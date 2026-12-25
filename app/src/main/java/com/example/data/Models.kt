package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.MessageDigest

enum class MoodStatus(val key: String, val emoji: String, val label: String) {
    MISSING("missing", "\uD83D\uDCAD", "Missing you"),
    SLEEPY("sleepy", "\uD83C\uDF19", "Sleepy"),
    HAPPY("happy", "\u2728", "Happy"),
    MUSIC("music", "\uD83C\uDFA7", "Listening to music"),
    HUG("hug", "\uD83E\uDD17", "Need a hug");

    companion object {
        fun fromKey(raw: String?): MoodStatus =
            entries.firstOrNull { it.key == raw } ?: MISSING
    }
}

enum class MessageType(val key: String) {
    TEXT("text"),
    DOODLE("doodle"),
    QUESTION("question"),
    THINKING("thinking");

    companion object {
        fun fromKey(raw: String?): MessageType =
            entries.firstOrNull { it.key == raw } ?: TEXT
    }
}

enum class LetterAccent(val key: String) {
    ROSE("rose"),
    LAVENDER("lavender"),
    AMBER("amber");

    companion object {
        fun fromKey(raw: String?): LetterAccent =
            entries.firstOrNull { it.key == raw } ?: ROSE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val activeRoomId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SecretRoom(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val roomName: String = "Our Secret Room",
    val passcodeHash: String = "",
    val ownerName: String = "You",
    val partnerName: String = "Your Love",
    val ownerMood: String = MoodStatus.MISSING.key,
    val partnerMood: String = MoodStatus.HAPPY.key,
    val songTitle: String = "",
    val songArtist: String = "",
    val songUrl: String = "",
    val songUpdatedBy: String = "",
    val lastThinkingSenderId: String = "",
    val lastThinkingSenderName: String = "",
    val lastThinkingCount: Long = 0L,
    val typingUid: String = "",
    val typingName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val memberUids: List<String> = emptyList(),
    val text: String = "",
    val type: String = MessageType.TEXT.key,
    val doodleData: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class OpenWhenLetter(
    @DocumentId val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val note: String = "",
    val accent: String = LetterAccent.ROSE.key,
    val updatedBy: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class RoomTab(val label: String) {
    CHAT("Chat"),
    DOODLE("Doodle"),
    MOMENTS("Moments"),
}

fun hashPasscode(passcode: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(passcode.trim().toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}

fun generateRoomInviteCode(): String {
    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    return (1..6).map { chars.random() }.joinToString("")
}

private val heartTriggerRegex = Regex("[❤♥💕💖💗💓💘💝💞💟💌🥰😍😘💜💙🤍💗✨]+")

fun containsHeartOrSparkle(text: String): Boolean = heartTriggerRegex.containsMatchIn(text)
