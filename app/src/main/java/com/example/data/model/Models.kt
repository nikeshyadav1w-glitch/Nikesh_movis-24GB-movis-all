package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val DEFAULT_QUOTA_24GB_BYTES: Long = 25_769_803_776L // 24 * 1024^3
const val BOOTSTRAP_ADMIN_EMAIL: String = "hsishdjsishd@gmail.com"

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class UserRole {
    USER,
    ADMIN;

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: USER
    }
}

enum class ShareVisibility {
    PRIVATE,
    PUBLIC,
    DISABLED;

    companion object {
        fun fromRaw(raw: String?): ShareVisibility =
            entries.firstOrNull { it.name == raw } ?: PRIVATE
    }
}

enum class MovieStatus {
    READY,
    REMOVED,
    FLAGGED;

    companion object {
        fun fromRaw(raw: String?): MovieStatus =
            entries.firstOrNull { it.name == raw } ?: READY
    }
}

enum class UploadState {
    QUEUED,
    UPLOADING,
    PAUSED,
    FAILED,
    COMPLETED;

    companion object {
        fun fromRaw(raw: String?): UploadState =
            entries.firstOrNull { it.name == raw } ?: QUEUED
    }
}

enum class ReportReason(val labelEn: String, val labelHi: String) {
    COPYRIGHT_INFRINGEMENT("Copyright Infringement", "कॉपीराइट उल्लंघन"),
    UNAUTHORIZED_DISTRIBUTION("Unauthorized Distribution", "अनधिकृत वितरण"),
    INAPPROPRIATE_CONTENT("Inappropriate Content", "अनुचित सामग्री"),
    OTHER("Other Legal Claim", "अन्य कानूनी दावा");

    companion object {
        fun fromRaw(raw: String?): ReportReason =
            entries.firstOrNull { it.name == raw } ?: COPYRIGHT_INFRINGEMENT
    }
}

enum class ReportStatus {
    OPEN,
    UNDER_REVIEW,
    REMOVED,
    DISMISSED;

    companion object {
        fun fromRaw(raw: String?): ReportStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val role: String = UserRole.USER.name,
    val storageQuotaBytes: Long = DEFAULT_QUOTA_24GB_BYTES,
    val usedStorageBytes: Long = 0L,
    val preferredLanguage: String = "en",
    val uploadCount: Long = 0L,
    val downloadCount: Long = 0L,
    val suspended: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val remainingBytes: Long
        get() = (storageQuotaBytes - usedStorageBytes).coerceAtLeast(0L)

    val usageFraction: Float
        get() = if (storageQuotaBytes <= 0L) 0f else (usedStorageBytes.toFloat() / storageQuotaBytes.toFloat()).coerceIn(0f, 1f)

    val parsedRole: UserRole
        get() = UserRole.fromRaw(role)

    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("displayName", displayName)
        put("email", email)
        if (!photoUrl.isNullOrBlank()) put("photoUrl", photoUrl)
        put("role", role)
        put("storageQuotaBytes", storageQuotaBytes)
        put("usedStorageBytes", usedStorageBytes)
        put("preferredLanguage", preferredLanguage)
        put("uploadCount", uploadCount)
        put("downloadCount", downloadCount)
        put("suspended", suspended)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class Movie(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "Cinema",
    val videoUrl: String = "",
    val storagePath: String = "",
    val fileName: String = "",
    val mimeType: String = "video/mp4",
    val resolutionLabel: String = "1080p Full HD",
    val fileSizeBytes: Long = 0L,
    val durationMs: Long = 0L,
    val thumbnailUrl: String? = null,
    val subtitleUrl: String? = null,
    val subtitleLanguage: String? = null,
    val shareToken: String = "",
    val shareVisibility: String = ShareVisibility.PRIVATE.name,
    val authorizedViewerEmails: List<String> = emptyList(),
    val viewCount: Long = 0L,
    val downloadCount: Long = 0L,
    val lastPositionMs: Long = 0L,
    val status: String = MovieStatus.READY.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedVisibility: ShareVisibility
        get() = ShareVisibility.fromRaw(shareVisibility)

    val parsedStatus: MovieStatus
        get() = MovieStatus.fromRaw(status)

    fun shareDeepLink(): String = "https://24gb.cloud/watch/$id?token=$shareToken"

    fun toCreateMap(): Map<String, Any> = buildMap {
        put("ownerId", ownerId)
        put("ownerName", ownerName)
        put("title", title)
        put("description", description)
        put("category", category)
        put("videoUrl", videoUrl)
        put("storagePath", storagePath)
        put("fileName", fileName)
        put("mimeType", mimeType)
        put("resolutionLabel", resolutionLabel)
        put("fileSizeBytes", fileSizeBytes)
        put("durationMs", durationMs)
        if (!thumbnailUrl.isNullOrBlank()) put("thumbnailUrl", thumbnailUrl)
        if (!subtitleUrl.isNullOrBlank()) put("subtitleUrl", subtitleUrl)
        if (!subtitleLanguage.isNullOrBlank()) put("subtitleLanguage", subtitleLanguage)
        put("shareToken", shareToken)
        put("shareVisibility", shareVisibility)
        put("authorizedViewerEmails", authorizedViewerEmails.take(25))
        put("viewCount", viewCount)
        put("downloadCount", downloadCount)
        put("lastPositionMs", lastPositionMs)
        put("status", status)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class UploadSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val movieId: String = "",
    val fileName: String = "",
    val title: String = "",
    val category: String = "Cinema",
    val mimeType: String = "video/mp4",
    val totalBytes: Long = 0L,
    val uploadedBytes: Long = 0L,
    val chunkSizeBytes: Long = 2_097_152L,
    val completedParts: Long = 0L,
    val totalParts: Long = 1L,
    val uploadState: String = UploadState.QUEUED.name,
    val resumableSessionUri: String? = null,
    val storagePath: String = "",
    val deviceName: String = "",
    val errorMessage: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedState: UploadState
        get() = UploadState.fromRaw(uploadState)

    val progressFraction: Float
        get() = if (totalBytes <= 0L) 0f else (uploadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)

    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("movieId", movieId)
        put("fileName", fileName)
        put("title", title)
        put("category", category)
        put("mimeType", mimeType)
        put("totalBytes", totalBytes)
        put("uploadedBytes", uploadedBytes)
        put("chunkSizeBytes", chunkSizeBytes)
        put("completedParts", completedParts)
        put("totalParts", totalParts)
        put("uploadState", uploadState)
        if (!resumableSessionUri.isNullOrBlank()) put("resumableSessionUri", resumableSessionUri)
        put("storagePath", storagePath)
        put("deviceName", deviceName)
        if (!errorMessage.isNullOrBlank()) put("errorMessage", errorMessage)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class Category(
    @DocumentId val id: String = "",
    val nameEn: String = "",
    val nameHi: String = "",
    val sortOrder: Long = 0L,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "nameEn" to nameEn,
        "nameHi" to nameHi,
        "sortOrder" to sortOrder,
        "createdBy" to createdBy,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CopyrightReport(
    @DocumentId val id: String = "",
    val movieId: String = "",
    val movieTitle: String = "",
    val movieOwnerId: String = "",
    val reporterId: String = "",
    val reporterEmail: String = "",
    val reason: String = ReportReason.COPYRIGHT_INFRINGEMENT.name,
    val details: String = "",
    val rightsHolderName: String = "",
    val status: String = ReportStatus.OPEN.name,
    val resolutionNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedReason: ReportReason
        get() = ReportReason.fromRaw(reason)

    val parsedStatus: ReportStatus
        get() = ReportStatus.fromRaw(status)

    fun toCreateMap(): Map<String, Any> = buildMap {
        put("movieId", movieId)
        put("movieTitle", movieTitle)
        put("movieOwnerId", movieOwnerId)
        put("reporterId", reporterId)
        put("reporterEmail", reporterEmail)
        put("reason", reason)
        put("details", details)
        put("rightsHolderName", rightsHolderName)
        put("status", status)
        if (!resolutionNote.isNullOrBlank()) put("resolutionNote", resolutionNote)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class SystemConfig(
    @DocumentId val id: String = "storage",
    val defaultQuotaBytes: Long = DEFAULT_QUOTA_24GB_BYTES,
    val cdnBaseUrl: String = "",
    val customUploadEndpoint: String = "",
    val maxUploadFileBytes: Long = DEFAULT_QUOTA_24GB_BYTES,
    val totalUploadsCount: Long = 0L,
    val totalDownloadsCount: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "defaultQuotaBytes" to defaultQuotaBytes,
        "cdnBaseUrl" to cdnBaseUrl,
        "customUploadEndpoint" to customUploadEndpoint,
        "maxUploadFileBytes" to maxUploadFileBytes,
        "totalUploadsCount" to totalUploadsCount,
        "totalDownloadsCount" to totalDownloadsCount,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
