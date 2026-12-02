package com.example.data.remote

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.data.model.SystemConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.UploadTask
import com.google.firebase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class LocalVideoMetadata(
    val fileName: String,
    val sizeBytes: Long,
    val mimeType: String
)

data class UploadTransferProgress(
    val uploadedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long,
    val completedParts: Long,
    val totalParts: Long,
    val resumableSessionUri: String?
)

data class CloudUploadResult(
    val videoUrl: String,
    val storagePath: String,
    val thumbnailUrl: String?,
    val subtitleUrl: String?
)

class CloudStorageUploader(private val context: Context) {

    private val storage by lazy { Firebase.storage }
    private val activeFirebaseTasks = ConcurrentHashMap<String, UploadTask>()
    private val pausedSessions = ConcurrentHashMap<String, Boolean>()
    private val cancelledSessions = ConcurrentHashMap<String, Boolean>()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    fun inspectUri(uri: Uri): LocalVideoMetadata {
        val resolver = context.contentResolver
        var fileName = "movie_${System.currentTimeMillis()}.mp4"
        var size = 0L
        resolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (cursor.moveToFirst()) {
                if (nameIdx >= 0) fileName = cursor.getString(nameIdx) ?: fileName
                if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
            }
        }
        val mime = resolver.getType(uri) ?: inferMimeType(fileName)
        return LocalVideoMetadata(fileName = fileName, sizeBytes = size.coerceAtLeast(1L), mimeType = mime)
    }

    private fun inferMimeType(fileName: String): String {
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".mkv") -> "video/x-matroska"
            lower.endsWith(".webm") -> "video/webm"
            lower.endsWith(".mov") -> "video/quicktime"
            lower.endsWith(".avi") -> "video/x-msvideo"
            lower.endsWith(".srt") -> "application/x-subrip"
            lower.endsWith(".vtt") -> "text/vtt"
            else -> "video/mp4"
        }
    }

    fun pauseUpload(sessionId: String) {
        pausedSessions[sessionId] = true
        activeFirebaseTasks[sessionId]?.pause()
    }

    fun cancelUpload(sessionId: String) {
        cancelledSessions[sessionId] = true
        pausedSessions[sessionId] = false
        activeFirebaseTasks.remove(sessionId)?.cancel()
    }

    suspend fun uploadMovieBundle(
        sessionId: String,
        userId: String,
        movieId: String,
        videoUri: Uri,
        videoMeta: LocalVideoMetadata,
        posterUri: Uri?,
        subtitleUri: Uri?,
        existingSessionUri: String?,
        startingOffsetBytes: Long,
        systemConfig: SystemConfig?,
        onProgress: suspend (UploadTransferProgress) -> Unit
    ): CloudUploadResult = withContext(Dispatchers.IO) {
        pausedSessions[sessionId] = false
        cancelledSessions[sessionId] = false

        val safeName = videoMeta.fileName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
        val storagePath = "users/$userId/movies/$movieId/$safeName"

        val customEndpoint = systemConfig?.customUploadEndpoint?.trim().orEmpty()
        val cdnBaseUrl = systemConfig?.cdnBaseUrl?.trim()?.trimEnd('/').orEmpty()

        val rawVideoUrl = if (customEndpoint.startsWith("https://")) {
            uploadViaResumableMultipartHttp(
                sessionId = sessionId,
                endpointUrl = customEndpoint,
                storagePath = storagePath,
                fileUri = videoUri,
                totalBytes = videoMeta.sizeBytes,
                mimeType = videoMeta.mimeType,
                startingOffsetBytes = startingOffsetBytes,
                onProgress = onProgress
            )
        } else {
            uploadViaFirebaseStorageResumable(
                sessionId = sessionId,
                storagePath = storagePath,
                fileUri = videoUri,
                totalBytes = videoMeta.sizeBytes,
                mimeType = videoMeta.mimeType,
                existingSessionUri = existingSessionUri,
                onProgress = onProgress
            )
        }

        val finalVideoUrl = if (cdnBaseUrl.startsWith("https://") && !rawVideoUrl.startsWith(cdnBaseUrl)) {
            if (customEndpoint.startsWith("https://")) {
                "$cdnBaseUrl/$storagePath"
            } else {
                rawVideoUrl
            }
        } else {
            rawVideoUrl
        }

        val thumbnailUrl = posterUri?.let { uri ->
            runCatching {
                val meta = inspectUri(uri)
                val posterPath = "users/$userId/movies/$movieId/poster_${meta.fileName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_")}"
                uploadSmallAssetToFirebaseStorage(posterPath, uri, meta.mimeType)
            }.getOrNull()
        }

        val subtitleUrl = subtitleUri?.let { uri ->
            runCatching {
                val meta = inspectUri(uri)
                val subPath = "users/$userId/movies/$movieId/sub_${meta.fileName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_")}"
                uploadSmallAssetToFirebaseStorage(subPath, uri, meta.mimeType)
            }.getOrNull()
        }

        CloudUploadResult(
            videoUrl = finalVideoUrl,
            storagePath = storagePath,
            thumbnailUrl = thumbnailUrl,
            subtitleUrl = subtitleUrl
        )
    }

    private suspend fun uploadSmallAssetToFirebaseStorage(
        storagePath: String,
        uri: Uri,
        mimeType: String
    ): String {
        val ref = storage.reference.child(storagePath)
        val metadata = StorageMetadata.Builder().setContentType(mimeType).build()
        ref.putFile(uri, metadata).await()
        return ref.downloadUrl.await().toString()
    }

    private suspend fun uploadViaFirebaseStorageResumable(
        sessionId: String,
        storagePath: String,
        fileUri: Uri,
        totalBytes: Long,
        mimeType: String,
        existingSessionUri: String?,
        onProgress: suspend (UploadTransferProgress) -> Unit
    ): String {
        val ref = storage.reference.child(storagePath)
        val metadata = StorageMetadata.Builder()
            .setContentType(mimeType)
            .setCustomMetadata("app", "24GB")
            .build()

        val parsedSessionUri = existingSessionUri
            ?.takeIf { it.startsWith("https://") }
            ?.let { runCatching { Uri.parse(it) }.getOrNull() }

        val chunkSize = 2_097_152L
        val totalParts = ((totalBytes + chunkSize - 1) / chunkSize).coerceAtLeast(1L)
        var lastTickTime = System.currentTimeMillis()
        var lastTickBytes = 0L

        return suspendCancellableCoroutine { cont ->
            val task = if (parsedSessionUri != null) {
                ref.putFile(fileUri, metadata, parsedSessionUri)
            } else {
                ref.putFile(fileUri, metadata)
            }
            activeFirebaseTasks[sessionId] = task

            cont.invokeOnCancellation {
                activeFirebaseTasks.remove(sessionId)
                task.pause()
            }

            task.addOnProgressListener { snapshot ->
                val transferred = snapshot.bytesTransferred
                val total = snapshot.totalByteCount.coerceAtLeast(totalBytes)
                val now = System.currentTimeMillis()
                val elapsedMs = (now - lastTickTime).coerceAtLeast(250L)
                val deltaBytes = (transferred - lastTickBytes).coerceAtLeast(0L)
                val speed = (deltaBytes * 1000L) / elapsedMs
                if (now - lastTickTime >= 600L) {
                    lastTickTime = now
                    lastTickBytes = transferred
                }
                val completedParts = (transferred / chunkSize).coerceAtMost(totalParts)
                val sessionStr = snapshot.uploadSessionUri?.toString()
                // Dispatch non-blocking progress update
                kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launchProgress {
                    onProgress(
                        UploadTransferProgress(
                            uploadedBytes = transferred,
                            totalBytes = total,
                            speedBytesPerSec = speed,
                            completedParts = completedParts,
                            totalParts = totalParts,
                            resumableSessionUri = sessionStr
                        )
                    )
                }
            }.addOnPausedListener {
                activeFirebaseTasks.remove(sessionId)
                if (cont.isActive) {
                    cont.resumeWithException(UploadPausedException("Upload paused by user"))
                }
            }.addOnCanceledListener {
                activeFirebaseTasks.remove(sessionId)
                if (cont.isActive) {
                    cont.resumeWithException(CancellationException("Upload cancelled"))
                }
            }.addOnFailureListener { error ->
                activeFirebaseTasks.remove(sessionId)
                if (cont.isActive) {
                    val friendly = mapStorageException(error)
                    cont.resumeWithException(IOException(friendly, error))
                }
            }.addOnSuccessListener {
                activeFirebaseTasks.remove(sessionId)
                ref.downloadUrl
                    .addOnSuccessListener { downloadUri ->
                        if (cont.isActive) cont.resume(downloadUri.toString())
                    }
                    .addOnFailureListener { err ->
                        if (cont.isActive) cont.resumeWithException(err)
                    }
            }
        }
    }

    private suspend fun uploadViaResumableMultipartHttp(
        sessionId: String,
        endpointUrl: String,
        storagePath: String,
        fileUri: Uri,
        totalBytes: Long,
        mimeType: String,
        startingOffsetBytes: Long,
        onProgress: suspend (UploadTransferProgress) -> Unit
    ): String {
        val chunkSize = 2_097_152L // 2 MB multipart chunks
        val totalParts = ((totalBytes + chunkSize - 1) / chunkSize).coerceAtLeast(1L)
        val idToken = Firebase.auth.currentUser?.getIdToken(false)?.await()?.token

        val resolver = context.contentResolver
        var offset = startingOffsetBytes.coerceIn(0L, totalBytes)
        var partNumber = (offset / chunkSize) + 1L
        var finalDownloadUrl = "${endpointUrl.trimEnd('/')}/$storagePath"

        resolver.openInputStream(fileUri)?.use { input ->
            var remainingToSkip = offset
            while (remainingToSkip > 0) {
                val skipped = input.skip(remainingToSkip)
                if (skipped <= 0) break
                remainingToSkip -= skipped
            }

            val buffer = ByteArray(chunkSize.toInt())
            while (offset < totalBytes) {
                if (cancelledSessions[sessionId] == true) {
                    throw CancellationException("Upload cancelled")
                }
                if (pausedSessions[sessionId] == true) {
                    throw UploadPausedException("Upload paused by user")
                }

                var bytesRead = 0
                while (bytesRead < buffer.size && offset + bytesRead < totalBytes) {
                    val read = input.read(buffer, bytesRead, buffer.size - bytesRead)
                    if (read == -1) break
                    bytesRead += read
                }
                if (bytesRead <= 0) break

                val partStart = offset
                val partEnd = offset + bytesRead - 1
                val chunkBytes = if (bytesRead == buffer.size) buffer else buffer.copyOf(bytesRead)

                var attempt = 0
                var lastErr: Exception? = null
                val startTime = System.currentTimeMillis()
                while (attempt < 3) {
                    try {
                        val body = object : RequestBody() {
                            override fun contentType() = mimeType.toMediaTypeOrNull()
                            override fun contentLength() = chunkBytes.size.toLong()
                            override fun writeTo(sink: BufferedSink) {
                                sink.write(chunkBytes)
                            }
                        }
                        val targetUrl = "${endpointUrl.trimEnd('/')}/$storagePath"
                        val reqBuilder = Request.Builder()
                            .url(targetUrl)
                            .put(body)
                            .header("Content-Range", "bytes $partStart-$partEnd/$totalBytes")
                            .header("X-Upload-Part", partNumber.toString())
                            .header("X-Upload-Total-Parts", totalParts.toString())
                        if (!idToken.isNullOrBlank()) {
                            reqBuilder.header("Authorization", "Bearer $idToken")
                        }
                        httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                            if (!resp.isSuccessful && resp.code != 308) {
                                throw IOException("Cloud endpoint HTTP ${resp.code}: ${resp.message}")
                            }
                            val bodyStr = resp.body?.string().orEmpty().trim()
                            if (bodyStr.startsWith("https://")) {
                                finalDownloadUrl = bodyStr
                            }
                        }
                        lastErr = null
                        break
                    } catch (e: Exception) {
                        lastErr = e
                        attempt++
                        if (attempt < 3) delay(1000L * attempt)
                    }
                }
                if (lastErr != null) throw lastErr

                offset += bytesRead
                val elapsedMs = (System.currentTimeMillis() - startTime).coerceAtLeast(100L)
                val speed = (bytesRead * 1000L) / elapsedMs
                onProgress(
                    UploadTransferProgress(
                        uploadedBytes = offset,
                        totalBytes = totalBytes,
                        speedBytesPerSec = speed,
                        completedParts = partNumber.coerceAtMost(totalParts),
                        totalParts = totalParts,
                        resumableSessionUri = finalDownloadUrl
                    )
                )
                partNumber++
            }
        } ?: throw IOException("Unable to read selected video file from device.")

        return finalDownloadUrl
    }

    suspend fun deleteCloudObjectIfOwned(storagePath: String) {
        if (storagePath.isBlank()) return
        try {
            storage.reference.child(storagePath).delete().await()
        } catch (e: Exception) {
            Log.w("CloudUploader", "Storage delete skipped for $storagePath: ${e.message}")
        }
    }

    private fun mapStorageException(error: Exception): String {
        return if (error is StorageException) {
            when (error.errorCode) {
                StorageException.ERROR_BUCKET_NOT_FOUND,
                StorageException.ERROR_PROJECT_NOT_FOUND ->
                    "Firebase Storage bucket is not activated yet. Enable Storage in the Firebase Console or configure a Custom Endpoint in Admin > Overview."
                StorageException.ERROR_NOT_AUTHORIZED,
                StorageException.ERROR_NOT_AUTHENTICATED ->
                    "Storage authorization denied. Verify Firebase Storage rules or sign in again."
                StorageException.ERROR_RETRY_LIMIT_EXCEEDED ->
                    "Network interruption during upload. Tap Retry to resume from last chunk."
                else -> error.localizedMessage ?: "Cloud upload failed (${error.errorCode})."
            }
        } else {
            error.localizedMessage ?: "Network upload failed. Tap Retry to resume."
        }
    }

    private val progressScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + Dispatchers.IO
    )

    private fun kotlinx.coroutines.CoroutineScope.launchProgress(block: suspend () -> Unit) {
        progressScope.launch {
            try {
                block()
            } catch (_: Exception) {
            }
        }
    }
}

class UploadPausedException(message: String) : Exception(message)
