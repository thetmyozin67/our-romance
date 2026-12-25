package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Logout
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
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SecretRoom
import com.example.ui.components.GlassCard
import com.example.ui.theme.MidnightDeep
import com.example.ui.theme.MoonlightText
import com.example.ui.theme.RosePrimary
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.StarDustMuted
import com.example.ui.theme.TwilightBorder
import com.example.ui.theme.TwilightBorderStrong
import com.example.ui.theme.TwilightSurface

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomSettingsSheet(
    room: SecretRoom,
    myName: String,
    onDismiss: () -> Unit,
    onSave: (roomName: String, myName: String, newPasscode: String?) -> Unit,
    onCopiedCode: () -> Unit,
    onLockRoom: () -> Unit,
    onSignOut: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var roomName by remember(room.roomName) { mutableStateOf(room.roomName) }
    var nickname by remember(myName) { mutableStateOf(myName) }
    var newPasscode by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = TwilightSurface,
        contentColor = MoonlightText,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Room Sanctuary",
                style = MaterialTheme.typography.headlineSmall,
                color = RoseSoft,
            )

            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = RosePrimary.copy(alpha = 0.45f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "PARTNER INVITE CODE",
                            style = MaterialTheme.typography.labelSmall,
                            color = StarDustMuted,
                        )
                        Text(
                            text = room.id,
                            style = MaterialTheme.typography.titleLarge.copy(
                                letterSpacing = 3.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = RoseSoft,
                        )
                    }
                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(room.id))
                            onCopiedCode()
                        },
                        modifier = Modifier.testTag("copy_invite_code_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = "Copy invite code",
                            tint = RosePrimary,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = roomName,
                onValueChange = { if (it.length <= 40) roomName = it },
                label = { Text("Room title") },
                singleLine = true,
                colors = settingsFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = nickname,
                onValueChange = { if (it.length <= 40) nickname = it },
                label = { Text("Your nickname") },
                singleLine = true,
                colors = settingsFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = newPasscode,
                onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) newPasscode = it },
                label = { Text("New 4-digit passcode (optional)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                colors = settingsFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = {
                    val code = newPasscode.takeIf { it.length == 4 }
                    onSave(roomName, nickname, code)
                    onDismiss()
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RosePrimary,
                    contentColor = MidnightDeep,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_room_settings_button"),
            ) {
                Text("Save Changes", fontWeight = FontWeight.SemiBold)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onLockRoom()
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, TwilightBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = RoseSoft,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Lock", color = RoseSoft)
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onSignOut()
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, TwilightBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Logout,
                        contentDescription = null,
                        tint = StarDustMuted,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Sign Out", color = StarDustMuted)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun settingsFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = RosePrimary,
    unfocusedBorderColor = TwilightBorderStrong,
    focusedLabelColor = RoseSoft,
    unfocusedLabelColor = StarDustMuted,
    focusedTextColor = MoonlightText,
    unfocusedTextColor = MoonlightText,
    cursorColor = RosePrimary,
)
