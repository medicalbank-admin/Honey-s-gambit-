package com.honeysgambit.app

import android.os.Bundle
import android.content.Context
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Menu
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.core.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Square

private val Night = Color(0xFF11120F)
private val Panel = Color(0xFF1B1C17)
private val Gold = Color(0xFFC8A96B)
private val Ivory = Color(0xFFE9E0CE)
private val LightSquare = Color(0xFFE7DDC8)
private val DarkSquare = Color(0xFF9A886B)

private fun squareAt(index: Int): Square {
    val row = index / 8
    val col = index % 8
    return Square.valueOf("${('A'.code + col).toChar()}${8 - row}")
}

private fun clockLabel(seconds: Int): String = "%02d:%02d".format(seconds / 60, seconds % 60)

private fun playChessFeedback(context: Context, event: String) {
    val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 75)
    when (event) {
        "check" -> tone.startTone(ToneGenerator.TONE_PROP_BEEP, 180)
        "checkmate" -> tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 700)
        "capture" -> tone.startTone(ToneGenerator.TONE_PROP_NACK, 130)
        else -> tone.startTone(ToneGenerator.TONE_PROP_ACK, 90)
    }
    val vibrator = if (Build.VERSION.SDK_INT >= 31) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
    if (vibrator?.hasVibrator() == true) {
        val pattern = when (event) {
            "checkmate" -> longArrayOf(0, 180, 90, 260, 90, 420)
            "check" -> longArrayOf(0, 110, 70, 110)
            "capture" -> longArrayOf(0, 80)
            else -> longArrayOf(0, 35)
        }
        if (Build.VERSION.SDK_INT >= 26) vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
        else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(pattern, -1)
        }
    }
    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ tone.release() }, 900)
}

@Composable
internal fun ChessPieceArt(piece: Piece, modifier: Modifier = Modifier, fontSizeSp: Int = 34) {
    // Every piece is drawn inside its own Compose grid cell. No independent
    // world coordinates, perspective projection, or mesh scaling are involved.
    val isWhite = piece.name.startsWith("WHITE")
    val glyph = pieceGlyph(piece)
    val pieceColor = if (isWhite) Color(0xFFFFF3D9) else Color(0xFF24211D)
    val outline = if (isWhite) Color(0xFF5C4529) else Color(0xFFE0C28A)
    Box(
        modifier = modifier.padding(1.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = glyph,
            color = pieceColor,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp + 2).sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            style = androidx.compose.ui.text.TextStyle(
                shadow = Shadow(
                    color = outline.copy(alpha = if (isWhite) .78f else .62f),
                    offset = Offset(0f, 1.5f),
                    blurRadius = 2.5f
                )
            ),
            maxLines = 1
        )
    }
}

internal fun pieceGlyph(piece: Piece): String = when (piece.name) {
    "WHITE_KING" -> "♔"
    "WHITE_QUEEN" -> "♕"
    "WHITE_ROOK" -> "♖"
    "WHITE_BISHOP" -> "♗"
    "WHITE_KNIGHT" -> "♘"
    "WHITE_PAWN" -> "♙"
    "BLACK_KING" -> "♚"
    "BLACK_QUEEN" -> "♛"
    "BLACK_ROOK" -> "♜"
    "BLACK_BISHOP" -> "♝"
    "BLACK_KNIGHT" -> "♞"
    "BLACK_PAWN" -> "♟"
    else -> ""
}

private fun evaluateForBlack(board: Board): Int {
    var score = 0
    Square.values().forEach { square ->
        val piece = board.getPiece(square)
        if (piece == Piece.NONE) return@forEach
        val value = when {
            piece.name.endsWith("PAWN") -> 100
            piece.name.endsWith("KNIGHT") -> 320
            piece.name.endsWith("BISHOP") -> 335
            piece.name.endsWith("ROOK") -> 500
            piece.name.endsWith("QUEEN") -> 900
            piece.name.endsWith("KING") -> 20000
            else -> 0
        }
        score += if (piece.name.startsWith("BLACK")) value else -value
    }
    if (board.isKingAttacked) score += if (board.sideToMove.name == "WHITE") 35 else -35
    return score
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(17, 18, 15)
        window.navigationBarColor = android.graphics.Color.rgb(17, 18, 15)
        val inviteCode = if (intent?.data?.scheme == "honeysgambit" && intent?.data?.host == "invite") {
            intent?.data?.lastPathSegment.orEmpty().uppercase()
        } else ""
        LoveMatchRepository.startClockSync()
        setContent { HoneyGambitApp(inviteCode) }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        recreate()
    }
}


@Composable
private fun ProfileCompletionScreen(onSaved: (LoveMatchRepository.PlayerProfile) -> Unit) {
    var name by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF24191B), Night, Color(0xFF0B0C0A))))
        .verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        Text("♛", color = Gold, fontSize = 54.sp)
        Text("COMPLETE YOUR PLAYER PROFILE", color = Ivory, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text("Your name and country will appear beside your pieces during matches.", color = Color.LightGray, fontSize = 12.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(22.dp))
        OutlinedTextField(name, { name = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Display name") }, singleLine = true)
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth()) {
            OutlinedTextField(gender, {}, modifier = Modifier.fillMaxWidth(), readOnly = true, label = { Text("Gender") }, trailingIcon = { Text("▾", color = Gold) })
            Box(Modifier.matchParentSize().clickable { expanded = true })
            DropdownMenu(expanded, { expanded = false }) {
                listOf("Male", "Female", "Prefer not to say").forEach { item ->
                    DropdownMenuItem(text = { Text(item) }, onClick = { gender = item; expanded = false })
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(country, { country = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Country") }, singleLine = true)
        Spacer(Modifier.height(18.dp))
        Button(onClick = {
            busy = true; error = ""
            val profile = LoveMatchRepository.PlayerProfile(name.trim(), gender, country.trim())
            LoveMatchRepository.saveProfile(profile) { result ->
                busy = false
                result.fold(onSuccess = { onSaved(profile) }, onFailure = { error = it.localizedMessage ?: "Could not save your profile." })
            }
        }, enabled = !busy && name.trim().length >= 2 && gender.isNotBlank() && country.trim().length >= 2,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Night)) {
            Text(if (busy) "SAVING…" else "SAVE PROFILE", fontWeight = FontWeight.Bold)
        }
        if (error.isNotBlank()) Text(error, color = Color(0xFFFF9292), fontSize = 12.sp)
    }
}

@Composable
private fun HomeMenu(
    onPlay: () -> Unit,
    onLove: () -> Unit,
    onComputer: () -> Unit,
    onPuzzles: () -> Unit,
    onLearn: () -> Unit,
    onSettings: () -> Unit,
    onOurStory: () -> Unit,
    notice: String,
    onDismissNotice: () -> Unit,
    accountEmail: String,
    profile: LoveMatchRepository.PlayerProfile,
    onProfileUpdate: (LoveMatchRepository.PlayerProfile) -> Unit,
    onSignOut: () -> Unit
) {
    val halo = rememberInfiniteTransition(label = "home_halo")
    val haloAlpha by halo.animateFloat(.16f, .42f,
        infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "haloAlpha")
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var infoPage by remember { mutableStateOf("") }
    var editingProfile by remember { mutableStateOf(false) }
    var editName by remember(profile.name) { mutableStateOf(profile.name) }
    var editGender by remember(profile.gender) { mutableStateOf(profile.gender) }
    var editCountry by remember(profile.country) { mutableStateOf(profile.country) }
    var editGenderMenu by remember { mutableStateOf(false) }
    var editBusy by remember { mutableStateOf(false) }
    var editError by remember { mutableStateOf("") }
    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Color(0xFF17171B),
                drawerContentColor = Ivory
            ) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text("♛", color = Gold, fontSize = 42.sp)
                    Text("HONEY'S GAMBIT", color = Ivory, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
                    Text("PLAYER NAVIGATION", color = Gold, fontSize = 9.sp, letterSpacing = 2.sp)
                    Spacer(Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PlayerAvatar(profile.initials, Modifier.size(46.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(profile.name, color = Ivory, fontWeight = FontWeight.Bold)
                            Text(profile.country, color = Color.LightGray, fontSize = 11.sp)
                        }
                    }
                }
                HorizontalDivider(color = Gold.copy(alpha = .25f))
                val entries = listOf(
                    Triple("⌂", "Dashboard", "dashboard"),
                    Triple("♟", "Play Chess", "play"),
                    Triple("♥", "Play With My Love", "love"),
                    Triple("✧", "Our Story", "story"),
                    Triple("♞", "Play Computer", "computer"),
                    Triple("✦", "Puzzles", "puzzles"),
                    Triple("♜", "Learn", "learn"),
                    Triple("▥", "Analytics", "analytics"),
                    Triple("◉", "Profile", "profile"),
                    Triple("⚙", "Settings", "settings")
                )
                entries.forEach { (icon, label, key) ->
                    NavigationDrawerItem(
                        icon = { Text(icon, color = Gold, fontSize = 19.sp) },
                        label = { Text(label, color = Ivory) },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            when (key) {
                                "play" -> onPlay()
                                "love" -> onLove()
                                "story" -> onOurStory()
                                "computer" -> onComputer()
                                "puzzles" -> onPuzzles()
                                "learn" -> onLearn()
                                "settings" -> onSettings()
                                "profile", "analytics" -> infoPage = key
                                else -> Unit
                            }
                        },
                        modifier = Modifier.padding(horizontal = 10.dp),
                        colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = Color.Transparent)
                    )
                }
                Spacer(Modifier.weight(1f))
                HorizontalDivider(color = Gold.copy(alpha = .25f))
                NavigationDrawerItem(
                    icon = { Text("⇥", color = Color(0xFFFF9B9B), fontSize = 20.sp) },
                    label = { Text("Log out", color = Color(0xFFFFB0B0)) },
                    selected = false,
                    onClick = onSignOut,
                    modifier = Modifier.padding(10.dp)
                )
                Spacer(Modifier.height(12.dp))
            }
        }
    ) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .background(Brush.verticalGradient(listOf(Color(0xFF211A1B), Color(0xFF101116), Color(0xFF080A10))))
                .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                    Text("☰", color = Gold, fontSize = 25.sp)
                }
                Box(Modifier.size(44.dp).background(Brush.radialGradient(listOf(Color(0xFF6B5230), Color(0xFF211C19))), RoundedCornerShape(15.dp))
                    .border(1.dp, Gold.copy(alpha = .65f), RoundedCornerShape(15.dp)), contentAlignment = Alignment.Center) {
                    Text("♛", color = Color(0xFFFFE6B5), fontSize = 29.sp)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("HONEY'S GAMBIT", color = Ivory, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                    Text("LOVE AT FIRST CHECKMATE", color = Gold, fontSize = 8.sp, letterSpacing = 1.8.sp)
                }
                PlayerAvatar(profile.initials, Modifier.size(38.dp))
            }
            Spacer(Modifier.height(22.dp))
            Box(Modifier.fillMaxWidth().height(232.dp)
                .background(Brush.verticalGradient(listOf(Color(0xFF3A2A2B), Color(0xFF1B1A20), Color(0xFF13151D))), RoundedCornerShape(26.dp))
                .border(1.dp, Gold.copy(alpha = .42f), RoundedCornerShape(26.dp)), contentAlignment = Alignment.Center) {
                Box(Modifier.size(210.dp).background(Brush.radialGradient(listOf(Color(0x66D9AD68).copy(alpha = haloAlpha), Color.Transparent)), RoundedCornerShape(50)))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("♜", color = Color(0xFFB9A88E), fontSize = 54.sp)
                        Spacer(Modifier.width(9.dp))
                        Text("♕", color = Color(0xFFFFE7B8), fontSize = 88.sp,
                            style = androidx.compose.ui.text.TextStyle(shadow = Shadow(Color(0xFFE2B66B), Offset(0f, 5f), 22f)))
                        Spacer(Modifier.width(9.dp))
                        Text("♚", color = Color(0xFFB9A88E), fontSize = 54.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("A GAME OF WIT. A STORY OF TWO.", color = Color(0xFFE9D9C7), fontSize = 9.sp, letterSpacing = 2.sp)
                }
                Text("EST. IN STRATEGY  ·  UNITED BY PASSION", color = Gold.copy(alpha = .85f), fontSize = 8.sp,
                    letterSpacing = 1.4.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp))
            }
            Spacer(Modifier.height(24.dp))
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                Text("WELCOME BACK, ${profile.name.uppercase()}", color = Gold, fontSize = 9.sp, letterSpacing = 2.sp)
                Spacer(Modifier.height(5.dp))
                Text("Make your next move.", color = Ivory, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
                Text("Your chess journey starts here.", color = Color(0xFFAAA6A8), fontSize = 13.sp)
            }
            Spacer(Modifier.height(18.dp))
            Button(onClick = onPlay, modifier = Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE0C28B), contentColor = Color(0xFF17130F))) {
                Text("♟     PLAY CHESS     →", fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp, fontSize = 13.sp)
            }
            Spacer(Modifier.height(11.dp))
            Button(onClick = onLove, modifier = Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF472B36), contentColor = Color(0xFFFFE1E2))) {
                Text("♥     PLAY WITH MY LOVE     ♥", fontWeight = FontWeight.Bold, letterSpacing = 1.sp, fontSize = 12.sp)
            }
            Spacer(Modifier.height(10.dp))
            MenuTile("✧", "OUR STORY", "The moment behind the gambit", Modifier.fillMaxWidth(), onOurStory)
            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("EXPLORE", color = Gold, fontSize = 9.sp, letterSpacing = 2.sp)
                Spacer(Modifier.weight(1f))
                Text("MORE WAYS TO PLAY", color = Color(0xFF77747A), fontSize = 8.sp, letterSpacing = 1.sp)
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MenuTile("♟", "VS COMPUTER", "Practice your game", Modifier.weight(1f), onComputer)
                MenuTile("✦", "PUZZLES", "Train your tactics", Modifier.weight(1f), onPuzzles)
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MenuTile("♘", "LEARN", "Openings & lessons", Modifier.weight(1f), onLearn)
                MenuTile("⚙", "SETTINGS", "Personalise play", Modifier.weight(1f), onSettings)
            }
            Spacer(Modifier.height(22.dp))
            Text("HONEY'S GAMBIT  ·  LOVE AT FIRST CHECKMATE", color = Color(0xFF77747A), fontSize = 8.sp, letterSpacing = 1.3.sp)
            Spacer(Modifier.height(8.dp))
        }
    }
    if (notice.isNotBlank()) AlertDialog(onDismissRequest = onDismissNotice,
        confirmButton = { TextButton(onClick = onDismissNotice) { Text("GOT IT", color = Gold) } },
        title = { Text("COMING SOON", color = Gold) }, text = { Text(notice, color = Ivory) }, containerColor = Panel)
    if (infoPage == "profile") AlertDialog(
        onDismissRequest = { infoPage = "" },
        confirmButton = {
            Row {
                TextButton(onClick = { editingProfile = true; editName = profile.name; editGender = profile.gender; editCountry = profile.country; editError = "" }) { Text("EDIT", color = Gold) }
                TextButton(onClick = { infoPage = "" }) { Text("CLOSE", color = Gold) }
            }
        },
        title = { Text("PLAYER PROFILE", color = Gold) },
        text = { Column {
            PlayerAvatar(profile.initials, Modifier.size(58.dp))
            Spacer(Modifier.height(10.dp))
            Text(profile.name, color = Ivory, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("Gender: ${profile.gender}", color = Ivory)
            Text("Country: ${profile.country}", color = Ivory)
            Text(accountEmail, color = Color.LightGray, fontSize = 12.sp)
        } }, containerColor = Panel)
    if (editingProfile) AlertDialog(
        onDismissRequest = { if (!editBusy) editingProfile = false },
        title = { Text("EDIT PLAYER PROFILE", color = Gold) },
        text = {
            Column {
                OutlinedTextField(editName, { editName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Display name") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth()) {
                    OutlinedTextField(editGender, {}, modifier = Modifier.fillMaxWidth(), readOnly = true, label = { Text("Gender") }, trailingIcon = { Text("▾", color = Gold) })
                    Box(Modifier.matchParentSize().clickable { editGenderMenu = true })
                    DropdownMenu(editGenderMenu, { editGenderMenu = false }) {
                        listOf("Male", "Female", "Prefer not to say").forEach { option ->
                            DropdownMenuItem(text = { Text(option) }, onClick = { editGender = option; editGenderMenu = false })
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(editCountry, { editCountry = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Country") }, singleLine = true)
                if (editError.isNotBlank()) Text(editError, color = Color(0xFFFF9292), fontSize = 11.sp)
            }
        },
        confirmButton = {
            TextButton(enabled = !editBusy && editName.trim().length >= 2 && editGender.isNotBlank() && editCountry.trim().length >= 2,
                onClick = {
                    editBusy = true
                    val updated = LoveMatchRepository.PlayerProfile(editName.trim(), editGender, editCountry.trim())
                    LoveMatchRepository.saveProfile(updated) { result ->
                        editBusy = false
                        result.fold(onSuccess = { onProfileUpdate(updated); editingProfile = false },
                            onFailure = { editError = it.localizedMessage ?: "Could not update profile." })
                    }
                }) { Text(if (editBusy) "SAVING…" else "SAVE", color = Gold) }
        },
        dismissButton = { TextButton(onClick = { editingProfile = false }) { Text("CANCEL", color = Ivory) } },
        containerColor = Panel
    )
    if (infoPage == "analytics") AlertDialog(
        onDismissRequest = { infoPage = "" },
        confirmButton = { TextButton(onClick = { infoPage = "" }) { Text("CLOSE", color = Gold) } },
        title = { Text("YOUR ANALYTICS", color = Gold) },
        text = { Column {
            Text("PLAYER", color = Gold, fontSize = 9.sp, letterSpacing = 1.5.sp)
            Text(profile.name, color = Ivory, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("Match history, win rate, rating and performance charts will appear here as tracked match records are added.", color = Ivory)
            Text("Your account is ready for match statistics.", color = Color.LightGray, fontSize = 11.sp)
        } }, containerColor = Panel)
}

@Composable
private fun PlayerAvatar(initials: String, modifier: Modifier = Modifier) {
    Box(modifier.background(Brush.linearGradient(listOf(Color(0xFF80613B), Color(0xFF30232A))), RoundedCornerShape(50))
        .border(1.dp, Gold.copy(alpha = .8f), RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
        Text(initials.take(2).uppercase(), color = Ivory, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
    }
}

@Composable
private fun StartupLoadingScreen() {
    Box(
        Modifier.fillMaxSize().background(Night),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("⬡", color = Gold, fontSize = 64.sp)
            Text("HONEY'S GAMBIT", color = Ivory, fontSize = 18.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Text("LOVE AT FIRST CHECKMATE", color = Gold, fontSize = 9.sp, letterSpacing = 2.sp)
        }
    }
}

@Composable
private fun StartupAnimation(
    durationMillis: Long = 2300L,
    audio: StoryAudioController,
    playRain: Boolean,
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val reduceMotion = remember { systemReduceMotion(context) }
    var visible by remember { mutableStateOf(false) }
    val transition = rememberInfiniteTransition(label = "startup")
    val animatedGlow by transition.animateFloat(.25f, .9f,
        infiniteRepeatable(tween(850, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "startupGlow")
    val glow = if (reduceMotion) .55f else animatedGlow
    val animatedScale by animateFloatAsState(if (visible) 1f else .72f, tween(900, easing = FastOutSlowInEasing), label = "startupScale")
    val scale = if (reduceMotion) 1f else animatedScale
    LaunchedEffect(Unit) {
        if (playRain) audio.playAnniversaryRain()
        visible = true
        kotlinx.coroutines.delay(durationMillis)
        onFinished()
    }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF3A202A), Color(0xFF12121A), Color(0xFF080A10)))),
        contentAlignment = Alignment.Center) {
        Box(Modifier.size(260.dp).background(Brush.radialGradient(listOf(Gold.copy(alpha = glow * .35f), Color.Transparent)), RoundedCornerShape(50)))
        Canvas(Modifier.size(270.dp)) {
            val radius = size.minDimension * .105f
            for (row in -1..1) for (col in -1..1) {
                val cx = size.width * .5f + col.toFloat() * radius * 1.72f + if (row % 2 == 0) 0f else radius * .86f
                val cy = size.height * .5f + row.toFloat() * radius * 1.5f
                val hex = Path()
                for (side in 0..5) {
                    val angle = Math.PI / 3.0 * side
                    val point = Offset(
                        cx + kotlin.math.cos(angle).toFloat() * radius,
                        cy + kotlin.math.sin(angle).toFloat() * radius
                    )
                    if (side == 0) hex.moveTo(point.x, point.y) else hex.lineTo(point.x, point.y)
                }
                hex.close()
                drawPath(hex, Gold.copy(alpha = glow * .42f), style = Stroke(width = 2f))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("♛", color = Color(0xFFFFE5B6), fontSize = 94.sp,
                modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale },
                style = androidx.compose.ui.text.TextStyle(shadow = Shadow(Gold.copy(alpha = glow), Offset.Zero, 30f)))
            Spacer(Modifier.height(16.dp))
            Text("HONEY'S GAMBIT", color = Ivory, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 3.sp)
            Text("LOVE AT FIRST CHECKMATE", color = Gold, fontSize = 9.sp, letterSpacing = 3.sp)
        }
    }
}

@Composable
private fun LoveMatchScreen(initialInviteCode: String = "", onBack: () -> Unit, onStartMatch: (String) -> Unit) {
    val context = LocalContext.current
    var roomCode by remember(initialInviteCode) { mutableStateOf(initialInviteCode) }
    var selectedMinutes by remember { mutableIntStateOf(5) }
    var selectedHostColor by remember { mutableStateOf("WHITE") }
    var activeRoomCode by remember { mutableStateOf("") }
    var currentUid by remember { mutableStateOf("") }
    var roomStatus by remember { mutableStateOf("Create a room or enter an invitation code.") }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var roomIsFull by remember { mutableStateOf(false) }

    fun createRoom() {
        busy = true
        error = ""
        LoveMatchRepository.createRoom(selectedMinutes, selectedHostColor) { result ->
            busy = false
            result.fold(
                onSuccess = { code ->
                    activeRoomCode = code
                    roomCode = code
                    currentUid = LoveMatchRepository.currentUid.orEmpty()
                    roomStatus = "Private room created. Waiting for another player to join."
                },
                onFailure = { error = it.message ?: "Could not create the room. Check Firebase rules and try again." }
            )
        }
    }

    fun joinRoom() {
        busy = true
        error = ""
        LoveMatchRepository.joinRoom(roomCode) { result ->
            busy = false
            result.fold(
                onSuccess = { code ->
                    activeRoomCode = code
                    currentUid = LoveMatchRepository.currentUid.orEmpty()
                    roomStatus = "You joined the private room."
                },
                onFailure = { error = it.message ?: "Could not join this room. Check the code and Firebase rules." }
            )
        }
    }

    DisposableEffect(activeRoomCode) {
        if (activeRoomCode.isBlank()) {
            onDispose { }
        } else {
            val listener = LoveMatchRepository.observeRoom(
                activeRoomCode,
                onRoom = { room ->
                    if (room == null) {
                        roomStatus = "This room no longer exists."
                        roomIsFull = false
                    } else {
                        roomIsFull = room.isFull
                        roomStatus = when {
                            room.status == "ACTIVE" && room.isFull -> "Both players connected. The private room is ready."
                            else -> "Room created. Waiting for another player to join."
                        }
                    }
                },
                onError = { error = it }
            )
            onDispose { LoveMatchRepository.removeRoomListener(activeRoomCode, listener) }
        }
    }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
            .background(Brush.verticalGradient(listOf(Color(0xFF24191B), Night, Color(0xFF0B0C0A))))
            .verticalScroll(rememberScrollState()).padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹  BACK", color = Gold) }
            Spacer(Modifier.weight(1f))
            Text("PRIVATE MATCH", color = Gold, fontSize = 10.sp, letterSpacing = 1.5.sp)
        }
        Spacer(Modifier.height(28.dp))
        Text("♥", color = Color(0xFFFFC8C8), fontSize = 58.sp)
        Text("PLAY WITH MY LOVE", color = Ivory, fontSize = 23.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Text("Two hearts. One chessboard.", color = Color(0xFFCEB9B5), fontSize = 13.sp)
        Spacer(Modifier.height(26.dp))
        Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(18.dp))
            .border(1.dp, Gold.copy(alpha = .3f), RoundedCornerShape(18.dp)).padding(18.dp)) {
            Text("CREATE A PRIVATE ROOM", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(8.dp))
            Text("Create a private invitation and choose the match settings.", color = Ivory, fontSize = 13.sp)
            Spacer(Modifier.height(14.dp))
            Text("TIME PER PLAYER", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(7.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf(1, 3, 5, 10, 15, 30).forEach { minutes ->
                    val chosen = selectedMinutes == minutes
                    TextButton(onClick = { selectedMinutes = minutes }, modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 4.dp, horizontal = 0.dp)) {
                        Text("${minutes}m", color = if (chosen) Gold else Ivory,
                            fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("YOUR COLOUR", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("WHITE" to "White", "BLACK" to "Black", "RANDOM" to "Random").forEach { (value, label) ->
                    val chosen = selectedHostColor == value
                    OutlinedButton(onClick = { selectedHostColor = value }, modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                        border = BorderStroke(1.dp, if (chosen) Gold else Color.Gray)) {
                        Text(label, color = if (chosen) Gold else Ivory, fontSize = 11.sp)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Button(onClick = { createRoom() }, enabled = !busy && activeRoomCode.isBlank(),
                modifier = Modifier.fillMaxWidth().height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Night)) {
                Text(if (busy) "CONNECTING…" else "CREATE PRIVATE ROOM", fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(14.dp))
        Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(18.dp))
            .border(1.dp, Gold.copy(alpha = .3f), RoundedCornerShape(18.dp)).padding(18.dp)) {
            Text("JOIN A ROOM", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = roomCode, onValueChange = { roomCode = it.filter { ch -> ch.isLetterOrDigit() }.take(6).uppercase() },
                modifier = Modifier.fillMaxWidth(), label = { Text("Six-character invitation code") },
                singleLine = true, enabled = activeRoomCode.isBlank(),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Gold, unfocusedBorderColor = Color.Gray,
                    focusedLabelColor = Gold, cursorColor = Gold))
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = { joinRoom() }, enabled = !busy && activeRoomCode.isBlank() && roomCode.length == 6,
                modifier = Modifier.fillMaxWidth().height(50.dp), border = BorderStroke(1.dp, Gold)) {
                Text("JOIN PRIVATE ROOM", color = Ivory, fontWeight = FontWeight.Bold)
            }
        }
        if (activeRoomCode.isNotBlank()) {
            Spacer(Modifier.height(14.dp))
            Column(Modifier.fillMaxWidth().background(Color(0xFF302326), RoundedCornerShape(16.dp))
                .border(1.dp, Color(0xFFB77D82), RoundedCornerShape(16.dp)).padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text("YOUR INVITATION CODE", color = Color(0xFFFFD9D4), fontSize = 10.sp, letterSpacing = 1.4.sp)
                Text(activeRoomCode, color = Ivory, fontSize = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = 5.sp)
                TextButton(onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Honey’s Gambit invitation code", activeRoomCode))
                }) { Text("COPY INVITATION CODE", color = Gold) }
                OutlinedButton(onClick = {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "Join my private Honey's Gambit chess room. Enter code $activeRoomCode or open: honeysgambit://invite/$activeRoomCode")
                    }
                    context.startActivity(Intent.createChooser(share, "Share your chess invitation"))
                }, modifier = Modifier.fillMaxWidth(), border = BorderStroke(1.dp, Gold)) {
                    Text("SHARE INVITATION", color = Ivory, fontWeight = FontWeight.Bold)
                }
                Text(roomStatus, color = Ivory, fontSize = 12.sp, textAlign = TextAlign.Center)
                if (roomIsFull) {
                    Spacer(Modifier.height(8.dp))
                    Text("ROOM CONNECTED", color = Color(0xFF9FD6A4), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { onStartMatch(activeRoomCode) }, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Night)) {
                        Text("ENTER CHESS MATCH", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        if (error.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(error, color = Color(0xFFFF8F8F), fontSize = 12.sp, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(18.dp))
        Text("PRIVATE ROOM CONNECTION", color = Gold, fontSize = 9.sp, letterSpacing = 1.2.sp)
        Text("Private invitations, live board updates and shared clocks use your Firebase account.", color = Color(0xFFAAA69A), fontSize = 10.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun LoveDualIntro(onFinished: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "love_dual_intro")
    val glow by transition.animateFloat(
        initialValue = 0.22f, targetValue = 0.78f,
        animationSpec = infiniteRepeatable(tween(1150, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glow"
    )
    val scale by transition.animateFloat(
        initialValue = 0.88f, targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1450, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "scale"
    )
    var reveal by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        reveal = true
        kotlinx.coroutines.delay(3400)
        onFinished()
    }
    val titleAlpha by animateFloatAsState(if (reveal) 1f else 0f, tween(900), label = "titleAlpha")
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF351D2A), Color(0xFF15121B), Color(0xFF090B12)))
        ),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.fillMaxSize().background(
            Brush.radialGradient(listOf(Color(0x66D7A95B).copy(alpha = glow), Color.Transparent), radius = 720f)
        ))
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 26.dp).graphicsLayer { alpha = titleAlpha },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("✦", color = Gold.copy(alpha = glow), fontSize = 25.sp)
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Text("♔", color = Color(0xFFFFE8C1), fontSize = 54.sp,
                    modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale })
                Spacer(Modifier.width(22.dp))
                Text("♥", color = Color(0xFFFFA9B9), fontSize = 38.sp)
                Spacer(Modifier.width(22.dp))
                Text("♚", color = Color(0xFFB7C4E8), fontSize = 54.sp,
                    modifier = Modifier.graphicsLayer { scaleX = 2f - scale; scaleY = 2f - scale })
            }
            Spacer(Modifier.height(34.dp))
            Text(
                "THE LOVE DUAL",
                color = Color(0xFFFFE8C1),
                fontSize = 29.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 3.2.sp,
                textAlign = TextAlign.Center,
                style = androidx.compose.ui.text.TextStyle(
                    shadow = Shadow(Color(0xFFD5A65D).copy(alpha = glow), Offset(0f, 0f), 24f)
                )
            )
            Text("BEGINS", color = Color(0xFFFFD9D4), fontSize = 23.sp,
                fontWeight = FontWeight.Light, letterSpacing = 8.sp)
            Spacer(Modifier.height(20.dp))
            Box(Modifier.width(112.dp).height(1.dp).background(
                Brush.horizontalGradient(listOf(Color.Transparent, Gold, Color.Transparent))
            ))
            Spacer(Modifier.height(20.dp))
            Text("Two hearts. Two minds. One beautiful battle.", color = Color(0xFFE7D9D8),
                fontSize = 13.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(44.dp))
            Text("HONEY'S GAMBIT  ·  LOVE AT FIRST CHECKMATE", color = Gold.copy(alpha = .85f),
                fontSize = 8.sp, letterSpacing = 1.5.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun PlayerIdentityCard(label: String, profile: LoveMatchRepository.PlayerProfile?, modifier: Modifier = Modifier) {
    Column(modifier.background(Panel, RoundedCornerShape(13.dp)).border(1.dp, Gold.copy(alpha = .28f), RoundedCornerShape(13.dp)).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        PlayerAvatar(profile?.initials ?: "?", Modifier.size(42.dp))
        Spacer(Modifier.height(5.dp))
        Text(profile?.name?.ifBlank { "Connecting…" } ?: "Connecting…", color = Ivory, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(profile?.country ?: " ", color = Color.LightGray, fontSize = 10.sp, maxLines = 1)
        Text(label, color = Gold, fontSize = 8.sp, letterSpacing = 1.5.sp)
    }
}

@Composable
private fun OnlineMatchScreen(roomCode: String, onBack: () -> Unit) {
    val board = remember { Board() }
    var selected by remember { mutableIntStateOf(-1) }
    var flipped by remember { mutableStateOf(false) }
    var positionVersion by remember { mutableIntStateOf(0) }
    var room by remember { mutableStateOf<LoveMatchRepository.Room?>(null) }
    var whitePlayer by remember { mutableStateOf<LoveMatchRepository.PlayerProfile?>(null) }
    var blackPlayer by remember { mutableStateOf<LoveMatchRepository.PlayerProfile?>(null) }
    var error by remember { mutableStateOf("") }
    var syncing by remember { mutableStateOf(false) }
    var lastSeenMove by remember { mutableLongStateOf(0L) }
    var lastPositionFen by remember { mutableStateOf(board.fen) }
    val uid = LoveMatchRepository.currentUid.orEmpty()
    val isHost = room?.hostUid == uid
    val hostColor = room?.hostColor ?: "WHITE"
    val myColor = if (isHost) hostColor else if (hostColor == "WHITE") "BLACK" else "WHITE"
    val whiteUid = if (hostColor == "WHITE") room?.hostUid.orEmpty() else room?.guestUid.orEmpty()
    val blackUid = if (hostColor == "BLACK") room?.hostUid.orEmpty() else room?.guestUid.orEmpty()
    LaunchedEffect(whiteUid, blackUid) {
        if (whiteUid.isNotBlank()) LoveMatchRepository.loadProfile(whiteUid) { whitePlayer = it.getOrNull() }
        if (blackUid.isNotBlank()) LoveMatchRepository.loadProfile(blackUid) { blackPlayer = it.getOrNull() }
    }
    LaunchedEffect(myColor) { flipped = myColor == "BLACK" }
    val context = LocalContext.current
    val storyStore = remember(context) { StoryProgressStore(context) }
    var completionRecorded by remember(roomCode) { mutableStateOf(false) }
    var serverNow by remember { mutableLongStateOf(LoveMatchRepository.currentServerTimeMillis()) }
    LaunchedEffect(room?.turnStartedAt, room?.turn, room?.whiteMillis, room?.blackMillis) {
        while (room?.isFull == true && room?.status == "ACTIVE") {
            serverNow = LoveMatchRepository.currentServerTimeMillis()
            kotlinx.coroutines.delay(250)
        }
    }
    val elapsedMillis = if ((room?.turnStartedAt ?: 0L) > 0L && room?.status == "ACTIVE") {
        (serverNow - (room?.turnStartedAt ?: 0L)).coerceAtLeast(0L)
    } else 0L
    val whiteRemainingMs = ((room?.whiteMillis ?: 300_000L) - if (room?.turn == "WHITE") elapsedMillis else 0L).coerceAtLeast(0L)
    val blackRemainingMs = ((room?.blackMillis ?: 300_000L) - if (room?.turn == "BLACK") elapsedMillis else 0L).coerceAtLeast(0L)
    val whiteClock = clockLabel((whiteRemainingMs / 1000L).toInt())
    val blackClock = clockLabel((blackRemainingMs / 1000L).toInt())
    val timeExpired = room?.isFull == true && (whiteRemainingMs == 0L || blackRemainingMs == 0L)
    val whiteTurn = board.sideToMove.name == "WHITE"
    val gameResult = when {
        timeExpired -> if (whiteRemainingMs == 0L) "BLACK WINS ON TIME" else "WHITE WINS ON TIME"
        board.isMated -> if (whiteTurn) "BLACK WINS · CHECKMATE" else "WHITE WINS · CHECKMATE"
        board.isStaleMate -> "DRAW · STALEMATE"
        board.isDraw -> "DRAW"
        board.isKingAttacked -> if (whiteTurn) "WHITE KING IN CHECK" else "BLACK KING IN CHECK"
        else -> ""
    }

    LaunchedEffect(gameResult, room?.isFull) {
        val finished = gameResult.contains("WINS") || gameResult == "DRAW" || gameResult.startsWith("DRAW ·")
        if (finished && room?.isFull == true && !completionRecorded) {
            completionRecorded = true
            val result = when {
                gameResult.startsWith("DRAW") -> StoryGameResult.DRAW
                gameResult.startsWith(myColor) -> StoryGameResult.WIN
                else -> StoryGameResult.LOSS
            }
            storyStore.recordCompletedGame(result, matchId = roomCode)
        }
    }
    val legalMoves = remember(positionVersion) { board.legalMoves() }
    val destinations = remember(positionVersion, selected) {
        if (selected < 0) emptySet()
        else legalMoves.filter { it.from == squareAt(selected) }.map { it.to }.toSet()
    }
    val lastMoveSquares = remember(room?.lastMove) {
        room?.lastMove.orEmpty().split("-").mapNotNull {
            runCatching { Square.valueOf(it.trim().uppercase()) }.getOrNull()
        }.toSet()
    }

    DisposableEffect(roomCode) {
        val listener = LoveMatchRepository.observeRoom(roomCode,
            onRoom = { latest ->
                room = latest
                if (latest != null && latest.fen.isNotBlank() && latest.moveNumber > lastSeenMove) {
                    try {
                        val previousBoard = Board()
                        previousBoard.loadFromFen(lastPositionFen)
                        val moveParts = latest.lastMove.split("-")
                        val wasCapture = moveParts.size == 2 && runCatching {
                            previousBoard.getPiece(Square.valueOf(moveParts[1].uppercase())) != Piece.NONE
                        }.getOrDefault(false)
                        if (latest.fen != board.fen) {
                            board.loadFromFen(latest.fen)
                            selected = -1
                            positionVersion++
                        }
                        lastPositionFen = latest.fen
                        if (latest.moveNumber > 0L) {
                            val event = when {
                                board.isMated -> "checkmate"
                                board.isKingAttacked -> "check"
                                wasCapture -> "capture"
                                else -> "move"
                            }
                            playChessFeedback(context, event)
                        }
                        lastSeenMove = latest.moveNumber
                    } catch (e: Exception) { error = "Received an invalid board position." }
                }
            },
            onError = { error = it })
        onDispose { LoveMatchRepository.removeRoomListener(roomCode, listener) }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
        .background(Brush.verticalGradient(listOf(Color(0xFF24191B), Night, Color(0xFF0B0C0A))))
        .verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ BACK", color = Gold) }
            Spacer(Modifier.weight(1f))
            Text("ROOM $roomCode", color = Gold, fontSize = 11.sp, letterSpacing = 1.3.sp)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlayerIdentityCard("WHITE", whitePlayer, Modifier.weight(1f))
            PlayerIdentityCard("BLACK", blackPlayer, Modifier.weight(1f))
        }
        Text(if (myColor == "WHITE") "You are White · your partner is Black" else "You are Black · your partner is White",
            color = Color(0xFFCEB9B5), fontSize = 11.sp)
        Text("${room?.timeMinutes ?: 5} minutes per player · Host selected ${hostColor.lowercase().replaceFirstChar { it.uppercase() }}",
            color = Gold, fontSize = 10.sp)
        Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(10.dp)).padding(12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly) {
            Text("WHITE  $whiteClock", color = if (room?.turn == "WHITE") Gold else Ivory, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("BLACK  $blackClock", color = if (room?.turn == "BLACK") Gold else Ivory, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        if (gameResult.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().background(
                if (gameResult.contains("CHECKMATE") || gameResult.contains("WINS ON TIME"))
                    Color(0xFF49303A) else Color(0xFF302B22),
                RoundedCornerShape(10.dp)
            ).border(1.dp, Gold.copy(alpha = .55f), RoundedCornerShape(10.dp)).padding(12.dp)) {
                Text(gameResult, color = Color(0xFFFFDCA0), fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(10.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (whiteTurn) "♔" else "♚", color = Gold, fontSize = 24.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(if (whiteTurn) "White to move" else "Black to move", color = Ivory, fontWeight = FontWeight.SemiBold)
                Text(if (room?.isFull == true) "Both players connected" else "Waiting for second player", color = Color(0xFFAAA69A), fontSize = 10.sp)
            }
            Text(if (whiteTurn == (myColor == "WHITE")) "YOUR TURN" else "OPPONENT",
                color = Gold, fontSize = 9.sp, letterSpacing = 1.sp)
        }
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().background(Color(0xFF24231D), RoundedCornerShape(7.dp)).padding(7.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                (0..7).forEach { Text(if (flipped) "hgfedcba"[it].toString() else "abcdefgh"[it].toString(), color = Gold, fontSize = 9.sp) }
            }
            Spacer(Modifier.height(4.dp))
            repeat(8) { row ->
                Row(Modifier.fillMaxWidth()) {
                    repeat(8) { col ->
                        val displayIndex = row * 8 + col
                        val index = if (!flipped) displayIndex else (7 - row) * 8 + (7 - col)
                        val square = squareAt(index)
                        val piece = board.getPiece(square)
                        val light = (row + col) % 2 == 0
                        val squareColor = when {
                            selected == index -> Color(0xFFE0BC69)
                            square in lastMoveSquares -> if (light) Color(0xFFEBD89A) else Color(0xFFB9A16B)
                            light -> Color(0xFFE9DFC9)
                            else -> Color(0xFF806F5B)
                        }
                        Box(Modifier.weight(1f).aspectRatio(1f).padding(0.5.dp).background(squareColor)
                            .clickable(enabled = !syncing && room?.isFull == true && !timeExpired && !board.isMated && !board.isDraw && !board.isStaleMate) {
                                if (whiteTurn != (myColor == "WHITE")) return@clickable
                                if (selected < 0) {
                                    if (piece != Piece.NONE && piece.name.startsWith(myColor)) selected = index
                                } else {
                                    val move = legalMoves.firstOrNull { it.from == squareAt(selected) && it.to == square }
                                    if (move != null) {
                                        val before = board.fen
                                        try {
                                            board.doMove(move)
                                            syncing = true
                                            selected = -1
                                            positionVersion++
                                            val next = if (board.sideToMove.name == "WHITE") "WHITE" else "BLACK"
                                            val moveLabel = "${move.from.toString().lowercase()}-${move.to.toString().lowercase()}"
                                            val now = LoveMatchRepository.currentServerTimeMillis()
                                            val roomTurnStartedAt = room?.turnStartedAt ?: 0L
                                            val elapsed = if (roomTurnStartedAt > 0L) (now - roomTurnStartedAt).coerceAtLeast(0L) else 0L
                                            val whiteLeft = ((room?.whiteMillis ?: 300_000L) - if (room?.turn == "WHITE") elapsed else 0L).coerceAtLeast(0L)
                                            val blackLeft = ((room?.blackMillis ?: 300_000L) - if (room?.turn == "BLACK") elapsed else 0L).coerceAtLeast(0L)
                                            LoveMatchRepository.publishPosition(roomCode, board.fen, next, moveLabel, whiteLeft, blackLeft) { result ->
                                                syncing = false
                                                result.onFailure {
                                                    board.loadFromFen(before)
                                                    positionVersion++
                                                    error = it.message ?: "Move could not be synchronized."
                                                }
                                            }
                                        } catch (e: Exception) { error = "That move could not be applied." }
                                    } else if (piece != Piece.NONE && piece.name.startsWith(myColor)) selected = index
                                    else selected = -1
                                }
                            }, contentAlignment = Alignment.Center) {
                            if (square in destinations) {
                                Box(Modifier.size(if (piece == Piece.NONE) 11.dp else 30.dp)
                                    .border(2.dp, Color(0xFF4B4437).copy(alpha = .72f), RoundedCornerShape(50)))
                            }
                            if (piece != Piece.NONE) ChessPieceArt(piece, Modifier.fillMaxSize())
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                (0..7).forEach { Text(if (flipped) "abcdefgh"[it].toString() else "hgfedcba"[it].toString(), color = Gold, fontSize = 9.sp) }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { flipped = !flipped }, modifier = Modifier.weight(1f), border = BorderStroke(1.dp, Gold)) { Text("Flip board", color = Ivory) }
            OutlinedButton(onClick = { selected = -1 }, modifier = Modifier.weight(1f), border = BorderStroke(1.dp, Gold)) { Text("Clear selection", color = Ivory) }
        }
        if (syncing) Text("SYNCHRONIZING MOVE…", color = Gold, fontSize = 10.sp)
        if (error.isNotBlank()) Text(error, color = Color(0xFFFF8F8F), fontSize = 11.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Text("Moves are validated locally by the chess rules engine and synchronized through Firebase.",
            color = Color(0xFFAAA69A), fontSize = 9.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun MenuTile(icon: String, title: String, subtitle: String, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.height(104.dp).background(Panel, RoundedCornerShape(14.dp))
        .border(1.dp, Gold.copy(alpha = .22f), RoundedCornerShape(14.dp))
        .clickable(onClick = onClick).semantics { contentDescription = "$title. $subtitle" }.padding(12.dp),
        verticalArrangement = Arrangement.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(icon, color = Gold, fontSize = 20.sp)
            Spacer(Modifier.width(7.dp))
            Text(title, color = Ivory, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = .7.sp)
        }
        Spacer(Modifier.height(6.dp))
        Text(subtitle, color = Color(0xFFAAA69A), fontSize = 9.sp)
    }
}

@Composable
private fun HoneyGambitApp(initialInviteCode: String = "") {
    val context = LocalContext.current
    val appLifecycleOwner = LocalLifecycleOwner.current
    val storyStore = remember(context) { StoryProgressStore(context) }
    val storyAudio = remember(context) { StoryAudioController(context) }
    DisposableEffect(storyAudio) { onDispose { storyAudio.release() } }
    DisposableEffect(storyAudio, appLifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> storyAudio.pause()
                Lifecycle.Event.ON_START -> storyAudio.resume()
                else -> Unit
            }
        }
        appLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { appLifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val storyProgress by storyStore.progress.collectAsState(initial = StoryProgress())
    var persistedStoryProgress by remember { mutableStateOf<StoryProgress?>(null) }
    LaunchedEffect(storyStore) { persistedStoryProgress = storyStore.progress.first() }
    val anniversaryToday = remember { isStoryAnniversaryToday() }
    var anniversaryDismissed by remember { mutableStateOf(false) }
    var storyDismissed by remember { mutableStateOf(false) }
    var showStoryFromMenu by remember { mutableStateOf(false) }
    var showStorySettings by remember { mutableStateOf(false) }
    var authenticated by remember { mutableStateOf(LoveMatchRepository.currentUid != null) }
    var startupComplete by remember { mutableStateOf(false) }
    var profileLoaded by remember { mutableStateOf(false) }
    var playerProfile by remember { mutableStateOf<LoveMatchRepository.PlayerProfile?>(null) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(250); if (authenticated) { LoveMatchRepository.loadProfile { result -> playerProfile = result.getOrNull(); profileLoaded = true } } }
    LaunchedEffect(authenticated) { if (authenticated && !profileLoaded) { LoveMatchRepository.loadProfile { result -> playerProfile = result.getOrNull(); profileLoaded = true } } }
    val chess = remember { Board() }
    var showMenu by remember { mutableStateOf(initialInviteCode.isBlank()) }
    var showLoveMatch by remember { mutableStateOf(initialInviteCode.isNotBlank()) }
    var onlineRoomCode by remember { mutableStateOf("") }
    var showLoveDualIntro by remember { mutableStateOf(false) }
    var computerMode by remember { mutableStateOf(false) }
    var menuNotice by remember { mutableStateOf("") }
    var positionVersion by remember { mutableIntStateOf(0) }
    var selected by remember { mutableIntStateOf(-1) }
    var flipped by remember { mutableStateOf(false) }
    var moves by remember { mutableIntStateOf(0) }
    var selectedMinutes by remember { mutableIntStateOf(5) }
    var clockMenuExpanded by remember { mutableStateOf(false) }
    var whiteSeconds by remember { mutableIntStateOf(300) }
    var blackSeconds by remember { mutableIntStateOf(300) }
    var flagFall by remember { mutableStateOf(false) }
    var completedGameRecorded by remember { mutableStateOf(false) }
    var lastMove by remember { mutableStateOf("Your story begins with the first move.") }
    var message by remember { mutableStateOf("White to move") }
    val positionHistory = remember { mutableStateListOf<String>() }
    val clockHistory = remember { mutableStateListOf<Pair<Int, Int>>() }
    val moveHistory = remember { mutableStateListOf<String>() }

    val legalMoves = remember(positionVersion) { chess.legalMoves() }
    val destinations = remember(positionVersion, selected) {
        if (selected < 0) emptySet()
        else legalMoves.filter { it.from == squareAt(selected) }.map { it.to }.toSet()
    }
    val lastMoveSquares = remember(lastMove) {
        lastMove.split("–").mapNotNull {
            runCatching { Square.valueOf(it.trim().uppercase()) }.getOrNull()
        }.toSet()
    }
    val whiteTurn = chess.sideToMove.name == "WHITE"
    val gameOver = chess.isMated || chess.isStaleMate || chess.isDraw || flagFall

    fun resetGame() {
        chess.loadFromFen("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1")
        selected = -1
        moves = 0
        whiteSeconds = selectedMinutes * 60
        blackSeconds = selectedMinutes * 60
        flagFall = false
        completedGameRecorded = false
        positionHistory.clear()
        clockHistory.clear()
        moveHistory.clear()
        lastMove = "Your story begins with the first move."
        message = "White to move"
        positionVersion++
    }

    fun updateStatus() {
        message = when {
            flagFall -> if (chess.sideToMove.name == "WHITE") "Black wins · time" else "White wins · time"
            chess.isMated -> if (chess.sideToMove.name == "WHITE") "Black wins · checkmate" else "White wins · checkmate"
            chess.isStaleMate -> "Draw · stalemate"
            chess.isDraw -> "Draw"
            chess.isKingAttacked -> if (chess.sideToMove.name == "WHITE") "White is in check" else "Black is in check"
            else -> if (chess.sideToMove.name == "WHITE") "White to move" else "Black to move"
        }
    }

    LaunchedEffect(gameOver, moves, computerMode) {
        if (gameOver && moves > 0 && computerMode && !completedGameRecorded) {
            completedGameRecorded = true
            val result = when {
                chess.isDraw || chess.isStaleMate -> StoryGameResult.DRAW
                computerMode && whiteTurn -> StoryGameResult.LOSS
                computerMode -> StoryGameResult.WIN
                whiteTurn -> StoryGameResult.LOSS
                else -> StoryGameResult.WIN
            }
            storyStore.recordCompletedGame(result)
        }
    }

    LaunchedEffect(positionVersion, computerMode, gameOver) {
        if (computerMode && !whiteTurn && !gameOver) {
            kotlinx.coroutines.delay(650)
            val beforeFen = chess.fen
            val candidates = chess.legalMoves()
            if (candidates.isNotEmpty()) {
                val ranked = candidates.mapNotNull { move ->
                    runCatching {
                        val candidate = Board()
                        candidate.loadFromFen(beforeFen)
                        candidate.doMove(move)
                        move to evaluateForBlack(candidate)
                    }.getOrNull()
                }
                if (ranked.isNotEmpty()) {
                    val bestScore = ranked.maxOf { it.second }
                    val bestMoves = ranked.filter { it.second >= bestScore - 18 }
                    val chosen = bestMoves.random().first
                    positionHistory.add(chess.fen)
                    clockHistory.add(whiteSeconds to blackSeconds)
                    val label = "${chosen.from.toString().lowercase()}–${chosen.to.toString().lowercase()}"
                    moveHistory.add("Computer: $label")
                    chess.doMove(chosen)
                    moves++
                    lastMove = label
                    selected = -1
                    positionVersion++
                    updateStatus()
                    playChessFeedback(context, when {
                        chess.isMated -> "checkmate"
                        chess.isKingAttacked -> "check"
                        else -> "move"
                    })
                }
            }
        }
    }

    LaunchedEffect(moves, whiteTurn, gameOver) {
        if (moves > 0 && !gameOver) {
            while (true) {
                kotlinx.coroutines.delay(1000)
                if (whiteTurn) {
                    if (whiteSeconds <= 1) {
                        whiteSeconds = 0
                        flagFall = true
                        message = "Black wins · time"
                        break
                    }
                    whiteSeconds--
                } else {
                    if (blackSeconds <= 1) {
                        blackSeconds = 0
                        flagFall = true
                        message = "White wins · time"
                        break
                    }
                    blackSeconds--
                }
            }
        }
    }

    fun undoMove() {
        if (positionHistory.isNotEmpty()) {
            chess.loadFromFen(positionHistory.removeAt(positionHistory.lastIndex))
            val previousClocks = clockHistory.removeAt(clockHistory.lastIndex)
            whiteSeconds = previousClocks.first
            blackSeconds = previousClocks.second
            moveHistory.removeAt(moveHistory.lastIndex)
            moves = (moves - 1).coerceAtLeast(0)
            flagFall = false
            selected = -1
            lastMove = moveHistory.lastOrNull() ?: "Your story begins with the first move."
            positionVersion++
            updateStatus()
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Night, surface = Panel, primary = Gold,
        onBackground = Ivory, onSurface = Ivory
    )) {
        Surface(Modifier.fillMaxSize(), color = Night) {
            if (persistedStoryProgress == null) {
                StartupLoadingScreen()
            } else if (!startupComplete) {
                StartupAnimation(
                    durationMillis = if (persistedStoryProgress?.storySeen == true) 4000L else 2000L,
                    audio = storyAudio,
                    playRain = persistedStoryProgress?.storySeen != true,
                    onFinished = { startupComplete = true }
                )
            } else if (persistedStoryProgress?.storySeen != true && !storyDismissed) {
                StoryPlayer(store = storyStore, audio = storyAudio, onContinueToPlay = { storyDismissed = true })
            } else if (anniversaryToday && !anniversaryDismissed) {
                StoryAnniversaryCard(
                    audio = storyAudio,
                    onReplay = { anniversaryDismissed = true; showStoryFromMenu = true },
                    onContinue = { anniversaryDismissed = true }
                )
            } else if (showStoryFromMenu) {
                StoryPlayer(store = storyStore, audio = storyAudio, onContinueToPlay = { showStoryFromMenu = false })
            } else if (!authenticated) {
                EmailAuthScreen(onAuthenticated = { profileLoaded = false; authenticated = true })
            } else if (!profileLoaded) {
                Box(Modifier.fillMaxSize().background(Night), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Gold)
                }
            } else if (playerProfile == null) {
                ProfileCompletionScreen(onSaved = { playerProfile = it; profileLoaded = true })
            } else if (showStorySettings) {
                StoryAudioSettingsDialog(store = storyStore, audio = storyAudio, onDismiss = { showStorySettings = false })
            } else if (showMenu) {
                HomeMenu(
                    onPlay = { computerMode = false; resetGame(); showMenu = false },
                    onLove = { showMenu = false; showLoveMatch = true },
                    onComputer = { computerMode = true; resetGame(); showMenu = false },
                    onPuzzles = { menuNotice = "Chess puzzles are coming in a future update." },
                    onLearn = { menuNotice = "Guided lessons are coming in a future update." },
                    onSettings = { showStorySettings = true },
                    onOurStory = { showStoryFromMenu = true },
                    notice = menuNotice,
                    onDismissNotice = { menuNotice = "" },
                    accountEmail = LoveMatchRepository.currentEmail.orEmpty(),
                    profile = playerProfile!!,
                    onProfileUpdate = { playerProfile = it },
                    onSignOut = {
                        LoveMatchRepository.signOut()
                        playerProfile = null
                        profileLoaded = false
                        authenticated = false
                        showMenu = true
                        showLoveMatch = false
                        onlineRoomCode = ""
                        computerMode = false
                    }
                )
            } else if (showLoveMatch) {
                LoveMatchScreen(
                    initialInviteCode = initialInviteCode,
                    onBack = { showLoveMatch = false },
                    onStartMatch = { code -> onlineRoomCode = code; showLoveMatch = false; showLoveDualIntro = true }
                )
            } else if (onlineRoomCode.isNotBlank() && showLoveDualIntro) {
                LoveDualIntro(onFinished = { showLoveDualIntro = false })
            } else if (onlineRoomCode.isNotBlank()) {
                OnlineMatchScreen(roomCode = onlineRoomCode, onBack = { onlineRoomCode = ""; showLoveMatch = true })
            } else Column(
                modifier = Modifier.fillMaxSize().statusBarsPadding()
                    .navigationBarsPadding().verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(42.dp).border(1.dp, Gold, RoundedCornerShape(50)),
                        contentAlignment = Alignment.Center
                    ) { Text("♛", color = Gold, fontSize = 24.sp) }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text("HONEY'S GAMBIT", color = Ivory, fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                        Text("LOVE AT FIRST CHECKMATE", color = Gold, fontSize = 8.sp, letterSpacing = 2.sp)
                    }
                    TextButton(onClick = { showMenu = true }) { Text("MENU", color = Gold, fontSize = 10.sp, letterSpacing = 1.sp) }
                    IconButton(onClick = { resetGame() }) {
                        Icon(Icons.Default.Refresh, "New game", tint = Gold)
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlayerIdentityCard("YOU · WHITE", playerProfile, Modifier.weight(1f))
                    PlayerIdentityCard(
                        if (computerMode) "COMPUTER · BLACK" else "LOCAL PLAYER 2",
                        if (computerMode) LoveMatchRepository.PlayerProfile("Honey's Gambit AI", "Computer", "AI")
                        else LoveMatchRepository.PlayerProfile("Player 2", "Local guest", "This device"),
                        Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(14.dp)).padding(14.dp)) {
                    Text("THE ART OF THE GAME", color = Gold, fontSize = 9.sp, letterSpacing = 2.sp)
                    Text("Every move tells a story.", color = Ivory, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
                    Text("A little strategy. A little romance. A timeless game.", color = Color(0xFFAAA69A), fontSize = 11.sp)
                }
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(9.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (whiteTurn) "♔" else "♚", color = Gold, fontSize = 25.sp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (whiteTurn) "White to play" else "Black to play", color = Ivory, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                        Text(if (computerMode) "You vs computer · You play White" else "Local two-player", color = Color.Gray, fontSize = 10.sp)
                        Text("WHITE ${clockLabel(whiteSeconds)}   BLACK ${clockLabel(blackSeconds)}", color = Gold, fontSize = 10.sp, letterSpacing = 0.5.sp)
                        Box {
                            TextButton(onClick = { clockMenuExpanded = true }, enabled = moves == 0, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp)) {
                                Text("TIME CONTROL · $selectedMinutes MIN  ▾", color = Gold, fontSize = 9.sp, letterSpacing = 0.8.sp)
                            }
                            DropdownMenu(expanded = clockMenuExpanded, onDismissRequest = { clockMenuExpanded = false }) {
                                listOf(3, 5, 10, 15).forEach { minutes ->
                                    DropdownMenuItem(
                                        text = { Text("$minutes minutes") },
                                        onClick = {
                                            selectedMinutes = minutes
                                            whiteSeconds = minutes * 60
                                            blackSeconds = minutes * 60
                                            clockMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                    Text(message.uppercase(), color = Gold, fontSize = 9.sp, letterSpacing = 1.sp, textAlign = TextAlign.End)
                }
                Spacer(Modifier.height(12.dp))

                Column(Modifier.fillMaxWidth().background(Color(0xFF24231D), RoundedCornerShape(7.dp)).padding(7.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        (0..7).forEach { Text(if (flipped) "hgfedcba"[it].toString() else "abcdefgh"[it].toString(), color = Gold, fontSize = 9.sp) }
                    }
                    Spacer(Modifier.height(4.dp))
                    repeat(8) { row ->
                        Row(Modifier.fillMaxWidth()) {
                            repeat(8) { col ->
                                val displayIndex = row * 8 + col
                                val index = if (!flipped) displayIndex else (7 - row) * 8 + (7 - col)
                                val piece = chess.getPiece(squareAt(index))
                                val square = squareAt(index)
                                val isLight = (row + col) % 2 == 0
                                val squareColor = when {
                                    selected == index -> Color(0xFFE0BC69)
                                    square in lastMoveSquares -> if (isLight) Color(0xFFEBD89A) else Color(0xFFB9A16B)
                                    isLight -> Color(0xFFE9DFC9)
                                    else -> Color(0xFF806F5B)
                                }
                                Box(
                                    Modifier.weight(1f).aspectRatio(1f).padding(0.5.dp)
                                        .background(squareColor)
                                        .clickable(enabled = !gameOver && (!computerMode || whiteTurn)) {
                                            val target = squareAt(index)
                                            if (selected == -1) {
                                                if (piece != Piece.NONE && piece.name.startsWith(if (whiteTurn) "WHITE" else "BLACK")) selected = index
                                            } else if (selected == index) {
                                                selected = -1
                                            } else {
                                                val from = squareAt(selected)
                                                val chosenMove = legalMoves.firstOrNull { it.from == from && it.to == target }
                                                if (chosenMove != null) {
                                                    positionHistory.add(chess.fen)
                                                    clockHistory.add(whiteSeconds to blackSeconds)
                                                    val moveText = "${chosenMove.from.toString().lowercase()}–${chosenMove.to.toString().lowercase()}"
                                                    moveHistory.add("${if (whiteTurn) "White" else "Black"}: $moveText")
                                                    chess.doMove(chosenMove)
                                                    moves++
                                                    lastMove = moveText
                                                    selected = -1
                                                    positionVersion++
                                                    updateStatus()
                                                } else if (piece != Piece.NONE && piece.name.startsWith(if (whiteTurn) "WHITE" else "BLACK")) {
                                                    selected = index
                                                } else {
                                                    selected = -1
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (squareAt(index) in destinations) {
                                        Box(Modifier.size(if (piece == Piece.NONE) 11.dp else 30.dp)
                                            .border(2.dp, Color(0xFF4B4437).copy(alpha = .72f), RoundedCornerShape(50)))
                                    }
                                    if (piece != Piece.NONE) ChessPieceArt(piece, Modifier.fillMaxSize())
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        (0..7).forEach { Text(if (flipped) "abcdefgh"[it].toString() else "hgfedcba"[it].toString(), color = Gold, fontSize = 9.sp) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { selected = -1; flipped = !flipped }, modifier = Modifier.weight(1f), border = BorderStroke(1.dp, Gold)) {
                        Icon(Icons.Default.SwapVert, null, tint = Gold); Spacer(Modifier.width(5.dp)); Text("Flip board", color = Ivory, fontSize = 11.sp)
                    }
                    OutlinedButton(onClick = { undoMove() }, enabled = positionHistory.isNotEmpty(), modifier = Modifier.weight(1f), border = BorderStroke(1.dp, Gold)) {
                        Text("Undo", color = Ivory, fontSize = 11.sp)
                    }
                    Button(onClick = { resetGame() }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Night)) {
                        Icon(Icons.Default.Refresh, null); Spacer(Modifier.width(5.dp)); Text("New game", fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("MOVE HISTORY", color = Gold, fontSize = 9.sp, letterSpacing = 1.5.sp, modifier = Modifier.weight(1f))
                    Text("$moves half-moves", color = Color.Gray, fontSize = 10.sp)
                }
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().heightIn(min = 76.dp, max = 140.dp).background(Panel, RoundedCornerShape(9.dp)).padding(14.dp), contentAlignment = Alignment.Center) {
                    if (moveHistory.isEmpty()) {
                        Text("Your story begins with the first move.", color = Color(0xFFAAA69A), fontSize = 12.sp, textAlign = TextAlign.Center)
                    } else {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                            moveHistory.takeLast(6).forEach { entry ->
                                Text(entry, color = Color(0xFFAAA69A), fontSize = 11.sp, modifier = Modifier.padding(vertical = 2.dp))
                            }
                        }
                    }
                }
                Text("© 2026 HONEY'S GAMBIT  ·  MADE FOR THE LOVE OF THE GAME", color = Color(0xFF77756B), fontSize = 8.sp, letterSpacing = 1.sp, modifier = Modifier.padding(vertical = 14.dp))
            }
        }
    }
}
