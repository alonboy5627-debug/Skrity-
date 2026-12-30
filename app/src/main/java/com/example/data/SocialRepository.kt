package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Handles engagement graph (likes, reposts, bookmarks, follows, blocks, reports),
 * notifications, and real-time direct messaging conversations.
 */
class SocialRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun <T> Flow<T>.logErrors(uid: String, op: OperationType, path: String): Flow<T> =
        this.catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val toLog = fsError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    private fun observeIdSet(uid: String, subcollection: String): Flow<Set<String>> = flow {
        val path = "users/$uid/$subcollection"
        emitAll(
            db.collection("users").document(uid).collection(subcollection)
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .logErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeLikedPostIds(uid: String): Flow<Set<String>> = observeIdSet(uid, "liked_posts")
    fun observeRepostedPostIds(uid: String): Flow<Set<String>> = observeIdSet(uid, "reposted_posts")
    fun observeBookmarkIds(uid: String): Flow<Set<String>> = observeIdSet(uid, "bookmarks")
    fun observeFollowingIds(uid: String): Flow<Set<String>> = observeIdSet(uid, "following")
    fun observeFollowerIds(uid: String): Flow<Set<String>> = observeIdSet(uid, "followers")
    fun observeBlockedIds(uid: String): Flow<Set<String>> = observeIdSet(uid, "blocked_users")

    fun observeNotifications(uid: String): Flow<List<NotificationItem>> = flow {
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeConversations(uid: String): Flow<List<Conversation>> = flow {
        val path = "conversations"
        emitAll(
            db.collection("conversations")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
                }
                .logErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeMessages(uid: String, conversationId: String): Flow<List<ChatMessage>> = flow {
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations").document(conversationId).collection("messages")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .logErrors(uid, OperationType.LIST, path)
        )
    }

    // --- ENGAGEMENT MUTATIONS ---

    suspend fun toggleLike(post: Post, actor: UserProfile, currentlyLiked: Boolean): Result<Unit> {
        val path = "posts/${post.id}/likes"
        return try {
            val uid = requireUserId()
            val postRef = db.collection("posts").document(post.id)
            val postLikeRef = postRef.collection("likes").document(uid)
            val userLikeRef = db.collection("users").document(uid).collection("liked_posts").document(post.id)

            val batch = db.batch()
            if (currentlyLiked) {
                batch.delete(postLikeRef)
                batch.delete(userLikeRef)
                if (post.likeCount > 0L) {
                    batch.update(
                        postRef,
                        mapOf("likeCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp()),
                    )
                }
            } else {
                batch.set(postLikeRef, mapOf("userId" to uid, "postId" to post.id, "createdAt" to FieldValue.serverTimestamp()))
                batch.set(userLikeRef, mapOf("actorId" to uid, "targetId" to post.id, "createdAt" to FieldValue.serverTimestamp()))
                batch.update(
                    postRef,
                    mapOf("likeCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp()),
                )
                if (post.authorId != uid) {
                    addNotificationToBatch(batch, post.authorId, actor, "like", post.id, post.content.take(90))
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleRepost(post: Post, actor: UserProfile, currentlyReposted: Boolean): Result<Unit> {
        val path = "posts/${post.id}"
        return try {
            val uid = requireUserId()
            val postRef = db.collection("posts").document(post.id)
            val userRepostRef = db.collection("users").document(uid).collection("reposted_posts").document(post.id)

            val batch = db.batch()
            if (currentlyReposted) {
                batch.delete(userRepostRef)
                if (post.repostCount > 0L) {
                    batch.update(
                        postRef,
                        mapOf("repostCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp()),
                    )
                }
            } else {
                batch.set(userRepostRef, mapOf("actorId" to uid, "targetId" to post.id, "createdAt" to FieldValue.serverTimestamp()))
                batch.update(
                    postRef,
                    mapOf("repostCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp()),
                )
                if (post.authorId != uid) {
                    addNotificationToBatch(batch, post.authorId, actor, "repost", post.id, post.content.take(90))
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleBookmark(postId: String, currentlySaved: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/bookmarks/$postId"
        return try {
            val ref = db.collection("users").document(uid).collection("bookmarks").document(postId)
            if (currentlySaved) {
                ref.delete().await()
            } else {
                ref.set(mapOf("actorId" to uid, "targetId" to postId, "createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFollow(
        actor: UserProfile,
        target: UserProfile,
        currentlyFollowing: Boolean,
    ): Result<Unit> {
        val targetUid = target.userId
        val path = "profiles/$targetUid"
        return try {
            val uid = requireUserId()
            if (uid == targetUid) return Result.success(Unit)

            val myFollowingRef = db.collection("users").document(uid).collection("following").document(targetUid)
            val targetFollowerRef = db.collection("users").document(targetUid).collection("followers").document(uid)
            val myProfileRef = db.collection("profiles").document(uid)
            val targetProfileRef = db.collection("profiles").document(targetUid)

            val batch = db.batch()
            if (currentlyFollowing) {
                batch.delete(myFollowingRef)
                batch.delete(targetFollowerRef)
                if (actor.followingCount > 0L) {
                    batch.update(
                        myProfileRef,
                        mapOf("followingCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp()),
                    )
                }
                if (target.followersCount > 0L) {
                    batch.update(
                        targetProfileRef,
                        mapOf("followersCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp()),
                    )
                }
            } else {
                batch.set(myFollowingRef, mapOf("actorId" to uid, "targetId" to targetUid, "createdAt" to FieldValue.serverTimestamp()))
                batch.set(targetFollowerRef, mapOf("actorId" to uid, "targetId" to targetUid, "createdAt" to FieldValue.serverTimestamp()))
                batch.update(
                    myProfileRef,
                    mapOf("followingCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp()),
                )
                batch.update(
                    targetProfileRef,
                    mapOf("followersCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp()),
                )
                addNotificationToBatch(batch, targetUid, actor, "follow", null, "started following you")
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(items: List<NotificationItem>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val unread = items.filter { !it.seen && it.id.isNotBlank() }
        if (unread.isEmpty()) return Result.success(Unit)
        return try {
            val batch = db.batch()
            unread.take(400).forEach { item ->
                batch.update(
                    db.collection("users").document(uid).collection("notifications").document(item.id),
                    mapOf("seen" to true),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/notifications")
            Result.failure(e)
        }
    }

    suspend fun blockUser(targetUid: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (uid == targetUid) return Result.success(Unit)
        return try {
            db.collection("users").document(uid).collection("blocked_users").document(targetUid)
                .set(mapOf("actorId" to uid, "targetId" to targetUid, "createdAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$uid/blocked_users/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun unblockUser(targetUid: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            db.collection("users").document(uid).collection("blocked_users").document(targetUid)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/blocked_users/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(notificationId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (notificationId.isBlank()) return Result.success(Unit)
        return try {
            db.collection("users").document(uid).collection("notifications").document(notificationId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/notifications/$notificationId")
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(
        otherUserId: String,
        messageId: String,
        isLatestMessage: Boolean = false,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (messageId.isBlank()) return Result.success(Unit)
        val convId = deterministicConversationId(uid, otherUserId)
        return try {
            val convRef = db.collection("conversations").document(convId)
            val msgRef = convRef.collection("messages").document(messageId)
            if (isLatestMessage) {
                val convSnap = convRef.get().await()
                val batch = db.batch()
                batch.delete(msgRef)
                if (convSnap.exists() && convSnap.getString("lastMessageSenderId") == uid) {
                    batch.update(
                        convRef,
                        mapOf(
                            "lastMessageText" to "Message deleted",
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                batch.commit().await()
            } else {
                msgRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "conversations/$convId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun submitReport(targetType: String, targetId: String, reason: String): Result<Unit> {
        val cleanReason = reason.trim().take(240)
        if (cleanReason.length < 2) return Result.failure(IllegalArgumentException("Please enter a short reason."))
        return try {
            val uid = requireUserId()
            val ref = db.collection("reports").document()
            ref.set(
                mapOf(
                    "reporterId" to uid,
                    "targetType" to if (targetType == "profile") "profile" else "post",
                    "targetId" to targetId.take(128),
                    "reason" to cleanReason,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "reports")
            Result.failure(e)
        }
    }

    // --- DIRECT MESSAGING ---

    fun deterministicConversationId(uidA: String, uidB: String): String =
        if (uidA < uidB) "${uidA}_${uidB}" else "${uidB}_${uidA}"

    suspend fun sendMessage(
        me: UserProfile,
        other: UserProfile,
        text: String,
    ): Result<String> {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.length > 1000) {
            return Result.failure(IllegalArgumentException("Message must be 1 to 1000 characters."))
        }
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val otherUid = other.userId
        val convId = deterministicConversationId(uid, otherUid)
        val sortedUids = listOf(uid, otherUid).sorted()

        return try {
            val convRef = db.collection("conversations").document(convId)
            val msgRef = convRef.collection("messages").document()
            val existingConv = convRef.get().await()

            val names = mapOf(
                uid to me.displayName.ifBlank { "Skrity User" }.take(60),
                otherUid to other.displayName.ifBlank { "Skrity User" }.take(60),
            )
            val handles = mapOf(
                uid to sanitizeHandle(me.handle.ifBlank { "user" }),
                otherUid to sanitizeHandle(other.handle.ifBlank { "user" }),
            )
            val accents = mapOf(
                uid to me.accentColorHex.ifBlank { "#EC4082" },
                otherUid to other.accentColorHex.ifBlank { "#38A5F5" },
            )

            val batch = db.batch()
            if (!existingConv.exists()) {
                batch.set(
                    convRef,
                    mapOf(
                        "participantUids" to sortedUids,
                        "participantNames" to names,
                        "participantHandles" to handles,
                        "participantAccents" to accents,
                        "lastMessageText" to trimmed.take(200),
                        "lastMessageSenderId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            } else {
                batch.update(
                    convRef,
                    mapOf(
                        "participantNames" to names,
                        "participantHandles" to handles,
                        "participantAccents" to accents,
                        "lastMessageText" to trimmed.take(200),
                        "lastMessageSenderId" to uid,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.set(
                msgRef,
                mapOf(
                    "conversationId" to convId,
                    "participantUids" to sortedUids,
                    "senderId" to uid,
                    "text" to trimmed,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "conversations/$convId")
            Result.failure(e)
        }
    }

    private fun addNotificationToBatch(
        batch: com.google.firebase.firestore.WriteBatch,
        recipientId: String,
        actor: UserProfile,
        type: String,
        postId: String?,
        previewText: String?,
    ) {
        val ref = db.collection("users").document(recipientId).collection("notifications").document()
        val payload = mutableMapOf<String, Any>(
            "recipientId" to recipientId,
            "actorId" to actor.userId,
            "actorName" to actor.displayName.ifBlank { "Skrity User" }.take(60),
            "actorHandle" to sanitizeHandle(actor.handle.ifBlank { "user" }),
            "actorAccentHex" to actor.accentColorHex.ifBlank { "#EC4082" },
            "type" to type,
            "seen" to false,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        if (actor.avatarUrl.isNotBlank()) payload["actorAvatarUrl"] = actor.avatarUrl.take(500)
        if (!postId.isNullOrBlank()) payload["postId"] = postId
        if (!previewText.isNullOrBlank()) payload["previewText"] = previewText.take(160)
        batch.set(ref, payload)
    }
}
