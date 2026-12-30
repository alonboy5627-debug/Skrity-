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

class SkrityRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun <T> Flow<T>.logFirestoreErrors(uid: String, op: OperationType, path: String): Flow<T> =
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

    // --- PROFILES & PRIVATE ACCOUNT ---

    fun observeMyProfile(uid: String): Flow<UserProfile?> = flow {
        val path = "profiles/$uid"
        emitAll(
            db.collection("profiles").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    fun observePrivateAccount(uid: String): Flow<PrivateAccount?> = flow {
        val path = "users/$uid/private/account"
        emitAll(
            db.collection("users").document(uid)
                .collection("private").document("account")
                .snapshots()
                .map { snap -> snap.toObject(PrivateAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    fun observeDiscoverableProfiles(uid: String): Flow<List<UserProfile>> = flow {
        val path = "profiles"
        emitAll(
            db.collection("profiles")
                .whereEqualTo("discoverable", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.followersCount }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun completeOnboarding(
        displayName: String,
        rawHandle: String,
        bio: String,
        location: String,
        accentColorHex: String,
        photoUrl: String?,
        email: String?,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanName = displayName.trim().take(60)
        val cleanHandle = sanitizeHandle(rawHandle)
        val cleanBio = bio.trim().take(240)
        val cleanLocation = location.trim().take(60)
        val cleanAvatar = photoUrl?.trim()?.take(500).orEmpty()
        val cleanEmail = email?.trim()?.take(160).orEmpty()

        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Please enter your display name."))
        if (cleanHandle.length < 3) return Result.failure(IllegalArgumentException("Handle must be at least 3 characters."))

        return try {
            val profileRef = db.collection("profiles").document(uid)
            val privateRef = db.collection("users").document(uid).collection("private").document("account")
            val existingProfile = profileRef.get().await()
            val existingPrivate = privateRef.get().await()

            val batch = db.batch()
            if (!existingProfile.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "handle" to cleanHandle,
                    "bio" to cleanBio,
                    "location" to cleanLocation,
                    "accentColorHex" to accentColorHex,
                    "discoverable" to true,
                    "postsCount" to 0L,
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (cleanAvatar.isNotEmpty()) payload["avatarUrl"] = cleanAvatar
                batch.set(profileRef, payload)
            } else {
                val updateMap = mutableMapOf<String, Any>(
                    "displayName" to cleanName,
                    "handle" to cleanHandle,
                    "bio" to cleanBio,
                    "location" to cleanLocation,
                    "accentColorHex" to accentColorHex,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (cleanAvatar.isNotEmpty()) updateMap["avatarUrl"] = cleanAvatar
                batch.update(profileRef, updateMap)
            }

            if (!existingPrivate.exists()) {
                val privatePayload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "themeMode" to "system",
                    "onboardingDone" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (cleanEmail.isNotEmpty()) privatePayload["email"] = cleanEmail
                batch.set(privateRef, privatePayload)
            } else {
                val privateUpdate = mutableMapOf<String, Any>(
                    "onboardingDone" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (cleanEmail.isNotEmpty()) privateUpdate["email"] = cleanEmail
                batch.update(privateRef, privateUpdate)
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "profiles/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        displayName: String,
        rawHandle: String,
        bio: String,
        location: String,
        website: String,
        accentColorHex: String,
        discoverable: Boolean,
    ): Result<Unit> {
        val path = "profiles/${auth.currentUser?.uid ?: "unauth"}"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(60)
            val cleanHandle = sanitizeHandle(rawHandle)
            if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Display name cannot be empty."))
            if (cleanHandle.length < 3) return Result.failure(IllegalArgumentException("Handle must be at least 3 characters."))
            db.collection("profiles").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "handle" to cleanHandle,
                    "bio" to bio.trim().take(240),
                    "location" to location.trim().take(60),
                    "website" to website.trim().take(120),
                    "accentColorHex" to accentColorHex,
                    "discoverable" to discoverable,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateThemeMode(themeMode: String): Result<Unit> {
        if (themeMode !in setOf("system", "light", "dark")) {
            return Result.failure(IllegalArgumentException("Invalid theme mode."))
        }
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/private/account"
        return try {
            db.collection("users").document(uid).collection("private").document("account")
                .update(
                    mapOf(
                        "themeMode" to themeMode,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- POSTS FEED ---

    fun observePublicPosts(uid: String): Flow<List<Post>> = flow {
        val path = "posts"
        emitAll(
            db.collection("posts")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeMyPosts(uid: String): Flow<List<Post>> = flow {
        val path = "posts"
        emitAll(
            db.collection("posts")
                .whereEqualTo("authorId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeComments(uid: String, postId: String, postVisibility: String): Flow<List<PostComment>> = flow {
        val path = "posts/$postId/comments"
        val query = if (postVisibility == "public") {
            db.collection("posts").document(postId)
                .collection("comments")
                .whereEqualTo("postVisibility", "public")
        } else {
            db.collection("posts").document(postId)
                .collection("comments")
                .whereEqualTo("postAuthorId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(PostComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun createPost(
        author: UserProfile,
        content: String,
        category: String,
        visibility: String,
        mediaDataUrl: String?,
        extraTags: List<String> = emptyList(),
    ): Result<String> {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Write something before posting."))
        if (trimmed.length > 1000) return Result.failure(IllegalArgumentException("Post cannot exceed 1000 characters."))
        val safeCategory = PostCategory.fromKey(category).key
        val safeVisibility = if (visibility == "private") "private" else "public"
        val mergedTags = (extractHashtags(trimmed) + extraTags.map { it.trim().lowercase().take(28) })
            .filter { it.isNotEmpty() }
            .distinct()
            .take(6)

        return try {
            val uid = requireUserId()
            val postRef = db.collection("posts").document()
            val profileRef = db.collection("profiles").document(uid)

            val payload = mutableMapOf<String, Any>(
                "authorId" to uid,
                "authorName" to author.displayName.ifBlank { "Skrity User" }.take(60),
                "authorHandle" to sanitizeHandle(author.handle.ifBlank { "user" }),
                "authorAccentHex" to author.accentColorHex.ifBlank { "#EC4082" },
                "content" to trimmed,
                "category" to safeCategory,
                "tags" to mergedTags,
                "visibility" to safeVisibility,
                "likeCount" to 0L,
                "commentCount" to 0L,
                "repostCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (author.avatarUrl.isNotBlank()) payload["authorAvatarUrl"] = author.avatarUrl.take(500)
            if (!mediaDataUrl.isNullOrBlank()) payload["mediaDataUrl"] = mediaDataUrl

            val batch = db.batch()
            batch.set(postRef, payload)
            batch.update(
                profileRef,
                mapOf(
                    "postsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(postRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "posts")
            Result.failure(e)
        }
    }

    suspend fun updatePost(
        postId: String,
        content: String,
        category: String,
        visibility: String,
    ): Result<Unit> {
        val trimmed = content.trim()
        if (trimmed.isEmpty() || trimmed.length > 1000) {
            return Result.failure(IllegalArgumentException("Post text must be between 1 and 1000 characters."))
        }
        val path = "posts/$postId"
        return try {
            requireUserId()
            val safeCategory = PostCategory.fromKey(category).key
            val safeVisibility = if (visibility == "private") "private" else "public"
            db.collection("posts").document(postId).update(
                mapOf(
                    "content" to trimmed,
                    "category" to safeCategory,
                    "tags" to extractHashtags(trimmed),
                    "visibility" to safeVisibility,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePost(postId: String, currentPostsCount: Long): Result<Unit> {
        val path = "posts/$postId"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            batch.delete(db.collection("posts").document(postId))
            if (currentPostsCount > 0L) {
                batch.update(
                    db.collection("profiles").document(uid),
                    mapOf(
                        "postsCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addComment(post: Post, actor: UserProfile, content: String): Result<Unit> {
        val trimmed = content.trim()
        if (trimmed.isEmpty() || trimmed.length > 500) {
            return Result.failure(IllegalArgumentException("Comment must be 1 to 500 characters."))
        }
        val path = "posts/${post.id}/comments"
        return try {
            val uid = requireUserId()
            val commentRef = db.collection("posts").document(post.id).collection("comments").document()
            val postRef = db.collection("posts").document(post.id)

            val payload = mutableMapOf<String, Any>(
                "postId" to post.id,
                "postVisibility" to post.visibility,
                "postAuthorId" to post.authorId,
                "authorId" to uid,
                "authorName" to actor.displayName.ifBlank { "Skrity User" }.take(60),
                "authorHandle" to sanitizeHandle(actor.handle.ifBlank { "user" }),
                "authorAccentHex" to actor.accentColorHex.ifBlank { "#EC4082" },
                "content" to trimmed,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            if (actor.avatarUrl.isNotBlank()) payload["authorAvatarUrl"] = actor.avatarUrl.take(500)

            val batch = db.batch()
            batch.set(commentRef, payload)
            batch.update(
                postRef,
                mapOf(
                    "commentCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            if (post.authorId != uid) {
                val notifRef = db.collection("users").document(post.authorId).collection("notifications").document()
                val notif = mutableMapOf<String, Any>(
                    "recipientId" to post.authorId,
                    "actorId" to uid,
                    "actorName" to actor.displayName.ifBlank { "Skrity User" }.take(60),
                    "actorHandle" to sanitizeHandle(actor.handle.ifBlank { "user" }),
                    "actorAccentHex" to actor.accentColorHex.ifBlank { "#EC4082" },
                    "type" to "comment",
                    "postId" to post.id,
                    "previewText" to trimmed.take(120),
                    "seen" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
                if (actor.avatarUrl.isNotBlank()) notif["actorAvatarUrl"] = actor.avatarUrl.take(500)
                batch.set(notifRef, notif)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(post: Post, commentId: String): Result<Unit> {
        val path = "posts/${post.id}/comments/$commentId"
        return try {
            requireUserId()
            val batch = db.batch()
            batch.delete(db.collection("posts").document(post.id).collection("comments").document(commentId))
            if (post.commentCount > 0L) {
                batch.update(
                    db.collection("posts").document(post.id),
                    mapOf(
                        "commentCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- LIVE MOMENTS (24H STATUS NOTES) ---

    fun observePublicMoments(uid: String): Flow<List<Moment>> = flow {
        val path = "moments"
        emitAll(
            db.collection("moments")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Moment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { isMomentFresh(it) }
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveMoment(author: UserProfile, text: String, moodEmoji: String): Result<Unit> {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.length > 120) {
            return Result.failure(IllegalArgumentException("Note must be 1 to 120 characters."))
        }
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "moments/$uid"
        return try {
            val docRef = db.collection("moments").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "authorName" to author.displayName.ifBlank { "Skrity User" }.take(60),
                    "authorHandle" to sanitizeHandle(author.handle.ifBlank { "user" }),
                    "authorAccentHex" to author.accentColorHex.ifBlank { "#EC4082" },
                    "text" to trimmed,
                    "moodEmoji" to moodEmoji.trim().take(12),
                    "visibility" to "public",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (author.avatarUrl.isNotBlank()) payload["authorAvatarUrl"] = author.avatarUrl.take(500)
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "authorName" to author.displayName.ifBlank { "Skrity User" }.take(60),
                    "authorHandle" to sanitizeHandle(author.handle.ifBlank { "user" }),
                    "authorAccentHex" to author.accentColorHex.ifBlank { "#EC4082" },
                    "text" to trimmed,
                    "moodEmoji" to moodEmoji.trim().take(12),
                    "visibility" to "public",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (author.avatarUrl.isNotBlank()) updates["authorAvatarUrl"] = author.avatarUrl.take(500)
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMoment(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "moments/$uid"
        return try {
            db.collection("moments").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchProfileOnce(targetUid: String): UserProfile? {
        if (targetUid.isBlank()) return null
        return try {
            db.collection("profiles").document(targetUid).get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "profiles/$targetUid")
            null
        }
    }
}
