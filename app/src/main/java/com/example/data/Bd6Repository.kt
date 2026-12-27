package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class Bd6Repository(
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

    // --- BOOTSTRAP ACCOUNT, PUBLIC PROFILE & CURRENT AUTHORIZED DEVICE ---

    suspend fun ensureUserAndDeviceRegistered(
        user: FirebaseUser,
        deviceManager: DeviceSecurityManager,
        localUsedBytes: Long,
        localFileCount: Int
    ): Result<Unit> {
        val uid = user.uid
        return try {
            val rawName = user.displayName?.trim().orEmpty().ifBlank { "Creator" }.take(60)
            val defaultHandle = sanitizeHandle(
                user.email?.substringBefore("@") ?: rawName
            ).ifBlank { "bd6_${uid.take(6).lowercase()}" }

            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            if (!userSnap.exists()) {
                val createMap = mapOf(
                    "userId" to uid,
                    "email" to user.email?.take(160),
                    "displayName" to rawName,
                    "handle" to defaultHandle,
                    "bio" to "Creating short videos on bd6shorts",
                    "avatarUrl" to user.photoUrl?.toString()?.take(600),
                    "deviceCount" to 1L,
                    "totalShorts" to localFileCount.toLong(),
                    "localStorageBytes" to localUsedBytes,
                    "lanServerUrl" to deviceManager.getLocalLanServerUrl().ifBlank { null },
                    "serverQuotaGb" to deviceManager.getLocalQuotaGb().toLong(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                userRef.set(createMap).await()
            } else {
                userRef.update(
                    mapOf(
                        "localStorageBytes" to localUsedBytes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val publicRef = db.collection("public_profiles").document(uid)
            val publicSnap = publicRef.get().await()
            if (!publicSnap.exists()) {
                val publicMap = mapOf(
                    "userId" to uid,
                    "displayName" to rawName,
                    "handle" to defaultHandle,
                    "bio" to "Creating short videos on bd6shorts",
                    "avatarUrl" to user.photoUrl?.toString()?.take(600),
                    "visibility" to "public",
                    "deviceVerified" to true,
                    "followersCount" to 0L,
                    "shortsCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                publicRef.set(publicMap).await()
            }

            val devId = deviceManager.deviceId
            val devRef = userRef.collection("devices").document(devId)
            val devSnap = devRef.get().await()
            if (!devSnap.exists()) {
                devRef.set(
                    mapOf(
                        "userId" to uid,
                        "deviceId" to devId,
                        "deviceName" to deviceManager.deviceDisplayName,
                        "manufacturer" to deviceManager.manufacturer,
                        "model" to deviceManager.model,
                        "androidVersion" to deviceManager.androidVersion,
                        "status" to "AUTHORIZED",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                devRef.update(
                    mapOf(
                        "androidVersion" to deviceManager.androidVersion,
                        "status" to "AUTHORIZED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    // --- REALTIME FLOWS ---

    fun observeUserAccount(userId: String): Flow<UserAccount?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snap -> snap.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error -> logAndRethrow("users/$userId", OperationType.GET, userId, error) }

    fun observeAuthorizedDevices(userId: String): Flow<List<AuthorizedDevice>> =
        db.collection("users").document(userId).collection("devices")
            .snapshots()
            .map { snap -> snap.toObjects(AuthorizedDevice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error -> logAndRethrow("users/$userId/devices", OperationType.LIST, userId, error) }

    fun observePublicShorts(): Flow<List<ShortItem>> =
        db.collection("shorts")
            .whereEqualTo("visibility", "public")
            .limit(100)
            .snapshots()
            .map { snap ->
                snap.toObjects(ShortItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { error -> logAndRethrow("shorts", OperationType.LIST, auth.currentUser?.uid, error) }

    fun observeMyShorts(userId: String): Flow<List<ShortItem>> =
        db.collection("shorts")
            .whereEqualTo("authorId", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(ShortItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { error -> logAndRethrow("shorts", OperationType.LIST, userId, error) }

    fun observePublicProfiles(): Flow<List<PublicProfile>> =
        db.collection("public_profiles")
            .whereEqualTo("visibility", "public")
            .limit(50)
            .snapshots()
            .map { snap -> snap.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error -> logAndRethrow("public_profiles", OperationType.LIST, auth.currentUser?.uid, error) }

    fun observeLikes(userId: String): Flow<Set<String>> =
        db.collection("users").document(userId).collection("likes")
            .snapshots()
            .map { snap -> snap.documents.map { it.id }.toSet() }
            .catch { error -> logAndRethrow("users/$userId/likes", OperationType.LIST, userId, error) }

    fun observeBookmarks(userId: String): Flow<List<UserBookmark>> =
        db.collection("users").document(userId).collection("bookmarks")
            .snapshots()
            .map { snap ->
                snap.toObjects(UserBookmark::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { error -> logAndRethrow("users/$userId/bookmarks", OperationType.LIST, userId, error) }

    fun observeFollowing(userId: String): Flow<Set<String>> =
        db.collection("users").document(userId).collection("following")
            .snapshots()
            .map { snap -> snap.documents.map { it.id }.toSet() }
            .catch { error -> logAndRethrow("users/$userId/following", OperationType.LIST, userId, error) }

    fun observeComments(shortId: String): Flow<List<ShortComment>> = flow {
        requireUserId()
        val path = "shorts/$shortId/comments"
        emitAll(
            db.collection("shorts").document(shortId).collection("comments")
                .whereEqualTo("visibility", "public")
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ShortComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error -> logAndRethrow(path, OperationType.LIST, auth.currentUser?.uid, error) }
        )
    }

    // --- MUTATIONS (ALL RETURN Result<T>) ---

    suspend fun publishShortMetadata(
        authorHandle: String,
        authorDisplayName: String,
        caption: String,
        hashtags: List<String>,
        audioTitle: String,
        visibility: String,
        importedVideo: ImportedVideo,
        deviceId: String
    ): Result<String> {
        var docPath = "shorts"
        return try {
            val uid = requireUserId()
            require(importedVideo.sizeBytes in 1..MAX_VIDEO_BYTES) {
                "Video exceeds 100 MB limit."
            }
            val cleanCaption = caption.trim().take(280)
            require(cleanCaption.isNotEmpty()) { "Caption cannot be empty." }
            val cleanTags = hashtags.map { it.trim().removePrefix("#").take(30) }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(8)
            val safeVis = if (visibility == "private") "private" else "public"
            val docRef = db.collection("shorts").document()
            docPath = docRef.path

            val payload = mapOf(
                "authorId" to uid,
                "authorHandle" to sanitizeHandle(authorHandle).take(32),
                "authorDisplayName" to authorDisplayName.trim().ifBlank { "Creator" }.take(60),
                "caption" to cleanCaption,
                "hashtags" to cleanTags,
                "audioTitle" to audioTitle.trim().ifBlank { "Original Audio" }.take(100),
                "visibility" to safeVis,
                "storageMode" to STORAGE_MODE_DEVICE_LOCAL,
                "fileSizeBytes" to importedVideo.sizeBytes,
                "durationMs" to importedVideo.durationMs,
                "mimeType" to importedVideo.mimeType.take(60),
                "deviceId" to deviceId.take(128),
                "localFileName" to importedVideo.fileName.take(140),
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "bookmarksCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            // Bump user local counters best-effort
            db.collection("users").document(uid).update(
                mapOf(
                    "totalShorts" to FieldValue.increment(1L),
                    "localStorageBytes" to FieldValue.increment(importedVideo.sizeBytes),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("public_profiles").document(uid).update(
                mapOf(
                    "shortsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteShort(shortItem: ShortItem): Result<Unit> {
        val docPath = "shorts/${shortItem.id}"
        return try {
            val uid = requireUserId()
            check(shortItem.authorId == uid) { "Only the author can delete this short." }
            db.collection("shorts").document(shortItem.id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleLike(shortItem: ShortItem, currentlyLiked: Boolean): Result<Unit> {
        val docPath = "shorts/${shortItem.id}"
        return try {
            val uid = requireUserId()
            val likeRef = db.collection("users").document(uid).collection("likes").document(shortItem.id)
            val shortRef = db.collection("shorts").document(shortItem.id)

            if (currentlyLiked) {
                likeRef.delete().await()
                if (shortItem.visibility == "public" && shortItem.likesCount > 0L) {
                    shortRef.update(
                        mapOf(
                            "likesCount" to FieldValue.increment(-1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else {
                likeRef.set(
                    mapOf(
                        "userId" to uid,
                        "shortId" to shortItem.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                if (shortItem.visibility == "public") {
                    shortRef.update(
                        mapOf(
                            "likesCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleBookmark(shortItem: ShortItem, currentlySaved: Boolean): Result<Unit> {
        val docPath = "shorts/${shortItem.id}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("bookmarks").document(shortItem.id)
            val shortRef = db.collection("shorts").document(shortItem.id)

            if (currentlySaved) {
                ref.delete().await()
                if (shortItem.visibility == "public" && shortItem.bookmarksCount > 0L) {
                    shortRef.update(
                        mapOf(
                            "bookmarksCount" to FieldValue.increment(-1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "shortId" to shortItem.id,
                        "authorHandle" to shortItem.authorHandle.take(32),
                        "caption" to shortItem.caption.take(280),
                        "fileSizeBytes" to shortItem.fileSizeBytes.coerceIn(1L, MAX_VIDEO_BYTES),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                if (shortItem.visibility == "public") {
                    shortRef.update(
                        mapOf(
                            "bookmarksCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleFollow(targetUserId: String, targetHandle: String, currentlyFollowing: Boolean): Result<Unit> {
        val docPath = "public_profiles/$targetUserId"
        return try {
            val uid = requireUserId()
            if (uid == targetUserId) return Result.success(Unit)
            val followRef = db.collection("users").document(uid).collection("following").document(targetUserId)
            val profileRef = db.collection("public_profiles").document(targetUserId)

            if (currentlyFollowing) {
                followRef.delete().await()
                profileRef.update(
                    mapOf(
                        "followersCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                followRef.set(
                    mapOf(
                        "userId" to uid,
                        "targetUserId" to targetUserId,
                        "targetHandle" to sanitizeHandle(targetHandle).take(32),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                profileRef.update(
                    mapOf(
                        "followersCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addComment(
        shortItem: ShortItem,
        authorHandle: String,
        authorDisplayName: String,
        text: String
    ): Result<Unit> {
        val path = "shorts/${shortItem.id}/comments"
        return try {
            val uid = requireUserId()
            val clean = text.trim().take(300)
            require(clean.isNotEmpty()) { "Comment cannot be empty." }
            val commentRef = db.collection("shorts").document(shortItem.id).collection("comments").document()
            commentRef.set(
                mapOf(
                    "shortId" to shortItem.id,
                    "authorId" to uid,
                    "authorHandle" to sanitizeHandle(authorHandle).take(32),
                    "authorDisplayName" to authorDisplayName.trim().ifBlank { "Creator" }.take(60),
                    "text" to clean,
                    "visibility" to "public",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (shortItem.visibility == "public") {
                db.collection("shorts").document(shortItem.id).update(
                    mapOf(
                        "commentsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(displayName: String, handle: String, bio: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val cleanName = displayName.trim().take(60)
            val cleanHandle = sanitizeHandle(handle).take(32)
            val cleanBio = bio.trim().take(200)
            require(cleanName.isNotEmpty()) { "Display name is required." }
            require(cleanHandle.length >= 2) { "Handle must be at least 2 characters." }

            val updates = mapOf(
                "displayName" to cleanName,
                "handle" to cleanHandle,
                "bio" to cleanBio,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).update(updates).await()
            db.collection("public_profiles").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateLanServerSettings(url: String, quotaGb: Int): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "lanServerUrl" to url.trim().take(250),
                    "serverQuotaGb" to quotaGb.coerceIn(1, 2000).toLong(),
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

    suspend fun revokeDevice(deviceId: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid/devices/$deviceId"
            db.collection("users").document(uid).collection("devices").document(deviceId).update(
                mapOf(
                    "status" to "REVOKED",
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

    suspend fun reauthorizeDevice(deviceId: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid/devices/$deviceId"
            db.collection("users").document(uid).collection("devices").document(deviceId).update(
                mapOf(
                    "status" to "AUTHORIZED",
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

    suspend fun syncLocalStorageBytes(bytes: Long): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "localStorageBytes" to bytes.coerceAtLeast(0L),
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

    // --- ADMIN RBAC & MODERATION ---

    fun isCurrentUserRootAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email.equals(ROOT_ADMIN_EMAIL, ignoreCase = true)
    }

    fun observeMyAdminDoc(userId: String): Flow<Boolean> =
        db.collection("admins").document(userId)
            .snapshots()
            .map { snap -> snap.exists() }
            .catch { error ->
                // Non-admins may get denied only if rule changes; fail closed to false.
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(false)
            }

    fun observeAdmins(): Flow<List<AdminRecord>> =
        db.collection("admins")
            .snapshots()
            .map { snap -> snap.toObjects(AdminRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error -> logAndRethrow("admins", OperationType.LIST, auth.currentUser?.uid, error) }

    fun observeAllShortsForAdmin(): Flow<List<ShortItem>> =
        db.collection("shorts")
            .limit(200)
            .snapshots()
            .map { snap ->
                snap.toObjects(ShortItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { error -> logAndRethrow("shorts", OperationType.LIST, auth.currentUser?.uid, error) }

    fun observeAllProfilesForAdmin(): Flow<List<PublicProfile>> =
        db.collection("public_profiles")
            .limit(200)
            .snapshots()
            .map { snap -> snap.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error -> logAndRethrow("public_profiles", OperationType.LIST, auth.currentUser?.uid, error) }

    suspend fun adminDeleteShort(shortItem: ShortItem): Result<Unit> {
        val path = "shorts/${shortItem.id}"
        return try {
            requireUserId()
            db.collection("shorts").document(shortItem.id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSetCreatorVerified(targetUserId: String, verified: Boolean): Result<Unit> {
        val path = "public_profiles/$targetUserId"
        return try {
            requireUserId()
            db.collection("public_profiles").document(targetUserId).update(
                mapOf(
                    "deviceVerified" to verified,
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

    suspend fun adminGrantRole(targetUid: String, email: String): Result<Unit> {
        val cleanUid = targetUid.trim()
        val cleanEmail = email.trim()
        val path = "admins/$cleanUid"
        return try {
            requireUserId()
            require(cleanUid.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) { "Invalid Firebase UID format." }
            require(cleanEmail.contains("@") && cleanEmail.length in 3..160) { "Enter a valid email address." }
            db.collection("admins").document(cleanUid).set(
                mapOf(
                    "userId" to cleanUid,
                    "email" to cleanEmail,
                    "role" to "ADMIN",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminRevokeRole(targetUid: String): Result<Unit> {
        val path = "admins/$targetUid"
        return try {
            requireUserId()
            db.collection("admins").document(targetUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun logAndRethrow(path: String, op: OperationType, uid: String?, error: Throwable): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && uid != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    companion object {
        fun sanitizeHandle(raw: String): String =
            raw.lowercase()
                .replace(Regex("[^a-z0-9_.]"), "_")
                .trim('_')
                .take(30)
                .ifBlank { "creator" }
    }
}
