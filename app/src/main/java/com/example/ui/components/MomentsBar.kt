package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Moment
import com.example.data.UserProfile
import com.example.data.formatRelativeTime
import com.example.ui.theme.SkrityBrandGradient
import com.example.ui.theme.SkrityDuoGradient

private val MOMENT_EMOJIS = listOf("😊", "☕", "✨", "🔥", "🎧", "💭", "🌿", "🚀")

@Composable
fun MomentsBar(
    myProfile: UserProfile?,
    moments: List<Moment>,
    currentUserId: String,
    isBusy: Boolean,
    onSaveMoment: (text: String, moodEmoji: String, onDone: () -> Unit) -> Unit,
    onDeleteMoment: (onDone: () -> Unit) -> Unit,
    onOpenProfile: (String) -> Unit,
    onReplyMomentInDm: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showComposer by remember { mutableStateOf(false) }
    var viewingMoment by remember { mutableStateOf<Moment?>(null) }

    val myMoment = remember(moments, currentUserId) {
        moments.firstOrNull { it.userId == currentUserId }
    }
    val othersMoments = remember(moments, currentUserId) {
        moments.filter { it.userId != currentUserId }
    }

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // User's own Moment Bubble
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(74.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showComposer = true }
                    .padding(vertical = 4.dp)
                    .testTag("my_moment_bubble"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .then(
                                if (myMoment != null) {
                                    Modifier.border(2.5.dp, SkrityBrandGradient, CircleShape)
                                } else {
                                    Modifier.border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                }
                            )
                            .padding(3.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        SkrityAvatar(
                            name = myProfile?.displayName ?: "You",
                            avatarUrl = myProfile?.avatarUrl.orEmpty(),
                            accentHex = myProfile?.accentColorHex ?: "#EC4082",
                            size = 54.dp,
                        )
                    }
                    if (myMoment == null) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(SkrityDuoGradient)
                                .border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
                                .align(Alignment.BottomEnd),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Share a note",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    } else if (myMoment.moodEmoji.isNotBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.align(Alignment.BottomEnd),
                        ) {
                            Text(
                                text = myMoment.moodEmoji,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    text = myMoment?.text?.take(12)?.let { if (myMoment.text.length > 12) "$it…" else it } ?: "Your note",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (myMoment != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // Other Users' Moments
        items(othersMoments, key = { it.userId }) { moment ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(74.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { viewingMoment = moment }
                    .padding(vertical = 4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .border(2.5.dp, SkrityBrandGradient, CircleShape)
                        .padding(3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    SkrityAvatar(
                        name = moment.authorName,
                        avatarUrl = moment.authorAvatarUrl,
                        accentHex = moment.authorAccentHex,
                        size = 54.dp,
                    )
                    if (moment.moodEmoji.isNotBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.align(Alignment.BottomEnd),
                        ) {
                            Text(
                                text = moment.moodEmoji,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = moment.authorName.substringBefore(" "),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

    // Composer Dialog
    if (showComposer) {
        var noteText by remember { mutableStateOf(myMoment?.text.orEmpty()) }
        var mood by remember { mutableStateOf(myMoment?.moodEmoji.orEmpty().ifBlank { "✨" }) }
        AlertDialog(
            onDismissRequest = { showComposer = false },
            title = { Text(if (myMoment == null) "Share a 24h note" else "Update your note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(MOMENT_EMOJIS) { emoji ->
                            val selected = emoji == mood
                            Surface(
                                shape = CircleShape,
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable { mood = emoji },
                            ) {
                                Text(
                                    text = emoji,
                                    fontSize = 18.sp,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it.take(120) },
                        placeholder = { Text("What are you up to right now?") },
                        supportingText = { Text("${noteText.length}/120 · visible for 24h") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("moment_note_input"),
                    )
                    if (myMoment != null) {
                        TextButton(
                            onClick = {
                                onDeleteMoment { showComposer = false }
                            },
                            enabled = !isBusy,
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Remove note", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveMoment(noteText.trim(), mood) { showComposer = false }
                    },
                    enabled = noteText.trim().isNotEmpty() && !isBusy,
                ) {
                    Text(if (myMoment == null) "Share" else "Update")
                }
            },
            dismissButton = {
                TextButton(onClick = { showComposer = false }) { Text("Cancel") }
            },
        )
    }

    // Viewer Dialog
    viewingMoment?.let { moment ->
        AlertDialog(
            onDismissRequest = { viewingMoment = null },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.clickable {
                        viewingMoment = null
                        onOpenProfile(moment.userId)
                    },
                ) {
                    SkrityAvatar(
                        name = moment.authorName,
                        avatarUrl = moment.authorAvatarUrl,
                        accentHex = moment.authorAccentHex,
                        size = 40.dp,
                    )
                    Column {
                        Text(moment.authorName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "@${moment.authorHandle} · ${formatRelativeTime(moment.updatedAt ?: moment.createdAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            text = {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (moment.moodEmoji.isNotBlank()) {
                            Text(text = moment.moodEmoji, fontSize = 28.sp)
                            Spacer(Modifier.height(6.dp))
                        }
                        Text(
                            text = moment.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val uid = moment.userId
                    viewingMoment = null
                    onReplyMomentInDm(uid)
                }) {
                    Icon(Icons.Outlined.MailOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reply")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { viewingMoment = null }) { Text("Close") }
            },
        )
    }
}
