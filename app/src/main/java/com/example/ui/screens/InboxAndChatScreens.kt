package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChatMessage
import com.example.data.Conversation
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.formatRelativeTime
import com.example.ui.components.EmptyIllustrationState
import com.example.ui.components.SkrityAvatar
import com.example.ui.theme.SkrityDuoGradient

@Composable
fun InboxScreen(
    conversationsState: UiState<List<Conversation>>,
    currentUserId: String,
    profiles: List<UserProfile>,
    blockedIds: Set<String>,
    onConversationClick: (String) -> Unit,
    onStartNewChat: (UserProfile) -> Unit,
) {
    var showNewChatDialog by remember { mutableStateOf(false) }
    var inboxQuery by remember { mutableStateOf("") }

    val availableUsers = remember(profiles, currentUserId, blockedIds) {
        profiles.filter { it.userId != currentUserId && it.userId !in blockedIds }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.inbox_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (availableUsers.isNotEmpty()) {
                    IconButton(
                        onClick = { showNewChatDialog = true },
                        modifier = Modifier.testTag("inbox_new_chat_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddComment,
                            contentDescription = "New message",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))

            when (conversationsState) {
                UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }

                is UiState.Error -> {
                    EmptyIllustrationState(title = "Could not load inbox", subtitle = conversationsState.message)
                }

                is UiState.Success -> {
                    val visibleConversations = remember(conversationsState.data, currentUserId, blockedIds, inboxQuery) {
                        val q = inboxQuery.trim().lowercase()
                        conversationsState.data.filter { conv ->
                            val otherUid = conv.participantUids.firstOrNull { it != currentUserId }
                            if (otherUid == null || otherUid in blockedIds) return@filter false
                            if (q.isEmpty()) return@filter true
                            val name = conv.participantNames[otherUid].orEmpty().lowercase()
                            val handle = conv.participantHandles[otherUid].orEmpty().lowercase()
                            name.contains(q) || handle.contains(q) || conv.lastMessageText.lowercase().contains(q)
                        }
                    }

                    if (conversationsState.data.isNotEmpty()) {
                        OutlinedTextField(
                            value = inboxQuery,
                            onValueChange = { inboxQuery = it },
                            placeholder = { Text("Search messages…") },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            trailingIcon = {
                                if (inboxQuery.isNotEmpty()) {
                                    IconButton(onClick = { inboxQuery = "" }) {
                                        Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                        )
                    }

                    if (visibleConversations.isEmpty()) {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 100.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            item {
                                EmptyIllustrationState(
                                    title = if (inboxQuery.isNotBlank()) "No matching messages" else "No messages yet",
                                    subtitle = if (inboxQuery.isNotBlank()) "Try a different name or keyword." else stringResource(R.string.inbox_empty),
                                )
                            }
                            if (inboxQuery.isBlank() && availableUsers.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Start a conversation",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                }
                                items(availableUsers.take(6), key = { it.userId }) { user ->
                                    UserPickRow(user = user, onClick = { onStartNewChat(user) })
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 100.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.testTag("inbox_lazy_column"),
                        ) {
                            items(visibleConversations, key = { it.id }) { conv ->
                                val otherUid = conv.participantUids.firstOrNull { it != currentUserId } ?: return@items
                                val otherProfile = profiles.firstOrNull { it.userId == otherUid }
                                val otherName = conv.participantNames[otherUid] ?: otherProfile?.displayName ?: "Skrity User"
                                val otherHandle = conv.participantHandles[otherUid] ?: otherProfile?.handle ?: "user"
                                val otherAccent = conv.participantAccents[otherUid] ?: otherProfile?.accentColorHex ?: "#38A5F5"
                                val otherAvatarUrl = otherProfile?.avatarUrl.orEmpty()
                                val previewPrefix = if (conv.lastMessageSenderId == currentUserId) "You: " else ""

                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onConversationClick(otherUid) }
                                        .testTag("conversation_row_${conv.id}"),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(14.dp),
                                    ) {
                                        SkrityAvatar(
                                            name = otherName,
                                            avatarUrl = otherAvatarUrl,
                                            accentHex = otherAccent,
                                            size = 48.dp,
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = otherName,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = formatRelativeTime(conv.updatedAt),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Text(
                                                text = "@$otherHandle",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = "$previewPrefix${conv.lastMessageText}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewChatDialog) {
        var userQuery by remember { mutableStateOf("") }
        val filteredUsers = remember(availableUsers, userQuery) {
            val q = userQuery.trim().lowercase().removePrefix("@")
            if (q.isEmpty()) availableUsers
            else availableUsers.filter {
                it.displayName.lowercase().contains(q) || it.handle.lowercase().contains(q)
            }
        }
        AlertDialog(
            onDismissRequest = { showNewChatDialog = false },
            title = { Text("New message") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = userQuery,
                        onValueChange = { userQuery = it },
                        placeholder = { Text("Search people…") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(filteredUsers, key = { it.userId }) { user ->
                            UserPickRow(user = user) {
                                showNewChatDialog = false
                                onStartNewChat(user)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNewChatDialog = false }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun UserPickRow(user: UserProfile, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp),
        ) {
            SkrityAvatar(
                name = user.displayName,
                avatarUrl = user.avatarUrl,
                accentHex = user.accentColorHex,
                size = 42.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(user.displayName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Text("@${user.handle}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun ChatThreadScreen(
    otherUser: UserProfile?,
    messagesState: UiState<List<ChatMessage>>,
    currentUserId: String,
    onBack: () -> Unit,
    onProfileClick: (String) -> Unit,
    onSendMessage: (UserProfile, String, () -> Unit) -> Unit,
    onDeleteMessage: (otherUserId: String, messageId: String, isLatestMessage: Boolean) -> Unit,
) {
    BackHandler(onBack = onBack)

    var draft by remember { mutableStateOf("") }
    var pendingDeleteMsg by remember { mutableStateOf<ChatMessage?>(null) }
    val listState = rememberLazyListState()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            if (otherUser != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onProfileClick(otherUser.userId) },
                ) {
                    SkrityAvatar(
                        name = otherUser.displayName,
                        avatarUrl = otherUser.avatarUrl,
                        accentHex = otherUser.accentColorHex,
                        size = 40.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = otherUser.displayName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "@${otherUser.handle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Messages
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            if (messagesState is UiState.Loading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                }
            } else if (messages.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Say hello to ${otherUser?.displayName ?: "your friend"}!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(messages, key = { it.id }) { msg ->
                        val isMine = msg.senderId == currentUserId
                        val bubbleShape = RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = if (isMine) 18.dp else 4.dp,
                            bottomEnd = if (isMine) 4.dp else 18.dp,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 290.dp)
                                    .clip(bubbleShape)
                                    .then(
                                        if (isMine) {
                                            Modifier
                                                .background(SkrityDuoGradient)
                                                .clickable { pendingDeleteMsg = msg }
                                        } else {
                                            Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                                        }
                                    ),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = formatRelativeTime(msg.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isMine) {
                                            Color.White.copy(alpha = 0.82f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.align(Alignment.End),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Message Composer
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it.take(1000) },
                placeholder = { Text(stringResource(R.string.chat_hint)) },
                maxLines = 4,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_message_input"),
            )
            IconButton(
                onClick = {
                    val user = otherUser ?: return@IconButton
                    val text = draft.trim()
                    if (text.isNotEmpty()) {
                        onSendMessage(user, text) { draft = "" }
                    }
                },
                enabled = otherUser != null && draft.trim().isNotEmpty(),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier.testTag("chat_send_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send message")
            }
        }
    }

    pendingDeleteMsg?.let { msg ->
        AlertDialog(
            onDismissRequest = { pendingDeleteMsg = null },
            title = { Text("Delete message?") },
            text = { Text("This removes the message from the conversation.") },
            confirmButton = {
                TextButton(onClick = {
                    val partnerUid = otherUser?.userId
                    val isLatest = msg.id == messages.lastOrNull()?.id
                    if (partnerUid != null) onDeleteMessage(partnerUid, msg.id, isLatest)
                    pendingDeleteMsg = null
                }) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteMsg = null }) { Text("Cancel") }
            },
        )
    }
}
