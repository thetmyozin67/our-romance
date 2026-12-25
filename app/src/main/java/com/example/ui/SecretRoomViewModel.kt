package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatMessage
import com.example.data.MessageType
import com.example.data.MoodStatus
import com.example.data.OpenWhenLetter
import com.example.data.RoomTab
import com.example.data.SecretRoom
import com.example.data.SecretRoomRepository
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.containsHeartOrSparkle
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RoomUiEvent(
    val heartBurst: Boolean = false,
    val thinkingBanner: String? = null,
    val toastMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class SecretRoomViewModel(
    private val repository: SecretRoomRepository,
    val currentUserId: String,
    private val googleDisplayName: String,
) : ViewModel() {

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _activeTab = MutableStateFlow(RoomTab.CHAT)
    val activeTab: StateFlow<RoomTab> = _activeTab.asStateFlow()

    private val _manualRoomId = MutableStateFlow<String?>(null)

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = MutableSharedFlow<RoomUiEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<RoomUiEvent> = _events.asSharedFlow()

    private var typingJob: Job? = null
    private var lastObservedThinkingCount: Long? = null
    private var lastObservedMessageIds: Set<String> = emptySet()
    private var lastSyncedMemberSignature: String = ""

    val profileState: StateFlow<UiState<UserProfile?>> = repository
        .observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing profile", root)
            emit(UiState.Error(root.message ?: "Unable to load profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val activeRoomId: StateFlow<String?> = combine(profileState, _manualRoomId) { state, manual ->
        manual ?: (state as? UiState.Success)?.data?.activeRoomId?.takeIf { it.isNotBlank() }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null,
    )

    val roomState: StateFlow<UiState<SecretRoom?>> = activeRoomId
        .flatMapLatest { roomId ->
            if (roomId.isNullOrBlank()) {
                flowOf<UiState<SecretRoom?>>(UiState.Success(null))
            } else {
                repository.observeRoom(roomId)
                    .map<SecretRoom?, UiState<SecretRoom?>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val root = firestoreError ?: error
                        Log.w(TAG, "Error observing room $roomId", root)
                        emit(UiState.Error(root.message ?: "Could not connect to room"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = combine(activeRoomId, isUnlocked) { id, unlocked ->
        if (unlocked && !id.isNullOrBlank()) id else null
    }.flatMapLatest { roomId ->
        if (roomId == null) {
            flowOf<UiState<List<ChatMessage>>>(UiState.Success(emptyList()))
        } else {
            repository.observeMessages(roomId)
                .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val root = firestoreError ?: error
                    Log.w(TAG, "Error observing messages", root)
                    emit(UiState.Error(root.message ?: "Unable to load chat"))
                }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
    )

    val lettersState: StateFlow<UiState<List<OpenWhenLetter>>> = combine(activeRoomId, isUnlocked) { id, unlocked ->
        if (unlocked && !id.isNullOrBlank()) id else null
    }.flatMapLatest { roomId ->
        if (roomId == null) {
            flowOf<UiState<List<OpenWhenLetter>>>(UiState.Success(emptyList()))
        } else {
            repository.observeLetters(roomId)
                .map<List<OpenWhenLetter>, UiState<List<OpenWhenLetter>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val root = firestoreError ?: error
                    Log.w(TAG, "Error observing letters", root)
                    emit(UiState.Error(root.message ?: "Unable to load letters"))
                }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
    )

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(defaultFirstName())
                .onFailure { _actionError.value = it.localizedMessage }
        }

        // Observe room Thinking of You pulses and partner join sync
        viewModelScope.launch {
            roomState
                .map { (it as? UiState.Success)?.data }
                .filterNotNull()
                .collect { room ->
                    val prevCount = lastObservedThinkingCount
                    lastObservedThinkingCount = room.lastThinkingCount
                    if (prevCount != null && room.lastThinkingCount > prevCount) {
                        val senderName = room.lastThinkingSenderName.ifBlank { "Your person" }
                        if (room.lastThinkingSenderId != currentUserId) {
                            _events.tryEmit(
                                RoomUiEvent(
                                    heartBurst = true,
                                    thinkingBanner = "$senderName is thinking of you",
                                )
                            )
                        }
                    }

                    // Owner propagates newly joined partner UID to older messages/letters
                    val memberSignature = "${room.id}:${room.memberUids.sorted().joinToString(",")}"
                    if (room.memberUids.size == 2 &&
                        currentUserId in room.memberUids &&
                        memberSignature != lastSyncedMemberSignature &&
                        currentUserId == room.ownerId
                    ) {
                        lastSyncedMemberSignature = memberSignature
                        repository.syncMemberUidsAfterPartnerJoin(room)
                    }
                }
        }

        // Trigger floating hearts when partner sends a message with heart/sparkle emojis
        viewModelScope.launch {
            messagesState
                .map { (it as? UiState.Success)?.data.orEmpty() }
                .collect { messages ->
                    val currentIds = messages.map { it.id }.toSet()
                    if (lastObservedMessageIds.isNotEmpty()) {
                        val newPartnerHearts = messages.any { msg ->
                            msg.id !in lastObservedMessageIds &&
                                msg.senderId != currentUserId &&
                                containsHeartOrSparkle(msg.text)
                        }
                        if (newPartnerHearts) {
                            _events.tryEmit(RoomUiEvent(heartBurst = true))
                        }
                    }
                    lastObservedMessageIds = currentIds
                }
        }
    }

    private fun defaultFirstName(): String {
        val cleaned = googleDisplayName.trim().substringBefore(" ")
        return cleaned.ifEmpty { "Dreamer" }.take(40)
    }

    fun myDisplayName(room: SecretRoom): String =
        if (currentUserId == room.ownerId) {
            room.ownerName.ifBlank { defaultFirstName() }
        } else {
            room.partnerName.ifBlank { defaultFirstName() }
        }

    fun partnerDisplayName(room: SecretRoom): String =
        if (currentUserId == room.ownerId) {
            room.partnerName.ifBlank { "Your Love" }
        } else {
            room.ownerName.ifBlank { "Your Love" }
        }

    fun myMood(room: SecretRoom): MoodStatus =
        MoodStatus.fromKey(if (currentUserId == room.ownerId) room.ownerMood else room.partnerMood)

    fun partnerMood(room: SecretRoom): MoodStatus =
        MoodStatus.fromKey(if (currentUserId == room.ownerId) room.partnerMood else room.ownerMood)

    fun selectTab(tab: RoomTab) {
        _activeTab.value = tab
    }

    fun clearError() {
        _actionError.value = null
    }

    fun lockRoom() {
        _isUnlocked.value = false
        _activeTab.value = RoomTab.CHAT
    }

    fun createNewRoom(passcode: String, myName: String, roomName: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            _actionError.value = null
            repository.createRoom(passcode, myName.ifBlank { defaultFirstName() }, roomName)
                .onSuccess { roomId ->
                    _manualRoomId.value = roomId
                    _isUnlocked.value = true
                    _isBusy.value = false
                    _events.tryEmit(
                        RoomUiEvent(
                            heartBurst = true,
                            toastMessage = "Room created! Share code $roomId with your person.",
                        )
                    )
                    onResult(true)
                }
                .onFailure { err ->
                    _isBusy.value = false
                    _actionError.value = err.localizedMessage ?: "Couldn't create your room."
                    onResult(false)
                }
        }
    }

    fun joinExistingRoom(inviteCode: String, passcode: String, myName: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            _actionError.value = null
            repository.joinRoom(inviteCode, passcode, myName.ifBlank { defaultFirstName() })
                .onSuccess { roomId ->
                    _manualRoomId.value = roomId
                    _isUnlocked.value = true
                    _isBusy.value = false
                    _events.tryEmit(
                        RoomUiEvent(
                            heartBurst = true,
                            toastMessage = "Joined Secret Room $roomId",
                        )
                    )
                    onResult(true)
                }
                .onFailure { err ->
                    _isBusy.value = false
                    _actionError.value = err.localizedMessage ?: "Couldn't join room."
                    onResult(false)
                }
        }
    }

    fun unlockWithPasscode(passcode: String, onResult: (Boolean) -> Unit) {
        val roomId = activeRoomId.value
        if (roomId.isNullOrBlank()) {
            _actionError.value = "Create or join a Secret Room first."
            onResult(false)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _actionError.value = null
            repository.verifyRoomPasscode(roomId, passcode)
                .onSuccess { matched ->
                    _isBusy.value = false
                    if (matched) {
                        _isUnlocked.value = true
                        onResult(true)
                    } else {
                        _actionError.value = "Wrong passcode — try again."
                        onResult(false)
                    }
                }
                .onFailure { err ->
                    _isBusy.value = false
                    _actionError.value = err.localizedMessage ?: "Couldn't verify passcode."
                    onResult(false)
                }
        }
    }

    fun sendChatMessage(room: SecretRoom, text: String, type: MessageType = MessageType.TEXT) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        if (containsHeartOrSparkle(trimmed)) {
            _events.tryEmit(RoomUiEvent(heartBurst = true))
        }
        onTypingChanged(room, "")
        viewModelScope.launch {
            repository.sendMessage(room, myDisplayName(room), trimmed, type)
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to send message." }
        }
    }

    fun sendDoodleToChat(room: SecretRoom, base64Png: String, caption: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.sendMessage(
                room = room,
                senderName = myDisplayName(room),
                text = caption.ifBlank { "Sent a midnight doodle" },
                type = MessageType.DOODLE,
                doodleData = base64Png,
            ).onSuccess {
                _isBusy.value = false
                _events.tryEmit(
                    RoomUiEvent(
                        heartBurst = true,
                        toastMessage = "Doodle sent to chat!",
                    )
                )
                _activeTab.value = RoomTab.CHAT
                onDone(true)
            }.onFailure { err ->
                _isBusy.value = false
                _actionError.value = err.localizedMessage ?: "Failed to send doodle."
                onDone(false)
            }
        }
    }

    fun updateMood(room: SecretRoom, mood: MoodStatus) {
        viewModelScope.launch {
            repository.updateMood(room, mood)
                .onFailure { _actionError.value = it.localizedMessage ?: "Couldn't update mood." }
        }
    }

    fun sendThinkingOfYou(room: SecretRoom) {
        _events.tryEmit(
            RoomUiEvent(
                heartBurst = true,
                thinkingBanner = "Sent a heartbeat to ${partnerDisplayName(room)}",
            )
        )
        viewModelScope.launch {
            repository.sendThinkingOfYou(room, myDisplayName(room))
                .onFailure { _actionError.value = it.localizedMessage ?: "Couldn't send heartbeat." }
        }
    }

    fun onTypingChanged(room: SecretRoom, text: String) {
        val currentlyTyping = text.isNotEmpty()
        typingJob?.cancel()
        if (!currentlyTyping) {
            if (room.typingUid == currentUserId) {
                viewModelScope.launch {
                    repository.updateTypingStatus(room.id, myDisplayName(room), false)
                }
            }
            return
        }
        typingJob = viewModelScope.launch {
            if (room.typingUid != currentUserId) {
                repository.updateTypingStatus(room.id, myDisplayName(room), true)
            }
            delay(2800L)
            repository.updateTypingStatus(room.id, myDisplayName(room), false)
        }
    }

    fun updateSong(room: SecretRoom, title: String, artist: String, url: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateSong(room.id, title, artist, url, myDisplayName(room))
                .onSuccess {
                    _isBusy.value = false
                    _events.tryEmit(RoomUiEvent(toastMessage = "Song synced for both of you"))
                }
                .onFailure { err ->
                    _isBusy.value = false
                    _actionError.value = err.localizedMessage ?: "Couldn't update song."
                }
        }
    }

    fun updateLetterNote(room: SecretRoom, letterId: String, note: String) {
        viewModelScope.launch {
            repository.updateLetterNote(room.id, letterId, note, myDisplayName(room))
                .onSuccess {
                    _events.tryEmit(
                        RoomUiEvent(
                            heartBurst = true,
                            toastMessage = "Letter saved safely",
                        )
                    )
                }
                .onFailure { err ->
                    _actionError.value = err.localizedMessage ?: "Couldn't save letter."
                }
        }
    }

    fun updateRoomSettings(room: SecretRoom, roomName: String, myName: String, newPasscode: String?) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateRoomSettings(room, roomName, myName, newPasscode)
                .onSuccess {
                    _isBusy.value = false
                    _events.tryEmit(RoomUiEvent(toastMessage = "Room updated"))
                }
                .onFailure { err ->
                    _isBusy.value = false
                    _actionError.value = err.localizedMessage ?: "Couldn't save settings."
                }
        }
    }

    private companion object {
        const val TAG = "SecretRoomVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
