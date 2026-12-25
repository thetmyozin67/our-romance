package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.ChatMessage
import com.example.data.MessageType
import com.example.data.MoodStatus
import com.example.data.QuestionCards
import com.example.data.SecretRoom
import com.example.ui.components.GlassCard
import com.example.ui.theme.LavenderContainer
import com.example.ui.theme.LavenderSecondary
import com.example.ui.theme.MidnightDeep
import com.example.ui.theme.MoonlightText
import com.example.ui.theme.RoseBubble
import com.example.ui.theme.RosePrimary
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.StarDustMuted
import com.example.ui.theme.StarlightGold
import com.example.ui.theme.TwilightBorder
import com.example.ui.theme.TwilightBorderStrong
import com.example.ui.theme.TwilightGlass
import com.example.ui.theme.TwilightSurface
import com.example.ui.theme.TwilightSurfaceElevated
import com.example.util.DoodleEncoder
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    room: SecretRoom,
    currentUserId: String,
    myName: String,
    partnerName: String,
    myMood: MoodStatus,
    partnerMood: MoodStatus,
    messages: List<ChatMessage>,
    onSendMessage: (String, MessageType) -> Unit,
    onMoodChange: (MoodStatus) -> Unit,
    onThinkingOfYou: () -> Unit,
    onTypingChanged: (String) -> Unit,
    onLockRoom: () -> Unit,
    onOpenSettings: () -> Unit,
    isImeVisible: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var draft by remember { mutableStateOf("") }
    var showMoodPicker by remember { mutableStateOf(false) }
    var showQuestionSheet by remember { mutableStateOf(false) }
    var questionIndex by remember { mutableIntStateOf((0 until QuestionCards.prompts.size).random()) }
    var fullScreenDoodle by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, isImeVisible) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val partnerIsTyping = room.typingUid.isNotBlank() && room.typingUid != currentUserId

    Column(modifier = modifier.fillMaxSize()) {
        // Compact shared glass header with live partner moods
        SharedMoodHeader(
            roomName = room.roomName,
            inviteCode = room.id,
            myName = myName,
            partnerName = partnerName,
            myMood = myMood,
            partnerMood = partnerMood,
            partnerConnected = room.memberUids.size >= 2,
            onMyMoodClick = { showMoodPicker = true },
            onLockClick = onLockRoom,
            onSettingsClick = onOpenSettings,
        )

        // Messages area with floating Thinking of You heart button
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (messages.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Send the first whisper under the stars...",
                        style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                        color = StarDustMuted,
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 10.dp,
                        bottom = if (isImeVisible) 14.dp else 84.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(messages, key = { it.id }) { msg ->
                        MessageBubble(
                            message = msg,
                            isMine = msg.senderId == currentUserId,
                            onOpenDoodle = { fullScreenDoodle = it },
                        )
                    }
                    item(key = "typing_slot") {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = partnerIsTyping,
                            enter = fadeIn(),
                            exit = fadeOut(),
                        ) {
                            TypingIndicatorPill(name = room.typingName.ifBlank { partnerName })
                        }
                    }
                }
            }

            // Prominent floating "Thinking of You" heart pulse button (hidden while typing)
            androidx.compose.animation.AnimatedVisibility(
                visible = !isImeVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 14.dp),
            ) {
                ThinkingOfYouButton(onClick = onThinkingOfYou)
            }
        }

        // Cozy chat input bar with Question Card button
        Surface(
            color = Color(0xF0141A33),
            border = BorderStroke(1.dp, TwilightBorderStrong.copy(alpha = 0.7f)),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IconButton(
                    onClick = {
                        questionIndex = (0 until QuestionCards.prompts.size).random()
                        showQuestionSheet = true
                    },
                    modifier = Modifier.testTag("question_card_button"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(LavenderContainer)
                            .border(1.dp, LavenderSecondary.copy(alpha = 0.4f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "Question Card",
                            tint = LavenderSecondary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }

                OutlinedTextField(
                    value = draft,
                    onValueChange = { value ->
                        if (value.length <= 1000) {
                            draft = value
                            onTypingChanged(value)
                        }
                    },
                    placeholder = {
                        Text(
                            "Write something sweet...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = StarDustMuted.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = false,
                    maxLines = 4,
                    shape = RoundedCornerShape(22.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RosePrimary.copy(alpha = 0.7f),
                        unfocusedBorderColor = TwilightBorder,
                        focusedTextColor = MoonlightText,
                        unfocusedTextColor = MoonlightText,
                        cursorColor = RosePrimary,
                        focusedContainerColor = Color(0x66111834),
                        unfocusedContainerColor = Color(0x55111834),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input"),
                )

                IconButton(
                    onClick = {
                        val toSend = draft.trim()
                        if (toSend.isNotEmpty()) {
                            onSendMessage(toSend, MessageType.TEXT)
                            draft = ""
                        }
                    },
                    enabled = draft.isNotBlank(),
                    modifier = Modifier.testTag("chat_send_button"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                if (draft.isNotBlank()) RosePrimary else TwilightSurfaceElevated
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send message",
                            tint = if (draft.isNotBlank()) MidnightDeep else StarDustMuted,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        }
    }

    // Mood Picker Bottom Sheet
    if (showMoodPicker) {
        ModalBottomSheet(
            onDismissRequest = { showMoodPicker = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = TwilightSurface,
            contentColor = MoonlightText,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "How are you feeling?",
                    style = MaterialTheme.typography.headlineSmall,
                    color = RoseSoft,
                )
                MoodStatus.entries.forEach { mood ->
                    val selected = mood == myMood
                    Surface(
                        onClick = {
                            onMoodChange(mood)
                            showMoodPicker = false
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) RoseBubble else TwilightSurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (selected) RosePrimary else TwilightBorder,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mood_option_${mood.key}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(text = mood.emoji, fontSize = 22.sp)
                            Text(
                                text = mood.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) RoseSoft else MoonlightText,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Question Card Bottom Sheet
    if (showQuestionSheet) {
        val currentQuestion = QuestionCards.prompts[questionIndex % QuestionCards.prompts.size]
        ModalBottomSheet(
            onDismissRequest = { showQuestionSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = TwilightSurface,
            contentColor = MoonlightText,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = StarlightGold,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Midnight Question Card",
                        style = MaterialTheme.typography.headlineSmall,
                        color = RoseSoft,
                    )
                }

                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = LavenderSecondary.copy(alpha = 0.5f),
                    containerColor = Color(0xFF1D1B3B),
                ) {
                    Text(
                        text = currentQuestion,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 21.sp,
                            lineHeight = 29.sp,
                        ),
                        color = MoonlightText,
                        modifier = Modifier.padding(24.dp),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            questionIndex = (questionIndex + 1 + (0..3).random()) % QuestionCards.prompts.size
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, TwilightBorderStrong),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("shuffle_question_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shuffle,
                            contentDescription = null,
                            tint = RoseSoft,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Shuffle", color = RoseSoft)
                    }
                    Button(
                        onClick = {
                            onSendMessage(currentQuestion, MessageType.QUESTION)
                            showQuestionSheet = false
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RosePrimary,
                            contentColor = MidnightDeep,
                        ),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("send_question_button"),
                    ) {
                        Text("Send to Chat", fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Full-screen Doodle viewer dialog
    if (fullScreenDoodle != null) {
        val bitmap = remember(fullScreenDoodle) {
            DoodleEncoder.decodeBase64ToBitmap(fullScreenDoodle.orEmpty())
        }
        Dialog(onDismissRequest = { fullScreenDoodle = null }) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = TwilightBorderStrong,
            ) {
                Box(modifier = Modifier.padding(12.dp)) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "Full doodle",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp)),
                        )
                    }
                    IconButton(
                        onClick = { fullScreenDoodle = null },
                        modifier = Modifier.align(Alignment.TopEnd),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close preview",
                            tint = RoseSoft,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SharedMoodHeader(
    roomName: String,
    inviteCode: String,
    myName: String,
    partnerName: String,
    myMood: MoodStatus,
    partnerMood: MoodStatus,
    partnerConnected: Boolean,
    onMyMoodClick: () -> Unit,
    onLockClick: () -> Unit,
    onSettingsClick: () -> Unit,
) {
    Surface(
        color = TwilightGlass,
        border = BorderStroke(1.dp, TwilightBorder),
        shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = roomName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = RoseSoft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (partnerConnected) "Just the two of you" else "Code: $inviteCode",
                        style = MaterialTheme.typography.bodySmall,
                        color = StarDustMuted,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onLockClick,
                        modifier = Modifier.testTag("header_lock_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = "Lock room",
                            tint = StarDustMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onSettingsClick,
                        modifier = Modifier.testTag("header_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Room settings",
                            tint = StarDustMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // Both partners' live moods
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MoodPill(
                    label = myName,
                    mood = myMood,
                    isEditable = true,
                    onClick = onMyMoodClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("my_mood_pill"),
                )
                MoodPill(
                    label = partnerName,
                    mood = partnerMood,
                    isEditable = false,
                    onClick = null,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MoodPill(
    label: String,
    mood: MoodStatus,
    isEditable: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isEditable) Color(0x663A1E35) else Color(0x66182246),
        border = BorderStroke(1.dp, if (isEditable) RosePrimary.copy(alpha = 0.45f) else TwilightBorder),
        modifier = modifier
            .height(48.dp)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text = mood.emoji, fontSize = 18.sp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isEditable) "$label (you)" else label,
                    style = MaterialTheme.typography.labelSmall,
                    color = RoseSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = mood.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = StarDustMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    onOpenDoodle: (String) -> Unit,
) {
    val timeText = remember(message.createdAt) {
        val date = (message.createdAt ?: Timestamp.now()).toDate()
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
    }
    val type = MessageType.fromKey(message.type)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
    ) {
        val bubbleShape = RoundedCornerShape(
            topStart = 20.dp,
            topEnd = 20.dp,
            bottomStart = if (isMine) 20.dp else 6.dp,
            bottomEnd = if (isMine) 6.dp else 20.dp,
        )

        val bgBrush = when {
            type == MessageType.QUESTION -> Brush.linearGradient(
                listOf(Color(0xFF28214A), Color(0xFF39234A))
            )
            isMine -> Brush.linearGradient(
                listOf(RoseBubble, Color(0xFF53244A))
            )
            else -> Brush.linearGradient(
                listOf(Color(0xDD182246), Color(0xDD131B38))
            )
        }

        val borderColor = when {
            type == MessageType.QUESTION -> LavenderSecondary.copy(alpha = 0.5f)
            isMine -> RosePrimary.copy(alpha = 0.35f)
            else -> TwilightBorder
        }

        Box(
            modifier = Modifier
                .widthIn(max = 290.dp)
                .clip(bubbleShape)
                .background(bgBrush)
                .border(1.dp, borderColor, bubbleShape),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (!isMine) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelSmall,
                        color = RosePrimary,
                    )
                }

                if (type == MessageType.QUESTION) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = StarlightGold,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Question Card",
                            style = MaterialTheme.typography.labelSmall,
                            color = StarlightGold,
                        )
                    }
                }

                if (type == MessageType.DOODLE && message.doodleData.isNotBlank()) {
                    val bitmap = remember(message.doodleData) {
                        DoodleEncoder.decodeBase64ToBitmap(message.doodleData)
                    }
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "Shared doodle from ${message.senderName}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onOpenDoodle(message.doodleData) },
                        )
                    }
                }

                if (message.text.isNotBlank()) {
                    Text(
                        text = message.text,
                        style = if (type == MessageType.QUESTION) {
                            MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic)
                        } else {
                            MaterialTheme.typography.bodyLarge
                        },
                        color = MoonlightText,
                    )
                }
            }
        }

        Text(
            text = timeText,
            style = MaterialTheme.typography.labelSmall,
            color = StarDustMuted.copy(alpha = 0.65f),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun TypingIndicatorPill(name: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = TwilightGlass,
        border = BorderStroke(1.dp, TwilightBorder),
    ) {
        Text(
            text = "$name is typing...",
            style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
            color = RoseSoft,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun ThinkingOfYouButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "heartbeat")
    val pulse by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_scale",
    )

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color(0xEE351735),
        border = BorderStroke(1.5.dp, RosePrimary.copy(alpha = 0.8f)),
        shadowElevation = 10.dp,
        modifier = modifier
            .scale(pulse)
            .testTag("thinking_of_you_button"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Favorite,
                contentDescription = "Thinking of you",
                tint = RosePrimary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = "Thinking of You",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = RoseSoft,
            )
        }
    }
}
