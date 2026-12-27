package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val MAX_VIDEO_BYTES: Long = 100L * 1024L * 1024L // 104,857,600 bytes (exact 100 MB)
const val MAX_PHOTOS_PER_USER: Int = 5
const val DEFAULT_MOBILE_SERVER_QUOTA_GB: Int = 5
const val DEFAULT_SERVER_QUOTA_GB: Int = 20
const val STORAGE_MODE_DEVICE_LOCAL: String = "DEVICE_LOCAL"

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val handle: String = "",
    val bio: String = "",
    val avatarUrl: String = "",
    val deviceCount: Long = 0L,
    val totalShorts: Long = 0L,
    val localStorageBytes: Long = 0L,
    val lanServerUrl: String = "",
    val serverQuotaGb: Long = DEFAULT_SERVER_QUOTA_GB.toLong(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuthorizedDevice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceId: String = "",
    val deviceName: String = "",
    val manufacturer: String = "",
    val model: String = "",
    val androidVersion: String = "",
    val status: String = "AUTHORIZED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val bio: String = "",
    val avatarUrl: String = "",
    val visibility: String = "public",
    val deviceVerified: Boolean = true,
    val followersCount: Long = 0L,
    val shortsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ShortItem(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorHandle: String = "",
    val authorDisplayName: String = "",
    val caption: String = "",
    val hashtags: List<String> = emptyList(),
    val audioTitle: String = "Original Audio",
    val visibility: String = "public",
    val storageMode: String = STORAGE_MODE_DEVICE_LOCAL,
    val fileSizeBytes: Long = 0L,
    val durationMs: Long = 0L,
    val mimeType: String = "video/mp4",
    val deviceId: String = "",
    val localFileName: String = "",
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val bookmarksCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ShortComment(
    @DocumentId val id: String = "",
    val shortId: String = "",
    val authorId: String = "",
    val authorHandle: String = "",
    val authorDisplayName: String = "",
    val text: String = "",
    val visibility: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserLike(
    @DocumentId val id: String = "",
    val userId: String = "",
    val shortId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserBookmark(
    @DocumentId val id: String = "",
    val userId: String = "",
    val shortId: String = "",
    val authorHandle: String = "",
    val caption: String = "",
    val fileSizeBytes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserFollow(
    @DocumentId val id: String = "",
    val userId: String = "",
    val targetUserId: String = "",
    val targetHandle: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val role: String = "ADMIN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

const val ROOT_ADMIN_EMAIL: String = "sd0614814@gmail.com"

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
