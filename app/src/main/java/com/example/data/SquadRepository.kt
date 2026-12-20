package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SquadRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun handleStreamError(error: Throwable, op: OperationType, path: String, expectedUid: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    fun observeCurrentMember(userId: String): Flow<SquadMember?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            SquadMember::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    } else {
                        null
                    }
                }
                .catch { error -> handleStreamError(error, OperationType.GET, path, userId) },
        )
    }

    fun observeMembers(currentUserId: String): Flow<List<SquadMember>> = flow {
        val path = "users"
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SquadMember::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { it.name.lowercase() }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, currentUserId) },
        )
    }

    fun observeTripConfig(currentUserId: String): Flow<TripConfig?> = flow {
        val path = "trip/${SquadConstants.TRIP_DOC_ID}"
        emitAll(
            db.collection("trip").document(SquadConstants.TRIP_DOC_ID)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            TripConfig::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    } else {
                        null
                    }
                }
                .catch { error -> handleStreamError(error, OperationType.GET, path, currentUserId) },
        )
    }

    fun observeMessages(currentUserId: String): Flow<List<ChatMessage>> = flow {
        val path = "messages"
        emitAll(
            db.collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.map { doc ->
                        val rawReacts = doc.get("reacts") as? Map<*, *>
                        val reactsMap = buildMap<String, Long> {
                            rawReacts?.forEach { (k, v) ->
                                val key = k as? String ?: return@forEach
                                val count = (v as? Number)?.toLong() ?: 0L
                                if (count > 0L) put(key, count)
                            }
                        }
                        ChatMessage(
                            id = doc.id,
                            uid = doc.getString("uid") ?: "",
                            name = doc.getString("name") ?: "",
                            avatar = doc.getString("avatar") ?: "🐶",
                            text = doc.getString("text") ?: "",
                            reacts = reactsMap,
                            createdAt = doc.getTimestamp(
                                "createdAt",
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                            ),
                        )
                    }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, currentUserId) },
        )
    }

    fun observeReels(currentUserId: String): Flow<List<SharedReel>> = flow {
        val path = "reels"
        emitAll(
            db.collection("reels")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SharedReel::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, currentUserId) },
        )
    }

    suspend fun saveProfile(name: String, avatar: String, isNew: Boolean): Result<Unit> {
        val trimmedName = name.trim()
        val safeAvatar = avatar.trim()
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            require(trimmedName.length in 1..SquadConstants.MAX_NAME_LENGTH) {
                "Display name must be between 1 and ${SquadConstants.MAX_NAME_LENGTH} characters."
            }
            require(safeAvatar.isNotEmpty() && safeAvatar.length <= 16) {
                "Please choose a valid avatar."
            }
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            if (isNew) {
                val payload = mapOf(
                    "userId" to uid,
                    "name" to trimmedName,
                    "avatar" to safeAvatar,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            } else {
                val payload = mapOf(
                    "name" to trimmedName,
                    "avatar" to safeAvatar,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveTripDate(isoDate: String, existingTripExists: Boolean): Result<Unit> {
        val path = "trip/${SquadConstants.TRIP_DOC_ID}"
        return try {
            val uid = requireUserId()
            require(DATE_REGEX.matches(isoDate)) { "Date must use YYYY-MM-DD format." }
            val docRef = db.collection("trip").document(SquadConstants.TRIP_DOC_ID)
            if (!existingTripExists) {
                val payload = mapOf(
                    "date" to isoDate,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            } else {
                val payload = mapOf(
                    "date" to isoDate,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(member: SquadMember, rawText: String): Result<Unit> {
        val text = rawText.trim()
        var path = "messages"
        return try {
            val uid = requireUserId()
            require(text.length in 1..SquadConstants.MAX_MESSAGE_LENGTH) {
                "Message must be between 1 and ${SquadConstants.MAX_MESSAGE_LENGTH} characters."
            }
            val docRef = db.collection("messages").document()
            path = docRef.path
            val payload = mapOf(
                "uid" to uid,
                "name" to member.name.take(SquadConstants.MAX_NAME_LENGTH).ifBlank { "Traveler" },
                "avatar" to member.avatar.take(16).ifBlank { "🐶" },
                "text" to text,
                "reacts" to emptyMap<String, Long>(),
                "createdAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun reactToMessage(messageId: String, emoji: String, currentReactCount: Int): Result<Unit> {
        val path = "messages/$messageId"
        return try {
            requireUserId()
            require(messageId.isNotBlank()) { "Invalid message ID." }
            require(emoji.isNotBlank() && emoji.length <= 16) { "Invalid emoji." }
            require(currentReactCount <= 12) { "Maximum reactions reached for this message." }
            db.collection("messages").document(messageId)
                .update(FieldPath.of("reacts", emoji), FieldValue.increment(1L))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(messageId: String): Result<Unit> {
        val path = "messages/$messageId"
        return try {
            requireUserId()
            require(messageId.isNotBlank()) { "Invalid message ID." }
            db.collection("messages").document(messageId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addReel(member: SquadMember, rawTitle: String, rawLink: String): Result<Unit> {
        val title = rawTitle.trim().ifBlank { "Untitled reel" }.take(SquadConstants.MAX_REEL_TITLE_LENGTH)
        val link = rawLink.trim()
        var path = "reels"
        return try {
            val uid = requireUserId()
            require(link.length in 8..SquadConstants.MAX_REEL_LINK_LENGTH && HTTP_URL_REGEX.matches(link)) {
                "Please enter a valid http:// or https:// link."
            }
            val docRef = db.collection("reels").document()
            path = docRef.path
            val payload = mapOf(
                "uid" to uid,
                "title" to title,
                "link" to link,
                "by" to member.name.take(SquadConstants.MAX_NAME_LENGTH).ifBlank { "Traveler" },
                "avatar" to member.avatar.take(16).ifBlank { "🐶" },
                "createdAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteReel(reelId: String): Result<Unit> {
        val path = "reels/$reelId"
        return try {
            requireUserId()
            require(reelId.isNotBlank()) { "Invalid reel ID." }
            db.collection("reels").document(reelId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private companion object {
        val DATE_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
        val HTTP_URL_REGEX = Regex("^https?://.+")
    }
}
