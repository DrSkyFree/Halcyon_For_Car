package com.ella.music.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ella.music.data.FileNameParseMode
import com.ella.music.data.PlaylistBatchImportResult
import com.ella.music.data.PlaylistBatchExportResult
import com.ella.music.data.PlaylistExportResult
import com.ella.music.data.PlaylistExportFormat
import com.ella.music.data.PlaylistImportResult
import com.ella.music.data.PlaylistImportMode
import com.ella.music.data.PlaylistStore
import com.ella.music.data.SettingsManager
import com.ella.music.data.PlaybackHistoryEntry
import com.ella.music.data.PlaybackHistorySource
import com.ella.music.data.PlaybackStatsStore
import com.ella.music.data.SongPlaybackStats
import com.ella.music.data.ArtistCoverRepository
import com.ella.music.data.ArtistCoverAsset
import com.ella.music.data.ArtistImageRepository
import com.ella.music.data.matchesArtistName
import com.ella.music.data.model.Album
import com.ella.music.data.model.AudioInfo
import com.ella.music.data.model.Song
import com.ella.music.data.scanner.UsbMountWatcher
import com.ella.music.data.model.SongTagInfo
import com.ella.music.data.metadata.AudioTagInfo
import com.ella.music.data.metadata.AudioCoverInfo
import com.ella.music.data.model.UserPlaylist
import com.ella.music.data.model.albumIdentityId
import com.ella.music.data.repository.CoverUsage
import com.ella.music.data.repository.MusicRepository
import com.ella.music.ui.analytics.prewarmLibraryAnalysisCache
import com.ella.music.ui.components.clearArtworkModelMemoryCache
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

class MainViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        /** U 盘事件去抖窗口：一次插拔的多个广播合并成一次重扫。 */
        private const val USB_VOLUME_RESCAN_DEBOUNCE_MS = 1_500L
    }

    val repository = MusicRepository.getInstance(application)
    val settingsManager = SettingsManager.getInstance(application)
    private val artistCoverRepository = ArtistCoverRepository.getInstance(application)
    private val playlistStore = PlaylistStore.getInstance(application)
    private val playbackStatsStore = PlaybackStatsStore.getInstance(application)
    private val aiCoordinator = MainViewModelAiCoordinator(getApplication(), settingsManager, repository)

    val songs: StateFlow<List<Song>> = repository.songs

    private val playlistCoordinator = MainViewModelPlaylistCoordinator(
        playlistStore = playlistStore,
        settingsManager = settingsManager,
        scope = viewModelScope,
        currentSongs = { songs.value },
        resolveSongForPlaylist = { song -> repository.resolveSongForPlayback(song) }
    )

    val albums: StateFlow<List<Album>> = repository.albums

    val isScanning: StateFlow<Boolean> = repository.isScanning
    val scanProgress: StateFlow<Int> = repository.scanProgress
    val scanSummaryEvents = repository.scanSummaryEvents
    val playbackStats: StateFlow<List<SongPlaybackStats>> = playbackStatsStore.stats
    /** Immediate sessions used by the home-page "recently played" list. */
    // 车机版裁剪（D-03）：Last.fm 打卡与网易云/插件云端历史全部下线，只保留本地历史。
    val recentPlaybackHistory: StateFlow<List<PlaybackHistoryEntry>> = playbackStatsStore.recentHistory
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Qualified history: local sessions appear only after the configured #419 threshold. */
    val playbackHistory: StateFlow<List<PlaybackHistoryEntry>> = playbackStatsStore.history
        .map { local -> local.filter(PlaybackHistoryEntry::playCounted) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val dailyListenMs: StateFlow<Map<String, Long>> = playbackStatsStore.dailyListenMs
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    suspend fun removePlaybackHistoryEntry(entry: PlaybackHistoryEntry) {
        if (entry.source == PlaybackHistorySource.LOCAL) {
            playbackStatsStore.removeHistoryEntry(entry)
        }
    }

    suspend fun removeRecentPlaybackHistoryEntry(entry: PlaybackHistoryEntry) {
        if (entry.source == PlaybackHistorySource.LOCAL) {
            playbackStatsStore.removeRecentHistoryEntry(entry)
        }
    }

    suspend fun removeRecentPlaybackHistoryEntries(entries: Collection<PlaybackHistoryEntry>) {
        playbackStatsStore.removeRecentHistoryEntries(entries)
    }
    suspend fun localSearchSnapshot() = repository.localSearchSnapshot()

    // 车机版裁剪（D-02/D-03）：远程曲库与在线账号歌单下线，只保留本地歌单。
    val playlists: StateFlow<List<UserPlaylist>> = playlistStore.playlists
        .stateIn(viewModelScope, SharingStarted.Eagerly, playlistStore.playlists.value)
    private val _libraryCacheLoaded = MutableStateFlow(false)
    val libraryCacheLoaded: StateFlow<Boolean> = _libraryCacheLoaded.asStateFlow()
    private val _ratingRevision = MutableStateFlow(0)
    val ratingRevision: StateFlow<Int> = _ratingRevision.asStateFlow()

    private val _selectedTab = MutableStateFlow(0)
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()
    private var scanJob: Job? = null
    private var cachedLibraryLoadJob: Job? = null
    private val librarySourceSwitchGeneration = AtomicLong(0L)
    private var searchSnapshotPrewarmJob: Job? = null
    private var autoScanRequested = false
    @Volatile private var usbVolumeRescanJob: Job? = null
    @Volatile private var incrementalRescanPending = false
    private val metadataCategoryItemsCache = ConcurrentHashMap<String, MetadataCategoryItemsCacheEntry>()

    val metadataBatchEditor = MetadataCategoryBatchEditor(viewModelScope,
        write = repository::writeCategoryTagForBatch, publish = repository::publishCategoryTagEdits)

    init {
        viewModelScope.launch {
            settingsManager.customMetadataCategories.distinctUntilChanged().collect { categories ->
                metadataCategoryItemsCache.clear()
                com.ella.music.data.CustomCategoryConfigStore.update(categories)
            }
        }
        viewModelScope.launch {
            combine(settingsManager.customMetadataCategories, songs) { categories, library ->
                categories.isNotEmpty() && library.any { !it.customTagsLoaded &&
                    (it.path.startsWith("/") || it.path.startsWith("content://") || it.path.startsWith("file://")) }
            }.distinctUntilChanged().collect { needed -> if (needed) repository.hydrateCustomCategoryTags() }
        }
        viewModelScope.launchNameSplitConfigObservers(
            settingsManager = settingsManager,
            onNameSplitConfigChanged = { metadataCategoryItemsCache.clear() },
            onAlbumIdentityConfigChanged = { repository.rebuildAlbumAggregation() }
        )
        // Start restoring the persisted library before the first composition. Previously the
        // activity waited for a post-frame LaunchedEffect, so every cold start rendered empty
        // collections once and then visibly rebuilt them from cache.
        loadCachedLibrary()
        scanMusicIfAutoEnabled()
        // U 盘热插拔：卷挂载 / 拔出 / 内容变化后自动重扫，10 秒内生效。
        viewModelScope.launch {
            UsbMountWatcher.events.collect {
                // 一次插拔会连发多个广播与轮询事件，这里做去抖，避免反复重扫。
                usbVolumeRescanJob?.cancel()
                usbVolumeRescanJob = viewModelScope.launch {
                    delay(USB_VOLUME_RESCAN_DEBOUNCE_MS)
                    if (settingsManager.librarySource.first() == SettingsManager.LIBRARY_SOURCE_LOCAL) {
                        scanMusic(refreshMediaStore = false)
                    }
                }
            }
        }
    }

    fun scanMusic(
        fullRescan: Boolean = false,
        deepRescan: Boolean? = null,
        refreshMediaStore: Boolean = true
    ) {
        if (scanJob?.isActive == true || isScanning.value) {
            if (!fullRescan) {
                // The running pass may have read older folder settings; run once more afterwards
                // instead of dropping this request (#117). Hook whichever scan is running now.
                if (!incrementalRescanPending) {
                    incrementalRescanPending = true
                    scanJob?.invokeOnCompletion { cause ->
                        if (incrementalRescanPending) {
                            incrementalRescanPending = false
                            if (cause == null) viewModelScope.launch { scanMusic() }
                        }
                    }
                }
                return
            }
            // A complete scan must replace an in-flight incremental pass; otherwise newly
            // copied files in custom folders stay invisible until MediaStore catches up.
            scanJob?.cancel()
        }
        incrementalRescanPending = false
        scanJob = viewModelScope.launch {
            awaitCachedLibraryRestoreBeforeScanning()
            val effectiveDeepRescan = deepRescan ?: (fullRescan || settingsManager.fullTagSearchEnabled.first())
            scanFromCurrentSettings(
                fullRescan = fullRescan,
                deepRescan = effectiveDeepRescan,
                refreshMediaStore = refreshMediaStore
            )
        }
    }

    fun setLibrarySource(source: String, forceRefresh: Boolean = false) {
        val requestedSource = SettingsManager.normalizeLibrarySource(source)
        val switchGeneration = librarySourceSwitchGeneration.incrementAndGet()
        scanJob?.cancel()
        scanJob = null
        repository.finishScanning()
        cachedLibraryLoadJob?.cancel()
        cachedLibraryLoadJob = null
        // Invalidate any previous remote page callbacks immediately; a cancelled fetch may still
        // finish an in-flight response while the next DataStore write is being committed.
        repository.clearInMemoryLibrary()
        _libraryCacheLoaded.value = false
        viewModelScope.launch sourceSwitch@{
            settingsManager.setLibrarySource(requestedSource)
            if (switchGeneration != librarySourceSwitchGeneration.get()) return@sourceSwitch
            scanJob = viewModelScope.launch sourceLoad@{
                if (switchGeneration != librarySourceSwitchGeneration.get()) return@sourceLoad
                // 车机版裁剪（D-02）：只保留本地曲库
                repository.loadCachedLibrary()
                scanFromCurrentSettings(fullRescan = false, deepRescan = false)
                if (switchGeneration == librarySourceSwitchGeneration.get()) {
                    _libraryCacheLoaded.value = true
                }
            }
        }
    }

    fun fullRescanMusic() {
        scanMusic(fullRescan = true, deepRescan = true)
    }

    /**
     * 文件名解析顺序变更：先作废按旧顺序归类出来的缓存，再重扫。
     *
     * 不作废缓存的话，扫描会直接命中旧结果，用户看不到歌手 / 歌名的变化。
     */
    fun setFileNameParseMode(mode: FileNameParseMode) {
        viewModelScope.launch {
            settingsManager.setFileNameParseMode(mode)
            repository.invalidateFileNameParseCache()
            scanMusic()
        }
    }

    /**
     * Refreshes (re-scans) the songs within the given [folders] and **merges** the results into
     * the current library. Unlike [scanMusicForFolders], this does NOT replace the entire library —
     * it only re-scans the specified folders for metadata/cover updates and adds any newly-found
     * songs in those folders, leaving all other library entries untouched.
     *
     * Use this for the "文件夹歌单" (folder playlist) refresh action.
     */
    fun refreshFolderPlaylistFolders(folders: List<String>) {
        if (scanJob?.isActive == true || isScanning.value) return
        val normalizedFolders = folders.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (normalizedFolders.isEmpty()) return
        scanJob = viewModelScope.launch {
            val ownerJob = currentCoroutineContext()[Job]
            awaitCachedLibraryRestoreBeforeScanning()
            repository.startScanning()
            val summary = try {
                val minDuration = settingsManager.minDurationSec.first() * 1000L
                val filterVideoFiles = settingsManager.filterVideoFiles.first()
                repository.refreshFolders(
                    folders = normalizedFolders,
                    minDurationMs = minDuration,
                    deepMetadata = true,
                    filterVideoFiles = filterVideoFiles
                )
            } finally {
                if (scanJob === ownerJob) {
                    repository.finishScanning()
                    scanJob = null
                }
            }
            repository.emitScanSummary(summary)
            preloadLibrarySearchSnapshot()
            withContext(Dispatchers.IO) {
                prewarmLibraryAnalysisCache(getApplication(), songs.value, this@MainViewModel)
            }
        }
    }

    fun scanMusicIfAutoEnabled() {
        if (autoScanRequested) return
        autoScanRequested = true
        if (scanJob?.isActive == true || isScanning.value) return
        scanJob = viewModelScope.launch {
            awaitCachedLibraryRestoreBeforeScanning()
            if (!settingsManager.coldStartAutoScan.first()) return@launch
            // 车机版裁剪（D-02）：只有本地曲库一种来源。
            scanFromCurrentSettings(fullRescan = false, deepRescan = false)
        }
    }

    /**
     * A cache restore and a full scan both replace the entire library state. Let the lightweight
     * restore finish first so an old on-disk snapshot cannot win a race after a user-initiated
     * scan has already discovered moved files and rebuilt their metadata.
     */
    private suspend fun awaitCachedLibraryRestoreBeforeScanning() {
        cachedLibraryLoadJob?.takeIf { it.isActive }?.join()
    }

    private suspend fun scanFromCurrentSettings(
        fullRescan: Boolean = false,
        deepRescan: Boolean = fullRescan,
        refreshMediaStore: Boolean = false
    ) {
        val includeFolders = settingsManager.scanIncludeFolders.first().toFolderFilterList()
        scanWithIncludeFolders(
            includeFolders = includeFolders,
            fullRescan = fullRescan,
            deepRescan = deepRescan,
            refreshMediaStore = refreshMediaStore
        )
    }

    private suspend fun scanWithIncludeFolders(
        includeFolders: List<String>,
        preferExplicitFolders: Boolean = false,
        fullRescan: Boolean = false,
        deepRescan: Boolean = fullRescan,
        refreshMediaStore: Boolean = false
    ) {
        val ownerJob = currentCoroutineContext()[Job]
        repository.startScanning()
        val completedSummary = try {
            val minDuration = settingsManager.minDurationSec.first() * 1000L
            val excludeFolders = settingsManager.scanExcludeFolders.first().toFolderFilterList()
            val useAndroidMediaLibrary = settingsManager.useAndroidMediaLibrary.first()
            val fullTagSearchEnabled = settingsManager.fullTagSearchEnabled.first()
            val filterVideoFiles = settingsManager.filterVideoFiles.first()
            // The media-store source and deep-tag indexing are independent preferences.  In
            // particular, disabling full tag search must not silently turn the media-store
            // source back on, otherwise the UI cannot honour an explicit "off" choice.
            val effectiveUseAndroidMediaLibrary = useAndroidMediaLibrary
            // A long-press full scan is intentionally stronger than the normal full-tag-search
            // preference: it re-reads tags and also checks configured folders that MediaStore may
            // not have indexed yet.
            val effectiveDeepRescan = fullRescan || (deepRescan && fullTagSearchEnabled)
            val scanIncludeFolders = when {
                preferExplicitFolders -> includeFolders
                effectiveUseAndroidMediaLibrary -> emptyList()
                else -> includeFolders.ifEmpty { listOf("__ella_no_custom_folder__") }
            }
            val filesystemFallbackFolders = when {
                preferExplicitFolders -> includeFolders
                includeFolders.isNotEmpty() -> includeFolders
                else -> scanIncludeFolders
            }
            var summary = repository.scanMusic(
                minDuration,
                scanIncludeFolders,
                excludeFolders,
                fullRescan = fullRescan,
                deepRescan = effectiveDeepRescan,
                deepMetadataEnabled = fullRescan || fullTagSearchEnabled,
                filesystemFallbackFolders = filesystemFallbackFolders,
                filterVideoFiles = filterVideoFiles,
                refreshMediaStore = refreshMediaStore
            )
            if (!preferExplicitFolders && summary.total == 0 && includeFolders.isNotEmpty() && (fullRescan || useAndroidMediaLibrary)) {
                summary = repository.scanMusic(
                    minDuration,
                    includeFolders,
                    excludeFolders,
                    fullRescan = fullRescan,
                    deepRescan = effectiveDeepRescan,
                    deepMetadataEnabled = fullRescan || fullTagSearchEnabled,
                    filterVideoFiles = filterVideoFiles,
                    refreshMediaStore = refreshMediaStore
                )
            }
            val usbFolderUris = settingsManager.usbFolderUris.first()
                .split('\n')
                .map { it.trim() }
                .filter { it.isNotBlank() }
            if (usbFolderUris.isNotEmpty()) {
                val uris = usbFolderUris.mapNotNull { runCatching { Uri.parse(it) }.getOrNull() }
                repository.scanUsbFolders(
                    usbUris = uris,
                    minDurationMs = minDuration,
                    deepMetadata = effectiveDeepRescan
                )
            }
            summary
        } finally {
            if (scanJob === ownerJob) {
                repository.finishScanning()
                // Release the scan gate as soon as the repository scan is done. Search/cache
                // prewarming below is intentionally best-effort and must not block a new scan.
                scanJob = null
            }
        }
        repository.emitScanSummary(completedSummary)
        preloadLibrarySearchSnapshot()
        withContext(Dispatchers.IO) {
            prewarmLibraryAnalysisCache(getApplication(), songs.value, this@MainViewModel)
        }
    }

    fun loadCachedLibrary() {
        if (_libraryCacheLoaded.value || cachedLibraryLoadJob?.isActive == true) return
        cachedLibraryLoadJob = viewModelScope.launch(Dispatchers.IO) {
            // 车机版裁剪（D-02）：远程曲库下线，启动只恢复本地缓存。
            repository.loadCachedLibrary()
            _libraryCacheLoaded.value = true
            preloadLibrarySearchSnapshot()
        }
    }

    fun preloadLibrarySearchSnapshot() {
        val currentSongs = songs.value
        if (currentSongs.isEmpty()) return
        searchSnapshotPrewarmJob?.cancel()
        searchSnapshotPrewarmJob = viewModelScope.launch(Dispatchers.IO) {
            // Prewarm a cheap base snapshot immediately so the first search can hit cached
            // normalized song fields. Deeper tag fields are enriched in a second pass.
            repository.preloadLibrarySearchSnapshot(currentSongs)
            repository.preloadSongRatings(currentSongs)
            if (settingsManager.fullTagSearchEnabled.first()) {
                repository.preloadSongTagInfos(currentSongs)
                repository.preloadLibrarySearchSnapshot(currentSongs, refreshExisting = true)
            }
        }
    }

    suspend fun updateSongModifiedTime(song: Song, modifiedAtMs: Long): Boolean =
        repository.updateSongModifiedTime(song, modifiedAtMs)

    fun getSongsForAlbum(albumId: Long): List<Song> {
        return repository.getSongsForAlbum(albumId)
    }

    fun getSongsForArtist(artistName: String, includeAlbumArtist: Boolean = false): List<Song> {
        return filterSongsForArtist(
            songs = songs.value,
            artistName = artistName,
            includeAlbumArtist = includeAlbumArtist
        )
    }

    fun getParticipatedAlbumsForArtist(artistName: String): List<Album> {
        val artistSongs = getSongsForArtist(artistName)
        val artistAlbumIds = artistSongs.map { it.albumIdentityId() }.toSet()
        return albums.value
            .filter { it.id in artistAlbumIds }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    fun getReleaseAlbumsForArtist(artistName: String): List<Album> {
        return albums.value
            .filter { it.albumArtist.isNotBlank() && it.albumArtist.matchesArtistName(artistName) }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    fun hasAlbumArtistTags(): Boolean {
        return songs.value.any { it.albumArtist.isNotBlank() } || albums.value.any { it.albumArtist.isNotBlank() }
    }

    fun getMetadataCategoryItems(type: String): List<MetadataCategoryItem> {
        return getMetadataCategoryItems(songs.value, type)
    }

    fun getMetadataCategoryItems(
        songs: List<Song>,
        type: String
    ): List<MetadataCategoryItem> {
        val cacheKey = "$type:${System.identityHashCode(songs)}"
        metadataCategoryItemsCache[cacheKey]?.let { return it.items }
        val items = buildMetadataCategoryItems(songs, type)
        metadataCategoryItemsCache.entries.removeIf { (key, _) -> key.startsWith("$type:") && key != cacheKey }
        metadataCategoryItemsCache[cacheKey] = MetadataCategoryItemsCacheEntry(items)
        return items
    }

    fun getMetadataCategoryCounts(types: Collection<String>): Map<String, Int> {
        return countMetadataCategories(songs.value, types)
    }

    fun getSongsForMetadataCategory(type: String, name: String): List<Song> {
        return filterSongsForMetadataCategory(songs.value, type, name)
    }

    fun getSongsForMetadataCategories(type: String, names: Collection<String>): List<Song> {
        return filterSongsForMetadataCategories(songs.value, type, names)
    }

    fun hasMetadataCategory(type: String, name: String): Boolean {
        return containsMetadataCategory(songs.value, type, name)
    }

    fun getAlbumArtUri(albumId: Long) = repository.getAlbumArtUri(albumId)

    fun getCoverArtBitmap(song: Song) = repository.getCoverArtBitmap(song, 128, CoverUsage.ListThumbnail)

    fun getMiniPlayerCoverArtBitmap(song: Song) =
        repository.getCoverArtBitmap(song, 512, CoverUsage.Player)

    fun getCoverArtBitmap(song: Song, maxSize: Int) = repository.getCoverArtBitmap(song, maxSize, CoverUsage.ListThumbnail)

    fun getAlbumCoverArtBitmap(song: Song) = repository.getCoverArtBitmap(song, 512, CoverUsage.AlbumGrid)

    fun getArtistCoverArtBitmap(song: Song) = repository.getCoverArtBitmap(song, 512, CoverUsage.ArtistImage)

    fun getLargeCoverArtBitmap(song: Song) = repository.getCoverArtBitmap(song, 1200, CoverUsage.Player)

    fun getOriginalCoverModel(song: Song): Any? = repository.getOriginalCoverModel(song)

    fun getArtistCoverModel(song: Song): Any? = repository.getArtistCoverModel(song)

    fun getReplayGain(song: Song): Float? {
        return repository.getReplayGain(song)
    }

    fun getAudioQualityInfo(song: Song): AudioInfo = repository.getAudioQualityInfo(song)
    val audioQualityRevision: Long get() = repository.audioQualityRevision

    fun getAudioInfo(song: Song): AudioInfo {
        return repository.getAudioInfo(song)
    }

    fun getSongTagInfo(song: Song): SongTagInfo {
        return repository.getSongTagInfo(song)
    }

    fun getArtistCoverUri(artistName: String, folderLocation: String): Uri? {
        return artistCoverRepository.getArtistCoverUri(artistName, folderLocation)
    }

    fun getArtistCoverAsset(artistName: String, folderLocation: String): ArtistCoverAsset? {
        return artistCoverRepository.getArtistCoverAsset(artistName, folderLocation)
    }

    fun getArtistCoverAssets(artistName: String, folderLocation: String): List<ArtistCoverAsset> {
        return artistCoverRepository.getArtistCoverAssets(artistName, folderLocation)
    }

    suspend fun getFiveStarSongs(): List<Song> = withContext(Dispatchers.IO) {
        songs.value.filter { repository.getSongRating(it) >= 5 }
    }

    fun getSongRating(song: Song): Int = repository.getSongRating(song)

    suspend fun writeSongRating(song: Song, rating: Int): Result<Song?> {
        val result = repository.writeSongRating(song, rating)
        if (result.isSuccess) {
            _ratingRevision.value += 1
        }
        return result
    }

    suspend fun writeSongCustomTag(song: Song, key: String, value: String): Result<Song?> =
        repository.writeSongCustomTag(song, key, value)

    suspend fun keepSongModifiedTime(song: Song) = repository.keepSongModifiedTime(song)

    suspend fun writeSongMetadata(song: Song, tags: AudioTagInfo): Result<Song?> {
        val result = repository.writeSongMetadata(song, tags)
        if (result.isSuccess && tags.rating != null) {
            _ratingRevision.value += 1
        }
        return result
    }

    suspend fun writeSongEmbeddedCover(song: Song, cover: AudioCoverInfo?): Result<Song?> =
        repository.writeSongEmbeddedCover(song, cover)

    fun getFullAudioTagInfo(song: Song): AudioTagInfo? =
        repository.getFullAudioTagInfo(song)

    suspend fun interpretSongWithOpenAi(song: Song): String =
        aiCoordinator.interpretSong(song)

    suspend fun chatWithOpenAiLibraryAssistant(
        message: String,
        conversationHistory: List<Pair<String, String>> = emptyList(),
        maxPlayableItems: Int = 30
    ): AiLibraryChatResult =
        aiCoordinator.chatWithLibrary(
            librarySongs = songs.value,
            playbackStats = playbackStats.value,
            playbackHistory = playbackHistory.value,
            message = message,
            conversationHistory = conversationHistory,
            maxPlayableItems = maxPlayableItems
        )

    suspend fun clearDownloadedArtistImageCache() {
        ArtistImageRepository.clearDownloadedCache(getApplication())
    }

    suspend fun resolveSongForPlayback(song: Song): Song =
        repository.resolveSongForPlayback(song)

    suspend fun songMatchesSearchSnapshot(song: Song, query: String): Boolean =
        repository.songMatchesSearchSnapshot(song, query, includeFullTags = settingsManager.fullTagSearchEnabled.first())

    suspend fun filterSongsBySearchSnapshot(songs: List<Song>, query: String): List<Song> =
        repository.filterSongsBySearchSnapshot(songs, query, includeFullTags = settingsManager.fullTagSearchEnabled.first())

    fun clearLibrarySnapshotCache() {
        viewModelScope.launch {
            repository.clearLibrarySnapshotCache()
        }
    }

    fun refreshSongAfterExternalEdit(song: Song, onUpdated: (Song?) -> Unit = {}) {
        viewModelScope.launch {
            onUpdated(repository.refreshSongAfterExternalEdit(song))
        }
    }

    fun playlistSongs(playlist: UserPlaylist): List<Song> {
        return playlistCoordinator.playlistSongs(playlist)
    }

    fun playlistSongsById(playlists: List<UserPlaylist>): Map<String, List<Song>> =
        playlistCoordinator.playlistSongsById(playlists)

    fun createPlaylist(name: String, onCreated: (UserPlaylist?) -> Unit = {}) {
        playlistCoordinator.createPlaylist(name, onCreated)
    }

    fun renamePlaylist(id: String, newName: String, onRenamed: (Boolean) -> Unit = {}) {
        playlistCoordinator.renamePlaylist(id, newName, onRenamed)
    }

    fun deletePlaylist(id: String) {
        playlistCoordinator.deletePlaylist(id)
    }

    fun deletePlaylists(ids: Set<String>) {
        playlistCoordinator.deletePlaylists(ids)
    }

    fun removeSongFromPlaylist(playlistId: String, songKey: String) {
        playlistCoordinator.removeSongFromPlaylist(playlistId, songKey)
    }

    fun removeSongsFromPlaylist(playlistId: String, songKeys: Set<String>) {
        playlistCoordinator.removeSongsFromPlaylist(playlistId, songKeys)
    }

    fun addSongsToPlaylist(playlistId: String, songs: Collection<Song>, appendToEnd: Boolean = false) {
        playlistCoordinator.addSongsToPlaylist(playlistId, songs, appendToEnd)
    }

    fun reorderPlaylistSongs(playlistId: String, orderedKeys: List<String>) {
        playlistCoordinator.reorderPlaylistSongs(playlistId, orderedKeys)
    }

    fun reorderPlaylists(orderedIds: List<String>) {
        playlistCoordinator.reorderPlaylists(orderedIds)
    }

    fun importLocalPlaylist(uri: Uri, onResult: (Result<PlaylistImportResult>) -> Unit) {
        playlistCoordinator.importLocalPlaylist(uri, onResult)
    }

    fun importLocalPlaylists(
        uris: List<Uri>,
        mode: PlaylistImportMode = PlaylistImportMode.MergeKeepExisting,
        onResult: (Result<PlaylistBatchImportResult>) -> Unit
    ) {
        playlistCoordinator.importLocalPlaylists(uris, mode, onResult)
    }

    fun scanLocalPlaylistFiles(
        onResult: (Result<PlaylistBatchImportResult>) -> Unit = {}
    ) {
        playlistCoordinator.scanLocalPlaylistFiles(onResult)
    }

    fun exportLocalPlaylist(
        playlist: UserPlaylist,
        uri: Uri,
        format: PlaylistExportFormat = PlaylistExportFormat.PlainText,
        onResult: (Result<PlaylistExportResult>) -> Unit
    ) {
        playlistCoordinator.exportLocalPlaylist(playlist, uri, format, onResult)
    }

    fun exportLocalPlaylists(
        playlists: List<UserPlaylist>,
        treeUri: Uri,
        format: PlaylistExportFormat = PlaylistExportFormat.PlainText,
        onResult: (Result<PlaylistBatchExportResult>) -> Unit
    ) {
        playlistCoordinator.exportLocalPlaylists(playlists, treeUri, format, onResult)
    }

    fun deleteSongs(songs: Collection<Song>) {
        if (songs.isEmpty()) return
        viewModelScope.launch {
            runCatching { repository.deleteSongs(songs) }
        }
    }

    suspend fun deleteSongsResult(songs: Collection<Song>): Result<Int> {
        if (songs.isEmpty()) return Result.success(0)
        return runCatching { repository.deleteSongs(songs) }
    }

    fun removeSongsFromLibrary(songs: Collection<Song>) {
        if (songs.isEmpty()) return
        viewModelScope.launch {
            repository.removeSongsFromLibrary(songs)
        }
    }

}

private data class MetadataCategoryItemsCacheEntry(
    val items: List<MetadataCategoryItem>
)
