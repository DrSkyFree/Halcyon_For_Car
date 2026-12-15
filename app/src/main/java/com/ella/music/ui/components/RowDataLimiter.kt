package com.ella.music.ui.components

import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Limits how many list rows may read their per-song metadata (audio quality, rating) at the
 * same time. Without it, scrolling a large library started dozens of file reads in parallel and
 * the disk contention showed up as dropped frames.
 */
object RowDataLimiter {
    private val semaphore = Semaphore(4)

    suspend fun <T> run(block: suspend () -> T): T = semaphore.withPermit { block() }
}
