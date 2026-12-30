package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Post
import com.example.data.PostCategory
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.EmptyIllustrationState
import com.example.ui.components.PostCard
import com.example.ui.components.SkrityAvatar
import com.example.ui.components.SkrityBrandWordmark
import com.example.ui.theme.SkrityBrandGradient

@Composable
fun FeedScreen(
    postsState: UiState<List<Post>>,
    visiblePosts: List<Post>,
    currentUserId: String,
    followingIds: Set<String>,
    likedIds: Set<String>,
    repostedIds: Set<String>,
    bookmarkedIds: Set<String>,
    activeTagFilter: String?,
    onClearTagFilter: () -> Unit,
    onTagClick: (String) -> Unit,
    onPostClick: (Post) -> Unit,
    onAuthorClick: (String) -> Unit,
    onLikeClick: (Post) -> Unit,
    onRepostClick: (Post) -> Unit,
    onBookmarkClick: (String) -> Unit,
    onShareClick: (Post) -> Unit,
    onEditPost: (Post) -> Unit,
    onDeletePost: (Post) -> Unit,
    onReportPost: (Post) -> Unit,
    onBlockAuthor: (String) -> Unit,
    onOpenCompose: () -> Unit,
    onGoExplore: () -> Unit,
    momentsBar: (@Composable () -> Unit)? = null,
) {
    var selectedFeedTab by remember { mutableIntStateOf(0) } // 0 = For You, 1 = Following

    val displayedPosts = remember(visiblePosts, selectedFeedTab, followingIds, currentUserId, activeTagFilter) {
        visiblePosts
            .filter { post ->
                if (selectedFeedTab == 1) post.authorId in followingIds || post.authorId == currentUserId
                else true
            }
            .filter { post ->
                if (activeTagFilter.isNullOrBlank()) true
                else post.tags.contains(activeTagFilter)
            }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Editorial Top Bar
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SkrityBrandWordmark()

                    // Compact Segmented Feed Switch
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Row(modifier = Modifier.padding(3.dp)) {
                            listOf(
                                stringResource(R.string.feed_for_you),
                                stringResource(R.string.feed_following),
                            ).forEachIndexed { idx, label ->
                                val active = selectedFeedTab == idx
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (active) MaterialTheme.colorScheme.surface else androidx.compose.ui.graphics.Color.Transparent,
                                    tonalElevation = if (active) 2.dp else 0.dp,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { selectedFeedTab = idx }
                                        .testTag("feed_tab_$idx"),
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                        color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                if (!activeTagFilter.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            ) {
                                Text(
                                    text = "#$activeTagFilter",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                IconButton(onClick = onClearTagFilter) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Clear hashtag filter",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.5.dp)
                    .background(SkrityBrandGradient),
            )
        }

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            when (postsState) {
                UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }

                is UiState.Error -> {
                    EmptyIllustrationState(
                        title = "Unable to load feed",
                        subtitle = postsState.message,
                    )
                }

                is UiState.Success -> {
                    if (displayedPosts.isEmpty()) {
                        if (selectedFeedTab == 1) {
                            EmptyIllustrationState(
                                title = stringResource(R.string.feed_following_empty_title),
                                subtitle = stringResource(R.string.feed_following_empty_subtitle),
                                action = {
                                    Button(
                                        onClick = onGoExplore,
                                        shape = RoundedCornerShape(14.dp),
                                    ) {
                                        Text("Explore people")
                                    }
                                },
                            )
                        } else {
                            Column(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp)) {
                                if (momentsBar != null) momentsBar()
                                EmptyIllustrationState(
                                    title = stringResource(R.string.feed_empty_title),
                                    subtitle = stringResource(R.string.feed_empty_subtitle),
                                    action = {
                                        Button(
                                            onClick = onOpenCompose,
                                            shape = RoundedCornerShape(14.dp),
                                        ) {
                                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Share first post")
                                        }
                                    },
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 680.dp)
                                .testTag("feed_lazy_column"),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 104.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (momentsBar != null) {
                                item(key = "moments_bar") { momentsBar() }
                            }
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
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExploreScreen(
    visiblePosts: List<Post>,
    profilesState: UiState<List<UserProfile>>,
    currentUserId: String,
    followingIds: Set<String>,
    blockedIds: Set<String>,
    likedIds: Set<String>,
    repostedIds: Set<String>,
    bookmarkedIds: Set<String>,
    onFollowToggle: (UserProfile) -> Unit,
    onAuthorClick: (String) -> Unit,
    onTagClick: (String) -> Unit,
    onPostClick: (Post) -> Unit,
    onLikeClick: (Post) -> Unit,
    onRepostClick: (Post) -> Unit,
    onBookmarkClick: (String) -> Unit,
    onShareClick: (Post) -> Unit,
    onEditPost: (Post) -> Unit,
    onDeletePost: (Post) -> Unit,
    onReportPost: (Post) -> Unit,
    onBlockAuthor: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var sortTop by remember { mutableStateOf(false) }

    val allProfiles = (profilesState as? UiState.Success)?.data.orEmpty()
        .filter { it.userId != currentUserId && it.userId !in blockedIds }

    val trendingTags = remember(visiblePosts) {
        visiblePosts.flatMap { it.tags }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(8)
    }

    val filteredProfiles = remember(allProfiles, query) {
        val q = query.trim().lowercase().removePrefix("@")
        if (q.isEmpty()) allProfiles.take(6)
        else allProfiles.filter {
            it.displayName.lowercase().contains(q) ||
                it.handle.lowercase().contains(q) ||
                it.bio.lowercase().contains(q)
        }
    }

    val filteredPosts = remember(visiblePosts, query, selectedCategory, sortTop) {
        val q = query.trim().lowercase().removePrefix("#")
        val list = visiblePosts.filter { post ->
            val catMatch = selectedCategory == null || post.category == selectedCategory
            val qMatch = q.isEmpty() ||
                post.content.lowercase().contains(q) ||
                post.authorName.lowercase().contains(q) ||
                post.tags.any { it.contains(q) }
            catMatch && qMatch
        }
        if (sortTop) list.sortedByDescending { it.likeCount + it.commentCount + it.repostCount }
        else list
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("explore_lazy_column"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(
                    text = "Explore",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.explore_search_hint)) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Search") },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("explore_search_input"),
                )
            }

            // Category chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("All") },
                        )
                    }
                    items(PostCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat.key,
                            onClick = {
                                selectedCategory = if (selectedCategory == cat.key) null else cat.key
                            },
                            label = { Text(cat.label) },
                        )
                    }
                    if (query.isNotBlank() || selectedCategory != null) {
                        item {
                            TextButton(
                                onClick = {
                                    query = ""
                                    selectedCategory = null
                                },
                            ) {
                                Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Clear")
                            }
                        }
                    }
                }
            }

            // Trending Tags
            if (trendingTags.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.explore_trending_tags),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(trendingTags) { (tag, count) ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { onTagClick(tag) },
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    ) {
                                        Icon(
                                            Icons.Outlined.Tag,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = tag,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "$count",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // People on Skrity
            if (filteredProfiles.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.explore_suggested_people),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                items(filteredProfiles, key = { it.userId }) { profile ->
                    val isFollowing = profile.userId in followingIds
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onAuthorClick(profile.userId) },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp),
                        ) {
                            SkrityAvatar(
                                name = profile.displayName,
                                avatarUrl = profile.avatarUrl,
                                accentHex = profile.accentColorHex,
                                size = 46.dp,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile.displayName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "@${profile.handle} · ${profile.followersCount} followers",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (profile.bio.isNotBlank()) {
                                    Text(
                                        text = profile.bio,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            if (isFollowing) {
                                OutlinedButton(
                                    onClick = { onFollowToggle(profile) },
                                    shape = RoundedCornerShape(999.dp),
                                ) {
                                    Text(stringResource(R.string.action_following), maxLines = 1)
                                }
                            } else {
                                Button(
                                    onClick = { onFollowToggle(profile) },
                                    shape = RoundedCornerShape(999.dp),
                                ) {
                                    Text(stringResource(R.string.action_follow), maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            // Matching Posts
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (query.isBlank() && selectedCategory == null) "Discover posts" else "Results (${filteredPosts.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = !sortTop,
                            onClick = { sortTop = false },
                            label = { Text("Latest") },
                        )
                        FilterChip(
                            selected = sortTop,
                            onClick = { sortTop = true },
                            label = { Text("Top") },
                        )
                    }
                }
            }

            if (filteredPosts.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.explore_no_results),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(24.dp),
                        )
                    }
                }
            } else {
                items(filteredPosts, key = { it.id }) { post ->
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
                    )
                }
            }
        }
    }
}
