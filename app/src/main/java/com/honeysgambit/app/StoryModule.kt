package com.honeysgambit.app

import android.content.Context
import android.provider.Settings
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Square
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.storyDataStore by preferencesDataStore(name = "honey_story_progress")

enum class StoryBackground { RAIN_CORRIDOR, CALENDAR_COURTYARD, HOSTEL_CHESS, CHALLENGE, GAMBIT_BOARD, CHECKMATE, HONEYCOMB }
data class ReplayFrame(val ply: Int, val san: String, val uci: String, val fen: String)

data class StoryProgress(
    val storySeen: Boolean = false,
    val lastChapter: Int = 1,
    val unlockedChapters: Set<Int> = setOf(1, 2, 3, 4),
    val gamesPlayed: Int = 0,
    val hasFirstWinOrLoss: Boolean = false
)
enum class StoryGameResult { WIN, LOSS, DRAW, ABANDONED }

class StoryProgressStore(private val context: Context) {
    private object Keys {
        val seen = booleanPreferencesKey("story_seen")
        val chapter = intPreferencesKey("last_chapter")
        val unlocked = stringSetPreferencesKey("unlocked_chapters")
        val completedMatchIds = stringSetPreferencesKey("completed_match_ids")
        val games = intPreferencesKey("games_played")
        val firstResult = booleanPreferencesKey("has_first_win_or_loss")
    }
    val progress: Flow<StoryProgress> = context.storyDataStore.data.map { prefs ->
        StoryProgress(
            storySeen = prefs[Keys.seen] ?: false,
            lastChapter = (prefs[Keys.chapter] ?: 1).coerceIn(1, 7),
            unlockedChapters = (prefs[Keys.unlocked] ?: setOf("1", "2", "3", "4"))
                .mapNotNull { it.toIntOrNull() }.filter { it in 1..7 }.toSet(),
            gamesPlayed = prefs[Keys.games] ?: 0,
            hasFirstWinOrLoss = prefs[Keys.firstResult] ?: false
        )
    }
    suspend fun markSeen() { context.storyDataStore.edit { it[Keys.seen] = true } }
    suspend fun setLastChapter(chapter: Int) {
        context.storyDataStore.edit { it[Keys.chapter] = chapter.coerceIn(1, 7) }
    }
    suspend fun recordCompletedGame(result: StoryGameResult, matchId: String? = null) {
        if (result == StoryGameResult.ABANDONED) return
        context.storyDataStore.edit { prefs ->
            if (!matchId.isNullOrBlank()) {
                val completed = prefs[Keys.completedMatchIds] ?: emptySet()
                if (matchId in completed) return@edit
                prefs[Keys.completedMatchIds] = completed + matchId
            }
            val count = (prefs[Keys.games] ?: 0) + 1
            prefs[Keys.games] = count
            val unlocked = (prefs[Keys.unlocked] ?: setOf("1", "2", "3", "4")).toMutableSet()
            unlocked.add("5")
            if (result == StoryGameResult.WIN || result == StoryGameResult.LOSS) {
                unlocked.add("6")
                prefs[Keys.firstResult] = true
            }
            if (count >= 10) unlocked.add("7")
            prefs[Keys.unlocked] = unlocked
        }
    }
}

private data class StaticStoryChapter(
    val id: Int, val title: String, val caption: String,
    val background: StoryBackground, val unlockAt: String? = null
)
private val staticStoryChapters = listOf(
    StaticStoryChapter(1, "14 November 2021",
        "It was a rainy evening on campus. I saw her for the first time in the hostel corridor. I wanted to speak, but not a single word came out.",
        StoryBackground.RAIN_CORRIDOR),
    StaticStoryChapter(2, "The Months of Silence",
        "For months, I found small excuses to be near her. A passing glance, a familiar corridor, one more chance to say hello. Still, I stayed silent.",
        StoryBackground.CALENDAR_COURTYARD),
    StaticStoryChapter(3, "The Board in the Hostel",
        "One evening, I found her playing chess with friends. At last, there was a reason to approach her — a chessboard between us.",
        StoryBackground.HOSTEL_CHESS),
    StaticStoryChapter(4, "The Challenge",
        "I gathered my courage and challenged her to a game. She accepted. For the first time, we had a reason to sit across from one another.",
        StoryBackground.CHALLENGE),
    StaticStoryChapter(5, "The Gambit",
        "The opening was simple: 1. e4 e5 2. Qh5 Nc6. Then, on move three, I deliberately offered my queen: 3. Qxf7+ Kxf7. I let her take it. The queen was a sacrifice I chose to make.",
        StoryBackground.GAMBIT_BOARD, "Play your first game to unlock"),
    StaticStoryChapter(6, "Checkmate, Willingly",
        "I may have lost that game, but the moment became something far more valuable. The gambit was never only about chess — it was about choosing what mattered most.",
        StoryBackground.CHECKMATE, "Finish your first win or loss to unlock"),
    StaticStoryChapter(7, "Honey's Gambit",
        "For my wife — the queen I'd sacrifice again, every time.",
        StoryBackground.HONEYCOMB, "Complete 10 games to unlock")
)

fun buildGambitReplayFrames(): List<ReplayFrame> {
    val board = Board()
    val moves = listOf(
        Triple("e4", "e2e4", 1), Triple("e5", "e7e5", 2),
        Triple("Qh5", "d1h5", 3), Triple("Nc6", "b8c6", 4),
        Triple("Qxf7+", "h5f7", 5), Triple("Kxf7", "e8f7", 6)
    )
    val frames = mutableListOf(ReplayFrame(0, "Start", "", board.fen))
    moves.forEach { (san, uci, ply) ->
        val from = Square.valueOf(uci.substring(0, 2).uppercase())
        val to = Square.valueOf(uci.substring(2, 4).uppercase())
        val move = board.legalMoves().firstOrNull { it.from == from && it.to == to }
            ?: error("Invalid story replay move: " + uci)
        board.doMove(move)
        frames.add(ReplayFrame(ply, san, uci, board.fen))
    }
    return frames
}

internal fun systemReduceMotion(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
}.getOrDefault(false)

@Composable
fun OurStoryScreen(store: StoryProgressStore, onBack: () -> Unit) {
    val progress by store.progress.collectAsState(initial = StoryProgress())
    var selectedChapter by remember { mutableIntStateOf(1) }
    val chapter = staticStoryChapters[selectedChapter - 1]
    val replayFrames = remember { buildGambitReplayFrames() }
    androidx.activity.compose.BackHandler(onBack = onBack)
    LaunchedEffect(selectedChapter) { store.setLastChapter(selectedChapter) }

    Column(Modifier.fillMaxSize().background(Color(0xFF111018))
        .statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹  DASHBOARD", color = Color(0xFFF2A93B)) }
            Spacer(Modifier.weight(1f))
            Text("OUR STORY", color = Color(0xFFFFF6E5), fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            staticStoryChapters.forEach { item ->
                val available = item.id <= 4 || item.id in progress.unlockedChapters
                val chosen = item.id == selectedChapter
                TextButton(onClick = { if (available) selectedChapter = item.id },
                    enabled = available, modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)) {
                    Text(item.id.toString(),
                        color = if (chosen) Color(0xFFFFD58C) else if (available) Color(0xFFE9E0CE) else Color.Gray,
                        fontWeight = if (chosen) FontWeight.ExtraBold else FontWeight.Normal)
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(290.dp)
                .border(1.dp, Color(0x66F2A93B), RoundedCornerShape(18.dp))) {
                StorySceneArtwork(chapter.background, true, Modifier.fillMaxSize())
                Text("CHAPTER " + chapter.id + " / 7", color = Color(0xFFFFE7B8),
                    fontSize = 9.sp, letterSpacing = 2.sp,
                    modifier = Modifier.align(Alignment.TopStart).padding(14.dp)
                        .background(Color(0x990F1016), RoundedCornerShape(6.dp)).padding(8.dp))
            }
            Spacer(Modifier.height(16.dp))
            Column(Modifier.fillMaxWidth().background(Color(0xFF211D1B), RoundedCornerShape(16.dp))
                .border(1.dp, Color(0x66F2A93B), RoundedCornerShape(16.dp)).padding(18.dp)) {
                Text("HONEY'S GAMBIT  ·  LOVE AT FIRST CHECKMATE",
                    color = Color(0xFFF2A93B), fontSize = 8.sp, letterSpacing = 1.4.sp)
                Spacer(Modifier.height(8.dp))
                Text(chapter.title, color = Color(0xFFFFF6E5), fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold, fontFamily = androidx.compose.ui.text.font.FontFamily.Serif)
                Spacer(Modifier.height(12.dp))
                Text(chapter.caption, color = Color(0xFFE8DED2), fontSize = 15.sp, lineHeight = 24.sp)
                if (chapter.id == 5) {
                    Spacer(Modifier.height(14.dp))
                    StoryReplayBoard(replayFrames.last().fen, "3. Qxf7+ Kxf7 · THE QUEEN SACRIFICE")
                    Spacer(Modifier.height(8.dp))
                    Text("The queen was offered intentionally. Her king captured it, and the moment became the heart of this story.",
                        color = Color(0xFFFFD58C), fontSize = 12.sp, lineHeight = 18.sp)
                }
                if (chapter.id == 7) {
                    Spacer(Modifier.height(18.dp))
                    Text("For my wife — the queen I'd sacrifice again, every time.",
                        color = Color(0xFFFFD58C), fontSize = 20.sp, lineHeight = 29.sp,
                        fontWeight = FontWeight.Medium, fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                if (chapter.id > 4 && chapter.id !in progress.unlockedChapters) {
                    Spacer(Modifier.height(12.dp))
                    Text(chapter.unlockAt ?: "Complete the required milestone to unlock this chapter.",
                        color = Color(0xFFBDB3A7), fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { selectedChapter = (selectedChapter - 1).coerceAtLeast(1) },
                enabled = selectedChapter > 1, modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFB99B65))) {
                Text("PREVIOUS", color = Color(0xFFFFF6E5))
            }
            Button(onClick = {
                if (selectedChapter == 7) onBack()
                else {
                    val next = staticStoryChapters[selectedChapter]
                    if (next.id <= 4 || next.id in progress.unlockedChapters) selectedChapter = next.id
                }
            }, enabled = selectedChapter == 7 || (selectedChapter < 7 &&
                (staticStoryChapters[selectedChapter].id <= 4 ||
                    staticStoryChapters[selectedChapter].id in progress.unlockedChapters)),
                modifier = Modifier.weight(1.25f).heightIn(min = 50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF2A93B), contentColor = Color(0xFF3B2412))) {
                Text(if (selectedChapter == 7) "BACK TO DASHBOARD" else "NEXT CHAPTER", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun StorySceneArtwork(
    background: StoryBackground,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val rain = rememberInfiniteTransition(label = "story_rain")
    val animatedRainOffset by rain.animateFloat(0f, 36f,
        animationSpec = infiniteRepeatable(tween(1200), repeatMode = androidx.compose.animation.core.RepeatMode.Restart),
        label = "rain_offset")
    val rainOffset = if (reducedMotion) 0f else animatedRainOffset
    val cameraZoom = remember(background, reducedMotion) { Animatable(1f) }
    LaunchedEffect(background, reducedMotion) {
        cameraZoom.snapTo(1f)
        if (!reducedMotion && (background == StoryBackground.RAIN_CORRIDOR || background == StoryBackground.CHECKMATE)) {
            cameraZoom.animateTo(1.06f, animationSpec = tween(18_000, easing = LinearEasing))
        }
    }
    Canvas(modifier.graphicsLayer {
        scaleX = cameraZoom.value
        scaleY = cameraZoom.value
    }) {
        val w = size.width
        val h = size.height
        val colors = when (background) {
            StoryBackground.RAIN_CORRIDOR, StoryBackground.CALENDAR_COURTYARD -> listOf(Color(0xFF34404E), Color(0xFF171C29), Color(0xFF100F17))
            StoryBackground.HOSTEL_CHESS, StoryBackground.CHALLENGE -> listOf(Color(0xFF644A35), Color(0xFF28202A), Color(0xFF100F17))
            StoryBackground.GAMBIT_BOARD -> listOf(Color(0xFF3A2B25), Color(0xFF1C171A), Color(0xFF100F17))
            StoryBackground.CHECKMATE -> listOf(Color(0xFF51402D), Color(0xFF211B22), Color(0xFF100F17))
            StoryBackground.HONEYCOMB -> listOf(Color(0xFF6A431D), Color(0xFF241A1D), Color(0xFF100F17))
        }
        drawRect(brush = Brush.verticalGradient(colors))
        // Warm corridor lamps and reflective floor highlights.
        if (background == StoryBackground.RAIN_CORRIDOR || background == StoryBackground.CALENDAR_COURTYARD) {
            for (i in 0..3) {
                val x = w * (0.14f + i * 0.24f)
                drawCircle(Color(0x44F2A93B), w * .09f, Offset(x, h * .34f))
                drawCircle(Color(0x99F2A93B), w * .012f, Offset(x, h * .34f))
                drawLine(Color(0x55E8B86C), Offset(x, h * .62f), Offset(x - 22f, h), 2f)
            }
        }
        if (background == StoryBackground.CALENDAR_COURTYARD) {
            // Passing months: four softly lit calendar leaves drifting through the courtyard.
            for (i in 0..3) {
                val x = w * (.12f + i.toFloat() * .21f)
                val y = h * (.16f + (i % 2).toFloat() * .055f)
                drawRoundRect(Color(0xD9FFF6E5), Offset(x, y), androidx.compose.ui.geometry.Size(w * .13f, h * .12f),
                    androidx.compose.ui.geometry.CornerRadius(5f))
                drawLine(Color(0xFFD6B98D), Offset(x + w * .018f, y + h * .035f),
                    Offset(x + w * .112f, y + h * .035f), 2f)
                for (line in 0..2) drawLine(Color(0x887B6A56),
                    Offset(x + w * .02f, y + h * (.06f + line.toFloat() * .018f)),
                    Offset(x + w * .105f, y + h * (.06f + line * .018f)), 1f)
            }
            for (leaf in 0..9) {
                val lx = ((leaf.toFloat() * 97f) % w)
                val ly = h * (.76f + (leaf % 3).toFloat() * .045f)
                drawOval(if (leaf % 2 == 0) Color(0xFF9B5A32) else Color(0xFFD18B3E),
                    Offset(lx, ly), androidx.compose.ui.geometry.Size(w * .025f, h * .012f))
            }
        }
        if (background == StoryBackground.HOSTEL_CHESS) {
            val lights = Path().apply {
                moveTo(w * .08f, h * .15f)
                cubicTo(w * .34f, h * .20f, w * .64f, h * .11f, w * .92f, h * .16f)
            }
            drawPath(lights, Color(0x88E5C58A), style = Stroke(2f))
            for (bulb in 0..7) {
                val x = w * (.10f + bulb.toFloat() * .112f)
                val y = h * (.16f + kotlin.math.sin(bulb.toFloat() * .75f) * .018f)
                drawCircle(Color(0x44F2A93B), w * .025f, Offset(x, y))
                drawCircle(Color(0xFFFFD58C), w * .006f, Offset(x, y))
            }
        }
        if (background == StoryBackground.CHALLENGE) {
            // The empty chair he gestures toward.
            val chairX = w * .78f
            val chairY = h * .53f
            drawRoundRect(Color(0xFF6B4934), Offset(chairX, chairY), androidx.compose.ui.geometry.Size(w * .11f, h * .13f),
                androidx.compose.ui.geometry.CornerRadius(7f))
            drawRect(Color(0xFF5B3C2C), Offset(chairX - w * .012f, chairY + h * .11f),
                androidx.compose.ui.geometry.Size(w * .135f, h * .025f))
            drawLine(Color(0xFF3E2B23), Offset(chairX + w * .01f, chairY + h * .13f),
                Offset(chairX + w * .005f, chairY + h * .27f), 5f)
            drawLine(Color(0xFF3E2B23), Offset(chairX + w * .105f, chairY + h * .13f),
                Offset(chairX + w * .11f, chairY + h * .27f), 5f)
        }
        if (background == StoryBackground.RAIN_CORRIDOR || background == StoryBackground.CALENDAR_COURTYARD ||
            background == StoryBackground.HOSTEL_CHESS) {
            for (i in 0..115) {
                val x = ((i * 83f) % w)
                val y = ((i * 47f + rainOffset * (1f + (i % 4) * .15f)) % h)
                drawLine(Color(0x88B9D1E8), Offset(x, y), Offset(x - 5f, y + 17f), if (i % 5 == 0) 1.5f else .8f)
            }
            drawRect(Color(0x304A5568))
        }
        when (background) {
            StoryBackground.HOSTEL_CHESS, StoryBackground.CHALLENGE, StoryBackground.GAMBIT_BOARD -> {
                val boardW = w * .76f
                val cell = boardW / 8f
                val left = (w - boardW) / 2f
                val top = h * .30f
                for (r in 0..7) for (c in 0..7) {
                    drawRect(if ((r + c) % 2 == 0) Color(0xFFE9DFC9) else Color(0xFF806F5B),
                        Offset(left + c * cell, top + r * cell), androidx.compose.ui.geometry.Size(cell, cell))
                }
                drawRect(Color(0xFFE0BC69), Offset(left, top), androidx.compose.ui.geometry.Size(boardW, boardW), style = Stroke(3f))
                if (background == StoryBackground.GAMBIT_BOARD) {
                    drawCircle(Color(0x88F2A93B), cell * .38f, Offset(left + cell * 5.5f, top + cell * 1.5f))
                }
            }
            StoryBackground.HONEYCOMB -> {
                val radius = w * .085f
                for (row in -2..7) for (col in -1..6) {
                    val cx = col.toFloat() * radius * 1.72f + if (row % 2 == 0) 0f else radius * .86f
                    val cy = row.toFloat() * radius * 1.5f + h * .25f
                    val path = Path()
                    for (k in 0..5) {
                        val angle = Math.PI / 3.0 * k
                        val p = Offset(cx + kotlin.math.cos(angle).toFloat() * radius, cy + kotlin.math.sin(angle).toFloat() * radius)
                        if (k == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                    }
                    path.close()
                    drawPath(path, Color(0x33F2A93B), style = Stroke(2f))
                }
            }
            else -> Unit
        }
        drawStoryCharacterRigs(background, rainOffset / 36f)
    }
}

 
@Composable
private fun StoryReplayBoard(fen: String, moveLabel: String) {
    val board = remember(fen) { Board().apply { loadFromFen(fen) } }
    Column(
        Modifier.fillMaxWidth().background(Color(0xFF211D1B), RoundedCornerShape(10.dp)).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("CHESS REPLAY  ·  $moveLabel", color = Color(0xFFF2A93B),
            fontSize = 8.sp, letterSpacing = 1.sp)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            (0..7).forEach { Text("abcdefgh"[it].toString(), color = Color(0xFFF2A93B), fontSize = 8.sp) }
        }
        Column(Modifier.fillMaxWidth().aspectRatio(1f)) {
            repeat(8) { row ->
                Row(Modifier.weight(1f)) {
                    repeat(8) { col ->
                        val square = Square.valueOf("${('A'.code + col).toChar()}${8 - row}")
                        val piece = board.getPiece(square)
                        Box(
                            Modifier.weight(1f).fillMaxHeight()
                                .background(if ((row + col) % 2 == 0) Color(0xFFE9DFC9) else Color(0xFF806F5B)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (piece != com.github.bhlangonijr.chesslib.Piece.NONE) {
                                ChessPieceArt(piece, Modifier.fillMaxSize(), fontSizeSp = 22)
                            }
                        }
                    }
                }
            }
        }
    }
}


