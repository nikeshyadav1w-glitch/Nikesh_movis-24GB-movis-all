package com.example.ui.viewmodel

import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.PreferencesManager
import com.example.data.model.BOOTSTRAP_ADMIN_EMAIL
import com.example.data.model.Category
import com.example.data.model.DEFAULT_QUOTA_24GB_BYTES
import com.example.data.model.Movie
import com.example.data.model.ReportReason
import com.example.data.model.ShareVisibility
import com.example.data.model.SystemConfig
import com.example.data.model.UiState
import com.example.data.model.UploadSession
import com.example.data.model.UploadState
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.remote.CloudStorageUploader
import com.example.data.remote.LocalVideoMetadata
import com.example.data.remote.UploadPausedException
import com.example.data.remote.VaultRepository
import com.example.localization.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class ActiveTransferStats(
    val sessionId: String,
    val speedBytesPerSec: Long = 0L,
    val uploadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val completedParts: Long = 0L,
    val totalParts: Long = 1L
)

class VaultViewModel(
    private val repository: VaultRepository,
    private val uploader: CloudStorageUploader,
    private val preferences: PreferencesManager,
    private val currentUserId: String
) : ViewModel() {

    private val currentUserEmail: String = Firebase.auth.currentUser?.email?.trim()?.lowercase().orEmpty()
    private val isEmailVerified: Boolean = Firebase.auth.currentUser?.isEmailVerified == true

    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val localVideoUris = ConcurrentHashMap<String, Uri>()
    private val localPosterUris = ConcurrentHashMap<String, Uri?>()
    private val localSubtitleUris = ConcurrentHashMap<String, Uri?>()

    private val _liveTransferStats = MutableStateFlow<Map<String, ActiveTransferStats>>(emptyMap())
    val liveTransferStats: StateFlow<Map<String, ActiveTransferStats>> = _liveTransferStats.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    val preferredLanguage: StateFlow<AppLanguage> = preferences.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), AppLanguage.ENGLISH)

    val preferredQuality: StateFlow<String> = preferences.qualityFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), "1080p")

    val userProfileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .toUiState("Failed to load profile")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val myMoviesState: StateFlow<UiState<List<Movie>>> = repository.observeMyMovies(currentUserId)
        .toUiState("Failed to load movies")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val publicSharedMoviesState: StateFlow<UiState<List<Movie>>> = repository.observePublicSharedMovies(currentUserId)
        .toUiState("Failed to load public shared videos")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val privateSharedMoviesState: StateFlow<UiState<List<Movie>>> =
        repository.observePrivateSharedMovies(currentUserId, currentUserEmail)
            .toUiState("Failed to load private shared videos")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val uploadSessionsState: StateFlow<UiState<List<UploadSession>>> = repository.observeUploadSessions(currentUserId)
        .toUiState("Failed to load upload sessions")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val categoriesState: StateFlow<UiState<List<Category>>> = repository.observeCategories(currentUserId)
        .toUiState("Failed to load categories")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val systemConfigState: StateFlow<UiState<SystemConfig?>> = repository.observeSystemConfig(currentUserId)
        .toUiState("Failed to load cloud configuration")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val isBootstrapAdmin: Boolean
        get() = isEmailVerified && currentUserEmail == BOOTSTRAP_ADMIN_EMAIL.lowercase()

    init {
        viewModelScope.launch {
            val firebaseUser = Firebase.auth.currentUser
            if (firebaseUser != null && firebaseUser.uid == currentUserId) {
                val lang = preferences.languageFlow.first()
                repository.ensureUserProfile(firebaseUser, lang.code).onSuccess { profile ->
                    val profileLang = if (profile.preferredLanguage == "hi") AppLanguage.HINDI else AppLanguage.ENGLISH
                    preferences.setLanguage(profileLang)
                }.onFailure { err ->
                    Log.w(TAG, "Profile ensure warning: ${err.message}")
                }
            }
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            preferences.setLanguage(language)
            repository.saveLanguagePreference(language.code)
        }
    }

    fun setPreferredQuality(quality: String) {
        viewModelScope.launch {
            preferences.setPreferredQuality(quality)
        }
    }

    fun inspectVideoFile(uri: Uri): LocalVideoMetadata = uploader.inspectUri(uri)

    fun startCloudUpload(
        videoUri: Uri,
        posterUri: Uri?,
        subtitleUri: Uri?,
        title: String,
        description: String,
        category: String,
        resolutionLabel: String,
        subtitleLanguage: String?
    ) {
        viewModelScope.launch {
            val profile = (userProfileState.value as? UiState.Success)?.data
            val meta = uploader.inspectUri(videoUri)
            val quotaBytes = profile?.storageQuotaBytes ?: DEFAULT_QUOTA_24GB_BYTES
            val usedBytes = profile?.usedStorageBytes ?: 0L

            if (profile?.suspended == true) {
                _snackbarMessage.value = "Account is currently suspended from uploading."
                return@launch
            }
            if (usedBytes + meta.sizeBytes > quotaBytes) {
                _snackbarMessage.value = "Insufficient cloud storage remaining for this file."
                return@launch
            }

            val movieId = "mov_" + UUID.randomUUID().toString().replace("-", "").take(18)
            val sessionId = "ses_" + UUID.randomUUID().toString().replace("-", "").take(18)
            val chunkSize = 2_097_152L
            val totalParts = ((meta.sizeBytes + chunkSize - 1) / chunkSize).coerceAtLeast(1L)
            val safeFileName = meta.fileName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
            val storagePath = "users/$currentUserId/movies/$movieId/$safeFileName"
            val deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(80)

            val session = UploadSession(
                id = sessionId,
                userId = currentUserId,
                movieId = movieId,
                fileName = meta.fileName.take(200),
                title = title.trim().take(120).ifBlank { meta.fileName.substringBeforeLast(".") },
                category = category.trim().take(60).ifBlank { "Cinema" },
                mimeType = meta.mimeType.take(80),
                totalBytes = meta.sizeBytes,
                uploadedBytes = 0L,
                chunkSizeBytes = chunkSize,
                completedParts = 0L,
                totalParts = totalParts,
                uploadState = UploadState.UPLOADING.name,
                storagePath = storagePath,
                deviceName = deviceName
            )

            repository.createUploadSession(session).onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Failed to create upload session"
                return@launch
            }

            localVideoUris[sessionId] = videoUri
            localPosterUris[sessionId] = posterUri
            localSubtitleUris[sessionId] = subtitleUri

            launchUploadTransfer(
                session = session,
                videoUri = videoUri,
                videoMeta = meta,
                posterUri = posterUri,
                subtitleUri = subtitleUri,
                description = description,
                resolutionLabel = resolutionLabel,
                subtitleLanguage = subtitleLanguage
            )
        }
    }

    fun pauseUpload(sessionId: String) {
        uploader.pauseUpload(sessionId)
        activeJobs.remove(sessionId)?.cancel()
        viewModelScope.launch {
            val stats = _liveTransferStats.value[sessionId]
            repository.updateUploadSessionProgress(
                sessionId = sessionId,
                uploadedBytes = stats?.uploadedBytes ?: 0L,
                completedParts = stats?.completedParts ?: 0L,
                state = UploadState.PAUSED
            )
        }
    }

    fun resumeOrRetryUpload(session: UploadSession, fallbackUri: Uri? = null) {
        val uri = localVideoUris[session.id] ?: fallbackUri
        if (uri == null) {
            _snackbarMessage.value = "Re-select the file on this device to resume from ${session.completedParts}/${session.totalParts} parts."
            return
        }
        localVideoUris[session.id] = uri
        val meta = LocalVideoMetadata(
            fileName = session.fileName,
            sizeBytes = session.totalBytes,
            mimeType = session.mimeType
        )
        viewModelScope.launch {
            repository.updateUploadSessionProgress(
                sessionId = session.id,
                uploadedBytes = session.uploadedBytes,
                completedParts = session.completedParts,
                state = UploadState.UPLOADING
            )
            launchUploadTransfer(
                session = session.copy(uploadState = UploadState.UPLOADING.name),
                videoUri = uri,
                videoMeta = meta,
                posterUri = localPosterUris[session.id],
                subtitleUri = localSubtitleUris[session.id],
                description = "",
                resolutionLabel = "1080p Full HD",
                subtitleLanguage = null
            )
        }
    }

    fun cancelUpload(sessionId: String) {
        uploader.cancelUpload(sessionId)
        activeJobs.remove(sessionId)?.cancel()
        localVideoUris.remove(sessionId)
        localPosterUris.remove(sessionId)
        localSubtitleUris.remove(sessionId)
        _liveTransferStats.value = _liveTransferStats.value - sessionId
        viewModelScope.launch {
            repository.deleteUploadSession(sessionId)
        }
    }

    private fun launchUploadTransfer(
        session: UploadSession,
        videoUri: Uri,
        videoMeta: LocalVideoMetadata,
        posterUri: Uri?,
        subtitleUri: Uri?,
        description: String,
        resolutionLabel: String,
        subtitleLanguage: String?
    ) {
        activeJobs[session.id]?.cancel()
        val job = viewModelScope.launch {
            var lastDbSyncAt = 0L
            try {
                val sysConfig = (systemConfigState.value as? UiState.Success)?.data
                val result = uploader.uploadMovieBundle(
                    sessionId = session.id,
                    userId = currentUserId,
                    movieId = session.movieId,
                    videoUri = videoUri,
                    videoMeta = videoMeta,
                    posterUri = posterUri,
                    subtitleUri = subtitleUri,
                    existingSessionUri = session.resumableSessionUri,
                    startingOffsetBytes = session.uploadedBytes,
                    systemConfig = sysConfig
                ) { progress ->
                    _liveTransferStats.value = _liveTransferStats.value + (
                        session.id to ActiveTransferStats(
                            sessionId = session.id,
                            speedBytesPerSec = progress.speedBytesPerSec,
                            uploadedBytes = progress.uploadedBytes,
                            totalBytes = progress.totalBytes,
                            completedParts = progress.completedParts,
                            totalParts = progress.totalParts
                        )
                    )
                    val now = System.currentTimeMillis()
                    if (now - lastDbSyncAt > 1800L) {
                        lastDbSyncAt = now
                        repository.updateUploadSessionProgress(
                            sessionId = session.id,
                            uploadedBytes = progress.uploadedBytes,
                            completedParts = progress.completedParts,
                            state = UploadState.UPLOADING,
                            resumableSessionUri = progress.resumableSessionUri
                        )
                    }
                }

                val profile = (userProfileState.value as? UiState.Success)?.data
                val ownerName = profile?.displayName ?: Firebase.auth.currentUser?.displayName ?: "24GB User"
                val movie = Movie(
                    id = session.movieId,
                    ownerId = currentUserId,
                    ownerName = ownerName.take(80),
                    title = session.title,
                    description = description.ifBlank { "Uploaded to 24GB Cloud Cinema Vault" },
                    category = session.category,
                    videoUrl = result.videoUrl,
                    storagePath = result.storagePath,
                    fileName = videoMeta.fileName,
                    mimeType = videoMeta.mimeType,
                    resolutionLabel = resolutionLabel,
                    fileSizeBytes = videoMeta.sizeBytes,
                    durationMs = 0L,
                    thumbnailUrl = result.thumbnailUrl,
                    subtitleUrl = result.subtitleUrl,
                    subtitleLanguage = subtitleLanguage ?: if (result.subtitleUrl != null) "EN / HI" else null,
                    shareToken = "v24_" + UUID.randomUUID().toString().replace("-", "").take(16),
                    shareVisibility = ShareVisibility.PRIVATE.name
                )

                repository.createMovieAndCommitUsage(
                    movieId = session.movieId,
                    movie = movie,
                    currentUsedBytes = profile?.usedStorageBytes ?: 0L,
                    userQuotaBytes = profile?.storageQuotaBytes ?: DEFAULT_QUOTA_24GB_BYTES
                ).onSuccess {
                    repository.updateUploadSessionProgress(
                        sessionId = session.id,
                        uploadedBytes = videoMeta.sizeBytes,
                        completedParts = session.totalParts,
                        state = UploadState.COMPLETED
                    )
                    _liveTransferStats.value = _liveTransferStats.value - session.id
                    _snackbarMessage.value = "${session.title} uploaded to 24GB Cloud!"
                }.onFailure { err ->
                    repository.updateUploadSessionProgress(
                        sessionId = session.id,
                        uploadedBytes = session.uploadedBytes,
                        completedParts = session.completedParts,
                        state = UploadState.FAILED,
                        errorMessage = err.localizedMessage
                    )
                    _snackbarMessage.value = err.localizedMessage ?: "Failed to finalize movie record"
                }
            } catch (_: UploadPausedException) {
                val stats = _liveTransferStats.value[session.id]
                repository.updateUploadSessionProgress(
                    sessionId = session.id,
                    uploadedBytes = stats?.uploadedBytes ?: session.uploadedBytes,
                    completedParts = stats?.completedParts ?: session.completedParts,
                    state = UploadState.PAUSED
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val stats = _liveTransferStats.value[session.id]
                repository.updateUploadSessionProgress(
                    sessionId = session.id,
                    uploadedBytes = stats?.uploadedBytes ?: session.uploadedBytes,
                    completedParts = stats?.completedParts ?: session.completedParts,
                    state = UploadState.FAILED,
                    errorMessage = e.localizedMessage ?: "Upload interrupted"
                )
                _snackbarMessage.value = e.localizedMessage ?: "Upload failed"
            } finally {
                activeJobs.remove(session.id)
            }
        }
        activeJobs[session.id] = job
    }

    fun updateMovieMetadata(
        movieId: String,
        title: String,
        description: String,
        category: String
    ) {
        viewModelScope.launch {
            repository.updateMovieMetadata(movieId, title, description, category, null, null, null)
                .onSuccess { _snackbarMessage.value = "Movie updated" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to update movie" }
        }
    }

    fun deleteMovie(movie: Movie) {
        viewModelScope.launch {
            uploader.deleteCloudObjectIfOwned(movie.storagePath)
            val profile = (userProfileState.value as? UiState.Success)?.data
            repository.deleteMovieRecord(movie, profile?.usedStorageBytes)
                .onSuccess { _snackbarMessage.value = "Removed ${movie.title} from cloud storage" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to delete movie" }
        }
    }

    fun updateSharingSettings(
        movieId: String,
        visibility: ShareVisibility,
        authorizedEmails: List<String>,
        regenerateToken: Boolean = false
    ) {
        viewModelScope.launch {
            repository.updateSharingSettings(movieId, visibility, authorizedEmails, regenerateToken)
                .onSuccess { _snackbarMessage.value = "Sharing permissions updated" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to update sharing settings" }
        }
    }

    fun savePlaybackPosition(movieId: String, positionMs: Long) {
        viewModelScope.launch {
            repository.updatePlaybackPosition(movieId, positionMs)
        }
    }

    fun recordMovieView(movieId: String) {
        viewModelScope.launch {
            repository.incrementMovieView(movieId)
        }
    }

    fun recordMovieDownload(movie: Movie) {
        viewModelScope.launch {
            repository.incrementMovieDownload(movie.id, currentUserId)
        }
    }

    fun submitCopyrightReport(
        movie: Movie,
        reason: ReportReason,
        rightsHolderName: String,
        details: String
    ) {
        viewModelScope.launch {
            repository.submitCopyrightReport(movie, reason, rightsHolderName, details)
                .onSuccess { _snackbarMessage.value = "Copyright report submitted for review." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to submit report" }
        }
    }

    suspend fun resolveMovieByIdOrLink(rawInput: String): Result<Movie?> {
        val cleaned = rawInput.trim()
        val movieId = when {
            cleaned.contains("/watch/") -> cleaned.substringAfter("/watch/").substringBefore("?").trim()
            cleaned.contains("watch/") -> cleaned.substringAfter("watch/").substringBefore("?").trim()
            else -> cleaned
        }
        return repository.getMovieById(movieId)
    }

    fun hasAdminPrivileges(): Boolean {
        val profile = (userProfileState.value as? UiState.Success)?.data
        return isBootstrapAdmin || profile?.parsedRole == UserRole.ADMIN
    }

    private fun <T> Flow<T>.toUiState(defaultError: String): Flow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, defaultError, rootError)
                emit(UiState.Error(rootError.message ?: defaultError))
            }

    override fun onCleared() {
        super.onCleared()
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
    }

    private companion object {
        const val TAG = "VaultVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
