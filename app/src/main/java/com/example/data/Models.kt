package com.example.data

import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

object SquadConstants {
    val AVATARS = listOf("🐶", "🐱", "🦊", "🐼", "🐨", "🐸", "🐵", "🐯", "🦄", "🐙", "🐧", "🐻‍❄️")
    val ANIMAL_SET = listOf("🐶", "🐱", "🦊", "🐼", "🐸", "🐧")
    val QUICK_EMOJIS = listOf("😂", "🔥", "❤️", "🐶", "🏔️", "❄️", "🎉", "👍", "🐼", "🦊")
    val REACTION_QUICK_PICKS = listOf("😂", "❤️", "🔥", "👍")
    val MILESTONE_DAYS = listOf(7, 3, 1, 0)
    const val TRIP_DOC_ID = "main"
    const val MAX_NAME_LENGTH = 40
    const val MAX_MESSAGE_LENGTH = 500
    const val MAX_REEL_TITLE_LENGTH = 100
    const val MAX_REEL_LINK_LENGTH = 500
}

@Keep
@IgnoreExtraProperties
data class SquadMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val avatar: String = "🐶",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TripConfig(
    @DocumentId val id: String = "",
    val date: String = "",
    val title: String? = null,
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val uid: String = "",
    val name: String = "",
    val avatar: String = "🐶",
    val text: String = "",
    val reacts: Map<String, Long> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SharedReel(
    @DocumentId val id: String = "",
    val uid: String = "",
    val title: String = "",
    val link: String = "",
    val by: String = "",
    val avatar: String = "🐶",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?,
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun extractFirestoreErrorMessage(error: Throwable, fallback: String): String {
    val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    val raw = firestoreError?.message ?: error.message ?: return fallback
    return when {
        raw.contains("Quota exceeded", ignoreCase = true) ->
            "Daily database quota exceeded. Quota resets tomorrow."
        raw.contains("PERMISSION_DENIED", ignoreCase = true) ->
            "You don't have permission for this action."
        else -> raw
    }
}
