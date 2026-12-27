package com.example.ui

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminRecord
import com.example.data.AuthorizedDevice
import com.example.data.Bd6Repository
import com.example.data.DeviceSecurityManager
import com.example.data.DeviceStorageSummary
import com.example.data.ImportedVideo
import com.example.data.LanHealthResult
import com.example.data.LanServerClient
import com.example.data.LocalVideoStorageManager
import com.example.data.MAX_PHOTOS_PER_USER
import com.example.data.MAX_VIDEO_BYTES
import com.example.data.MobileServerManager
import com.example.data.MobileServerMetrics
import com.example.data.MobileServerState
import com.example.data.PublicProfile
import com.example.data.ShortComment
import com.example.data.ShortItem
import com.example.data.UiState
import com.example.data.UserAccount
import com.example.data.UserBookmark
import com.example.data.VideoImportResult
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UploadStatus {
    data object Idle : UploadStatus
    data class Importing(val progress: Float) : UploadStatus
    data class Ready(val video: ImportedVideo) : UploadStatus
    data class RejectedTooLarge(val actualBytes: Long) : UploadStatus
    data object Publishing : UploadStatus
    data class Published(val shortId: String) : UploadStatus
    data class Error(val message: String) : UploadStatus
}

@OptIn(ExperimentalCoroutinesApi::class)
class Bd6ViewModel(
    private val repository: Bd6Repository,
    val storageManager: LocalVideoStorageManager,
    val deviceManager: DeviceSecurityManager,
    private val lanClient: LanServerClient,
    val currentUserId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    val userAccount: StateFlow<UiState<UserAccount?>> = repository.observeUserAccount(currentUserId)
        .map<UserAccount?, UiState<UserAccount?>> { UiState.Success(it) }
        .catch { emit(unwrapError("userAccount", it)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val devices: StateFlow<UiState<List<AuthorizedDevice>>> = repository.observeAuthorizedDevices(currentUserId)
        .map<List<AuthorizedDevice>, UiState<List<AuthorizedDevice>>> { UiState.Success(it) }
        .catch { emit(unwrapError("devices", it)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val publicShorts: StateFlow<UiState<List<ShortItem>>> = repository.observePublicShorts()
        .map<List<ShortItem>, UiState<List<ShortItem>>> { UiState.Success(it) }
        .catch { emit(unwrapError("publicShorts", it)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val myShorts: StateFlow<UiState<List<ShortItem>>> = repository.observeMyShorts(currentUserId)
        .map<List<ShortItem>, UiState<List<ShortItem>>> { UiState.Success(it) }
        .catch { emit(unwrapError("myShorts", it)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val myPhotoCount: StateFlow<Int> = myShorts
        .map { state ->
            (state as? UiState.Success)?.data?.count { it.mimeType.startsWith("image/", ignoreCase = true) } ?: 0
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    val publicProfiles: StateFlow<List<PublicProfile>> = repository.observePublicProfiles()
        .catch { e ->
            unwrapError("publicProfiles", e)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val likedShortIds: StateFlow<Set<String>> = repository.observeLikes(currentUserId)
        .catch { e ->
            unwrapError("likes", e)
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val bookmarks: StateFlow<List<UserBookmark>> = repository.observeBookmarks(currentUserId)
        .catch { e ->
            unwrapError("bookmarks", e)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val followingIds: StateFlow<Set<String>> = repository.observeFollowing(currentUserId)
        .catch { e ->
            unwrapError("following", e)
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    private val _activeCommentShortId = MutableStateFlow<String?>(null)
    val comments: StateFlow<List<ShortComment>> = _activeCommentShortId
        .flatMapLatest { shortId ->
            if (shortId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeComments(shortId).catch { e ->
                unwrapError("comments", e)
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val isAdmin: StateFlow<Boolean> = repository.observeMyAdminDoc(currentUserId)
        .map { hasDoc -> hasDoc || repository.isCurrentUserRootAdmin() }
        .catch { emit(repository.isCurrentUserRootAdmin()) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            repository.isCurrentUserRootAdmin()
        )

    val adminShorts: StateFlow<List<ShortItem>> = isAdmin
        .flatMapLatest { admin ->
            if (!admin) flowOf(emptyList())
            else repository.observeAllShortsForAdmin().catch { e ->
                unwrapError("adminShorts", e)
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val adminProfiles: StateFlow<List<PublicProfile>> = isAdmin
        .flatMapLatest { admin ->
            if (!admin) flowOf(emptyList())
            else repository.observeAllProfilesForAdmin().catch { e ->
                unwrapError("adminProfiles", e)
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val adminsList: StateFlow<List<AdminRecord>> = isAdmin
        .flatMapLatest { admin ->
            if (!admin) flowOf(emptyList())
            else repository.observeAdmins().catch { e ->
                unwrapError("admins", e)
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val _storageSummary = MutableStateFlow(
        DeviceStorageSummary(0L, 0, 0L, 0L, emptyList())
    )
    val storageSummary: StateFlow<DeviceStorageSummary> = _storageSummary.asStateFlow()

    private val _uploadStatus = MutableStateFlow<UploadStatus>(UploadStatus.Idle)
    val uploadStatus: StateFlow<UploadStatus> = _uploadStatus.asStateFlow()

    private val _lanUrl = MutableStateFlow(deviceManager.getLocalLanServerUrl())
    val lanUrl: StateFlow<String> = _lanUrl.asStateFlow()

    private val _serverQuotaGb = MutableStateFlow(deviceManager.getLocalQuotaGb())
    val serverQuotaGb: StateFlow<Int> = _serverQuotaGb.asStateFlow()

    private val _mobileQuotaGb = MutableStateFlow(deviceManager.getMobileQuotaGb())
    val mobileQuotaGb: StateFlow<Int> = _mobileQuotaGb.asStateFlow()

    private val mobileServer = MobileServerManager {
        val summary = _storageSummary.value
        MobileServerMetrics(
            quotaGb = _mobileQuotaGb.value,
            usedBytes = summary.bd6UsedBytes,
            fileCount = summary.bd6FileCount,
            deviceName = deviceManager.deviceDisplayName,
            ownerId = currentUserId
        )
    }
    val mobileServerState: StateFlow<MobileServerState> = mobileServer.state

    private val _lanHealth = MutableStateFlow<LanHealthResult?>(null)
    val lanHealth: StateFlow<LanHealthResult?> = _lanHealth.asStateFlow()

    private val _isPingingLan = MutableStateFlow(false)
    val isPingingLan: StateFlow<Boolean> = _isPingingLan.asStateFlow()

    private val _isPinEnabled = MutableStateFlow(deviceManager.isPinEnabled())
    val isPinEnabled: StateFlow<Boolean> = _isPinEnabled.asStateFlow()

    private val _isAppLocked = MutableStateFlow(deviceManager.isPinEnabled())
    val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()

    init {
        bootstrapSession()
    }

    private fun bootstrapSession() {
        viewModelScope.launch {
            val summary = storageManager.getStorageSummary()
            _storageSummary.value = summary
            val firebaseUser = Firebase.auth.currentUser
            if (firebaseUser != null && firebaseUser.uid == currentUserId) {
                repository.ensureUserAndDeviceRegistered(
                    user = firebaseUser,
                    deviceManager = deviceManager,
                    localUsedBytes = summary.bd6UsedBytes,
                    localFileCount = summary.bd6FileCount
                )
            }
        }
    }

    fun refreshStorage() {
        viewModelScope.launch {
            val summary = storageManager.getStorageSummary()
            _storageSummary.value = summary
            mobileServer.refreshLocalIp()
            repository.syncLocalStorageBytes(summary.bd6UsedBytes)
        }
    }

    fun selectVideoForUpload(uri: Uri) {
        viewModelScope.launch {
            _uploadStatus.value = UploadStatus.Importing(0.05f)
            val quotaBytes = _mobileQuotaGb.value.toLong() * 1024L * 1024L * 1024L
            val result = storageManager.importVideoWithLimit(
                uri = uri,
                fileBaseName = "bd6_${currentUserId.take(6)}",
                totalQuotaBytes = quotaBytes,
                onProgress = { progress ->
                    _uploadStatus.value = UploadStatus.Importing(progress)
                }
            )
            when (result) {
                is VideoImportResult.Success -> {
                    _uploadStatus.value = UploadStatus.Ready(result.video)
                    refreshStorage()
                }
                is VideoImportResult.TooLarge -> {
                    _uploadStatus.value = UploadStatus.RejectedTooLarge(result.actualBytes)
                    _events.emit(
                        "Rejected: ${LocalVideoStorageManager.formatBytes(result.actualBytes)} exceeds the 100 MB limit."
                    )
                }
                is VideoImportResult.QuotaExceeded -> {
                    val msg = "Mobile server quota full (${LocalVideoStorageManager.formatBytes(result.currentUsedBytes)} / ${_mobileQuotaGb.value} GB). Delete a video or raise the quota."
                    _uploadStatus.value = UploadStatus.Error(msg)
                    _events.emit(msg)
                }
                is VideoImportResult.Error -> {
                    _uploadStatus.value = UploadStatus.Error(result.message)
                }
            }
        }
    }

    fun selectPhotoForUpload(uri: Uri) {
        if (myPhotoCount.value >= MAX_PHOTOS_PER_USER) {
            val msg = "Photo limit reached ($MAX_PHOTOS_PER_USER/$MAX_PHOTOS_PER_USER). Delete a photo from Profile to upload another."
            _uploadStatus.value = UploadStatus.Error(msg)
            viewModelScope.launch { _events.emit(msg) }
            return
        }
        viewModelScope.launch {
            _uploadStatus.value = UploadStatus.Importing(0.1f)
            val quotaBytes = _mobileQuotaGb.value.toLong() * 1024L * 1024L * 1024L
            val result = storageManager.importPhotoWithLimit(
                uri = uri,
                fileBaseName = "bd6_${currentUserId.take(6)}",
                totalQuotaBytes = quotaBytes,
                onProgress = { progress ->
                    _uploadStatus.value = UploadStatus.Importing(progress)
                }
            )
            when (result) {
                is VideoImportResult.Success -> {
                    _uploadStatus.value = UploadStatus.Ready(result.video)
                    refreshStorage()
                }
                is VideoImportResult.TooLarge -> {
                    _uploadStatus.value = UploadStatus.RejectedTooLarge(result.actualBytes)
                    _events.emit("Rejected: photo exceeds the 100 MB limit.")
                }
                is VideoImportResult.QuotaExceeded -> {
                    val msg = "Storage quota full (${LocalVideoStorageManager.formatBytes(result.currentUsedBytes)} / ${_mobileQuotaGb.value} GB)."
                    _uploadStatus.value = UploadStatus.Error(msg)
                    _events.emit(msg)
                }
                is VideoImportResult.Error -> {
                    _uploadStatus.value = UploadStatus.Error(result.message)
                }
            }
        }
    }

    fun clearPendingUpload(deleteFile: Boolean = true) {
        val current = _uploadStatus.value
        if (deleteFile && current is UploadStatus.Ready) {
            storageManager.deleteLocalVideo(current.video.fileName)
            refreshStorage()
        }
        _uploadStatus.value = UploadStatus.Idle
    }

    fun publishShort(
        caption: String,
        hashtagsRaw: String,
        audioTitle: String,
        visibility: String
    ) {
        val ready = _uploadStatus.value as? UploadStatus.Ready ?: return
        val cleanCaption = caption.trim()
        if (cleanCaption.isEmpty()) {
            _uploadStatus.value = UploadStatus.Error("Please write a short caption first.")
            return
        }
        if (ready.video.sizeBytes > MAX_VIDEO_BYTES) {
            _uploadStatus.value = UploadStatus.RejectedTooLarge(ready.video.sizeBytes)
            return
        }
        val isPhoto = ready.video.mimeType.startsWith("image/", ignoreCase = true)
        if (isPhoto && myPhotoCount.value >= MAX_PHOTOS_PER_USER) {
            val msg = "Photo limit reached ($MAX_PHOTOS_PER_USER/$MAX_PHOTOS_PER_USER). Delete a photo from Profile first."
            _uploadStatus.value = UploadStatus.Error(msg)
            viewModelScope.launch { _events.emit(msg) }
            return
        }
        val account = (userAccount.value as? UiState.Success)?.data
        val handle = account?.handle?.ifBlank { "bd6_${currentUserId.take(6)}" } ?: "bd6_${currentUserId.take(6)}"
        val displayName = account?.displayName?.ifBlank { "Creator" } ?: "Creator"
        val tags = hashtagsRaw.split(",", " ", "#")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(8)

        viewModelScope.launch {
            _uploadStatus.value = UploadStatus.Publishing
            val res = repository.publishShortMetadata(
                authorHandle = handle,
                authorDisplayName = displayName,
                caption = cleanCaption,
                hashtags = tags,
                audioTitle = audioTitle,
                visibility = visibility,
                importedVideo = ready.video,
                deviceId = deviceManager.deviceId
            )
            res.onSuccess { shortId ->
                _uploadStatus.value = UploadStatus.Published(shortId)
                refreshStorage()
                _events.emit("Short published! Stored on your phone (${LocalVideoStorageManager.formatBytes(ready.video.sizeBytes)}).")
            }.onFailure { err ->
                _uploadStatus.value = UploadStatus.Error(err.localizedMessage ?: "Failed to publish short metadata.")
            }
        }
    }

    fun deleteShortAndLocalFile(shortItem: ShortItem) {
        viewModelScope.launch {
            val res = repository.deleteShort(shortItem)
            res.onSuccess {
                storageManager.deleteLocalVideo(shortItem.localFileName)
                refreshStorage()
                _events.emit("Short deleted and phone storage reclaimed.")
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Could not delete short.")
            }
        }
    }

    fun deleteLocalFileOnly(fileName: String) {
        viewModelScope.launch {
            if (storageManager.deleteLocalVideo(fileName)) {
                refreshStorage()
                _events.emit("Removed local file $fileName from phone storage.")
            }
        }
    }

    fun toggleLike(shortItem: ShortItem) {
        val isLiked = likedShortIds.value.contains(shortItem.id)
        viewModelScope.launch {
            repository.toggleLike(shortItem, isLiked).onFailure {
                _events.emit(it.localizedMessage ?: "Unable to update like.")
            }
        }
    }

    fun toggleBookmark(shortItem: ShortItem) {
        val isSaved = bookmarks.value.any { it.shortId == shortItem.id }
        viewModelScope.launch {
            repository.toggleBookmark(shortItem, isSaved).onSuccess {
                _events.emit(if (isSaved) "Removed from saved" else "Saved short")
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Unable to save short.")
            }
        }
    }

    fun toggleFollow(targetUserId: String, targetHandle: String) {
        val isFollowing = followingIds.value.contains(targetUserId)
        viewModelScope.launch {
            repository.toggleFollow(targetUserId, targetHandle, isFollowing).onFailure {
                _events.emit(it.localizedMessage ?: "Unable to update follow.")
            }
        }
    }

    fun openComments(shortId: String?) {
        _activeCommentShortId.value = shortId
    }

    fun postComment(shortItem: ShortItem, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val account = (userAccount.value as? UiState.Success)?.data
        val handle = account?.handle?.ifBlank { "bd6_${currentUserId.take(6)}" } ?: "bd6_${currentUserId.take(6)}"
        val displayName = account?.displayName?.ifBlank { "Creator" } ?: "Creator"
        viewModelScope.launch {
            repository.addComment(shortItem, handle, displayName, clean).onFailure {
                _events.emit(it.localizedMessage ?: "Could not post comment.")
            }
        }
    }

    fun updateProfile(displayName: String, handle: String, bio: String) {
        viewModelScope.launch {
            repository.updateProfile(displayName, handle, bio).onSuccess {
                _events.emit("Profile updated.")
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Failed to update profile.")
            }
        }
    }

    fun saveAndTestLanServer(url: String, quotaGb: Int) {
        val cleanUrl = url.trim()
        val safeQuota = quotaGb.coerceIn(1, 2000)
        deviceManager.setLocalLanServerUrl(cleanUrl)
        deviceManager.setLocalQuotaGb(safeQuota)
        _lanUrl.value = cleanUrl
        _serverQuotaGb.value = safeQuota

        viewModelScope.launch {
            repository.updateLanServerSettings(cleanUrl, safeQuota)
            _isPingingLan.value = true
            val result = lanClient.pingHealth(cleanUrl)
            _lanHealth.value = result
            _isPingingLan.value = false
        }
    }

    fun toggleMobileServer() {
        if (!isAdmin.value) {
            mobileServer.stop()
            viewModelScope.launch { _events.emit("Only the app admin can run the server.") }
            return
        }
        if (mobileServer.state.value.isRunning) {
            mobileServer.stop()
            viewModelScope.launch { _events.emit("Mobile server stopped.") }
        } else {
            mobileServer.start()
            viewModelScope.launch { _events.emit("On-phone ${_mobileQuotaGb.value} GB mobile server started.") }
        }
    }

    fun updateMobileQuotaGb(gb: Int) {
        if (!isAdmin.value) return
        val safe = gb.coerceIn(1, 50)
        deviceManager.setMobileQuotaGb(safe)
        _mobileQuotaGb.value = safe
        viewModelScope.launch { _events.emit("Mobile server quota set to $safe GB.") }
    }

    override fun onCleared() {
        mobileServer.stop()
        super.onCleared()
    }

    fun revokeDevice(deviceId: String) {
        viewModelScope.launch {
            repository.revokeDevice(deviceId).onSuccess {
                _events.emit("Device access revoked.")
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Failed to revoke device.")
            }
        }
    }

    fun reauthorizeDevice(deviceId: String) {
        viewModelScope.launch {
            repository.reauthorizeDevice(deviceId).onSuccess {
                _events.emit("Device re-authorized.")
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Failed to authorize device.")
            }
        }
    }

    fun setPinLock(pin: String) {
        deviceManager.setPin(pin)
        _isPinEnabled.value = true
        _isAppLocked.value = false
        viewModelScope.launch { _events.emit("Device PIN lock enabled.") }
    }

    fun disablePinLock() {
        deviceManager.clearPin()
        _isPinEnabled.value = false
        _isAppLocked.value = false
        viewModelScope.launch { _events.emit("Device PIN lock disabled.") }
    }

    fun unlockWithPin(pin: String): Boolean {
        val ok = deviceManager.verifyPin(pin)
        if (ok) _isAppLocked.value = false
        return ok
    }

    fun lockNow() {
        if (_isPinEnabled.value) _isAppLocked.value = true
    }

    fun adminDeleteShort(shortItem: ShortItem) {
        viewModelScope.launch {
            repository.adminDeleteShort(shortItem).onSuccess {
                if (shortItem.authorId == currentUserId) {
                    storageManager.deleteLocalVideo(shortItem.localFileName)
                    refreshStorage()
                }
                _events.emit("Short removed by admin.")
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Admin delete failed.")
            }
        }
    }

    fun adminToggleCreatorVerified(profile: PublicProfile) {
        viewModelScope.launch {
            val next = !profile.deviceVerified
            repository.adminSetCreatorVerified(profile.userId, next).onSuccess {
                _events.emit(if (next) "Marked @${profile.handle} verified." else "Removed verified badge from @${profile.handle}.")
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Failed to update verification.")
            }
        }
    }

    fun adminAddRole(uid: String, email: String) {
        viewModelScope.launch {
            repository.adminGrantRole(uid, email).onSuccess {
                _events.emit("Admin role granted to $email.")
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Failed to add admin.")
            }
        }
    }

    fun adminRemoveRole(uid: String) {
        viewModelScope.launch {
            repository.adminRevokeRole(uid).onSuccess {
                _events.emit("Admin role revoked.")
            }.onFailure {
                _events.emit(it.localizedMessage ?: "Failed to revoke admin.")
            }
        }
    }

    private fun unwrapError(streamName: String, error: Throwable): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing $streamName", rootError)
        return UiState.Error(rootError.message ?: "Failed to load $streamName")
    }

    private companion object {
        const val TAG = "Bd6ViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
