package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.model.BOOTSTRAP_ADMIN_EMAIL
import com.example.data.model.Category
import com.example.data.model.CopyrightReport
import com.example.data.model.DEFAULT_QUOTA_24GB_BYTES
import com.example.data.model.Movie
import com.example.data.model.MovieStatus
import com.example.data.model.ReportReason
import com.example.data.model.ReportStatus
import com.example.data.model.ShareVisibility
import com.example.data.model.SystemConfig
import com.example.data.model.UploadSession
import com.example.data.model.UploadState
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class VaultRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> Flow<T>.logAndRethrowFirestoreError(
        operationType: OperationType,
        path: String,
        uid: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    suspend fun ensureUserProfile(firebaseUser: FirebaseUser, preferredLanguage: String): Result<UserProfile> {
        val uid = firebaseUser.uid
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: error("Failed to parse existing user profile")
                Result.success(existing)
            } else {
                val email = firebaseUser.email?.trim()?.lowercase() ?: "${uid}@users.24gb.cloud"
                val isBootstrap = firebaseUser.isEmailVerified && email == BOOTSTRAP_ADMIN_EMAIL.lowercase()
                val profile = UserProfile(
                    id = uid,
                    userId = uid,
                    displayName = (firebaseUser.displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore("@")).take(80),
                    email = email.take(150),
                    photoUrl = firebaseUser.photoUrl?.toString()?.take(500),
                    role = if (isBootstrap) UserRole.ADMIN.name else UserRole.USER.name,
                    storageQuotaBytes = DEFAULT_QUOTA_24GB_BYTES,
                    usedStorageBytes = 0L,
                    preferredLanguage = if (preferredLanguage == "hi") "hi" else "en",
                    uploadCount = 0L,
                    downloadCount = 0L,
                    suspended = false
                )
                docRef.set(profile.toCreateMap()).await()
                if (isBootstrap) {
                    seedDefaultCategoriesIfEmpty(uid)
                    ensureSystemConfigExists()
                }
                Result.success(profile)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId"
        db.collection("users").document(userId)
            .snapshots()
            .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrowFirestoreError(OperationType.GET, path, userId)
            .collect { emit(it) }
    }

    fun observeMyMovies(userId: String): Flow<List<Movie>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "movies"
        db.collection(path)
            .whereEqualTo("ownerId", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(Movie::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.parsedStatus != MovieStatus.REMOVED }
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logAndRethrowFirestoreError(OperationType.LIST, path, userId)
            .collect { emit(it) }
    }

    fun observePublicSharedMovies(userId: String): Flow<List<Movie>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "movies"
        db.collection(path)
            .whereEqualTo("shareVisibility", ShareVisibility.PUBLIC.name)
            .whereEqualTo("status", MovieStatus.READY.name)
            .snapshots()
            .map { snap ->
                snap.toObjects(Movie::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logAndRethrowFirestoreError(OperationType.LIST, path, userId)
            .collect { emit(it) }
    }

    fun observePrivateSharedMovies(userId: String, userEmail: String): Flow<List<Movie>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        if (userEmail.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "movies"
        db.collection(path)
            .whereEqualTo("shareVisibility", ShareVisibility.PRIVATE.name)
            .whereEqualTo("status", MovieStatus.READY.name)
            .whereArrayContains("authorizedViewerEmails", userEmail.trim().lowercase())
            .snapshots()
            .map { snap ->
                snap.toObjects(Movie::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logAndRethrowFirestoreError(OperationType.LIST, path, userId)
            .collect { emit(it) }
    }

    fun observeUploadSessions(userId: String): Flow<List<UploadSession>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/upload_sessions"
        db.collection("users").document(userId).collection("upload_sessions")
            .snapshots()
            .map { snap ->
                snap.toObjects(UploadSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
            .logAndRethrowFirestoreError(OperationType.LIST, path, userId)
            .collect { emit(it) }
    }

    fun observeCategories(userId: String): Flow<List<Category>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "categories"
        db.collection(path)
            .whereGreaterThanOrEqualTo("sortOrder", 0L)
            .snapshots()
            .map { snap ->
                snap.toObjects(Category::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.sortOrder }
            }
            .logAndRethrowFirestoreError(OperationType.LIST, path, userId)
            .collect { emit(it) }
    }

    fun observeSystemConfig(userId: String): Flow<SystemConfig?> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "system_config/storage"
        db.collection("system_config").document("storage")
            .snapshots()
            .map { snap -> snap.toObject(SystemConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrowFirestoreError(OperationType.GET, path, userId)
            .collect { emit(it) }
    }

    fun observeAllUsers(adminUid: String): Flow<List<UserProfile>> = flow {
        val path = "users"
        db.collection(path)
            .snapshots()
            .map { snap ->
                snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.usedStorageBytes }
            }
            .logAndRethrowFirestoreError(OperationType.LIST, path, adminUid)
            .collect { emit(it) }
    }

    fun observeAllMovies(adminUid: String): Flow<List<Movie>> = flow {
        val path = "movies"
        db.collection(path)
            .snapshots()
            .map { snap ->
                snap.toObjects(Movie::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logAndRethrowFirestoreError(OperationType.LIST, path, adminUid)
            .collect { emit(it) }
    }

    fun observeCopyrightReports(userId: String, isBootstrapAdmin: Boolean): Flow<List<CopyrightReport>> = flow {
        val path = "copyright_reports"
        val query = if (isBootstrapAdmin) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("reporterId", userId)
        }
        query.snapshots()
            .map { snap ->
                snap.toObjects(CopyrightReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logAndRethrowFirestoreError(OperationType.LIST, path, userId)
            .collect { emit(it) }
    }

    suspend fun getMovieById(movieId: String): Result<Movie?> {
        val path = "movies/$movieId"
        return try {
            requireUserId()
            require(movieId.isNotBlank()) { "Movie ID cannot be blank" }
            val snap = db.collection("movies").document(movieId).get().await()
            val movie = snap.toObject(Movie::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(movie)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun saveLanguagePreference(languageCode: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "users/$uid"
        return try {
            val code = if (languageCode == "hi") "hi" else "en"
            db.collection("users").document(uid)
                .update(mapOf("preferredLanguage" to code, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createUploadSession(session: UploadSession): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unknown"}/upload_sessions"
        return try {
            val uid = requireUserId()
            val sessionRef = if (session.id.isNotBlank()) {
                db.collection("users").document(uid).collection("upload_sessions").document(session.id)
            } else {
                db.collection("users").document(uid).collection("upload_sessions").document()
            }
            docPath = sessionRef.path
            val payload = session.copy(userId = uid).toCreateMap()
            sessionRef.set(payload).await()
            Result.success(sessionRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUploadSessionProgress(
        sessionId: String,
        uploadedBytes: Long,
        completedParts: Long,
        state: UploadState,
        resumableSessionUri: String? = null,
        errorMessage: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/upload_sessions/$sessionId"
        return try {
            val updates = buildMap<String, Any> {
                put("uploadedBytes", uploadedBytes.coerceAtLeast(0L))
                put("completedParts", completedParts.coerceAtLeast(0L))
                put("uploadState", state.name)
                if (!resumableSessionUri.isNullOrBlank()) {
                    put("resumableSessionUri", resumableSessionUri.take(2000))
                }
                if (!errorMessage.isNullOrBlank()) {
                    put("errorMessage", errorMessage.take(500))
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("users").document(uid).collection("upload_sessions")
                .document(sessionId)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteUploadSession(sessionId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/upload_sessions/$sessionId"
        return try {
            db.collection("users").document(uid).collection("upload_sessions")
                .document(sessionId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createMovieAndCommitUsage(
        movieId: String,
        movie: Movie,
        currentUsedBytes: Long,
        userQuotaBytes: Long
    ): Result<Movie> {
        val path = "movies/$movieId"
        return try {
            val uid = requireUserId()
            require(movieId.isNotBlank()) { "movieId cannot be blank" }
            require(movie.fileSizeBytes > 0) { "fileSizeBytes must be > 0" }
            val newUsed = (currentUsedBytes + movie.fileSizeBytes).coerceAtMost(userQuotaBytes)

            val shareTok = movie.shareToken.ifBlank {
                "v24_" + UUID.randomUUID().toString().replace("-", "").take(16)
            }
            val cleanMovie = movie.copy(
                id = movieId,
                ownerId = uid,
                title = movie.title.trim().take(120).ifBlank { "Untitled Video" },
                description = movie.description.trim().take(1000),
                category = movie.category.trim().take(60).ifBlank { "Cinema" },
                shareToken = shareTok,
                shareVisibility = ShareVisibility.fromRaw(movie.shareVisibility).name,
                status = MovieStatus.READY.name
            )

            db.collection("movies").document(movieId).set(cleanMovie.toCreateMap()).await()
            db.collection("users").document(uid).update(
                mapOf(
                    "usedStorageBytes" to newUsed,
                    "uploadCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            try {
                db.collection("system_config").document("storage").update(
                    mapOf(
                        "totalUploadsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (_: Exception) {
                // Non-critical if system_config hasn't been initialized by admin yet
            }

            Result.success(cleanMovie)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMovieMetadata(
        movieId: String,
        title: String,
        description: String,
        category: String,
        thumbnailUrl: String?,
        subtitleUrl: String?,
        subtitleLanguage: String?
    ): Result<Unit> {
        val path = "movies/$movieId"
        return try {
            requireUserId()
            require(title.trim().isNotEmpty()) { "Title cannot be empty" }
            val updates = buildMap<String, Any> {
                put("title", title.trim().take(120))
                put("description", description.trim().take(1000))
                put("category", category.trim().take(60))
                if (!thumbnailUrl.isNullOrBlank()) put("thumbnailUrl", thumbnailUrl.trim().take(1000))
                if (!subtitleUrl.isNullOrBlank()) put("subtitleUrl", subtitleUrl.trim().take(1000))
                if (!subtitleLanguage.isNullOrBlank()) put("subtitleLanguage", subtitleLanguage.trim().take(40))
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("movies").document(movieId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePlaybackPosition(movieId: String, positionMs: Long): Result<Unit> {
        val path = "movies/$movieId"
        return try {
            requireUserId()
            db.collection("movies").document(movieId).update(
                mapOf(
                    "lastPositionMs" to positionMs.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("VaultRepo", "Could not persist playback position: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun incrementMovieView(movieId: String): Result<Unit> {
        val path = "movies/$movieId"
        return try {
            requireUserId()
            db.collection("movies").document(movieId).update(
                mapOf(
                    "viewCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementMovieDownload(movieId: String, userId: String): Result<Unit> {
        val path = "movies/$movieId"
        return try {
            val uid = requireUserId()
            db.collection("movies").document(movieId).update(
                mapOf(
                    "downloadCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (uid == userId) {
                db.collection("users").document(uid).update(
                    mapOf(
                        "downloadCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            try {
                db.collection("system_config").document("storage").update(
                    mapOf(
                        "totalDownloadsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (_: Exception) {
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSharingSettings(
        movieId: String,
        visibility: ShareVisibility,
        authorizedEmails: List<String>,
        regenerateToken: Boolean = false
    ): Result<Unit> {
        val path = "movies/$movieId"
        return try {
            requireUserId()
            val cleanedEmails = authorizedEmails
                .map { it.trim().lowercase() }
                .filter { it.contains("@") && it.length in 3..150 }
                .distinct()
                .take(25)

            val updates = buildMap<String, Any> {
                put("shareVisibility", visibility.name)
                put("authorizedViewerEmails", cleanedEmails)
                if (regenerateToken) {
                    put("shareToken", "v24_" + UUID.randomUUID().toString().replace("-", "").take(16))
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("movies").document(movieId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMovieRecord(movie: Movie, ownerCurrentUsedBytes: Long?): Result<Unit> {
        val path = "movies/${movie.id}"
        return try {
            val uid = requireUserId()
            db.collection("movies").document(movie.id).delete().await()
            if (movie.ownerId == uid && ownerCurrentUsedBytes != null) {
                val updatedUsed = (ownerCurrentUsedBytes - movie.fileSizeBytes).coerceAtLeast(0L)
                db.collection("users").document(uid).update(
                    mapOf(
                        "usedStorageBytes" to updatedUsed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun submitCopyrightReport(
        movie: Movie,
        reason: ReportReason,
        rightsHolderName: String,
        details: String
    ): Result<Unit> {
        val reportRef = db.collection("copyright_reports").document()
        val path = reportRef.path
        return try {
            val uid = requireUserId()
            val email = auth.currentUser?.email ?: "${uid}@users.24gb.cloud"
            require(rightsHolderName.trim().length >= 2) { "Rights holder name must be at least 2 characters" }
            require(details.trim().length >= 10) { "Details must be at least 10 characters" }

            val report = CopyrightReport(
                id = reportRef.id,
                movieId = movie.id,
                movieTitle = movie.title.take(120),
                movieOwnerId = movie.ownerId,
                reporterId = uid,
                reporterEmail = email.take(150),
                reason = reason.name,
                details = details.trim().take(1000),
                rightsHolderName = rightsHolderName.trim().take(120),
                status = ReportStatus.OPEN.name
            )
            reportRef.set(report.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Admin Actions ---

    suspend fun adminUpdateUserQuota(targetUserId: String, newQuotaBytes: Long): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            val clamped = newQuotaBytes.coerceIn(1_073_741_824L, 1_099_511_627_776L)
            db.collection("users").document(targetUserId).update(
                mapOf(
                    "storageQuotaBytes" to clamped,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminToggleUserSuspended(targetUserId: String, suspended: Boolean): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            db.collection("users").document(targetUserId).update(
                mapOf(
                    "suspended" to suspended,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSetUserRole(targetUser: UserProfile, makeAdmin: Boolean): Result<Unit> {
        val path = "users/${targetUser.userId}"
        return try {
            val actorUid = requireUserId()
            val newRole = if (makeAdmin) UserRole.ADMIN.name else UserRole.USER.name
            db.collection("users").document(targetUser.userId).update(
                mapOf(
                    "role" to newRole,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val adminRef = db.collection("admins").document(targetUser.userId)
            if (makeAdmin) {
                adminRef.set(
                    mapOf(
                        "userId" to targetUser.userId,
                        "email" to targetUser.email,
                        "grantedBy" to actorUid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                adminRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminCreateCategory(nameEn: String, nameHi: String, sortOrder: Long): Result<Unit> {
        val ref = db.collection("categories").document()
        val path = ref.path
        return try {
            val uid = requireUserId()
            require(nameEn.trim().isNotEmpty() && nameHi.trim().isNotEmpty()) {
                "Category names in English and Hindi are required"
            }
            val category = Category(
                id = ref.id,
                nameEn = nameEn.trim().take(50),
                nameHi = nameHi.trim().take(50),
                sortOrder = sortOrder.coerceIn(0L, 1000L),
                createdBy = uid
            )
            ref.set(category.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteCategory(categoryId: String): Result<Unit> {
        val path = "categories/$categoryId"
        return try {
            requireUserId()
            db.collection("categories").document(categoryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminResolveCopyrightReport(
        report: CopyrightReport,
        newStatus: ReportStatus,
        resolutionNote: String,
        removeMovie: Boolean
    ): Result<Unit> {
        val path = "copyright_reports/${report.id}"
        return try {
            requireUserId()
            db.collection("copyright_reports").document(report.id).update(
                mapOf(
                    "status" to newStatus.name,
                    "resolutionNote" to resolutionNote.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (removeMovie) {
                db.collection("movies").document(report.movieId).update(
                    mapOf(
                        "status" to MovieStatus.REMOVED.name,
                        "shareVisibility" to ShareVisibility.DISABLED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateSystemConfig(
        cdnBaseUrl: String,
        customUploadEndpoint: String,
        defaultQuotaBytes: Long
    ): Result<Unit> {
        val path = "system_config/storage"
        return try {
            requireUserId()
            val ref = db.collection("system_config").document("storage")
            val snap = ref.get().await()
            val clampedQuota = defaultQuotaBytes.coerceIn(1_073_741_824L, 1_099_511_627_776L)
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "cdnBaseUrl" to cdnBaseUrl.trim().take(300),
                        "customUploadEndpoint" to customUploadEndpoint.trim().take(300),
                        "defaultQuotaBytes" to clampedQuota,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val cfg = SystemConfig(
                    defaultQuotaBytes = clampedQuota,
                    cdnBaseUrl = cdnBaseUrl.trim().take(300),
                    customUploadEndpoint = customUploadEndpoint.trim().take(300),
                    maxUploadFileBytes = clampedQuota
                )
                ref.set(cfg.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun ensureSystemConfigExists() {
        try {
            val ref = db.collection("system_config").document("storage")
            if (!ref.get().await().exists()) {
                ref.set(SystemConfig().toCreateMap()).await()
            }
        } catch (_: Exception) {
        }
    }

    private suspend fun seedDefaultCategoriesIfEmpty(adminUid: String) {
        try {
            val existing = db.collection("categories")
                .whereGreaterThanOrEqualTo("sortOrder", 0L)
                .limit(1)
                .get()
                .await()
            if (!existing.isEmpty) return

            val defaults = listOf(
                Triple("Cinema", "सिनेमा", 1L),
                Triple("Action", "एक्शन", 2L),
                Triple("Drama", "ड्रामा", 3L),
                Triple("Sci-Fi", "विज्ञान कथा", 4L),
                Triple("Documentary", "डॉक्यूमेंट्री", 5L),
                Triple("Family", "पारिवारिक", 6L),
                Triple("Personal Vault", "व्यक्तिगत वॉल्ट", 7L)
            )
            defaults.forEachIndexed { idx, (en, hi, order) ->
                val cat = Category(
                    id = "default_$idx",
                    nameEn = en,
                    nameHi = hi,
                    sortOrder = order,
                    createdBy = adminUid
                )
                db.collection("categories").document("default_$idx").set(cat.toCreateMap()).await()
            }
        } catch (e: Exception) {
            Log.w("VaultRepo", "Default category seed skipped: ${e.message}")
        }
    }
}
