package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOut
import com.example.data.Bd6Repository
import com.example.data.DeviceSecurityManager
import com.example.data.LanServerClient
import com.example.data.LocalVideoStorageManager
import com.example.ui.Bd6ViewModel
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.StorageServerScreen
import com.example.ui.screens.UploadScreen
import com.example.ui.theme.Bd6ShortsTheme
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.ObsidianBg
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class Bd6Tab { FEED, DISCOVER, UPLOAD, STORAGE, PROFILE }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Bd6ShortsTheme {
                Bd6AppRoot()
            }
        }
    }
}

@Composable
private fun Bd6AppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedAppShell(currentUserId = user.uid)
        }
    }
}

@Composable
private fun AuthenticatedAppShell(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: Bd6ViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                Bd6ViewModel(
                    repository = Bd6Repository(db),
                    storageManager = LocalVideoStorageManager(app),
                    deviceManager = DeviceSecurityManager(app),
                    lanClient = LanServerClient(),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val userAccount by viewModel.userAccount.collectAsStateWithLifecycle()
    val devices by viewModel.devices.collectAsStateWithLifecycle()
    val publicShorts by viewModel.publicShorts.collectAsStateWithLifecycle()
    val myShorts by viewModel.myShorts.collectAsStateWithLifecycle()
    val myPhotoCount by viewModel.myPhotoCount.collectAsStateWithLifecycle()
    val publicProfiles by viewModel.publicProfiles.collectAsStateWithLifecycle()
    val likedIds by viewModel.likedShortIds.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val followingIds by viewModel.followingIds.collectAsStateWithLifecycle()
    val comments by viewModel.comments.collectAsStateWithLifecycle()
    val storageSummary by viewModel.storageSummary.collectAsStateWithLifecycle()
    val uploadStatus by viewModel.uploadStatus.collectAsStateWithLifecycle()
    val lanUrl by viewModel.lanUrl.collectAsStateWithLifecycle()
    val serverQuotaGb by viewModel.serverQuotaGb.collectAsStateWithLifecycle()
    val mobileQuotaGb by viewModel.mobileQuotaGb.collectAsStateWithLifecycle()
    val mobileServerState by viewModel.mobileServerState.collectAsStateWithLifecycle()
    val lanHealth by viewModel.lanHealth.collectAsStateWithLifecycle()
    val isPingingLan by viewModel.isPingingLan.collectAsStateWithLifecycle()
    val isPinEnabled by viewModel.isPinEnabled.collectAsStateWithLifecycle()
    val isAppLocked by viewModel.isAppLocked.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val adminShorts by viewModel.adminShorts.collectAsStateWithLifecycle()
    val adminProfiles by viewModel.adminProfiles.collectAsStateWithLifecycle()
    val adminsList by viewModel.adminsList.collectAsStateWithLifecycle()

    val savedIds = remember(bookmarks) { bookmarks.map { it.shortId }.toSet() }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (isAppLocked) {
        PinLockScreen(
            deviceName = viewModel.deviceManager.deviceDisplayName,
            onUnlockAttempt = { pin -> viewModel.unlockWithPin(pin) },
            onSignOutRequested = {
                signOut(credentialManager = credentialManager, scope = scope)
            }
        )
        return
    }

    var currentTab by remember { mutableStateOf(Bd6Tab.FEED) }
    var showAdminConsole by remember { mutableStateOf(false) }

    if (isAdmin && showAdminConsole) {
        BackHandler { showAdminConsole = false }
        Scaffold(
            containerColor = ObsidianBg,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { _ ->
            AdminDashboardScreen(
                shorts = adminShorts,
                profiles = adminProfiles,
                admins = adminsList,
                currentUserId = currentUserId,
                onDeleteShort = viewModel::adminDeleteShort,
                onToggleCreatorVerified = viewModel::adminToggleCreatorVerified,
                onAddAdmin = viewModel::adminAddRole,
                onRemoveAdmin = viewModel::adminRemoveRole,
                onBack = { showAdminConsole = false }
            )
        }
        return
    }

    if (currentTab != Bd6Tab.FEED) {
        BackHandler { currentTab = Bd6Tab.FEED }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
        val useRail = maxWidth >= 680.dp

        val mainContent: @Composable (androidx.compose.foundation.layout.PaddingValues) -> Unit = { padding ->
            when (currentTab) {
                Bd6Tab.FEED -> FeedScreen(
                    shortsState = publicShorts,
                    likedIds = likedIds,
                    savedIds = savedIds,
                    followingIds = followingIds,
                    currentUserId = currentUserId,
                    comments = comments,
                    storageManager = viewModel.storageManager,
                    onToggleLike = viewModel::toggleLike,
                    onToggleBookmark = viewModel::toggleBookmark,
                    onToggleFollow = viewModel::toggleFollow,
                    onOpenComments = viewModel::openComments,
                    onPostComment = viewModel::postComment,
                    onNavigateToUpload = { currentTab = Bd6Tab.UPLOAD },
                    contentPadding = padding
                )
                Bd6Tab.DISCOVER -> DiscoverScreen(
                    shortsState = publicShorts,
                    profiles = publicProfiles,
                    followingIds = followingIds,
                    currentUserId = currentUserId,
                    storageManager = viewModel.storageManager,
                    onToggleFollow = viewModel::toggleFollow,
                    onOpenFeed = { currentTab = Bd6Tab.FEED },
                    contentPadding = padding
                )
                Bd6Tab.UPLOAD -> UploadScreen(
                    uploadStatus = uploadStatus,
                    myPhotoCount = myPhotoCount,
                    onVideoPicked = viewModel::selectVideoForUpload,
                    onPhotoPicked = viewModel::selectPhotoForUpload,
                    onClearPending = { viewModel.clearPendingUpload(true) },
                    onPublishShort = viewModel::publishShort,
                    onPublishedNavigateFeed = { currentTab = Bd6Tab.FEED },
                    contentPadding = padding
                )
                Bd6Tab.STORAGE -> StorageServerScreen(
                    storageSummary = storageSummary,
                    isAdmin = isAdmin,
                    mobileQuotaGb = mobileQuotaGb,
                    mobileServerState = mobileServerState,
                    savedLanUrl = lanUrl,
                    savedQuotaGb = serverQuotaGb,
                    lanHealth = lanHealth,
                    isPingingLan = isPingingLan,
                    onRefreshStorage = viewModel::refreshStorage,
                    onDeleteLocalFile = viewModel::deleteLocalFileOnly,
                    onToggleMobileServer = viewModel::toggleMobileServer,
                    onUpdateMobileQuotaGb = viewModel::updateMobileQuotaGb,
                    onSaveAndTestLan = viewModel::saveAndTestLanServer,
                    contentPadding = padding
                )
                Bd6Tab.PROFILE -> ProfileScreen(
                    userAccountState = userAccount,
                    devicesState = devices,
                    myShortsState = myShorts,
                    bookmarks = bookmarks,
                    storageSummary = storageSummary,
                    currentDeviceId = viewModel.deviceManager.deviceId,
                    isPinEnabled = isPinEnabled,
                    storageManager = viewModel.storageManager,
                    onEditProfile = viewModel::updateProfile,
                    onDeleteShort = viewModel::deleteShortAndLocalFile,
                    onRevokeDevice = viewModel::revokeDevice,
                    onReauthorizeDevice = viewModel::reauthorizeDevice,
                    onSetPin = viewModel::setPinLock,
                    onDisablePin = viewModel::disablePinLock,
                    onLockNow = viewModel::lockNow,
                    onSignOut = {
                        signOut(credentialManager = credentialManager, scope = scope)
                    },
                    isAdmin = isAdmin,
                    onOpenAdmin = { showAdminConsole = true },
                    contentPadding = padding
                )
            }
        }

        if (useRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = ObsidianBg,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Spacer(modifier = Modifier.height(16.dp))
                    NavigationRailItem(
                        selected = currentTab == Bd6Tab.FEED,
                        onClick = { currentTab = Bd6Tab.FEED },
                        icon = { Icon(if (currentTab == Bd6Tab.FEED) Icons.Filled.Home else Icons.Outlined.Home, contentDescription = stringResource(R.string.nav_feed)) },
                        label = { Text(stringResource(R.string.nav_feed)) }
                    )
                    NavigationRailItem(
                        selected = currentTab == Bd6Tab.DISCOVER,
                        onClick = { currentTab = Bd6Tab.DISCOVER },
                        icon = { Icon(if (currentTab == Bd6Tab.DISCOVER) Icons.Filled.Search else Icons.Outlined.Search, contentDescription = stringResource(R.string.nav_discover)) },
                        label = { Text(stringResource(R.string.nav_discover)) }
                    )
                    NavigationRailItem(
                        selected = currentTab == Bd6Tab.UPLOAD,
                        onClick = { currentTab = Bd6Tab.UPLOAD },
                        icon = { UploadPillIcon() },
                        label = { Text(stringResource(R.string.nav_upload)) }
                    )
                    NavigationRailItem(
                        selected = currentTab == Bd6Tab.STORAGE,
                        onClick = { currentTab = Bd6Tab.STORAGE },
                        icon = { Icon(if (currentTab == Bd6Tab.STORAGE) Icons.Filled.Storage else Icons.Outlined.Storage, contentDescription = stringResource(R.string.nav_storage)) },
                        label = { Text(stringResource(R.string.nav_storage)) }
                    )
                    NavigationRailItem(
                        selected = currentTab == Bd6Tab.PROFILE,
                        onClick = { currentTab = Bd6Tab.PROFILE },
                        icon = { Icon(if (currentTab == Bd6Tab.PROFILE) Icons.Filled.Person else Icons.Outlined.Person, contentDescription = stringResource(R.string.nav_profile)) },
                        label = { Text(stringResource(R.string.nav_profile)) }
                    )
                }
                Scaffold(
                    containerColor = ObsidianBg,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets(0, 0, 0, 0)
                ) { innerPadding ->
                    mainContent(innerPadding)
                }
            }
        } else {
            Scaffold(
                containerColor = ObsidianBg,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    NavigationBar(
                        containerColor = ObsidianBg,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        val itemColors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.White,
                            selectedTextColor = Color.White,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            indicatorColor = Color.Transparent
                        )
                        NavigationBarItem(
                            selected = currentTab == Bd6Tab.FEED,
                            onClick = { currentTab = Bd6Tab.FEED },
                            icon = {
                                Icon(
                                    if (currentTab == Bd6Tab.FEED) Icons.Filled.Home else Icons.Outlined.Home,
                                    contentDescription = stringResource(R.string.nav_feed)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_feed)) },
                            colors = itemColors,
                            modifier = Modifier.testTag("nav_feed")
                        )
                        NavigationBarItem(
                            selected = currentTab == Bd6Tab.DISCOVER,
                            onClick = { currentTab = Bd6Tab.DISCOVER },
                            icon = {
                                Icon(
                                    if (currentTab == Bd6Tab.DISCOVER) Icons.Filled.Search else Icons.Outlined.Search,
                                    contentDescription = stringResource(R.string.nav_discover)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_discover)) },
                            colors = itemColors,
                            modifier = Modifier.testTag("nav_discover")
                        )
                        NavigationBarItem(
                            selected = currentTab == Bd6Tab.UPLOAD,
                            onClick = { currentTab = Bd6Tab.UPLOAD },
                            icon = { UploadPillIcon() },
                            label = { Text(stringResource(R.string.nav_upload)) },
                            colors = itemColors,
                            modifier = Modifier.testTag("nav_upload")
                        )
                        NavigationBarItem(
                            selected = currentTab == Bd6Tab.STORAGE,
                            onClick = { currentTab = Bd6Tab.STORAGE },
                            icon = {
                                Icon(
                                    if (currentTab == Bd6Tab.STORAGE) Icons.Filled.Storage else Icons.Outlined.Storage,
                                    contentDescription = stringResource(R.string.nav_storage)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_storage)) },
                            colors = itemColors,
                            modifier = Modifier.testTag("nav_storage")
                        )
                        NavigationBarItem(
                            selected = currentTab == Bd6Tab.PROFILE,
                            onClick = { currentTab = Bd6Tab.PROFILE },
                            icon = {
                                Icon(
                                    if (currentTab == Bd6Tab.PROFILE) Icons.Filled.Person else Icons.Outlined.Person,
                                    contentDescription = stringResource(R.string.nav_profile)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_profile)) },
                            colors = itemColors,
                            modifier = Modifier.testTag("nav_profile")
                        )
                    }
                }
            ) { innerPadding ->
                mainContent(innerPadding)
            }
        }
    }
}

@Composable
private fun UploadPillIcon() {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.Transparent,
        modifier = Modifier
            .width(44.dp)
            .height(28.dp)
            .background(
                brush = Brush.horizontalGradient(listOf(EmeraldSecondary, CoralPrimary)),
                shape = RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 3.dp, vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White, shape = RoundedCornerShape(7.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Upload short",
                tint = ObsidianBg,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
