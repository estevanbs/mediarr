package com.mediarr.app.data.offline

import com.mediarr.app.data.api.ApiJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.Serializable
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.coroutineContext

@Serializable
internal data class ChunkRangeState(
    val index: Int,
    val start: Long,
    val end: Long,
    val downloaded: Long = 0L,
) {
    val totalLength: Long
        get() = (end - start + 1L).coerceAtLeast(0L)

    val isComplete: Boolean
        get() = downloaded >= totalLength
}

@Serializable
internal data class ChunkDownloadManifest(
    val totalBytes: Long,
    val mediaSourceId: String,
    val qualityKey: String,
    val chunks: List<ChunkRangeState>,
)

internal data class DownloadTransferResult(
    val totalBytes: Long,
    val usedParallelChunks: Boolean,
)

internal class ChunkedMediaDownloader(
    private val clientProvider: () -> OkHttpClient,
    private val parallelChunkCount: Int = DEFAULT_PARALLEL_CHUNKS,
    private val parallelMinBytes: Long = DEFAULT_PARALLEL_MIN_BYTES,
    private val ioBufferBytes: Int = DEFAULT_IO_BUFFER_BYTES,
) {
    private val manifestLock = Any()

    @Suppress("LongParameterList")
    suspend fun download(
        streamUrl: String,
        authHeader: String,
        tmpFile: File,
        chunksFile: File,
        mediaSourceId: String,
        qualityKey: String,
        expectedSize: Long,
        allowRangeAndParallel: Boolean,
        registerCall: (Call) -> Unit,
        unregisterCall: (Call) -> Unit,
        checkCancelled: () -> Unit,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): DownloadTransferResult {
        if (!allowRangeAndParallel) {
            chunksFile.delete()
            return downloadSingleStream(
                streamUrl = streamUrl,
                authHeader = authHeader,
                tmpFile = tmpFile,
                expectedSize = expectedSize,
                resumeFromBytes = 0L,
                registerCall = registerCall,
                unregisterCall = unregisterCall,
                checkCancelled = checkCancelled,
                onProgress = onProgress,
            )
        }

        // Fast path: resume an existing valid parallel chunk manifest without extra probe
        val existingManifest = loadMatchingManifest(chunksFile, tmpFile, mediaSourceId, qualityKey)
        if (existingManifest != null) {
            return downloadParallelChunks(
                streamUrl = streamUrl,
                authHeader = authHeader,
                tmpFile = tmpFile,
                chunksFile = chunksFile,
                manifest = existingManifest,
                registerCall = registerCall,
                unregisterCall = unregisterCall,
                checkCancelled = checkCancelled,
                onProgress = onProgress,
            )
        }

        val hasPartialFile = tmpFile.exists() && tmpFile.length() > 0L
        val shouldProbeRange = hasPartialFile || expectedSize <= 0L || expectedSize >= parallelMinBytes
        if (!shouldProbeRange) {
            return downloadSingleStream(
                streamUrl = streamUrl,
                authHeader = authHeader,
                tmpFile = tmpFile,
                expectedSize = expectedSize,
                resumeFromBytes = 0L,
                registerCall = registerCall,
                unregisterCall = unregisterCall,
                checkCancelled = checkCancelled,
                onProgress = onProgress,
            )
        }

        return probeAndDownload(
            streamUrl = streamUrl,
            authHeader = authHeader,
            tmpFile = tmpFile,
            chunksFile = chunksFile,
            mediaSourceId = mediaSourceId,
            qualityKey = qualityKey,
            expectedSize = expectedSize,
            registerCall = registerCall,
            unregisterCall = unregisterCall,
            checkCancelled = checkCancelled,
            onProgress = onProgress,
        )
    }

    @Suppress("LongParameterList")
    private suspend fun probeAndDownload(
        streamUrl: String,
        authHeader: String,
        tmpFile: File,
        chunksFile: File,
        mediaSourceId: String,
        qualityKey: String,
        expectedSize: Long,
        registerCall: (Call) -> Unit,
        unregisterCall: (Call) -> Unit,
        checkCancelled: () -> Unit,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): DownloadTransferResult {
        coroutineContext.ensureActive()
        checkCancelled()

        val probeReq = Request.Builder()
            .url(streamUrl)
            .header("Authorization", authHeader)
            .header("Range", "bytes=0-0")
            .get()
            .build()
        val probeCall = clientProvider().newCall(probeReq)
        registerCall(probeCall)
        var shouldParallelSize: Long? = null
        var singleResumeOffset: Long? = null
        var fallbackTotalSize = expectedSize

        try {
            probeCall.execute().use { resp ->
                if (resp.code == HTTP_PARTIAL_CONTENT) {
                    val totalSize = parseTotalBytesFromContentRange(resp.header("Content-Range"))
                    if (totalSize != null && totalSize >= parallelMinBytes && parallelChunkCount > 1) {
                        shouldParallelSize = totalSize
                    } else if (totalSize != null && totalSize > 0L) {
                        fallbackTotalSize = totalSize
                        val existing = if (tmpFile.exists()) tmpFile.length() else 0L
                        singleResumeOffset = if (existing in 1L until totalSize) existing else 0L
                    } else {
                        singleResumeOffset = 0L
                    }
                } else if (resp.isSuccessful) {
                    // Server ignored Range and returned 200 OK — consume directly to avoid a duplicate request
                    chunksFile.delete()
                    val copied = streamResponseToFile(
                        resp = resp,
                        tmpFile = tmpFile,
                        append = false,
                        startingBytes = 0L,
                        fallbackTotal = expectedSize,
                        checkCancelled = checkCancelled,
                        onProgress = onProgress,
                    )
                    return DownloadTransferResult(totalBytes = copied, usedParallelChunks = false)
                } else {
                    error("HTTP ${resp.code} while downloading media")
                }
            }
        } finally {
            unregisterCall(probeCall)
        }

        val parallelTotal = shouldParallelSize
        if (parallelTotal != null) {
            val manifest = buildInitialManifest(
                totalBytes = parallelTotal,
                mediaSourceId = mediaSourceId,
                qualityKey = qualityKey,
                chunkCount = parallelChunkCount,
            )
            RandomAccessFile(tmpFile, "rw").use { raf ->
                raf.setLength(parallelTotal)
            }
            saveManifest(chunksFile, manifest)
            return downloadParallelChunks(
                streamUrl = streamUrl,
                authHeader = authHeader,
                tmpFile = tmpFile,
                chunksFile = chunksFile,
                manifest = manifest,
                registerCall = registerCall,
                unregisterCall = unregisterCall,
                checkCancelled = checkCancelled,
                onProgress = onProgress,
            )
        }

        chunksFile.delete()
        return downloadSingleStream(
            streamUrl = streamUrl,
            authHeader = authHeader,
            tmpFile = tmpFile,
            expectedSize = fallbackTotalSize,
            resumeFromBytes = singleResumeOffset ?: 0L,
            registerCall = registerCall,
            unregisterCall = unregisterCall,
            checkCancelled = checkCancelled,
            onProgress = onProgress,
        )
    }

    @Suppress("LongParameterList")
    private suspend fun downloadParallelChunks(
        streamUrl: String,
        authHeader: String,
        tmpFile: File,
        chunksFile: File,
        manifest: ChunkDownloadManifest,
        registerCall: (Call) -> Unit,
        unregisterCall: (Call) -> Unit,
        checkCancelled: () -> Unit,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): DownloadTransferResult {
        val totalBytes = manifest.totalBytes
        val chunkProgress = manifest.chunks.map { AtomicLong(it.downloaded) }
        val totalCopied = AtomicLong(manifest.chunks.sumOf { it.downloaded })
        val lastProgressEmit = AtomicLong(0L)
        val lastManifestSave = AtomicLong(System.currentTimeMillis())

        fun snapshotManifest(): ChunkDownloadManifest {
            return manifest.copy(
                chunks = manifest.chunks.mapIndexed { idx, chunk ->
                    chunk.copy(downloaded = chunkProgress[idx].get().coerceAtMost(chunk.totalLength))
                },
            )
        }

        onProgress(totalCopied.get(), totalBytes)

        RandomAccessFile(tmpFile, "rw").use { raf ->
            val channel = raf.channel
            try {
                coroutineScope {
                    manifest.chunks.mapIndexed { idx, chunk ->
                        async(Dispatchers.IO) {
                            if (chunkProgress[idx].get() >= chunk.totalLength) return@async
                            downloadSingleChunk(
                                streamUrl = streamUrl,
                                authHeader = authHeader,
                                channel = channel,
                                chunk = chunk,
                                chunkDone = chunkProgress[idx],
                                totalCopied = totalCopied,
                                totalBytes = totalBytes,
                                lastProgressEmit = lastProgressEmit,
                                lastManifestSave = lastManifestSave,
                                registerCall = registerCall,
                                unregisterCall = unregisterCall,
                                checkCancelled = checkCancelled,
                                onProgress = onProgress,
                                onPersistManifest = { saveManifest(chunksFile, snapshotManifest()) },
                            )
                        }
                    }.awaitAll()
                }
                channel.force(false)
            } finally {
                val latest = snapshotManifest()
                val allDone = latest.chunks.all { it.isComplete }
                if (allDone) {
                    chunksFile.delete()
                } else {
                    saveManifest(chunksFile, latest)
                }
            }
        }

        val finalManifest = snapshotManifest()
        check(finalManifest.chunks.all { it.isComplete }) { "Incomplete parallel chunk download" }
        chunksFile.delete()
        onProgress(totalBytes, totalBytes)
        return DownloadTransferResult(totalBytes = totalBytes, usedParallelChunks = true)
    }

    @Suppress("LongParameterList")
    private suspend fun downloadSingleChunk(
        streamUrl: String,
        authHeader: String,
        channel: FileChannel,
        chunk: ChunkRangeState,
        chunkDone: AtomicLong,
        totalCopied: AtomicLong,
        totalBytes: Long,
        lastProgressEmit: AtomicLong,
        lastManifestSave: AtomicLong,
        registerCall: (Call) -> Unit,
        unregisterCall: (Call) -> Unit,
        checkCancelled: () -> Unit,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        onPersistManifest: () -> Unit,
    ) {
        coroutineContext.ensureActive()
        checkCancelled()

        val currentOffset = chunk.start + chunkDone.get()
        if (currentOffset > chunk.end) return

        val req = Request.Builder()
            .url(streamUrl)
            .header("Authorization", authHeader)
            .header("Range", "bytes=$currentOffset-${chunk.end}")
            .get()
            .build()
        val call = clientProvider().newCall(req)
        registerCall(call)
        try {
            call.execute().use { resp ->
                if (resp.code != HTTP_PARTIAL_CONTENT) {
                    error("HTTP ${resp.code} while downloading chunk ${chunk.index}")
                }
                val body = resp.body
                val expectedChunkRemaining = chunk.end - currentOffset + 1L
                var writtenForRequest = 0L
                var writePos = currentOffset
                val buffer = ByteArray(ioBufferBytes)

                body.byteStream().use { input ->
                    while (true) {
                        coroutineContext.ensureActive()
                        checkCancelled()
                        val read = input.read(buffer)
                        if (read == -1) break
                        val allowed = minOf(read.toLong(), expectedChunkRemaining - writtenForRequest).toInt()
                        if (allowed <= 0) break

                        val byteBuf = ByteBuffer.wrap(buffer, 0, allowed)
                        while (byteBuf.hasRemaining()) {
                            writePos += channel.write(byteBuf, writePos)
                        }
                        writtenForRequest += allowed
                        chunkDone.addAndGet(allowed.toLong())
                        val aggregate = totalCopied.addAndGet(allowed.toLong())

                        val now = System.currentTimeMillis()
                        val prevEmit = lastProgressEmit.get()
                        if (now - prevEmit >= PROGRESS_EMIT_INTERVAL_MS && lastProgressEmit.compareAndSet(prevEmit, now)) {
                            onProgress(aggregate.coerceAtMost(totalBytes), totalBytes)
                        }
                        val prevSave = lastManifestSave.get()
                        if (now - prevSave >= MANIFEST_SAVE_INTERVAL_MS && lastManifestSave.compareAndSet(prevSave, now)) {
                            onPersistManifest()
                        }
                    }
                }
                if (writtenForRequest < expectedChunkRemaining) {
                    error("Chunk ${chunk.index} ended early ($writtenForRequest / $expectedChunkRemaining bytes)")
                }
                onPersistManifest()
            }
        } finally {
            unregisterCall(call)
        }
    }

    @Suppress("LongParameterList")
    private suspend fun downloadSingleStream(
        streamUrl: String,
        authHeader: String,
        tmpFile: File,
        expectedSize: Long,
        resumeFromBytes: Long,
        registerCall: (Call) -> Unit,
        unregisterCall: (Call) -> Unit,
        checkCancelled: () -> Unit,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): DownloadTransferResult {
        coroutineContext.ensureActive()
        checkCancelled()

        val reqBuilder = Request.Builder()
            .url(streamUrl)
            .header("Authorization", authHeader)
            .get()
        if (resumeFromBytes > 0L) {
            reqBuilder.header("Range", "bytes=$resumeFromBytes-")
        }
        val call = clientProvider().newCall(reqBuilder.build())
        registerCall(call)
        try {
            call.execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("HTTP ${resp.code} while downloading media")
                }
                val isAppending = resumeFromBytes > 0L && resp.code == HTTP_PARTIAL_CONTENT
                val startBytes = if (isAppending) resumeFromBytes else 0L
                val totalFromRange = parseTotalBytesFromContentRange(resp.header("Content-Range"))
                val copied = streamResponseToFile(
                    resp = resp,
                    tmpFile = tmpFile,
                    append = isAppending,
                    startingBytes = startBytes,
                    fallbackTotal = totalFromRange ?: expectedSize,
                    checkCancelled = checkCancelled,
                    onProgress = onProgress,
                )
                return DownloadTransferResult(totalBytes = copied, usedParallelChunks = false)
            }
        } finally {
            unregisterCall(call)
        }
    }

    @Suppress("LongParameterList")
    private suspend fun streamResponseToFile(
        resp: Response,
        tmpFile: File,
        append: Boolean,
        startingBytes: Long,
        fallbackTotal: Long,
        checkCancelled: () -> Unit,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): Long {
        val body = resp.body
        val bodyLen = body.contentLength()
        val totalExpected = when {
            append && fallbackTotal > 0L -> fallbackTotal
            append && bodyLen > 0L -> startingBytes + bodyLen
            bodyLen > 0L -> bodyLen
            else -> fallbackTotal
        }
        var copied = startingBytes
        var lastEmit = 0L

        body.byteStream().use { input ->
            FileOutputStream(tmpFile, append).buffered(ioBufferBytes).use { output ->
                val buffer = ByteArray(ioBufferBytes)
                while (true) {
                    coroutineContext.ensureActive()
                    checkCancelled()
                    val read = input.read(buffer)
                    if (read == -1) break
                    output.write(buffer, 0, read)
                    copied += read
                    val now = System.currentTimeMillis()
                    if (now - lastEmit >= PROGRESS_EMIT_INTERVAL_MS) {
                        lastEmit = now
                        onProgress(copied, totalExpected)
                    }
                }
            }
        }
        onProgress(copied, totalExpected.coerceAtLeast(copied))
        return copied
    }

    private fun loadMatchingManifest(
        chunksFile: File,
        tmpFile: File,
        mediaSourceId: String,
        qualityKey: String,
    ): ChunkDownloadManifest? {
        if (!chunksFile.exists() || !tmpFile.exists()) return null
        return runCatching {
            val raw = chunksFile.readText()
            if (raw.isBlank()) return null
            val manifest = ApiJson.instance.decodeFromString(ChunkDownloadManifest.serializer(), raw)
            val matchesSource = manifest.mediaSourceId == mediaSourceId && manifest.qualityKey == qualityKey
            val matchesSize = manifest.totalBytes > 0L && tmpFile.length() == manifest.totalBytes
            if (matchesSource && matchesSize && manifest.chunks.isNotEmpty()) {
                manifest
            } else {
                null
            }
        }.getOrNull()
    }

    private fun saveManifest(chunksFile: File, manifest: ChunkDownloadManifest) {
        synchronized(manifestLock) {
            runCatching {
                val tmp = File(chunksFile.parentFile, "${chunksFile.name}.tmp")
                tmp.writeText(ApiJson.instance.encodeToString(ChunkDownloadManifest.serializer(), manifest))
                tmp.renameTo(chunksFile)
            }
        }
    }

    companion object {
        const val DEFAULT_PARALLEL_CHUNKS = 4
        const val DEFAULT_PARALLEL_MIN_BYTES = 20L * 1024L * 1024L // 20 MB
        const val DEFAULT_IO_BUFFER_BYTES = 256 * 1024 // 256 KB
        private const val HTTP_PARTIAL_CONTENT = 206
        private const val PROGRESS_EMIT_INTERVAL_MS = 350L
        private const val MANIFEST_SAVE_INTERVAL_MS = 1_500L

        internal fun parseTotalBytesFromContentRange(header: String?): Long? {
            if (header.isNullOrBlank()) return null
            val slashIdx = header.lastIndexOf('/')
            if (slashIdx == -1 || slashIdx + 1 >= header.length) return null
            val totalPart = header.substring(slashIdx + 1).trim()
            if (totalPart == "*") return null
            return totalPart.toLongOrNull()?.takeIf { it > 0L }
        }

        internal fun buildInitialManifest(
            totalBytes: Long,
            mediaSourceId: String,
            qualityKey: String,
            chunkCount: Int,
        ): ChunkDownloadManifest {
            val safeCount = chunkCount.coerceIn(1, 8).coerceAtMost(totalBytes.toInt().coerceAtLeast(1))
            val baseSize = totalBytes / safeCount
            val chunks = (0 until safeCount).map { idx ->
                val start = idx * baseSize
                val end = if (idx == safeCount - 1) totalBytes - 1L else ((idx + 1) * baseSize) - 1L
                ChunkRangeState(index = idx, start = start, end = end, downloaded = 0L)
            }
            return ChunkDownloadManifest(
                totalBytes = totalBytes,
                mediaSourceId = mediaSourceId,
                qualityKey = qualityKey,
                chunks = chunks,
            )
        }
    }
}
