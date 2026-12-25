package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.GlassCard
import com.example.ui.components.NightSkyBackdrop
import com.example.ui.theme.MoonlightText
import com.example.ui.theme.RosePrimary
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.StarDustMuted
import com.example.ui.theme.TwilightBorder
import com.example.ui.theme.TwilightBorderStrong
import com.example.ui.theme.TwilightSurfaceElevated
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class LockMode { UNLOCK, CREATE, JOIN }

@Composable
fun PasscodeLockScreen(
    hasExistingRoom: Boolean,
    defaultName: String,
    isBusy: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onUnlock: (String, (Boolean) -> Unit) -> Unit,
    onCreateRoom: (passcode: String, myName: String, roomName: String, (Boolean) -> Unit) -> Unit,
    onJoinRoom: (inviteCode: String, passcode: String, myName: String, (Boolean) -> Unit) -> Unit,
    onSignOut: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var mode by remember(hasExistingRoom) {
        mutableStateOf(if (hasExistingRoom) LockMode.UNLOCK else LockMode.CREATE)
    }
    var passcode by remember { mutableStateOf("") }
    var myName by remember(defaultName) { mutableStateOf(defaultName) }
    var roomName by remember { mutableStateOf("Our Midnight Room") }
    var inviteCode by remember { mutableStateOf("") }
    var unlockVisualSuccess by remember { mutableStateOf(false) }

    val shakeOffset = remember { Animatable(0f) }

    fun triggerShake() {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
            listOf(-18f, 18f, -12f, 12f, -6f, 0f).forEach { target ->
                shakeOffset.animateTo(target, tween(45))
            }
        }
    }

    LaunchedEffect(passcode, mode) {
        if (passcode.length == 4 && !isBusy && !unlockVisualSuccess) {
            onClearError()
            when (mode) {
                LockMode.UNLOCK -> onUnlock(passcode) { ok ->
                    if (ok) {
                        unlockVisualSuccess = true
                    } else {
                        passcode = ""
                        triggerShake()
                    }
                }
                LockMode.CREATE -> onCreateRoom(passcode, myName, roomName) { ok ->
                    if (ok) {
                        unlockVisualSuccess = true
                    } else {
                        passcode = ""
                        triggerShake()
                    }
                }
                LockMode.JOIN -> {
                    if (inviteCode.trim().length < 6) {
                        triggerShake()
                        passcode = ""
                    } else {
                        onJoinRoom(inviteCode, passcode, myName) { ok ->
                            if (ok) {
                                unlockVisualSuccess = true
                            } else {
                                passcode = ""
                                triggerShake()
                            }
                        }
                    }
                }
            }
        }
    }

    val lockScale by animateFloatAsState(
        targetValue = if (unlockVisualSuccess) 1.22f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "lock_scale",
    )
    val lockLift by animateDpAsState(
        targetValue = if (unlockVisualSuccess) (-6).dp else 0.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "lock_lift",
    )

    NightSkyBackdrop(scrimAlpha = 0.52f) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
        ) {
            IconButton(
                onClick = onSignOut,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .testTag("lock_sign_out_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Logout,
                    contentDescription = "Sign out",
                    tint = StarDustMuted,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 380.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    // Animated Lock Icon
                    Box(
                        modifier = Modifier
                            .offset(y = lockLift)
                            .scale(lockScale)
                            .size(74.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(RosePrimary.copy(alpha = 0.30f), Color(0x661C2447))
                                )
                            )
                            .border(1.5.dp, RosePrimary.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedContent(targetState = unlockVisualSuccess, label = "lock_icon") { open ->
                            Icon(
                                imageVector = if (open) Icons.Filled.LockOpen else Icons.Filled.Lock,
                                contentDescription = if (open) "Unlocked" else "Locked",
                                tint = RoseSoft,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                    }

                    // Mode titles
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = when (mode) {
                                LockMode.UNLOCK -> "Secret Room"
                                LockMode.CREATE -> "Create Your Room"
                                LockMode.JOIN -> "Join a Partner"
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = RoseSoft,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = when (mode) {
                                LockMode.UNLOCK -> "Enter your 4-digit passcode to step inside"
                                LockMode.CREATE -> "Pick a private 4-digit passcode to lock your space"
                                LockMode.JOIN -> "Enter your room invite code & 4-digit passcode"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = StarDustMuted,
                            textAlign = TextAlign.Center,
                        )
                    }

                    // Optional compact form for Create / Join
                    if (mode == LockMode.CREATE || mode == LockMode.JOIN) {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = TwilightBorder,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedTextField(
                                    value = myName,
                                    onValueChange = { if (it.length <= 40) myName = it },
                                    label = { Text("Your nickname") },
                                    singleLine = true,
                                    colors = nightFieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("lock_name_input"),
                                )
                                if (mode == LockMode.CREATE) {
                                    OutlinedTextField(
                                        value = roomName,
                                        onValueChange = { if (it.length <= 40) roomName = it },
                                        label = { Text("Room title") },
                                        singleLine = true,
                                        colors = nightFieldColors(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("lock_room_name_input"),
                                    )
                                } else {
                                    OutlinedTextField(
                                        value = inviteCode,
                                        onValueChange = {
                                            if (it.length <= 6) inviteCode = it.uppercase()
                                        },
                                        label = { Text("6-char room code") },
                                        singleLine = true,
                                        colors = nightFieldColors(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("lock_invite_code_input"),
                                    )
                                }
                            }
                        }
                    }

                    // 4 glowing passcode dots
                    Row(
                        modifier = Modifier
                            .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(4) { idx ->
                            val filled = idx < passcode.length
                            val dotScale by animateFloatAsState(
                                targetValue = if (filled) 1.25f else 1f,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                label = "dot_$idx",
                            )
                            Box(
                                modifier = Modifier
                                    .scale(dotScale)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (filled) RosePrimary else Color.Transparent
                                    )
                                    .border(
                                        width = 1.5.dp,
                                        color = if (filled) RoseSoft else StarDustMuted.copy(alpha = 0.6f),
                                        shape = CircleShape,
                                    ),
                            )
                        }
                    }

                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = RosePrimary,
                            strokeWidth = 2.dp,
                        )
                    } else if (!errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                        )
                    } else if (mode == LockMode.JOIN && inviteCode.trim().length < 6) {
                        Text(
                            text = "Type the 6-character code first, then tap the passcode",
                            style = MaterialTheme.typography.bodySmall,
                            color = StarDustMuted,
                            textAlign = TextAlign.Center,
                        )
                    } else {
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    // Sleek glass numeric keypad
                    PasscodeKeypad(
                        onDigit = { digit ->
                            if (passcode.length < 4 && !isBusy) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                passcode += digit
                            }
                        },
                        onBackspace = {
                            if (passcode.isNotEmpty() && !isBusy) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                passcode = passcode.dropLast(1)
                            }
                        },
                    )

                    // Switch mode links
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (hasExistingRoom && mode != LockMode.UNLOCK) {
                            TextButton(onClick = { passcode = ""; onClearError(); mode = LockMode.UNLOCK }) {
                                Text("Unlock Room", color = RosePrimary)
                            }
                        }
                        if (mode != LockMode.JOIN) {
                            TextButton(
                                onClick = { passcode = ""; onClearError(); mode = LockMode.JOIN },
                                modifier = Modifier.testTag("switch_to_join_button"),
                            ) {
                                Text("Have an invite code?", color = RoseSoft)
                            }
                        }
                        if (mode != LockMode.CREATE) {
                            TextButton(
                                onClick = { passcode = ""; onClearError(); mode = LockMode.CREATE },
                                modifier = Modifier.testTag("switch_to_create_button"),
                            ) {
                                Text("Create new room", color = StarDustMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PasscodeKeypad(
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("", "0", "back"),
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                row.forEach { key ->
                    when (key) {
                        "" -> Spacer(modifier = Modifier.size(68.dp))
                        "back" -> Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onBackspace)
                                .testTag("keypad_backspace"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = "Delete digit",
                                tint = StarDustMuted,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        else -> Surface(
                            onClick = { onDigit(key) },
                            shape = CircleShape,
                            color = TwilightSurfaceElevated.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, TwilightBorderStrong.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .size(68.dp)
                                .testTag("keypad_digit_$key"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = key,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = MoonlightText,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun nightFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = RosePrimary,
    unfocusedBorderColor = TwilightBorderStrong,
    focusedLabelColor = RoseSoft,
    unfocusedLabelColor = StarDustMuted,
    focusedTextColor = MoonlightText,
    unfocusedTextColor = MoonlightText,
    cursorColor = RosePrimary,
    focusedContainerColor = Color(0x55141C3A),
    unfocusedContainerColor = Color(0x33141C3A),
)
