package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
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

class SecretRoomRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before entering Secret Room.")

    private fun sanitizeName(raw: String?, fallback: String): String {
        val cleaned = raw?.trim().orEmpty()
        return if (cleaned.isNotEmpty()) cleaned.take(40) else fallback
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Account mismatch while loading profile." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (firestoreError != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(displayName: String): Result<UserProfile?> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                Result.success(
                    snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                )
            } else {
                val safeName = sanitizeName(displayName, "Dreamer")
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                val created = docRef.get().await()
                Result.success(
                    created.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createRoom(
        passcode: String,
        ownerName: String,
        roomName: String = "Our Midnight Room",
    ): Result<String> {
        var docPath = "rooms"
        return try {
            val uid = requireUserId()
            require(passcode.length == 4 && passcode.all { it.isDigit() }) {
                "Passcode must be 4 digits."
            }
            val safeOwnerName = sanitizeName(ownerName, "Me")
            val safeRoomName = roomName.trim().take(40).ifEmpty { "Our Midnight Room" }
            val roomId = generateRoomInviteCode()
            val roomRef = db.collection("rooms").document(roomId)
            docPath = roomRef.path

            val members = listOf(uid)
            val batch = db.batch()
            batch.set(
                roomRef,
                mapOf(
                    "ownerId" to uid,
                    "memberUids" to members,
                    "roomName" to safeRoomName,
                    "passcodeHash" to hashPasscode(passcode),
                    "ownerName" to safeOwnerName,
                    "partnerName" to "Your Love",
                    "ownerMood" to MoodStatus.MISSING.key,
                    "partnerMood" to MoodStatus.HAPPY.key,
                    "songTitle" to "Starlight Lullaby",
                    "songArtist" to "Paste a song to sync",
                    "songUrl" to "",
                    "songUpdatedBy" to safeOwnerName,
                    "lastThinkingCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )

            // Seed a warm first welcome note in chat
            val welcomeMsgRef = roomRef.collection("messages").document("welcome_note")
            batch.set(
                welcomeMsgRef,
                mapOf(
                    "senderId" to uid,
                    "senderName" to safeOwnerName,
                    "memberUids" to members,
                    "text" to "Welcome to our private midnight sky ✨ Share the room code to invite your person.",
                    "type" to MessageType.TEXT.key,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )

            // Seed the 3 interactive "Open When..." envelopes
            val defaultLetters = listOf(
                Triple(
                    "open_when_miss",
                    "Open when you miss me",
                    Triple(
                        "For quiet midnight hours",
                        "Look up at the same sky tonight — even from miles away, my favorite place is still right next to you. Close your eyes, take a slow breath, and know I'm sending you the warmest hug.",
                        LetterAccent.ROSE.key,
                    ),
                ),
                Triple(
                    "open_when_sleep",
                    "Open when you can't sleep",
                    Triple(
                        "When thoughts feel loud",
                        "Put your phone on dim, rest your head on the pillow, and count three tiny good things from today. I hope tonight wraps you in gentle dreams until morning light.",
                        LetterAccent.LAVENDER.key,
                    ),
                ),
                Triple(
                    "open_when_smile",
                    "Open when you need a smile",
                    Triple(
                        "A pocket full of starlight",
                        "Reminder: your laugh makes ordinary Tuesdays feel like magic. Whatever felt heavy today does not get to keep your peace — tap edit anytime to leave a secret note back.",
                        LetterAccent.AMBER.key,
                    ),
                ),
            )

            defaultLetters.forEach { (letterId, title, rest) ->
                val (subtitle, note, accent) = rest
                batch.set(
                    roomRef.collection("letters").document(letterId),
                    mapOf(
                        "title" to title,
                        "subtitle" to subtitle,
                        "note" to note,
                        "accent" to accent,
                        "updatedBy" to safeOwnerName,
                        "memberUids" to members,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }

            // Save active room on private user profile
            val userRef = db.collection("users").document(uid)
            batch.update(
                userRef,
                mapOf(
                    "activeRoomId" to roomId,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )

            batch.commit().await()
            Result.success(roomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinRoom(inviteCode: String, passcode: String, partnerName: String): Result<String> {
        val roomId = inviteCode.trim().uppercase()
        var docPath = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            require(roomId.length in 6..64 && roomId.matches(Regex("^[A-Za-z0-9_\\-]+$"))) {
                "Enter a valid 6-character room code."
            }
            require(passcode.length == 4 && passcode.all { it.isDigit() }) {
                "Passcode must be 4 digits."
            }

            val roomRef = db.collection("rooms").document(roomId)
            docPath = roomRef.path
            val snapshot = roomRef.get().await()
            if (!snapshot.exists()) {
                return Result.failure(IllegalArgumentException("No Secret Room found with code $roomId."))
            }
            val room = snapshot.toObject(
                SecretRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            ) ?: return Result.failure(IllegalStateException("Could not read room details."))

            if (room.passcodeHash != hashPasscode(passcode)) {
                return Result.failure(IllegalArgumentException("That 4-digit passcode didn't match."))
            }

            val safeName = sanitizeName(partnerName, "Partner")
            if (uid !in room.memberUids) {
                if (room.memberUids.size >= 2) {
                    return Result.failure(IllegalStateException("This Secret Room already has two partners."))
                }
                val newMembers = listOf(room.ownerId, uid)
                roomRef.update(
                    mapOf(
                        "memberUids" to newMembers,
                        "partnerName" to safeName,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            db.collection("users").document(uid).update(
                mapOf(
                    "activeRoomId" to roomId,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            Result.success(roomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun verifyRoomPasscode(roomId: String, passcode: String): Result<Boolean> {
        val path = "rooms/$roomId"
        return try {
            requireUserId()
            val snapshot = db.collection("rooms").document(roomId).get().await()
            val room = snapshot.toObject(
                SecretRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            ) ?: return Result.failure(IllegalStateException("Room not found."))
            Result.success(room.passcodeHash == hashPasscode(passcode))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    fun observeRoom(roomId: String): Flow<SecretRoom?> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomId"
        emitAll(
            db.collection("rooms").document(roomId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            SecretRoom::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (firestoreError != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(roomId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomId/messages"
        emitAll(
            db.collection("rooms").document(roomId)
                .collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { it.createdAt ?: com.google.firebase.Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (firestoreError != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeLetters(roomId: String): Flow<List<OpenWhenLetter>> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomId/letters"
        val orderMap = mapOf(
            "open_when_miss" to 0,
            "open_when_sleep" to 1,
            "open_when_smile" to 2,
        )
        emitAll(
            db.collection("rooms").document(roomId)
                .collection("letters")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        OpenWhenLetter::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { orderMap[it.id] ?: 99 }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (firestoreError != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun syncMemberUidsAfterPartnerJoin(room: SecretRoom): Result<Unit> {
        val path = "rooms/${room.id}"
        return try {
            val uid = requireUserId()
            if (room.memberUids.size < 2 || uid !in room.memberUids) return Result.success(Unit)
            val batch = db.batch()
            var hasChanges = false

            val messages = db.collection("rooms").document(room.id)
                .collection("messages")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
            messages.documents.forEach { doc ->
                val current = (doc.get("memberUids") as? List<*>)?.filterIsInstance<String>().orEmpty()
                if (current != room.memberUids) {
                    batch.update(doc.reference, mapOf("memberUids" to room.memberUids))
                    hasChanges = true
                }
            }

            val letters = db.collection("rooms").document(room.id)
                .collection("letters")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
            letters.documents.forEach { doc ->
                val current = (doc.get("memberUids") as? List<*>)?.filterIsInstance<String>().orEmpty()
                if (current != room.memberUids) {
                    batch.update(
                        doc.reference,
                        mapOf(
                            "memberUids" to room.memberUids,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                    hasChanges = true
                }
            }

            if (hasChanges) {
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        room: SecretRoom,
        senderName: String,
        text: String,
        type: MessageType = MessageType.TEXT,
        doodleData: String? = null,
    ): Result<Unit> {
        var docPath = "rooms/${room.id}/messages"
        return try {
            val uid = requireUserId()
            val cleanedText = text.trim().take(1000)
            if (type != MessageType.DOODLE && cleanedText.isEmpty()) {
                return Result.failure(IllegalArgumentException("Message cannot be empty."))
            }
            if (type == MessageType.DOODLE) {
                require(!doodleData.isNullOrBlank() && doodleData.length <= 300_000) {
                    "Drawing is empty or too large to send."
                }
            }

            val msgRef = db.collection("rooms").document(room.id)
                .collection("messages").document()
            docPath = msgRef.path

            val payload = mutableMapOf<String, Any>(
                "senderId" to uid,
                "senderName" to sanitizeName(senderName, "Me"),
                "memberUids" to room.memberUids,
                "text" to cleanedText,
                "type" to type.key,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            if (!doodleData.isNullOrBlank()) {
                payload["doodleData"] = doodleData
            }
            msgRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMood(room: SecretRoom, mood: MoodStatus): Result<Unit> {
        val docPath = "rooms/${room.id}"
        return try {
            val uid = requireUserId()
            val field = if (uid == room.ownerId) "ownerMood" else "partnerMood"
            db.collection("rooms").document(room.id).update(
                mapOf(
                    field to mood.key,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendThinkingOfYou(room: SecretRoom, senderName: String): Result<Unit> {
        val docPath = "rooms/${room.id}"
        return try {
            val uid = requireUserId()
            db.collection("rooms").document(room.id).update(
                mapOf(
                    "lastThinkingSenderId" to uid,
                    "lastThinkingSenderName" to sanitizeName(senderName, "Someone special"),
                    "lastThinkingCount" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTypingStatus(roomId: String, senderName: String, typing: Boolean): Result<Unit> {
        val docPath = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            db.collection("rooms").document(roomId).update(
                mapOf(
                    "typingUid" to if (typing) uid else "",
                    "typingName" to if (typing) sanitizeName(senderName, "Partner") else "",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSong(
        roomId: String,
        title: String,
        artist: String,
        url: String,
        updatedBy: String,
    ): Result<Unit> {
        val docPath = "rooms/$roomId"
        return try {
            requireUserId()
            val cleanTitle = title.trim().take(100)
            val cleanArtist = artist.trim().take(80)
            val cleanUrl = url.trim().take(300)
            if (cleanTitle.isEmpty() && cleanUrl.isEmpty()) {
                return Result.failure(IllegalArgumentException("Add a song title or link."))
            }
            if (cleanUrl.isNotEmpty() &&
                !cleanUrl.startsWith("https://", ignoreCase = true) &&
                !cleanUrl.startsWith("http://", ignoreCase = true)
            ) {
                return Result.failure(IllegalArgumentException("Song link must start with https://"))
            }
            db.collection("rooms").document(roomId).update(
                mapOf(
                    "songTitle" to cleanTitle.ifEmpty { "Shared Track" },
                    "songArtist" to cleanArtist.ifEmpty { "Now spinning" },
                    "songUrl" to cleanUrl,
                    "songUpdatedBy" to sanitizeName(updatedBy, "Partner"),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateLetterNote(roomId: String, letterId: String, note: String, updatedBy: String): Result<Unit> {
        val docPath = "rooms/$roomId/letters/$letterId"
        return try {
            requireUserId()
            db.collection("rooms").document(roomId)
                .collection("letters").document(letterId)
                .update(
                    mapOf(
                        "note" to note.trim().take(1500),
                        "updatedBy" to sanitizeName(updatedBy, "Partner"),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateRoomSettings(
        room: SecretRoom,
        roomName: String,
        myName: String,
        newPasscode: String?,
    ): Result<Unit> {
        val docPath = "rooms/${room.id}"
        return try {
            val uid = requireUserId()
            val nameKey = if (uid == room.ownerId) "ownerName" else "partnerName"
            val payload = mutableMapOf<String, Any>(
                "roomName" to roomName.trim().take(40).ifEmpty { "Our Midnight Room" },
                nameKey to sanitizeName(myName, "Me"),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!newPasscode.isNullOrBlank()) {
                require(newPasscode.length == 4 && newPasscode.all { it.isDigit() }) {
                    "New passcode must be 4 digits."
                }
                payload["passcodeHash"] = hashPasscode(newPasscode)
            }
            db.collection("rooms").document(room.id).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
