package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BOOTSTRAP_ADMIN_EMAIL
import com.example.data.model.CopyrightReport
import com.example.data.model.Movie
import com.example.data.model.ReportStatus
import com.example.data.model.ShareVisibility
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.remote.CloudStorageUploader
import com.example.data.remote.VaultRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val repository: VaultRepository,
    private val uploader: CloudStorageUploader,
    private val currentUserId: String
) : ViewModel() {

    private val currentEmail = Firebase.auth.currentUser?.email?.trim()?.lowercase().orEmpty()
    private val isEmailVerified = Firebase.auth.currentUser?.isEmailVerified == true
    val isBootstrapAdmin: Boolean = isEmailVerified && currentEmail == BOOTSTRAP_ADMIN_EMAIL.lowercase()

    private val _adminNotice = MutableStateFlow<String?>(null)
    val adminNotice: StateFlow<String?> = _adminNotice.asStateFlow()

    val allUsersState: StateFlow<UiState<List<UserProfile>>> =
        if (isBootstrapAdmin) {
            repository.observeAllUsers(currentUserId)
                .toUiState("Failed to load users")
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
        } else {
            flowOf(UiState.Success(emptyList<UserProfile>()))
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))
        }

    val allMoviesState: StateFlow<UiState<List<Movie>>> =
        if (isBootstrapAdmin) {
            repository.observeAllMovies(currentUserId)
                .toUiState("Failed to load all movies")
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
        } else {
            flowOf(UiState.Success(emptyList<Movie>()))
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))
        }

    val reportsState: StateFlow<UiState<List<CopyrightReport>>> =
        repository.observeCopyrightReports(currentUserId, isBootstrapAdmin)
            .toUiState("Failed to load copyright reports")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun clearNotice() {
        _adminNotice.value = null
    }

    fun increaseUserQuotaBy24Gb(user: UserProfile) {
        val addBytes = 25_769_803_776L // +24 GB
        viewModelScope.launch {
            repository.adminUpdateUserQuota(user.userId, user.storageQuotaBytes + addBytes)
                .onSuccess { _adminNotice.value = "Upgraded ${user.displayName} storage quota by +24 GB." }
                .onFailure { _adminNotice.value = it.localizedMessage ?: "Failed to update quota" }
        }
    }

    fun setCustomUserQuotaGb(user: UserProfile, quotaGb: Long) {
        val bytes = (quotaGb.coerceIn(1L, 1024L)) * 1_073_741_824L
        viewModelScope.launch {
            repository.adminUpdateUserQuota(user.userId, bytes)
                .onSuccess { _adminNotice.value = "Updated ${user.displayName} quota to $quotaGb GB." }
                .onFailure { _adminNotice.value = it.localizedMessage ?: "Failed to update quota" }
        }
    }

    fun toggleSuspendUser(user: UserProfile) {
        viewModelScope.launch {
            repository.adminToggleUserSuspended(user.userId, !user.suspended)
                .onSuccess {
                    _adminNotice.value = if (!user.suspended) "${user.displayName} suspended." else "${user.displayName} restored."
                }
                .onFailure { _adminNotice.value = it.localizedMessage ?: "Failed to update user status" }
        }
    }

    fun toggleAdminRole(user: UserProfile, makeAdmin: Boolean) {
        viewModelScope.launch {
            repository.adminSetUserRole(user, makeAdmin)
                .onSuccess {
                    _adminNotice.value = if (makeAdmin) "Granted Admin role to ${user.displayName}." else "Revoked Admin role."
                }
                .onFailure { _adminNotice.value = it.localizedMessage ?: "Failed to update role" }
        }
    }

    fun createCategory(nameEn: String, nameHi: String, sortOrder: Long) {
        viewModelScope.launch {
            repository.adminCreateCategory(nameEn, nameHi, sortOrder)
                .onSuccess { _adminNotice.value = "Category '$nameEn' added." }
                .onFailure { _adminNotice.value = it.localizedMessage ?: "Failed to add category" }
        }
    }

    fun deleteCategory(categoryId: String) {
        viewModelScope.launch {
            repository.adminDeleteCategory(categoryId)
                .onSuccess { _adminNotice.value = "Category deleted." }
                .onFailure { _adminNotice.value = it.localizedMessage ?: "Failed to delete category" }
        }
    }

    fun adminDeleteMovie(movie: Movie) {
        viewModelScope.launch {
            uploader.deleteCloudObjectIfOwned(movie.storagePath)
            repository.deleteMovieRecord(movie, null)
                .onSuccess { _adminNotice.value = "Deleted '${movie.title}'." }
                .onFailure { _adminNotice.value = it.localizedMessage ?: "Failed to delete movie" }
        }
    }

    fun adminSetMovieSharing(movie: Movie, visibility: ShareVisibility) {
        viewModelScope.launch {
            repository.updateSharingSettings(movie.id, visibility, movie.authorizedViewerEmails)
                .onSuccess { _adminNotice.value = "Updated sharing for '${movie.title}' to ${visibility.name}." }
                .onFailure { _adminNotice.value = it.localizedMessage ?: "Failed to update sharing" }
        }
    }

    fun resolveCopyrightReport(report: CopyrightReport, removeContent: Boolean, note: String) {
        viewModelScope.launch {
            val status = if (removeContent) ReportStatus.REMOVED else ReportStatus.DISMISSED
            repository.adminResolveCopyrightReport(
                report = report,
                newStatus = status,
                resolutionNote = note.ifBlank { if (removeContent) "Content removed per DMCA claim." else "Claim dismissed." },
                removeMovie = removeContent
            ).onSuccess {
                _adminNotice.value = if (removeContent) "Removed flagged movie & closed report." else "Report dismissed."
            }.onFailure {
                _adminNotice.value = it.localizedMessage ?: "Failed to resolve report"
            }
        }
    }

    fun updateCloudConfig(cdnBaseUrl: String, customEndpoint: String, defaultQuotaGb: Long) {
        viewModelScope.launch {
            val quotaBytes = defaultQuotaGb.coerceIn(1L, 1024L) * 1_073_741_824L
            repository.adminUpdateSystemConfig(cdnBaseUrl, customEndpoint, quotaBytes)
                .onSuccess { _adminNotice.value = "Cloud storage & CDN settings saved." }
                .onFailure { _adminNotice.value = it.localizedMessage ?: "Failed to save cloud config" }
        }
    }

    private fun <T> Flow<T>.toUiState(defaultError: String): Flow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w("AdminVM", defaultError, rootError)
                emit(UiState.Error(rootError.message ?: defaultError))
            }
}
