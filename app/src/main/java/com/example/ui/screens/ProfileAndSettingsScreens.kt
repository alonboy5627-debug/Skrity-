package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Post
import com.example.data.UserProfile
import com.example.data.sanitizeHandle
import com.example.ui.components.EmptyIllustrationState
import com.example.ui.components.PostCard
import com.example.ui.components.SkrityAvatar
import com.example.ui.components.SkrityLogoMark
import com.example.ui.components.formatCompactCount
import com.example.ui.components.parseHexColor
import com.example.ui.theme.SkrityAccentChoices
import com.example.ui.theme.SkrityBrandGradient
import com.example.ui.theme.SkrityDuoGradient

@Composable
fun ProfileScreen(
    profile: UserProfile?,
    isOwnProfile: Boolean,
    showBackButton: Boolean,
    posts: List<Post>,
    allPublicPosts: List<Post>,
    currentUserId: String,
    isFollowing: Boolean,
    likedIds: Set<String>,
    repostedIds: Set<String>,
    bookmarkedIds: Set<String>,
    onBack: () -> Unit = {},
    onEditProfile: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onFollowToggle: (UserProfile) -> Unit = {},
    onMessageClick: (UserProfile) -> Unit = {},
    onPostClick: (Post) -> Unit,
    onAuthorClick: (String) -> Unit,
    onLikeClick: (Post) -> Unit,
    onRepostClick: (Post) -> Unit,
    onBookmarkClick: (String) -> Unit,
    onShareClick: (Post) -> Unit,
    onTagClick: (String) -> Unit,
    onEditPost: (Post) -> Unit,
    onDeletePost: (Post) -> Unit,
    onReportPost: (Post) -> Unit,
    onBlockAuthor: (String) -> Unit,
    onOpenConnections: (Int) -> Unit = {},
    onShareProfile: (UserProfile) -> Unit = {},
    onReportProfile: (UserProfile) -> Unit = {},
) {
    if (showBackButton) {
        BackHandler(onBack = onBack)
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Posts, 1 = Reposts, 2 = Saved
    val tabs = if (isOwnProfile) {
        listOf(
            stringResource(R.string.profile_posts_tab),
            stringResource(R.string.profile_reposts_tab),
            stringResource(R.string.profile_saved_tab),
        )
    } else {
        listOf(stringResource(R.string.profile_posts_tab))
    }

    val displayedPosts = remember(selectedTab, posts, allPublicPosts, repostedIds, bookmarkedIds, isOwnProfile) {
        when {
            !isOwnProfile || selectedTab == 0 -> posts
            selectedTab == 1 -> allPublicPosts.filter { it.id in repostedIds }
            else -> (posts + allPublicPosts).distinctBy { it.id }.filter { it.id in bookmarkedIds }
        }
    }

    var showAvatarPreview by remember { mutableStateOf(false) }
    val coverPreview = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_profile_cover_1798621306958)
    } else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .let { if (showBackButton) it.statusBarsPadding().navigationBarsPadding() else it },
        contentAlignment = Alignment.TopCenter,
    ) {
        if (profile == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .testTag("profile_lazy_column"),
                contentPadding = PaddingValues(bottom = 104.dp),
            ) {
                item {
                    // Aurora Cover Banner + Overlapping Gradient-Ring Avatar
                    Box(modifier = Modifier.fillMaxWidth()) {
                        AsyncImage(
                            model = R.drawable.img_profile_cover_1798621306958,
                            contentDescription = "Profile cover banner",
                            placeholder = coverPreview,
                            error = coverPreview,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(164.dp),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(164.dp)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Black.copy(alpha = 0.22f),
                                            Color.Transparent,
                                            MaterialTheme.colorScheme.background.copy(alpha = 0.18f),
                                        )
                                    )
                                ),
                        )

                        if (showBackButton) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(12.dp),
                            ) {
                                IconButton(onClick = onBack) {
                                    Icon(
                                        Icons.AutoMirrored.Outlined.ArrowBack,
                                        contentDescription = "Back",
                                        tint = Color.White,
                                    )
                                }
                            }
                        }

                        if (isOwnProfile) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(12.dp),
                            ) {
                                IconButton(
                                    onClick = onOpenSettings,
                                    modifier = Modifier.testTag("profile_settings_button"),
                                ) {
                                    Icon(
                                        Icons.Outlined.Settings,
                                        contentDescription = stringResource(R.string.settings_title),
                                        tint = Color.White,
                                    )
                                }
                            }
                        } else {
                            var menuOpen by remember { mutableStateOf(false) }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(12.dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.45f),
                                ) {
                                    IconButton(onClick = { menuOpen = true }) {
                                        Icon(
                                            Icons.Outlined.MoreVert,
                                            contentDescription = "Profile options",
                                            tint = Color.White,
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = menuOpen,
                                    onDismissRequest = { menuOpen = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Share profile") },
                                        leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                                        onClick = { menuOpen = false; onShareProfile(profile) },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Report profile") },
                                        leadingIcon = { Icon(Icons.Outlined.Flag, contentDescription = null) },
                                        onClick = { menuOpen = false; onReportProfile(profile) },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Block @${profile.handle}", color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = {
                                            Icon(Icons.Outlined.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                        },
                                        onClick = { menuOpen = false; onBlockAuthor(profile.userId) },
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 18.dp)
                                .offset(y = 38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.background)
                                .padding(4.dp)
                                .clip(CircleShape)
                                .border(2.5.dp, SkrityBrandGradient, CircleShape)
                                .padding(3.dp)
                                .clickable { showAvatarPreview = true },
                        ) {
                            SkrityAvatar(
                                name = profile.displayName,
                                avatarUrl = profile.avatarUrl,
                                accentHex = profile.accentColorHex,
                                size = 76.dp,
                            )
                        }
                    }

                    // Action Buttons Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isOwnProfile) {
                            OutlinedButton(
                                onClick = onEditProfile,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.testTag("edit_profile_button"),
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.action_edit_profile))
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onMessageClick(profile) },
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.testTag("message_user_button"),
                            ) {
                                Icon(Icons.Outlined.MailOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.action_message))
                            }
                            Spacer(Modifier.width(8.dp))
                            if (isFollowing) {
                                OutlinedButton(
                                    onClick = { onFollowToggle(profile) },
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.testTag("follow_toggle_button"),
                                ) {
                                    Text(stringResource(R.string.action_following))
                                }
                            } else {
                                Button(
                                    onClick = { onFollowToggle(profile) },
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.testTag("follow_toggle_button"),
                                ) {
                                    Text(stringResource(R.string.action_follow))
                                }
                            }
                        }
                    }

                    // Bio & Identity Details
                    Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                        Text(
                            text = profile.displayName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "@${profile.handle}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (profile.bio.isNotBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = profile.bio,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (profile.location.isNotBlank() || profile.website.isNotBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (profile.location.isNotBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Outlined.LocationOn,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = profile.location,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (profile.website.isNotBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Outlined.Link,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = profile.website,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        // Stat Strip (Followers & Following open Connections on own profile)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                StatColumn("Posts", profile.postsCount, onClick = null)
                                StatColumn(
                                    "Followers",
                                    profile.followersCount,
                                    onClick = if (isOwnProfile) ({ onOpenConnections(0) }) else null,
                                )
                                StatColumn(
                                    "Following",
                                    profile.followingCount,
                                    onClick = if (isOwnProfile) ({ onOpenConnections(1) }) else null,
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        // Tabs
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            tabs.forEachIndexed { idx, label ->
                                val active = selectedTab == idx
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(999.dp))
                                        .then(
                                            if (active) {
                                                Modifier.background(SkrityDuoGradient)
                                            } else {
                                                Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                                            }
                                        )
                                        .clickable { selectedTab = idx },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                }

                if (displayedPosts.isEmpty()) {
                    item {
                        EmptyIllustrationState(
                            title = when (selectedTab) {
                                1 -> "No reposts yet"
                                2 -> "No saved posts yet"
                                else -> "No posts yet"
                            },
                            subtitle = when (selectedTab) {
                                1 -> "Repost great moments from the feed to feature them here."
                                2 -> "Bookmark posts you love to revisit them anytime."
                                else -> "Posts shared on Skrity will show up here."
                            },
                        )
                    }
                } else {
                    items(displayedPosts, key = { it.id }) { post ->
                        PostCard(
                            post = post,
                            isOwnPost = post.authorId == currentUserId,
                            liked = post.id in likedIds,
                            reposted = post.id in repostedIds,
                            bookmarked = post.id in bookmarkedIds,
                            onPostClick = { onPostClick(post) },
                            onAuthorClick = { onAuthorClick(post.authorId) },
                            onLikeClick = { onLikeClick(post) },
                            onRepostClick = { onRepostClick(post) },
                            onBookmarkClick = { onBookmarkClick(post.id) },
                            onShareClick = { onShareClick(post) },
                            onTagClick = onTagClick,
                            onEditClick = { onEditPost(post) },
                            onDeleteClick = { onDeletePost(post) },
                            onReportClick = { onReportPost(post) },
                            onBlockClick = { onBlockAuthor(post.authorId) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            if (showAvatarPreview) {
                AlertDialog(
                    onDismissRequest = { showAvatarPreview = false },
                    title = { Text(profile.displayName) },
                    text = {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .border(3.dp, SkrityBrandGradient, CircleShape)
                                    .padding(4.dp),
                            ) {
                                SkrityAvatar(
                                    name = profile.displayName,
                                    avatarUrl = profile.avatarUrl,
                                    accentHex = profile.accentColorHex,
                                    size = 148.dp,
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showAvatarPreview = false }) {
                            Text("Close")
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun StatColumn(label: String, count: Long, onClick: (() -> Unit)? = null) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Text(
            text = formatCompactCount(count),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun EditProfileScreen(
    profile: UserProfile,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSave: (name: String, handle: String, bio: String, location: String, website: String, accentHex: String, discoverable: Boolean) -> Unit,
) {
    BackHandler(onBack = onBack)

    var displayName by remember { mutableStateOf(profile.displayName) }
    var handle by remember { mutableStateOf(profile.handle) }
    var bio by remember { mutableStateOf(profile.bio) }
    var location by remember { mutableStateOf(profile.location) }
    var website by remember { mutableStateOf(profile.website) }
    var accentHex by remember { mutableStateOf(profile.accentColorHex) }
    var discoverable by remember { mutableStateOf(profile.discoverable) }
    val cleanedHandle = sanitizeHandle(handle)
    val isHandleValid = cleanedHandle.length >= 3
    val isNameValid = displayName.trim().isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                Text(stringResource(R.string.action_edit_profile), style = MaterialTheme.typography.titleLarge)
            }
            Button(
                onClick = {
                    onSave(displayName.trim(), cleanedHandle, bio.trim(), location.trim(), website.trim(), accentHex, discoverable)
                },
                enabled = !isBusy && isNameValid && isHandleValid,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.padding(end = 8.dp),
            ) {
                if (isBusy) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                else Text("Save")
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Accent color", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SkrityAccentChoices.forEach { hex ->
                    val selected = hex == accentHex
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(parseHexColor(hex))
                            .border(
                                if (selected) 3.dp else 0.dp,
                                if (selected) MaterialTheme.colorScheme.onBackground else Color.Transparent,
                                CircleShape,
                            )
                            .clickable { accentHex = hex },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it.take(60) },
                label = { Text("Display name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = handle,
                onValueChange = { handle = it.lowercase().take(24) },
                label = { Text("Handle") },
                prefix = { Text("@") },
                isError = !isHandleValid,
                supportingText = {
                    Text(
                        if (!isHandleValid) "Handle must be at least 3 characters (letters, numbers, dots, or underscores)"
                        else "@$cleanedHandle",
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it.take(240) },
                label = { Text("Bio") },
                supportingText = { Text("${bio.length} / 240") },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = location,
                onValueChange = { location = it.take(60) },
                label = { Text("Location") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = website,
                onValueChange = { website = it.take(120) },
                label = { Text("Website") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Discoverable profile", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text("Allow people to find you in Explore search.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = discoverable, onCheckedChange = { discoverable = it })
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    email: String?,
    themeMode: String,
    blockedCount: Int,
    onBack: () -> Unit,
    onThemeModeChange: (String) -> Unit,
    onOpenBlockedUsers: () -> Unit,
    onSignOut: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val options = listOf("system" to "System", "light" to "Light", "dark" to "Dark")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.titleLarge)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Skrity Brand & Theme Preview Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SkrityLogoMark(size = 42.dp)
                        Column {
                            Text(
                                text = "Skrity",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Aurora Theme · v1.0",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiary),
                        )
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondary),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.settings_appearance), style = MaterialTheme.typography.titleMedium)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    options.forEachIndexed { idx, (key, label) ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = options.size),
                            selected = themeMode == key,
                            onClick = { onThemeModeChange(key) },
                            label = { Text(label) },
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenBlockedUsers)
                    .testTag("settings_blocked_accounts"),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Outlined.Block, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Column {
                            Text("Blocked accounts", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text(
                                text = if (blockedCount == 0) "No accounts blocked" else "$blockedCount blocked",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Text("Manage", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text(stringResource(R.string.settings_account), style = MaterialTheme.typography.titleMedium)
                    }
                    if (!email.isNullOrBlank()) {
                        Text(text = email, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Text(
                        text = stringResource(R.string.settings_privacy_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sign_out_button"),
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.action_sign_out), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
