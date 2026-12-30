package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatMessage
import com.example.data.Conversation
import com.example.data.Moment
import com.example.data.NotificationItem
import com.example.data.Post
import com.example.data.PostComment
import com.example.data.PrivateAccount
import com.example.data.SkrityRepository
import com.example.data.SocialRepository
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.friendlyFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SkrityTab(val label: String) {
    FEED("Feed"),
    EXPLORE("Explore"),
    INBOX("Inbox"),
    ACTIVITY("Activity"),
    PROFILE("Profile"),
}

sealed interface SkrityOverlay {
    data class PostDetail(val postId: String) : SkrityOverlay
    data class UserProfileView(val userId: String) : SkrityOverlay
    data class ChatThread(val otherUserId: String) : SkrityOverlay
    data object Compose : SkrityOverlay
    data class EditPost(val post: Post) : SkrityOverlay
    data object EditProfile : SkrityOverlay
    data object Settings : SkrityOverlay
    data class Connections(val initialTab: Int) : SkrityOverlay
    data object BlockedUsers : SkrityOverlay
}

@OptIn(ExperimentalCoroutinesApi::class)
class SkrityViewModel(
    private val skrityRepo: SkrityRepository,
    private val socialRepo: SocialRepository,
    val currentUserId: String,
    val userDisplayName: String,
    val userEmail: String?,
    val userPhotoUrl: String?,
) : ViewModel() {

    private companion object {
        const val TAG = "SkrityVM"
        const val STOP_TIMEOUT_MS = 5000L
    }

    private val _selectedTab = MutableStateFlow(SkrityTab.FEED)
    val selectedTab: StateFlow<SkrityTab> = _selectedTab.asStateFlow()

    private val _overlayStack = MutableStateFlow<List<SkrityOverlay>>(emptyList())
    val overlayStack: StateFlow<List<SkrityOverlay>> = _overlayStack.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    private val _selectedPostKey = MutableStateFlow<Pair<String, String>?>(null)
    private val _activeChatPartnerId = MutableStateFlow<String?>(null)

    private val inFlightLikes = mutableSetOf<String>()
    private val inFlightReposts = mutableSetOf<String>()
    private val inFlightFollows = mutableSetOf<String>()

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(TAG, "Stream error ($label)", root)
                emit(UiState.Error(friendlyFirestoreMessage(root, "Could not load $label.")))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    private fun <T> Flow<T>.safeState(initial: T, label: String): StateFlow<T> =
        this.catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Stream warning ($label)", fsError ?: error)
            emit(initial)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = initial,
        )

    val myProfileState: StateFlow<UiState<UserProfile?>> =
        skrityRepo.observeMyProfile(currentUserId).toUiState("profile")

    val privateAccountState: StateFlow<UiState<PrivateAccount?>> =
        skrityRepo.observePrivateAccount(currentUserId).toUiState("account")

    val publicPostsState: StateFlow<UiState<List<Post>>> =
        skrityRepo.observePublicPosts(currentUserId).toUiState("posts")

    val myPostsState: StateFlow<UiState<List<Post>>> =
        skrityRepo.observeMyPosts(currentUserId).toUiState("your posts")

    val profilesState: StateFlow<UiState<List<UserProfile>>> =
        skrityRepo.observeDiscoverableProfiles(currentUserId).toUiState("people")

    val likedPostIds: StateFlow<Set<String>> =
        socialRepo.observeLikedPostIds(currentUserId).safeState(emptySet(), "likes")

    val repostedPostIds: StateFlow<Set<String>> =
        socialRepo.observeRepostedPostIds(currentUserId).safeState(emptySet(), "reposts")

    val bookmarkedPostIds: StateFlow<Set<String>> =
        socialRepo.observeBookmarkIds(currentUserId).safeState(emptySet(), "bookmarks")

    val followingIds: StateFlow<Set<String>> =
        socialRepo.observeFollowingIds(currentUserId).safeState(emptySet(), "following")

    val followerIds: StateFlow<Set<String>> =
        socialRepo.observeFollowerIds(currentUserId).safeState(emptySet(), "followers")

    val blockedIds: StateFlow<Set<String>> =
        socialRepo.observeBlockedIds(currentUserId).safeState(emptySet(), "blocked")

    val momentsState: StateFlow<UiState<List<Moment>>> =
        skrityRepo.observePublicMoments(currentUserId).toUiState("moments")

    val visibleMoments: StateFlow<List<Moment>> = combine(
        momentsState,
        blockedIds,
    ) { mState, blocked ->
        (mState as? UiState.Success)?.data.orEmpty().filter { it.userId !in blocked }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val _fetchedProfiles = MutableStateFlow<Map<String, UserProfile>>(emptyMap())
    val fetchedProfiles: StateFlow<Map<String, UserProfile>> = _fetchedProfiles.asStateFlow()

    val notificationsState: StateFlow<UiState<List<NotificationItem>>> =
        socialRepo.observeNotifications(currentUserId).toUiState("activity")

    val visibleNotificationsState: StateFlow<UiState<List<NotificationItem>>> = combine(
        notificationsState,
        blockedIds,
    ) { state, blocked ->
        when (state) {
            is UiState.Success -> UiState.Success(state.data.filter { it.actorId !in blocked })
            UiState.Loading -> UiState.Loading
            is UiState.Error -> state
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val unreadNotificationCount: StateFlow<Int> =
        visibleNotificationsState.map { state ->
            if (state is UiState.Success) state.data.count { !it.seen } else 0
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        socialRepo.observeConversations(currentUserId).toUiState("messages")

    val activeCommentsState: StateFlow<UiState<List<PostComment>>> =
        _selectedPostKey.flatMapLatest { pair ->
            if (pair == null) flowOf(emptyList())
            else skrityRepo.observeComments(currentUserId, pair.first, pair.second)
        }.toUiState("comments")

    val activeMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        _activeChatPartnerId.flatMapLatest { otherId ->
            if (otherId.isNullOrBlank()) flowOf(emptyList())
            else {
                val convId = socialRepo.deterministicConversationId(currentUserId, otherId)
                socialRepo.observeMessages(currentUserId, convId)
            }
        }.toUiState("chat")

    val myProfile: UserProfile?
        get() = (myProfileState.value as? UiState.Success)?.data

    val themeMode: StateFlow<String> = privateAccountState.map { state ->
        (state as? UiState.Success)?.data?.themeMode ?: "system"
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), "system")

    val visibleFeedPosts: StateFlow<List<Post>> = combine(
        publicPostsState,
        blockedIds,
    ) { postsState, blocked ->
        val list = (postsState as? UiState.Success)?.data.orEmpty()
        list.filter { it.authorId !in blocked }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    // --- NAVIGATION ---

    fun selectTab(tab: SkrityTab) {
        _selectedTab.value = tab
        _overlayStack.value = emptyList()
        _selectedPostKey.value = null
        _activeChatPartnerId.value = null
    }

    fun openPostDetail(post: Post) {
        _selectedPostKey.value = post.id to post.visibility
        _overlayStack.value = _overlayStack.value + SkrityOverlay.PostDetail(post.id)
    }

    fun openPostDetailById(postId: String) {
        val knownPost = (publicPostsState.value as? UiState.Success)?.data?.firstOrNull { it.id == postId }
            ?: (myPostsState.value as? UiState.Success)?.data?.firstOrNull { it.id == postId }
        val visibility = knownPost?.visibility ?: "public"
        _selectedPostKey.value = postId to visibility
        _overlayStack.value = _overlayStack.value + SkrityOverlay.PostDetail(postId)
    }

    fun openUserProfile(userId: String) {
        if (userId == currentUserId) {
            selectTab(SkrityTab.PROFILE)
        } else if (_overlayStack.value.lastOrNull() != SkrityOverlay.UserProfileView(userId)) {
            _overlayStack.value = _overlayStack.value + SkrityOverlay.UserProfileView(userId)
            ensureProfileLoaded(userId)
        }
    }

    fun openChat(otherUserId: String) {
        if (otherUserId == currentUserId) return
        _activeChatPartnerId.value = otherUserId
        if (_overlayStack.value.lastOrNull() != SkrityOverlay.ChatThread(otherUserId)) {
            _overlayStack.value = _overlayStack.value + SkrityOverlay.ChatThread(otherUserId)
            ensureProfileLoaded(otherUserId)
        }
    }

    fun openCompose() {
        _overlayStack.value = _overlayStack.value + SkrityOverlay.Compose
    }

    fun openEditPost(post: Post) {
        _overlayStack.value = _overlayStack.value + SkrityOverlay.EditPost(post)
    }

    fun openEditProfile() {
        _overlayStack.value = _overlayStack.value + SkrityOverlay.EditProfile
    }

    fun openSettings() {
        _overlayStack.value = _overlayStack.value + SkrityOverlay.Settings
    }

    fun openConnections(initialTab: Int) {
        _overlayStack.value = _overlayStack.value + SkrityOverlay.Connections(initialTab)
    }

    fun openBlockedUsers() {
        _overlayStack.value = _overlayStack.value + SkrityOverlay.BlockedUsers
    }

    private fun ensureProfileLoaded(uid: String) {
        if (uid == currentUserId) return
        if (findProfileById(uid) != null) return
        viewModelScope.launch {
            val loaded = skrityRepo.fetchProfileOnce(uid)
            if (loaded != null) {
                _fetchedProfiles.value = _fetchedProfiles.value + (uid to loaded)
            }
        }
    }

    fun popOverlay(): Boolean {
        val current = _overlayStack.value
        if (current.isEmpty()) return false
        val popped = current.last()
        val next = current.dropLast(1)
        _overlayStack.value = next
        if (popped is SkrityOverlay.PostDetail) {
            val prevPost = next.filterIsInstance<SkrityOverlay.PostDetail>().lastOrNull()
            _selectedPostKey.value = prevPost?.let {
                it.postId to (findPostById(it.postId)?.visibility ?: "public")
            }
        }
        if (popped is SkrityOverlay.ChatThread) {
            val prevChat = next.filterIsInstance<SkrityOverlay.ChatThread>().lastOrNull()
            _activeChatPartnerId.value = prevChat?.otherUserId
        }
        return true
    }

    // --- ACTIONS ---

    private fun emitMessage(message: String) {
        _toastMessages.tryEmit(message)
    }

    fun completeOnboarding(
        displayName: String,
        handle: String,
        bio: String,
        location: String,
        accentHex: String,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = skrityRepo.completeOnboarding(
                displayName = displayName,
                rawHandle = handle,
                bio = bio,
                location = location,
                accentColorHex = accentHex,
                photoUrl = userPhotoUrl,
                email = userEmail,
            )
            _isBusy.value = false
            res.onSuccess { emitMessage("Welcome to Skrity!") }
                .onFailure { emitMessage(friendlyFirestoreMessage(it, "Could not save profile.")) }
        }
    }

    fun updateProfile(
        displayName: String,
        handle: String,
        bio: String,
        location: String,
        website: String,
        accentHex: String,
        discoverable: Boolean,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = skrityRepo.updateProfile(displayName, handle, bio, location, website, accentHex, discoverable)
            _isBusy.value = false
            res.onSuccess {
                emitMessage("Profile updated")
                onSuccess()
            }.onFailure { emitMessage(friendlyFirestoreMessage(it, "Could not update profile.")) }
        }
    }

    fun updateThemeMode(mode: String) {
        viewModelScope.launch {
            skrityRepo.updateThemeMode(mode)
                .onFailure { emitMessage(friendlyFirestoreMessage(it, "Could not update theme.")) }
        }
    }

    fun createPost(
        content: String,
        category: String,
        visibility: String,
        mediaDataUrl: String?,
        onSuccess: () -> Unit,
    ) {
        val author = myProfile ?: run {
            emitMessage("Profile is still loading, please try again.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = skrityRepo.createPost(author, content, category, visibility, mediaDataUrl)
            _isBusy.value = false
            res.onSuccess {
                emitMessage("Posted to Skrity")
                onSuccess()
            }.onFailure { emitMessage(friendlyFirestoreMessage(it, "Failed to publish post.")) }
        }
    }

    fun updatePost(
        postId: String,
        content: String,
        category: String,
        visibility: String,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = skrityRepo.updatePost(postId, content, category, visibility)
            _isBusy.value = false
            res.onSuccess {
                emitMessage("Post updated")
                onSuccess()
            }.onFailure { emitMessage(friendlyFirestoreMessage(it, "Could not update post.")) }
        }
    }

    fun deletePost(postId: String) {
        val count = myProfile?.postsCount ?: 0L
        viewModelScope.launch {
            skrityRepo.deletePost(postId, count)
                .onSuccess { emitMessage("Post deleted") }
                .onFailure { emitMessage(friendlyFirestoreMessage(it, "Could not delete post.")) }
        }
    }

    fun toggleLike(post: Post) {
        val actor = myProfile ?: return
        if (!inFlightLikes.add(post.id)) return
        val currentlyLiked = post.id in likedPostIds.value
        viewModelScope.launch {
            try {
                socialRepo.toggleLike(post, actor, currentlyLiked)
                    .onFailure { emitMessage(friendlyFirestoreMessage(it, "Could not update like.")) }
            } finally {
                inFlightLikes.remove(post.id)
            }
        }
    }

    fun toggleRepost(post: Post) {
        val actor = myProfile ?: return
        if (!inFlightReposts.add(post.id)) return
        val currentlyReposted = post.id in repostedPostIds.value
        viewModelScope.launch {
            try {
                socialRepo.toggleRepost(post, actor, currentlyReposted)
                    .onSuccess { if (!currentlyReposted) emitMessage("Reposted to your profile") }
                    .onFailure { emitMessage(friendlyFirestoreMessage(it, "Could not repost.")) }
            } finally {
                inFlightReposts.remove(post.id)
            }
        }
    }

    fun toggleBookmark(postId: String) {
        val currentlySaved = postId in bookmarkedPostIds.value
        viewModelScope.launch {
            socialRepo.toggleBookmark(postId, currentlySaved)
                .onSuccess { emitMessage(if (currentlySaved) "Removed from saved" else "Saved to bookmarks") }
                .onFailure { emitMessage(friendlyFirestoreMessage(it, "Could not update bookmark.")) }
        }
    }

    fun toggleFollow(target: UserProfile) {
        val actor = myProfile ?: return
        if (!inFlightFollows.add(target.userId)) return
        val currentlyFollowing = target.userId in followingIds.value
        viewModelScope.launch {
            try {
                socialRepo.toggleFollow(actor, target, currentlyFollowing)
                    .onFailure { emitMessage(friendlyFirestoreMessage(it, "Could not update follow.")) }
            } finally {
                inFlightFollows.remove(target.userId)
            }
        }
    }

    fun addComment(post: Post, content: String, onSuccess: () -> Unit) {
        val actor = myProfile ?: return
        viewModelScope.launch {
            skrityRepo.addComment(post, actor, content)
                .onSuccess { onSuccess() }
                .onFailure { emitMessage(friendlyFirestoreMessage(it, "Could not send comment.")) }
        }
    }

    fun deleteComment(post: Post, commentId: String) {
        viewModelScope.launch {
            skrityRepo.deleteComment(post, commentId)
                .onFailure { emitMessage(friendlyFirestoreMessage(it, "Could not delete comment.")) }
        }
    }

    fun markAllNotificationsRead() {
        val items = (visibleNotificationsState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            socialRepo.markAllNotificationsRead(items)
        }
    }

    fun sendMessage(other: UserProfile, text: String, onSuccess: () -> Unit) {
        val me = myProfile ?: return
        viewModelScope.launch {
            socialRepo.sendMessage(me, other, text)
                .onSuccess { onSuccess() }
                .onFailure { emitMessage(friendlyFirestoreMessage(it, "Message failed to send.")) }
        }
    }

    fun blockUser(targetUid: String) {
        viewModelScope.launch {
            socialRepo.blockUser(targetUid)
                .onSuccess { emitMessage("User blocked. Their posts are hidden from your feed.") }
                .onFailure { emitMessage(friendlyFirestoreMessage(it, "Could not block user.")) }
        }
    }

    fun unblockUser(targetUid: String) {
        viewModelScope.launch {
            socialRepo.unblockUser(targetUid)
                .onSuccess { emitMessage("User unblocked") }
                .onFailure { emitMessage(friendlyFirestoreMessage(it, "Could not unblock user.")) }
        }
    }

    fun deleteNotification(notificationId: String) {
        viewModelScope.launch {
            socialRepo.deleteNotification(notificationId)
                .onFailure { emitMessage(friendlyFirestoreMessage(it, "Could not remove notification.")) }
        }
    }

    fun deleteMessage(otherUserId: String, messageId: String, isLatestMessage: Boolean = false) {
        viewModelScope.launch {
            socialRepo.deleteMessage(otherUserId, messageId, isLatestMessage)
                .onSuccess { emitMessage("Message deleted") }
                .onFailure { emitMessage(friendlyFirestoreMessage(it, "Could not delete message.")) }
        }
    }

    fun saveMoment(text: String, moodEmoji: String, onSuccess: () -> Unit) {
        val author = myProfile ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = skrityRepo.saveMoment(author, text, moodEmoji)
            _isBusy.value = false
            res.onSuccess {
                emitMessage("Moment shared for 24h")
                onSuccess()
            }.onFailure { emitMessage(friendlyFirestoreMessage(it, "Could not share moment.")) }
        }
    }

    fun deleteMoment(onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = skrityRepo.deleteMoment()
            _isBusy.value = false
            res.onSuccess {
                emitMessage("Moment removed")
                onSuccess()
            }.onFailure { emitMessage(friendlyFirestoreMessage(it, "Could not remove moment.")) }
        }
    }

    fun reportContent(targetType: String, targetId: String, reason: String) {
        viewModelScope.launch {
            socialRepo.submitReport(targetType, targetId, reason)
                .onSuccess { emitMessage("Report submitted. Thank you for keeping Skrity safe.") }
                .onFailure { emitMessage(friendlyFirestoreMessage(it, "Could not submit report.")) }
        }
    }

    fun findPostById(postId: String): Post? {
        val pub = (publicPostsState.value as? UiState.Success)?.data.orEmpty()
        val mine = (myPostsState.value as? UiState.Success)?.data.orEmpty()
        return pub.firstOrNull { it.id == postId } ?: mine.firstOrNull { it.id == postId }
    }

    fun findProfileById(userId: String): UserProfile? {
        if (userId == currentUserId) return myProfile
        val cached = (profilesState.value as? UiState.Success)?.data?.firstOrNull { it.userId == userId }
        if (cached != null) return cached
        val fetched = _fetchedProfiles.value[userId]
        if (fetched != null) return fetched
        // Fallback stub from conversation participant metadata so chat/profile never spins endlessly
        val conv = (conversationsState.value as? UiState.Success)?.data
            ?.firstOrNull { userId in it.participantUids }
        if (conv != null) {
            return UserProfile(
                userId = userId,
                displayName = conv.participantNames[userId] ?: "Skrity User",
                handle = conv.participantHandles[userId] ?: "user",
                accentColorHex = conv.participantAccents[userId] ?: "#38A5F5",
                discoverable = false,
            )
        }
        return null
    }
}
