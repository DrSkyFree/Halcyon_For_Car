package com.ella.music.storage

import android.content.ContentResolver
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * SAF 通道：遍历用户已授权的 tree uri。
 *
 * 直读通道看不见「用户只授权了 U 盘某个子目录」的场景，SAF 是那一场景的唯一入口；
 * 反过来，直读能覆盖整卷而 SAF 只能覆盖被授权的目录。两条通道互补，因此都要有。
 *
 * 代价是每次列目录都要过一次 provider（Binder 调用 + Cursor 解析），比直读慢得多。
 */
class SafFs(
    private val context: Context,
    private val treeUris: List<Uri>
) {

    /**
     * 遍历所有已授权目录，产出文件条目。
     *
     * @param onProgress 每产出一个条目回调一次（用于扫描进度）
     */
    suspend fun scan(onProgress: ((Int) -> Unit)? = null): List<FileEntry> =
        withContext(Dispatchers.IO) {
            if (treeUris.isEmpty()) return@withContext emptyList()
            val resolver = context.contentResolver
            val entries = ArrayList<FileEntry>()
            val queue = Channel<DirectoryTask>(Channel.UNLIMITED)
            coroutineScope {
                val workers = (1..PARALLELISM).map {
                    launch(Dispatchers.IO) {
                        for (task in queue) {
                            listDirectory(resolver, task, entries, onProgress, queue)
                        }
                    }
                }
                treeUris.forEach { treeUri ->
                    val documentId = runCatching {
                        DocumentsContract.getTreeDocumentId(treeUri)
                    }.getOrNull() ?: return@forEach
                    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                        treeUri,
                        documentId
                    )
                    queue.send(DirectoryTask(treeUri, documentId, childrenUri, "", 0))
                }
                queue.close()
                workers.forEach { it.join() }
            }
            entries
        }

    /** 一个待遍历的 SAF 目录任务。 */
    private data class DirectoryTask(
        val treeUri: Uri,
        val treeDocumentId: String,
        val childrenUri: Uri,
        val relativePath: String,
        val depth: Int
    )

    /** 列出一个 SAF 目录。 */
    private fun listDirectory(
        resolver: ContentResolver,
        task: DirectoryTask,
        entries: MutableList<FileEntry>,
        onProgress: ((Int) -> Unit)?,
        queue: Channel<DirectoryTask>
    ) {
        // 单目录读失败（U 盘刚被拔出、provider 失联）只跳过该目录。
        val cursor = runCatching {
            resolver.query(task.childrenUri, PROJECTION, null, null, null)
        }.getOrNull() ?: return
        cursor.use {
            // 第三方 provider 可能缺列，这里一律用安全取值，不因缺列整目录报废。
            val documentIdCol = it.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameCol = it.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeCol = it.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeCol = it.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            val modifiedCol = it.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
            while (it.moveToNext()) {
                val documentId = if (documentIdCol >= 0) it.getString(documentIdCol).orEmpty() else ""
                if (documentId.isEmpty()) continue
                val name = if (nameCol >= 0) it.getString(nameCol).orEmpty() else ""
                if (name.isEmpty()) continue
                if (name.startsWith('.')) continue
                val mimeType = if (mimeCol >= 0) it.getString(mimeCol).orEmpty() else ""
                val size = if (sizeCol >= 0) it.getLong(sizeCol) else 0L
                val modified = (if (modifiedCol >= 0) it.getLong(modifiedCol) else 0L) * 1000L
                val walkedRelative = if (task.relativePath.isEmpty()) {
                    name
                } else {
                    "${task.relativePath}/$name"
                }
                if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                    if (task.depth >= MAX_DEPTH) continue
                    val childChildrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                        task.treeUri,
                        documentId
                    )
                    queue.trySend(
                        DirectoryTask(
                            treeUri = task.treeUri,
                            treeDocumentId = task.treeDocumentId,
                            childrenUri = childChildrenUri,
                            relativePath = walkedRelative,
                            depth = task.depth + 1
                        )
                    )
                    continue
                }
                if (size <= 0L) continue
                if (!AudioMime.isAudioCandidate(mimeType, name)) continue
                val documentUri = DocumentsContract.buildDocumentUriUsingTree(
                    task.treeUri,
                    documentId
                )
                entries += FileEntry(
                    path = documentUri.toString(),
                    uri = documentUri.toString(),
                    absolutePath = null,
                    volumeIds = volumeIdsOf(documentId),
                    // 用 documentId 里的「卷内相对路径」而不是遍历出来的路径：
                    // 只有前者能与直读通道、MediaStore 的卷内路径对齐，跨通道去重才对得上。
                    relativePath = volumeRelativePathOf(documentId).ifBlank { walkedRelative },
                    displayName = name,
                    mimeType = AudioMime.of(name),
                    sizeBytes = size,
                    modifiedMs = modified,
                    source = FsSource.SAF
                )
                onProgress?.invoke(entries.size)
            }
        }
    }

    /**
     * 监听被授权目录的变化。
     *
     * 用 [ContentResolver.registerContentObserver] 挂在 tree uri 上（notifyForDescendants），
     * 而不是监听整机 DocumentsContract 变化：U 盘拔出时 provider 会先失联，
     * 挂在 tree uri 上的 observer 会随之收到一次变更通知，正好用于触发重扫。
     *
     * 加 [TRACK_DEBOUNCE_MS] 防抖，是因为一次拷贝几千首歌会连续触发几百次 onChange。
     */
    @OptIn(FlowPreview::class)
    fun observeChanges(): Flow<Unit> = callbackFlow {
        val handler = Handler(Looper.getMainLooper())
        val observers = treeUris.map { treeUri ->
            object : ContentObserver(handler) {
                override fun onChange(selfChange: Boolean, uri: Uri?) {
                    trySend(Unit)
                }
            }.also { observer ->
                runCatching {
                    context.contentResolver.registerContentObserver(treeUri, true, observer)
                }.onFailure { error ->
                    Log.w(TAG, "Unable to observe SAF tree $treeUri", error)
                }
            }
        }
        awaitClose {
            observers.forEach { observer ->
                runCatching { context.contentResolver.unregisterContentObserver(observer) }
            }
        }
    }.debounce(TRACK_DEBOUNCE_MS)

    /** SAF 的 document id 前半段是卷标识（与 StorageVolume 的 uuid 对应）。 */
    private fun volumeIdsOf(documentId: String): List<String> {
        if (!documentId.contains(':')) return emptyList()
        val volume = documentId.substringBefore(':').trim()
        return if (volume.isEmpty()) emptyList() else listOf(volume)
    }

    /** document id 的后半段是「卷内相对路径」。 */
    private fun volumeRelativePathOf(documentId: String): String {
        if (!documentId.contains(':')) return ""
        return documentId.substringAfter(':').trim('/')
    }

    companion object {
        private const val TAG = "SafFs"

        /**
         * 只查这 5 列：多查一列就多一次跨进程序列化，
         * 几万文件的 U 盘上这个开销是线性放大的。
         */
        private val PROJECTION = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )

        /** SAF 通道的目录级并发度（跨进程调用，低于直读）。 */
        private const val PARALLELISM = 4

        /** 最大遍历深度。 */
        private const val MAX_DEPTH = 12

        /** 变更通知防抖时间。 */
        const val TRACK_DEBOUNCE_MS = 500L
    }
}
