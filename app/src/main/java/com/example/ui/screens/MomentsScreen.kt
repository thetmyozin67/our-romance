package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.outlined.Drafts
import androidx.compose.material.icons.outlined.OpenInNew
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.LetterAccent
import com.example.data.OpenWhenLetter
import com.example.data.SecretRoom
import com.example.ui.components.GlassCard
import com.example.ui.theme.LavenderSecondary
import com.example.ui.theme.MidnightDeep
import com.example.ui.theme.MoonlightText
import com.example.ui.theme.RosePrimary
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.StarDustMuted
import com.example.ui.theme.StarlightGold
import com.example.ui.theme.TwilightBorder
import com.example.ui.theme.TwilightBorderStrong
import com.example.ui.theme.TwilightSurface
import com.example.ui.theme.TwilightSurfaceElevated

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MomentsScreen(
    room: SecretRoom,
    letters: List<OpenWhenLetter>,
    onUpdateSong: (title: String, artist: String, url: String) -> Unit,
    onUpdateLetterNote: (letterId: String, note: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showSongSheet by remember { mutableStateOf(false) }
    var editingLetter by remember { mutableStateOf<OpenWhenLetter?>(null) }
    val openStates = remember { mutableStateMapOf<String, Boolean>() }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Sweet Moments",
                    style = MaterialTheme.typography.headlineMedium,
                    color = RoseSoft,
                )
                Text(
                    text = "Shared soundtrack & sealed letters waiting for you",
                    style = MaterialTheme.typography.bodySmall,
                    color = StarDustMuted,
                )
            }
        }

        // Currently Listening Shared Music Card
        item {
            CurrentlyListeningCard(
                room = room,
                onEditClick = { showSongSheet = true },
                onOpenLink = { url ->
                    if (url.startsWith("https://", true) || url.startsWith("http://", true)) {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    }
                },
            )
        }

        item {
            Row(
                modifier = Modifier.padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.MailOutline,
                    contentDescription = null,
                    tint = RosePrimary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Open When...",
                    style = MaterialTheme.typography.headlineSmall,
                    color = RoseSoft,
                )
            }
        }

        // 3 Interactive Envelope Cards
        items(letters, key = { it.id }) { letter ->
            val isOpen = openStates[letter.id] == true
            OpenWhenEnvelopeCard(
                letter = letter,
                isOpen = isOpen,
                onToggleOpen = { openStates[letter.id] = !isOpen },
                onEditClick = { editingLetter = letter },
            )
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    // Edit Song Sheet
    if (showSongSheet) {
        var title by remember(room.songTitle) { mutableStateOf(room.songTitle) }
        var artist by remember(room.songArtist) { mutableStateOf(room.songArtist) }
        var url by remember(room.songUrl) { mutableStateOf(room.songUrl) }

        ModalBottomSheet(
            onDismissRequest = { showSongSheet = false },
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
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Sync what you're listening to",
                    style = MaterialTheme.typography.headlineSmall,
                    color = RoseSoft,
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 100) title = it },
                    label = { Text("Song title") },
                    singleLine = true,
                    colors = momentsFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("song_title_input"),
                )
                OutlinedTextField(
                    value = artist,
                    onValueChange = { if (it.length <= 80) artist = it },
                    label = { Text("Artist") },
                    singleLine = true,
                    colors = momentsFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("song_artist_input"),
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { if (it.length <= 300) url = it },
                    label = { Text("Spotify or YouTube link (optional)") },
                    singleLine = true,
                    colors = momentsFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("song_url_input"),
                )
                Button(
                    onClick = {
                        onUpdateSong(title, artist, url)
                        showSongSheet = false
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RosePrimary,
                        contentColor = MidnightDeep,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_song_button"),
                ) {
                    Text("Sync Song", fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Edit Open When Letter Note Sheet
    val targetLetter = editingLetter
    if (targetLetter != null) {
        var noteText by remember(targetLetter.id, targetLetter.note) { mutableStateOf(targetLetter.note) }
        ModalBottomSheet(
            onDismissRequest = { editingLetter = null },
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
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = targetLetter.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = RoseSoft,
                )
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { if (it.length <= 1500) noteText = it },
                    label = { Text("Your secret letter") },
                    minLines = 5,
                    maxLines = 8,
                    colors = momentsFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("letter_note_input"),
                )
                Button(
                    onClick = {
                        onUpdateLetterNote(targetLetter.id, noteText)
                        editingLetter = null
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RosePrimary,
                        contentColor = MidnightDeep,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_letter_button"),
                ) {
                    Text("Seal & Save Letter", fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun CurrentlyListeningCard(
    room: SecretRoom,
    onEditClick: () -> Unit,
    onOpenLink: (String) -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_song_art_1798202063331)
    } else {
        null
    }

    val eq = rememberInfiniteTransition(label = "eq_bars")
    val bar1 by eq.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bar1",
    )
    val bar2 by eq.animateFloat(
        initialValue = 0.85f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(430, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bar2",
    )
    val bar3 by eq.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(tween(610, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bar3",
    )

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = RosePrimary.copy(alpha = 0.45f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(Color(0x443A1E35), Color(0x33182246))
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.MusicNote,
                        contentDescription = null,
                        tint = RosePrimary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "CURRENTLY LISTENING",
                        style = MaterialTheme.typography.labelSmall,
                        color = RoseSoft,
                    )
                }

                // Subtle visualizer bars
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.height(14.dp),
                ) {
                    listOf(bar1, bar2, bar3).forEach { fraction ->
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height((14f * fraction).dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(RosePrimary),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                AsyncImage(
                    model = R.drawable.img_song_art_1798202063331,
                    contentDescription = "Synced track artwork",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, TwilightBorderStrong, RoundedCornerShape(16.dp)),
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = room.songTitle.ifBlank { "Pick our midnight song" },
                        style = MaterialTheme.typography.titleLarge,
                        color = MoonlightText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = room.songArtist.ifBlank { "Tap edit to paste a song or link" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = StarDustMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (room.songUpdatedBy.isNotBlank()) {
                        Text(
                            text = "Vibed by ${room.songUpdatedBy}",
                            style = MaterialTheme.typography.labelSmall,
                            color = RosePrimary,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onEditClick,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, TwilightBorderStrong),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("edit_song_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        tint = RoseSoft,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Change Song", color = RoseSoft)
                }

                if (room.songUrl.isNotBlank()) {
                    Button(
                        onClick = { onOpenLink(room.songUrl) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RosePrimary,
                            contentColor = MidnightDeep,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_song_link_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Listen")
                    }
                }
            }
        }
    }
}

@Composable
private fun OpenWhenEnvelopeCard(
    letter: OpenWhenLetter,
    isOpen: Boolean,
    onToggleOpen: () -> Unit,
    onEditClick: () -> Unit,
) {
    val accentColor = when (LetterAccent.fromKey(letter.accent)) {
        LetterAccent.ROSE -> RosePrimary
        LetterAccent.LAVENDER -> LavenderSecondary
        LetterAccent.AMBER -> StarlightGold
    }

    val flipRotation by animateFloatAsState(
        targetValue = if (isOpen) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow),
        label = "envelope_flip",
    )
    val density = LocalDensity.current.density

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = TwilightSurfaceElevated.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                rotationY = if (flipRotation <= 90f) flipRotation else 180f - flipRotation
                cameraDistance = 12f * density
            }
            .clickable(onClick = onToggleOpen)
            .testTag("envelope_card_${letter.id}"),
    ) {
        AnimatedContent(targetState = flipRotation > 90f, label = "envelope_face") { showBack ->
            if (!showBack) {
                // Sealed envelope front
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(accentColor.copy(alpha = 0.14f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 18.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Wax heart seal
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.22f))
                            .border(1.5.dp, accentColor, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = "Wax seal",
                            tint = accentColor,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = letter.title,
                            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 18.sp),
                            color = MoonlightText,
                        )
                        Text(
                            text = letter.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = StarDustMuted,
                        )
                    }
                    Text(
                        text = "Tap to open",
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                    )
                }
            } else {
                // Opened letter note
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Drafts,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = letter.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = accentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = onEditClick,
                            modifier = Modifier.testTag("edit_letter_${letter.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Edit letter",
                                tint = RoseSoft,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }

                    Text(
                        text = letter.note.ifBlank { "Tap edit to write something sweet here." },
                        style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                        color = MoonlightText,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (letter.updatedBy.isNotBlank()) "Written by ${letter.updatedBy}" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = StarDustMuted,
                        )
                        Text(
                            text = "Tap to close",
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor.copy(alpha = 0.85f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun momentsFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = RosePrimary,
    unfocusedBorderColor = TwilightBorderStrong,
    focusedLabelColor = RoseSoft,
    unfocusedLabelColor = StarDustMuted,
    focusedTextColor = MoonlightText,
    unfocusedTextColor = MoonlightText,
    cursorColor = RosePrimary,
)
