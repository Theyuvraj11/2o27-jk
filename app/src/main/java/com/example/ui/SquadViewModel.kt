package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatMessage
import com.example.data.PreferencesManager
import com.example.data.SharedReel
import com.example.data.SquadConstants
import com.example.data.SquadMember
import com.example.data.SquadRepository
import com.example.data.TripConfig
import com.example.data.UiState
import com.example.data.extractFirestoreErrorMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MilestoneEvent(val tripDate: String, val daysLeft: Int)

class SquadViewModel(
    private val repository: SquadRepository,
    private val prefs: PreferencesManager,
    val currentUserId: String,
    val suggestedDisplayName: String,
) : ViewModel() {

    val currentMemberState: StateFlow<UiState<SquadMember?>> =
        repository.observeCurrentMember(currentUserId)
            .map<SquadMember?, UiState<SquadMember?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing profile", rootError)
                emit(UiState.Error(extractFirestoreErrorMessage(rootError, "Failed to load profile")))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    val membersState: StateFlow<UiState<List<SquadMember>>> =
        repository.observeMembers(currentUserId)
            .map<List<SquadMember>, UiState<List<SquadMember>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing squad members", rootError)
                emit(UiState.Error(extractFirestoreErrorMessage(rootError, "Failed to load squad")))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    val tripState: StateFlow<UiState<TripConfig?>> =
        repository.observeTripConfig(currentUserId)
            .map<TripConfig?, UiState<TripConfig?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing trip config", rootError)
                emit(UiState.Error(extractFirestoreErrorMessage(rootError, "Failed to load trip date")))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    val messagesState: StateFlow<UiState<List<ChatMessage>>> =
        repository.observeMessages(currentUserId)
            .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing messages", rootError)
                emit(UiState.Error(extractFirestoreErrorMessage(rootError, "Failed to load messages")))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    val reelsState: StateFlow<UiState<List<SharedReel>>> =
        repository.observeReels(currentUserId)
            .map<List<SharedReel>, UiState<List<SharedReel>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing reels", rootError)
                emit(UiState.Error(extractFirestoreErrorMessage(rootError, "Failed to load reels")))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    val snowEnabled: StateFlow<Boolean> = prefs.snowEnabled.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = true,
    )

    val notificationsEnabled: StateFlow<Boolean> = prefs.notificationsEnabled.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = false,
    )

    val tapBestScore: StateFlow<Int> = prefs.tapBestScore.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = 0,
    )

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private val _milestoneEvents = MutableSharedFlow<MilestoneEvent>(extraBufferCapacity = 4)
    val milestoneEvents: SharedFlow<MilestoneEvent> = _milestoneEvents.asSharedFlow()

    fun saveProfile(name: String, avatar: String, isNew: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveProfile(name, avatar, isNew)
            _isSaving.value = false
            result.onSuccess {
                _toastEvents.tryEmit(if (isNew) "Welcome to the squad!" else "Profile updated!")
                onDone()
            }.onFailure { err ->
                _toastEvents.tryEmit(extractFirestoreErrorMessage(err, "Could not save profile."))
            }
        }
    }

    fun saveTripDate(isoDate: String) {
        viewModelScope.launch {
            val exists = (tripState.value as? UiState.Success)?.data != null
            val result = repository.saveTripDate(isoDate, existingTripExists = exists)
            result.onSuccess {
                _toastEvents.tryEmit("Trip date saved for the whole squad!")
            }.onFailure { err ->
                _toastEvents.tryEmit(extractFirestoreErrorMessage(err, "Could not save trip date."))
            }
        }
    }

    fun sendMessage(member: SquadMember, text: String, onSent: () -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.sendMessage(member, text)
            result.onSuccess {
                onSent()
            }.onFailure { err ->
                _toastEvents.tryEmit(extractFirestoreErrorMessage(err, "Failed to send message."))
            }
        }
    }

    fun reactToMessage(message: ChatMessage, emoji: String) {
        viewModelScope.launch {
            val nextSize = if (message.reacts.containsKey(emoji)) message.reacts.size else message.reacts.size + 1
            val result = repository.reactToMessage(message.id, emoji, nextSize)
            result.onFailure { err ->
                _toastEvents.tryEmit(extractFirestoreErrorMessage(err, "Couldn't add reaction."))
            }
        }
    }

    fun deleteMessage(messageId: String) {
        viewModelScope.launch {
            val result = repository.deleteMessage(messageId)
            result.onFailure { err ->
                _toastEvents.tryEmit(extractFirestoreErrorMessage(err, "Couldn't delete message."))
            }
        }
    }

    fun addReel(member: SquadMember, title: String, link: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addReel(member, title, link)
            _isSaving.value = false
            result.onSuccess {
                _toastEvents.tryEmit("Reel added to the squad feed!")
                onDone()
            }.onFailure { err ->
                _toastEvents.tryEmit(extractFirestoreErrorMessage(err, "Could not add reel."))
            }
        }
    }

    fun deleteReel(reelId: String) {
        viewModelScope.launch {
            val result = repository.deleteReel(reelId)
            result.onSuccess {
                _toastEvents.tryEmit("Reel removed.")
            }.onFailure { err ->
                _toastEvents.tryEmit(extractFirestoreErrorMessage(err, "Could not remove reel."))
            }
        }
    }

    fun setSnowEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setSnowEnabled(enabled) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setNotificationsEnabled(enabled) }
    }

    fun recordTapScore(score: Int) {
        viewModelScope.launch { prefs.updateTapBestScore(score) }
    }

    fun checkMilestone(tripDate: String, daysLeft: Int) {
        if (daysLeft !in SquadConstants.MILESTONE_DAYS) return
        viewModelScope.launch {
            val key = "${tripDate}_$daysLeft"
            if (!prefs.hasMilestoneBeenSent(key)) {
                prefs.markMilestoneSent(key)
                _milestoneEvents.tryEmit(MilestoneEvent(tripDate, daysLeft))
            }
        }
    }

    fun showMessage(msg: String) {
        _toastEvents.tryEmit(msg)
    }

    private companion object {
        const val TAG = "SquadVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
