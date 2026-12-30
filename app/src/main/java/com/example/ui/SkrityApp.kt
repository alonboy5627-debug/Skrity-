package com.example.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
import com.example.auth.performSignOut
import com.example.data.Post
import com.example.data.SkrityRepository
import com.example.data.SocialRepository
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.EmptyIllustrationState
import com.example.ui.components.MomentsBar
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BlockedUsersScreen
import com.example.ui.screens.ChatThreadScreen
import com.example.ui.screens.ComposePostScreen
import com.example.ui.screens.ConnectionsScreen
import com.example.ui.screens.EditProfileScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.InboxScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PostDetailScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.SkrityBrandGradient
import com.example.ui.theme.SkrityTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun SkrityAppRoot() {
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        SkrityTheme(themeMode = "system") {
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            )
        }
    } else {
        key(user.uid) {
            AuthenticatedSkrityShell(
                user = user,
                onSignedOut = { currentUser = null },
            )
        }
    }
}

@Composable
private fun AuthenticatedSkrityShell(
    user: FirebaseUser,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: SkrityViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                SkrityViewModel(
                    skrityRepo = SkrityRepository(db),
                    socialRepo = SocialRepository(db),
                    currentUserId = user.uid,
                    userDisplayName = user.displayName.orEmpty(),
                    userEmail = user.email,
                    userPhotoUrl = user.photoUrl?.toString(),
                )
            }
        },
    )

    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val myProfileState by viewModel.myProfileState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val overlayStack by viewModel.overlayStack.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val publicPostsState by viewModel.publicPostsState.collectAsStateWithLifecycle()
    val myPostsState by viewModel.myPostsState.collectAsStateWithLifecycle()
    val visibleFeedPosts by viewModel.visibleFeedPosts.collectAsStateWithLifecycle()
    val profilesState by viewModel.profilesState.collectAsStateWithLifecycle()
    val likedIds by viewModel.likedPostIds.collectAsStateWithLifecycle()
    val repostedIds by viewModel.repostedPostIds.collectAsStateWithLifecycle()
    val bookmarkedIds by viewModel.bookmarkedPostIds.collectAsStateWithLifecycle()
    val followingIds by viewModel.followingIds.collectAsStateWithLifecycle()
    val followerIds by viewModel.followerIds.collectAsStateWithLifecycle()
    val blockedIds by viewModel.blockedIds.collectAsStateWithLifecycle()
    val visibleMoments by viewModel.visibleMoments.collectAsStateWithLifecycle()
    val fetchedProfiles by viewModel.fetchedProfiles.collectAsStateWithLifecycle()
    val visibleNotificationsState by viewModel.visibleNotificationsState.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val activeCommentsState by viewModel.activeCommentsState.collectAsStateWithLifecycle()
    val activeMessagesState by viewModel.activeMessagesState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var activeTagFilter by remember { mutableStateOf<String?>(null) }
    var pendingDeletePost by remember { mutableStateOf<Post?>(null) }
    var pendingReportTarget by remember { mutableStateOf<Pair<String, String>?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.toastMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    SkrityTheme(themeMode = themeMode) {
        when (val pState = myProfileState) {
            UiState.Loading -> {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            is UiState.Error -> {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    EmptyIllustrationState(
                        title = "Unable to load profile",
                        subtitle = pState.message,
                    )
                }
            }

            is UiState.Success -> {
                val myProfile = pState.data
                if (myProfile == null) {
                    OnboardingScreen(
                        initialName = user.displayName.orEmpty(),
                        initialEmail = user.email,
                        photoUrl = user.photoUrl?.toString(),
                        isBusy = isBusy,
                        onFinish = { name, handle, bio, location, accent ->
                            viewModel.completeOnboarding(name, handle, bio, location, accent)
                        },
                    )
                } else {
                    val topOverlay = overlayStack.lastOrNull()
                    val allPublicPosts = (publicPostsState as? UiState.Success)?.data.orEmpty()
                    val myPosts = (myPostsState as? UiState.Success)?.data.orEmpty()
                    val allProfiles = remember(profilesState, fetchedProfiles) {
                        val list = (profilesState as? UiState.Success)?.data.orEmpty()
                        (list + fetchedProfiles.values).distinctBy { it.userId }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        if (topOverlay != null) {
                            when (topOverlay) {
                                is SkrityOverlay.Compose -> {
                                    ComposePostScreen(
                                        author = myProfile,
                                        editingPost = null,
                                        isBusy = isBusy,
                                        onBack = { viewModel.popOverlay() },
                                        onPublish = { content, cat, vis, media ->
                                            viewModel.createPost(content, cat, vis, media) {
                                                viewModel.popOverlay()
                                            }
                                        },
                                    )
                                }

                                is SkrityOverlay.EditPost -> {
                                    ComposePostScreen(
                                        author = myProfile,
                                        editingPost = topOverlay.post,
                                        isBusy = isBusy,
                                        onBack = { viewModel.popOverlay() },
                                        onPublish = { content, cat, vis, _ ->
                                            viewModel.updatePost(topOverlay.post.id, content, cat, vis) {
                                                viewModel.popOverlay()
                                            }
                                        },
                                    )
                                }

                                is SkrityOverlay.PostDetail -> {
                                    val post = viewModel.findPostById(topOverlay.postId)
                                    PostDetailScreen(
                                        post = post,
                                        commentsState = activeCommentsState,
                                        currentUserId = user.uid,
                                        liked = post?.id in likedIds,
                                        reposted = post?.id in repostedIds,
                                        bookmarked = post?.id in bookmarkedIds,
                                        onBack = { viewModel.popOverlay() },
                                        onAuthorClick = { uid -> viewModel.openUserProfile(uid) },
                                        onLikeClick = { viewModel.toggleLike(it) },
                                        onRepostClick = { viewModel.toggleRepost(it) },
                                        onBookmarkClick = { viewModel.toggleBookmark(it) },
                                        onShareClick = { sharePost(context, it) },
                                        onTagClick = { tag ->
                                            activeTagFilter = tag
                                            viewModel.selectTab(SkrityTab.FEED)
                                        },
                                        onEditPost = { viewModel.openEditPost(it) },
                                        onDeletePost = { pendingDeletePost = it },
                                        onReportPost = { pendingReportTarget = "post" to it.id },
                                        onBlockAuthor = {
                                            viewModel.blockUser(it)
                                            viewModel.popOverlay()
                                        },
                                        onSendComment = { p, text, onDone -> viewModel.addComment(p, text, onDone) },
                                        onDeleteComment = { p, cid -> viewModel.deleteComment(p, cid) },
                                    )
                                }

                                is SkrityOverlay.UserProfileView -> {
                                    val target = viewModel.findProfileById(topOverlay.userId)
                                    val targetPosts = remember(allPublicPosts, topOverlay.userId) {
                                        allPublicPosts.filter { it.authorId == topOverlay.userId }
                                    }
                                    ProfileScreen(
                                        profile = target,
                                        isOwnProfile = false,
                                        showBackButton = true,
                                        posts = targetPosts,
                                        allPublicPosts = allPublicPosts,
                                        currentUserId = user.uid,
                                        isFollowing = topOverlay.userId in followingIds,
                                        likedIds = likedIds,
                                        repostedIds = repostedIds,
                                        bookmarkedIds = bookmarkedIds,
                                        onBack = { viewModel.popOverlay() },
                                        onFollowToggle = { viewModel.toggleFollow(it) },
                                        onMessageClick = { viewModel.openChat(it.userId) },
                                        onPostClick = { viewModel.openPostDetail(it) },
                                        onAuthorClick = { uid -> viewModel.openUserProfile(uid) },
                                        onLikeClick = { viewModel.toggleLike(it) },
                                        onRepostClick = { viewModel.toggleRepost(it) },
                                        onBookmarkClick = { viewModel.toggleBookmark(it) },
                                        onShareClick = { sharePost(context, it) },
                                        onTagClick = { tag ->
                                            activeTagFilter = tag
                                            viewModel.selectTab(SkrityTab.FEED)
                                        },
                                        onEditPost = { viewModel.openEditPost(it) },
                                        onDeletePost = { pendingDeletePost = it },
                                        onReportPost = { pendingReportTarget = "post" to it.id },
                                        onBlockAuthor = { viewModel.blockUser(it); viewModel.popOverlay() },
                                        onShareProfile = { shareProfile(context, it) },
                                        onReportProfile = { pendingReportTarget = "profile" to it.userId },
                                    )
                                }

                                is SkrityOverlay.ChatThread -> {
                                    val otherUser = viewModel.findProfileById(topOverlay.otherUserId)
                                    ChatThreadScreen(
                                        otherUser = otherUser,
                                        messagesState = activeMessagesState,
                                        currentUserId = user.uid,
                                        onBack = { viewModel.popOverlay() },
                                        onProfileClick = { uid -> viewModel.openUserProfile(uid) },
                                        onSendMessage = { partner, text, onDone ->
                                            viewModel.sendMessage(partner, text, onDone)
                                        },
                                        onDeleteMessage = { partnerUid, msgId, isLatest ->
                                            viewModel.deleteMessage(partnerUid, msgId, isLatest)
                                        },
                                    )
                                }

                                is SkrityOverlay.EditProfile -> {
                                    EditProfileScreen(
                                        profile = myProfile,
                                        isBusy = isBusy,
                                        onBack = { viewModel.popOverlay() },
                                        onSave = { name, handle, bio, loc, web, accent, disc ->
                                            viewModel.updateProfile(name, handle, bio, loc, web, accent, disc) {
                                                viewModel.popOverlay()
                                            }
                                        },
                                    )
                                }

                                is SkrityOverlay.Settings -> {
                                    SettingsScreen(
                                        email = user.email,
                                        themeMode = themeMode,
                                        blockedCount = blockedIds.size,
                                        onBack = { viewModel.popOverlay() },
                                        onThemeModeChange = { viewModel.updateThemeMode(it) },
                                        onOpenBlockedUsers = { viewModel.openBlockedUsers() },
                                        onSignOut = {
                                            performSignOut(
                                                credentialManager = credentialManager,
                                                scope = scope,
                                                onComplete = onSignedOut,
                                            )
                                        },
                                    )
                                }

                                is SkrityOverlay.Connections -> {
                                    ConnectionsScreen(
                                        initialTab = topOverlay.initialTab,
                                        followerIds = remember(followerIds, blockedIds) { followerIds - blockedIds },
                                        followingIds = remember(followingIds, blockedIds) { followingIds - blockedIds },
                                        allProfiles = allProfiles,
                                        onBack = { viewModel.popOverlay() },
                                        onProfileClick = { uid -> viewModel.openUserProfile(uid) },
                                        onFollowToggle = { viewModel.toggleFollow(it) },
                                    )
                                }

                                is SkrityOverlay.BlockedUsers -> {
                                    BlockedUsersScreen(
                                        blockedIds = blockedIds,
                                        allProfiles = allProfiles,
                                        onBack = { viewModel.popOverlay() },
                                        onUnblock = { uid -> viewModel.unblockUser(uid) },
                                    )
                                }
                            }
                        } else {
                            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                val useRail = maxWidth >= 720.dp

                                Scaffold(
                                    containerColor = MaterialTheme.colorScheme.background,
                                    contentWindowInsets = WindowInsets.safeDrawing,
                                    snackbarHost = { SnackbarHost(snackbarHostState) },
                                    floatingActionButton = {
                                        if (selectedTab == SkrityTab.FEED || selectedTab == SkrityTab.PROFILE) {
                                            Box(
                                                modifier = Modifier
                                                    .size(58.dp)
                                                    .shadow(
                                                        elevation = 10.dp,
                                                        shape = RoundedCornerShape(19.dp),
                                                        ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                                        spotColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f),
                                                    )
                                                    .clip(RoundedCornerShape(19.dp))
                                                    .background(SkrityBrandGradient)
                                                    .clickable { viewModel.openCompose() }
                                                    .testTag("compose_fab"),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Add,
                                                    contentDescription = stringResource(R.string.create_post_fab),
                                                    tint = Color.White,
                                                    modifier = Modifier.size(26.dp),
                                                )
                                            }
                                        }
                                    },
                                    bottomBar = {
                                        if (!useRail) {
                                            SkrityBottomBar(
                                                selectedTab = selectedTab,
                                                unreadCount = unreadCount,
                                                onSelectTab = { viewModel.selectTab(it) },
                                            )
                                        }
                                    },
                                ) { innerPadding ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(innerPadding),
                                    ) {
                                        if (useRail) {
                                            SkrityNavRail(
                                                selectedTab = selectedTab,
                                                unreadCount = unreadCount,
                                                onSelectTab = { viewModel.selectTab(it) },
                                            )
                                        }

                                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                            when (selectedTab) {
                                                SkrityTab.FEED -> FeedScreen(
                                                    postsState = publicPostsState,
                                                    visiblePosts = visibleFeedPosts,
                                                    currentUserId = user.uid,
                                                    followingIds = followingIds,
                                                    likedIds = likedIds,
                                                    repostedIds = repostedIds,
                                                    bookmarkedIds = bookmarkedIds,
                                                    activeTagFilter = activeTagFilter,
                                                    onClearTagFilter = { activeTagFilter = null },
                                                    onTagClick = { activeTagFilter = it },
                                                    onPostClick = { viewModel.openPostDetail(it) },
                                                    onAuthorClick = { viewModel.openUserProfile(it) },
                                                    onLikeClick = { viewModel.toggleLike(it) },
                                                    onRepostClick = { viewModel.toggleRepost(it) },
                                                    onBookmarkClick = { viewModel.toggleBookmark(it) },
                                                    onShareClick = { sharePost(context, it) },
                                                    onEditPost = { viewModel.openEditPost(it) },
                                                    onDeletePost = { pendingDeletePost = it },
                                                    onReportPost = { pendingReportTarget = "post" to it.id },
                                                    onBlockAuthor = { viewModel.blockUser(it) },
                                                    onOpenCompose = { viewModel.openCompose() },
                                                    onGoExplore = { viewModel.selectTab(SkrityTab.EXPLORE) },
                                                    momentsBar = {
                                                        MomentsBar(
                                                            myProfile = myProfile,
                                                            moments = visibleMoments,
                                                            currentUserId = user.uid,
                                                            isBusy = isBusy,
                                                            onSaveMoment = { text, mood, onDone ->
                                                                viewModel.saveMoment(text, mood, onDone)
                                                            },
                                                            onDeleteMoment = { onDone -> viewModel.deleteMoment(onDone) },
                                                            onOpenProfile = { uid -> viewModel.openUserProfile(uid) },
                                                            onReplyMomentInDm = { uid -> viewModel.openChat(uid) },
                                                        )
                                                    },
                                                )

                                                SkrityTab.EXPLORE -> ExploreScreen(
                                                    visiblePosts = visibleFeedPosts,
                                                    profilesState = profilesState,
                                                    currentUserId = user.uid,
                                                    followingIds = followingIds,
                                                    blockedIds = blockedIds,
                                                    likedIds = likedIds,
                                                    repostedIds = repostedIds,
                                                    bookmarkedIds = bookmarkedIds,
                                                    onFollowToggle = { viewModel.toggleFollow(it) },
                                                    onAuthorClick = { viewModel.openUserProfile(it) },
                                                    onTagClick = { tag ->
                                                        activeTagFilter = tag
                                                        viewModel.selectTab(SkrityTab.FEED)
                                                    },
                                                    onPostClick = { viewModel.openPostDetail(it) },
                                                    onLikeClick = { viewModel.toggleLike(it) },
                                                    onRepostClick = { viewModel.toggleRepost(it) },
                                                    onBookmarkClick = { viewModel.toggleBookmark(it) },
                                                    onShareClick = { sharePost(context, it) },
                                                    onEditPost = { viewModel.openEditPost(it) },
                                                    onDeletePost = { pendingDeletePost = it },
                                                    onReportPost = { pendingReportTarget = "post" to it.id },
                                                    onBlockAuthor = { viewModel.blockUser(it) },
                                                )

                                                SkrityTab.INBOX -> InboxScreen(
                                                    conversationsState = conversationsState,
                                                    currentUserId = user.uid,
                                                    profiles = allProfiles,
                                                    blockedIds = blockedIds,
                                                    onConversationClick = { uid -> viewModel.openChat(uid) },
                                                    onStartNewChat = { profile -> viewModel.openChat(profile.userId) },
                                                )

                                                SkrityTab.ACTIVITY -> ActivityScreen(
                                                    notificationsState = visibleNotificationsState,
                                                    unreadCount = unreadCount,
                                                    onMarkAllRead = { viewModel.markAllNotificationsRead() },
                                                    onDeleteNotification = { id -> viewModel.deleteNotification(id) },
                                                    onNotificationClick = { item ->
                                                        if (item.postId.isNotBlank()) viewModel.openPostDetailById(item.postId)
                                                        else viewModel.openUserProfile(item.actorId)
                                                    },
                                                )

                                                SkrityTab.PROFILE -> ProfileScreen(
                                                    profile = myProfile,
                                                    isOwnProfile = true,
                                                    showBackButton = false,
                                                    posts = myPosts,
                                                    allPublicPosts = allPublicPosts,
                                                    currentUserId = user.uid,
                                                    isFollowing = false,
                                                    likedIds = likedIds,
                                                    repostedIds = repostedIds,
                                                    bookmarkedIds = bookmarkedIds,
                                                    onEditProfile = { viewModel.openEditProfile() },
                                                    onOpenSettings = { viewModel.openSettings() },
                                                    onPostClick = { viewModel.openPostDetail(it) },
                                                    onAuthorClick = { uid -> viewModel.openUserProfile(uid) },
                                                    onLikeClick = { viewModel.toggleLike(it) },
                                                    onRepostClick = { viewModel.toggleRepost(it) },
                                                    onBookmarkClick = { viewModel.toggleBookmark(it) },
                                                    onShareClick = { sharePost(context, it) },
                                                    onTagClick = { tag ->
                                                        activeTagFilter = tag
                                                        viewModel.selectTab(SkrityTab.FEED)
                                                    },
                                                    onEditPost = { viewModel.openEditPost(it) },
                                                    onDeletePost = { pendingDeletePost = it },
                                                    onReportPost = { pendingReportTarget = "post" to it.id },
                                                    onBlockAuthor = { viewModel.blockUser(it) },
                                                    onOpenConnections = { tab -> viewModel.openConnections(tab) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Snackbar host above overlays if needed
                        if (topOverlay != null) {
                            SnackbarHost(
                                hostState = snackbarHostState,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(bottom = 16.dp),
                            )
                        }
                    }

                    // Confirm Delete Dialog
                    pendingDeletePost?.let { target ->
                        AlertDialog(
                            onDismissRequest = { pendingDeletePost = null },
                            title = { Text("Delete post?") },
                            text = { Text("This will permanently remove your post from Skrity.") },
                            confirmButton = {
                                TextButton(onClick = {
                                    viewModel.deletePost(target.id)
                                    if (topOverlay is SkrityOverlay.PostDetail && topOverlay.postId == target.id) {
                                        viewModel.popOverlay()
                                    }
                                    pendingDeletePost = null
                                }) {
                                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { pendingDeletePost = null }) {
                                    Text(stringResource(R.string.action_cancel))
                                }
                            },
                        )
                    }

                    // Report Content/Profile Dialog
                    pendingReportTarget?.let { (targetType, targetId) ->
                        val reasons = listOf("Spam or misleading", "Harassment or hate", "Inappropriate content", "Other")
                        var selectedReason by remember(targetType, targetId) { mutableStateOf(reasons.first()) }
                        AlertDialog(
                            onDismissRequest = { pendingReportTarget = null },
                            title = { Text(if (targetType == "profile") "Report profile" else "Report post") },
                            text = {
                                Column {
                                    reasons.forEach { reason ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { selectedReason = reason }
                                                .padding(vertical = 2.dp),
                                        ) {
                                            RadioButton(
                                                selected = selectedReason == reason,
                                                onClick = { selectedReason = reason },
                                            )
                                            Text(reason, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    viewModel.reportContent(targetType, targetId, selectedReason)
                                    pendingReportTarget = null
                                }) {
                                    Text("Submit report")
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { pendingReportTarget = null }) {
                                    Text(stringResource(R.string.action_cancel))
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SkrityBottomBar(
    selectedTab: SkrityTab,
    unreadCount: Int,
    onSelectTab: (SkrityTab) -> Unit,
) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            windowInsets = WindowInsets(0, 0, 0, 0),
        ) {
            SkrityTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val icon = tabIcon(tab, selected)
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelectTab(tab) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    icon = {
                        if (tab == SkrityTab.ACTIVITY && unreadCount > 0) {
                            BadgedBox(badge = { Badge(containerColor = MaterialTheme.colorScheme.primary) { Text(if (unreadCount > 9) "9+" else "$unreadCount") } }) {
                                Icon(icon, contentDescription = tab.label)
                            }
                        } else {
                            Icon(icon, contentDescription = tab.label)
                        }
                    },
                    label = { Text(tab.label) },
                    modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                )
            }
        }
    }
}

@Composable
private fun SkrityNavRail(
    selectedTab: SkrityTab,
    unreadCount: Int,
    onSelectTab: (SkrityTab) -> Unit,
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        SkrityTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            val icon = tabIcon(tab, selected)
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    if (tab == SkrityTab.ACTIVITY && unreadCount > 0) {
                        BadgedBox(badge = { Badge { Text(if (unreadCount > 9) "9+" else "$unreadCount") } }) {
                            Icon(icon, contentDescription = tab.label)
                        }
                    } else {
                        Icon(icon, contentDescription = tab.label)
                    }
                },
                label = { Text(tab.label) },
            )
        }
    }
}

private fun tabIcon(tab: SkrityTab, selected: Boolean) = when (tab) {
    SkrityTab.FEED -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
    SkrityTab.EXPLORE -> if (selected) Icons.Rounded.Explore else Icons.Outlined.Explore
    SkrityTab.INBOX -> if (selected) Icons.Rounded.Mail else Icons.Outlined.MailOutline
    SkrityTab.ACTIVITY -> if (selected) Icons.Rounded.Notifications else Icons.Outlined.Notifications
    SkrityTab.PROFILE -> if (selected) Icons.Rounded.Person else Icons.Outlined.PersonOutline
}

private fun sharePost(context: Context, post: Post) {
    val shareText = "${post.authorName} (@${post.authorHandle}) on Skrity:\n\n${post.content}"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    context.startActivity(Intent.createChooser(intent, "Share Skrity post"))
}

private fun shareProfile(context: Context, profile: UserProfile) {
    val shareText = "Check out ${profile.displayName} (@${profile.handle}) on Skrity!"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    context.startActivity(Intent.createChooser(intent, "Share Skrity profile"))
}
