package com.honeysgambit.app

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import java.util.Calendar
import kotlin.random.Random
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Square
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.storyDataStore by preferencesDataStore(name = "honey_story_progress")

enum class StoryAudioChannel { MUSIC, AMBIENCE_SFX }

data class AudioCue(
    val assetName: String,
    val channel: StoryAudioChannel,
    val startAtMillis: Long = 0L,
    val volume: Float = 1f,
    val exclusive: Boolean = false
)

sealed interface UnlockCondition {
    data object Always : UnlockCondition
    data object FirstGamePlayed : UnlockCondition
    data object FirstWinOrLoss : UnlockCondition
    data class GamesPlayed(val count: Int) : UnlockCondition
}

data class StoryScene(
    val id: String,
    val durationMillis: Long,
    val caption: String,
    val gentlemanState: String,
    val herState: String,
    val background: StoryBackground,
    val audioCues: List<AudioCue> = emptyList()
)

enum class StoryBackground { RAIN_CORRIDOR, CALENDAR_COURTYARD, HOSTEL_CHESS, CHALLENGE, GAMBIT_BOARD, CHECKMATE, HONEYCOMB }

data class ReplayFrame(
    val ply: Int,
    val san: String,
    val uci: String,
    val fen: String
)

data class ReplayScene(val pgn: String, val frames: List<ReplayFrame>)

data class StoryChapter(
    val id: Int,
    val title: String,
    val durationSeconds: Int,
    val scenes: List<StoryScene>,
    val unlockCondition: UnlockCondition
)

data class StoryProgress(
    val storySeen: Boolean = false,
    val lastChapter: Int = 1,
    val unlockedChapters: Set<Int> = setOf(1, 2, 3, 4),
    val audioMuted: Boolean = false,
    val musicVolume: Float = .82f,
    val ambienceVolume: Float = .62f,
    val musicMuted: Boolean = false,
    val ambienceMuted: Boolean = false,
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
        val muted = booleanPreferencesKey("audio_muted")
        val musicVolume = floatPreferencesKey("music_volume")
        val ambienceVolume = floatPreferencesKey("ambience_volume")
        val musicMuted = booleanPreferencesKey("music_muted")
        val ambienceMuted = booleanPreferencesKey("ambience_muted")
        val games = intPreferencesKey("games_played")
        val firstResult = booleanPreferencesKey("has_first_win_or_loss")
    }

    val progress: Flow<StoryProgress> = context.storyDataStore.data.map { prefs ->
        StoryProgress(
            storySeen = prefs[Keys.seen] ?: false,
            lastChapter = (prefs[Keys.chapter] ?: 1).coerceIn(1, 7),
            unlockedChapters = (prefs[Keys.unlocked] ?: setOf("1", "2", "3", "4"))
                .mapNotNull { it.toIntOrNull() }.filter { it in 1..7 }.toSet(),
            audioMuted = prefs[Keys.muted] ?: false,
            musicVolume = (prefs[Keys.musicVolume] ?: .82f).coerceIn(0f, 1f),
            ambienceVolume = (prefs[Keys.ambienceVolume] ?: .62f).coerceIn(0f, 1f),
            musicMuted = prefs[Keys.musicMuted] ?: false,
            ambienceMuted = prefs[Keys.ambienceMuted] ?: false,
            gamesPlayed = prefs[Keys.games] ?: 0,
            hasFirstWinOrLoss = prefs[Keys.firstResult] ?: false
        )
    }

    suspend fun markSeen() { context.storyDataStore.edit { it[Keys.seen] = true } }
    suspend fun setLastChapter(chapter: Int) {
        context.storyDataStore.edit { it[Keys.chapter] = chapter.coerceIn(1, 7) }
    }
    suspend fun setMuted(muted: Boolean) {
        context.storyDataStore.edit { it[Keys.muted] = muted }
    }
    suspend fun setVolumes(music: Float, ambience: Float) {
        context.storyDataStore.edit {
            it[Keys.musicVolume] = music.coerceIn(0f, 1f)
            it[Keys.ambienceVolume] = ambience.coerceIn(0f, 1f)
        }
    }
    suspend fun setChannelMuted(channel: StoryAudioChannel, muted: Boolean) {
        context.storyDataStore.edit {
            if (channel == StoryAudioChannel.MUSIC) it[Keys.musicMuted] = muted
            else it[Keys.ambienceMuted] = muted
        }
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

    suspend fun resetPlayback() {
        // Deliberately does not clear milestone unlocks or the story-seen flag.
        context.storyDataStore.edit { it[Keys.chapter] = 1 }
    }
}

const val CINEMATIC_CHECKMATE_FEN = "8/8/8/8/8/2k5/1q6/K7 w - - 0 1"

const val HONEYS_GAMBIT_PGN = """
[Event "The Gambit"]
[Date "2021.11.14"]
[White "The Gentleman"]
[Black "Her"]
[Result "*"]

1. e4 e5 2. Qh5 Nc6 3. Qxf7+ Kxf7 *
"""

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
            ?: error("Invalid story replay move: $uci")
        board.doMove(move)
        frames.add(ReplayFrame(ply, san, uci, board.fen))
    }
    return frames
}

/**
 * Creates a deterministic, legal cinematic continuation from the remembered Kxf7 position.
 * It is explicitly not represented as the historical game record.
 */
fun generateCinematicBlackMate(startFen: String = buildGambitReplayFrames().last().fen): List<ReplayFrame> {
    fun materialForBlack(position: Board): Int {
        var score = 0
        for (square in Square.values()) {
            val piece = position.getPiece(square)
            if (piece == com.github.bhlangonijr.chesslib.Piece.NONE) continue
            val value = when {
                piece.name.endsWith("PAWN") -> 100
                piece.name.endsWith("KNIGHT") -> 320
                piece.name.endsWith("BISHOP") -> 335
                piece.name.endsWith("ROOK") -> 500
                piece.name.endsWith("QUEEN") -> 900
                else -> 20_000
            }
            score += if (piece.name.startsWith("BLACK")) value else -value
        }
        return score
    }

    repeat(64) { attempt ->
        val board = Board()
        board.loadFromFen(startFen)
        val random = Random(20211114 + attempt * 7919)
        val frames = mutableListOf(ReplayFrame(0, "After Kxf7", "", board.fen))
        for (ply in 1..120) {
            if (board.isMated) {
                if (board.fen.split(" ").getOrNull(1) == "w") return frames
                break
            }
            if (board.isDraw || board.isStaleMate) break
            val legal = board.legalMoves()
            if (legal.isEmpty()) break
            val sideToMove = board.fen.split(" ").getOrNull(1)
            val move = if (sideToMove == "b") {
                val candidates = legal.shuffled(random).take(minOf(4, legal.size))
                candidates.maxByOrNull { candidate ->
                    val trial = Board()
                    trial.loadFromFen(board.fen)
                    trial.doMove(candidate)
                    materialForBlack(trial) + if (trial.isKingAttacked) 65 else 0
                } ?: legal.random(random)
            } else {
                legal.random(random)
            }
            val uci = "${move.from.toString().lowercase()}-${move.to.toString().lowercase()}"
            board.doMove(move)
            frames.add(ReplayFrame(ply, uci, uci, board.fen))
            if (board.isMated && board.fen.split(" ").getOrNull(1) == "w") return frames
        }
    }
    return emptyList()
}

private val storyChapters = listOf(
    StoryChapter(1, "14 November 2021", 20, listOf(
        StoryScene("first_sighting", 20_000, "14 November 2021. It was raining. I saw her for the first time. I didn't say a word.",
            "STILL_IN_RAIN", "WALK_PAST", StoryBackground.RAIN_CORRIDOR,
            listOf(AudioCue("story_music_ch01", StoryAudioChannel.MUSIC), AudioCue("story_ambience_ch01", StoryAudioChannel.AMBIENCE_SFX)))
    ), UnlockCondition.Always),
    StoryChapter(2, "The Months of Silence", 20, listOf(
        StoryScene("months_silence", 20_000, "For months, I found reasons to be near her. Never the courage to speak.",
            "HALF_WAVE_THEN_DROP", "WALK_PAST", StoryBackground.CALENDAR_COURTYARD,
            listOf(AudioCue("story_music_ch02", StoryAudioChannel.MUSIC), AudioCue("story_ambience_ch02", StoryAudioChannel.AMBIENCE_SFX)))
    ), UnlockCondition.Always),
    StoryChapter(3, "The Board in the Hostel", 15, listOf(
        StoryScene("hostel_board", 15_000, "Then one evening — she was playing chess.",
            "HESITATE_THEN_APPROACH", "SIT_AND_PLAY", StoryBackground.HOSTEL_CHESS,
            listOf(AudioCue("story_music_ch03", StoryAudioChannel.MUSIC), AudioCue("story_ambience_ch03", StoryAudioChannel.AMBIENCE_SFX)))
    ), UnlockCondition.Always),
    StoryChapter(4, "The Challenge", 15, listOf(
        StoryScene("the_challenge", 15_000, "'Fancy a game?' She smiled. 'You're on.'",
            "GESTURE_TO_CHAIR", "AMUSED_AND_SLIDE_BOARD", StoryBackground.CHALLENGE,
            listOf(AudioCue("story_music_ch04", StoryAudioChannel.MUSIC), AudioCue("story_ambience_ch04", StoryAudioChannel.AMBIENCE_SFX)))
    ), UnlockCondition.Always),
    StoryChapter(5, "The Gambit", 35, listOf(
        StoryScene("queen_sacrifice", 35_000, "On move three, I gave away my queen. Not because I had to — because I wanted her to win.",
            "SACRIFICE_QUEEN", "CAPTURE_QUEEN", StoryBackground.GAMBIT_BOARD,
            listOf(AudioCue("story_music_ch05", StoryAudioChannel.MUSIC), AudioCue("story_ambience_ch05", StoryAudioChannel.AMBIENCE_SFX),
                AudioCue("story_sfx_queen_capture_chime", StoryAudioChannel.AMBIENCE_SFX, exclusive = true)))
    ), UnlockCondition.FirstGamePlayed),
    StoryChapter(6, "Checkmate, Willingly", 20, listOf(
        StoryScene("cinematic_continuation", 20_000, "I lost the game. I won something far better.",
            "QUIET_EXHALE", "WARM_GAZE_AND_SETTLE", StoryBackground.CHECKMATE,
            listOf(AudioCue("story_music_ch06", StoryAudioChannel.MUSIC), AudioCue("story_ambience_ch06", StoryAudioChannel.AMBIENCE_SFX)))
    ), UnlockCondition.FirstWinOrLoss),
    StoryChapter(7, "Honey's Gambit", 20, listOf(
        StoryScene("title_card", 20_000, "For my wife — the queen I'd sacrifice again, every time.",
            "TITLE_SILHOUETTE", "TITLE_SILHOUETTE", StoryBackground.HONEYCOMB,
            listOf(AudioCue("story_music_ch07", StoryAudioChannel.MUSIC), AudioCue("story_ambience_ch07", StoryAudioChannel.AMBIENCE_SFX),
                AudioCue("story_sfx_honey_drop", StoryAudioChannel.AMBIENCE_SFX, exclusive = true)))
    ), UnlockCondition.GamesPlayed(10))
)

internal fun systemReduceMotion(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
}.getOrDefault(false)


fun isStoryAnniversaryToday(): Boolean {
    val calendar = Calendar.getInstance()
    return calendar.get(Calendar.MONTH) == Calendar.NOVEMBER &&
        calendar.get(Calendar.DAY_OF_MONTH) == 14
}

@Composable
fun StoryAnniversaryCard(audio: StoryAudioController, onReplay: () -> Unit, onContinue: () -> Unit) {
    val years = (Calendar.getInstance().get(Calendar.YEAR) - 2021).coerceAtLeast(1)
    LaunchedEffect(Unit) { audio.playAnniversaryRain() }
    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(
            listOf(Color(0xFF303B49), Color(0xFF191B27), Color(0xFF100F17))
        )).padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("14 NOVEMBER", color = Color(0xFFF2A93B), fontSize = 10.sp, letterSpacing = 3.sp)
            Spacer(Modifier.height(18.dp))
            Text("$years years ago today…", color = Color(0xFFFFF6E5), fontSize = 28.sp,
                fontWeight = FontWeight.Light, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Text("It was raining. And everything began with a glance.",
                color = Color(0xFFE1D6C9), fontSize = 14.sp, textAlign = TextAlign.Center, lineHeight = 22.sp)
            Spacer(Modifier.height(34.dp))
            Button(onClick = {
                audio.fadeOutAndPause(500L) { onReplay() }
            }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                .semantics { contentDescription = "Replay our love story" },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF2A93B), contentColor = Color(0xFF3B2412))) {
                Text("REPLAY OUR STORY", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = {
                audio.fadeOutAndPause(500L) { onContinue() }
            }, modifier = Modifier.heightIn(min = 48.dp)
                .semantics { contentDescription = "Continue to the chess app" }) {
                Text("CONTINUE TO PLAY", color = Color(0xFFFFF6E5))
            }
        }
    }
}

@Composable
fun StoryPlayer(
    store: StoryProgressStore,
    audio: StoryAudioController,
    onContinueToPlay: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val progress by store.progress.collectAsState(initial = StoryProgress())
    val reduceMotion = remember { systemReduceMotion(context) }
    var isResumed by remember { mutableStateOf(true) }
    var chapterIndex by remember { mutableIntStateOf(0) }
    var sceneIndex by remember { mutableIntStateOf(0) }
    var thirdMoveRevealed by remember { mutableStateOf(false) }
    var replayPly by remember { mutableIntStateOf(4) }
    var showChapterPicker by remember { mutableStateOf(false) }
    var showAudioSettings by remember { mutableStateOf(false) }
    var cinematicFrames by remember { mutableStateOf<List<ReplayFrame>>(emptyList()) }
    var cinematicFrameIndex by remember { mutableIntStateOf(0) }
    var editMusicVolume by remember { mutableFloatStateOf(progress.musicVolume) }
    var editAmbienceVolume by remember { mutableFloatStateOf(progress.ambienceVolume) }
    var sceneRemainingMillis by remember(sceneIndex, chapterIndex) { mutableLongStateOf(0L) }
    var sceneStartElapsed by remember { mutableLongStateOf(0L) }
    val honeycombTransition = remember { Animatable(1f) }
    var hasEnteredStory by remember { mutableStateOf(false) }
    val replayFrames = remember { buildGambitReplayFrames() }

    val chapter = storyChapters[chapterIndex]
    val scene = chapter.scenes[sceneIndex]
    val unlocked = chapter.id in progress.unlockedChapters || chapter.unlockCondition == UnlockCondition.Always

    fun exitStory() {
        scope.launch { store.markSeen() }
        audio.fadeOutAndPause(600L) { onContinueToPlay() }
    }

    fun nextScene(forceChapterFiveContinue: Boolean = false) {
        if (chapter.id == 5 && !forceChapterFiveContinue) return
        if (sceneIndex < chapter.scenes.lastIndex) {
            sceneIndex++
        } else if (chapterIndex < storyChapters.lastIndex) {
            val next = storyChapters[chapterIndex + 1]
            if (next.id in progress.unlockedChapters || next.unlockCondition == UnlockCondition.Always) {
                chapterIndex++
                sceneIndex = 0
                thirdMoveRevealed = false
                scope.launch { store.setLastChapter(next.id) }
            } else {
                exitStory()
            }
        } else {
            exitStory()
        }
    }

    LaunchedEffect(Unit) { audio.restartFromBeginning(preserveRainIntro = true) }
    LaunchedEffect(chapter.id) {
        if (chapter.id > 1) audio.playChapter(chapter.id)
    }
    LaunchedEffect(chapter.id) {
        if (hasEnteredStory && !reduceMotion) {
            honeycombTransition.snapTo(0f)
            honeycombTransition.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
        }
        hasEnteredStory = true
    }
    LaunchedEffect(chapter.id) {
        if (chapter.id == 6) {
            val frames = withContext(Dispatchers.Default) { generateCinematicBlackMate() }
            cinematicFrames = frames
            cinematicFrameIndex = 0
            if (frames.isNotEmpty()) {
                if (reduceMotion) {
                    cinematicFrameIndex = frames.lastIndex
                } else {
                    val step = maxOf(1, frames.lastIndex / 35)
                    for (index in frames.indices step step) {
                        while (!isResumed) kotlinx.coroutines.delay(100L)
                        cinematicFrameIndex = index
                        var frameDelay = 180L
                        while (frameDelay > 0L) {
                            if (isResumed) {
                                val part = minOf(30L, frameDelay)
                                kotlinx.coroutines.delay(part)
                                if (isResumed) frameDelay -= part
                            } else kotlinx.coroutines.delay(100L)
                        }
                    }
                    cinematicFrameIndex = frames.lastIndex
                }
            }
        } else {
            cinematicFrames = emptyList()
            cinematicFrameIndex = 0
        }
    }
    LaunchedEffect(progress.audioMuted) { audio.setMuted(progress.audioMuted) }
    LaunchedEffect(progress.musicVolume) { audio.setMusicVolume(progress.musicVolume) }
    LaunchedEffect(progress.ambienceVolume) { audio.setAmbienceVolume(progress.ambienceVolume) }
    LaunchedEffect(progress.musicMuted) { audio.setMusicMuted(progress.musicMuted) }
    LaunchedEffect(progress.ambienceMuted) { audio.setAmbienceMuted(progress.ambienceMuted) }
    LaunchedEffect(scene.id) { audio.duckForCaption() }
    LaunchedEffect(chapter.id, isResumed) {
        when (chapter.id) {
            2 -> repeat(4) {
                kotlinx.coroutines.delay(4_000L)
                if (isResumed) audio.playEffect("story_sfx_page_turn")
            }
            3 -> repeat(2) {
                kotlinx.coroutines.delay(5_000L)
                if (isResumed) audio.playEffect("story_sfx_wood_click")
            }
            4 -> {
                kotlinx.coroutines.delay(6_500L)
                if (isResumed) audio.playEffect("story_sfx_clock_tick")
            }
            6 -> {
                kotlinx.coroutines.delay(14_000L)
                if (isResumed) audio.playEffect("story_sfx_final_piece")
            }
            7 -> {
                kotlinx.coroutines.delay(16_500L)
                if (isResumed) audio.playEffect("story_sfx_honey_drop")
            }
        }
    }
    LaunchedEffect(chapterIndex, sceneIndex, isResumed) {
        if (chapter.id != 5 && isResumed) {
            if (sceneRemainingMillis <= 0L) sceneRemainingMillis = scene.durationMillis
            sceneStartElapsed = SystemClock.elapsedRealtime()
            kotlinx.coroutines.delay(sceneRemainingMillis)
            sceneStartElapsed = 0L
            sceneRemainingMillis = 0L
            nextScene()
        }
    }
    DisposableEffect(audio, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    if (sceneStartElapsed > 0L && chapter.id != 5) {
                        val elapsed = (SystemClock.elapsedRealtime() - sceneStartElapsed).coerceAtLeast(0L)
                        sceneRemainingMillis = (sceneRemainingMillis - elapsed).coerceAtLeast(0L)
                        sceneStartElapsed = 0L
                    }
                    isResumed = false
                    audio.pause()
                }
                Lifecycle.Event.ON_START -> {
                    isResumed = true
                    audio.resume()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF111018))) {
        StorySceneArtwork(
            background = scene.background,
            reducedMotion = reduceMotion,
            modifier = Modifier.fillMaxSize()
                .semantics {
                    contentDescription = when (scene.background) {
                        StoryBackground.RAIN_CORRIDOR -> "Rainy campus corridor at dusk. The Gentleman stands still in a charcoal three-piece suit while Her passes in a black abaya and niqab; only her warm brown eyes are visible."
                        StoryBackground.CALENDAR_COURTYARD -> "The months of silence. The Gentleman in his charcoal suit and Her in her flowing black abaya pass through a rain-softened courtyard."
                        StoryBackground.HOSTEL_CHESS -> "Warm hostel room with a chessboard and string lights. Her sits with her black abaya pooled around her; the Gentleman approaches."
                        StoryBackground.CHALLENGE -> "The Gentleman gestures toward an empty chair. Her responds with expressive warm brown eyes, her face respectfully covered by a niqab."
                        StoryBackground.GAMBIT_BOARD -> "The queen sacrifice chessboard. The Gentleman reaches toward the board; Her watches with only her eyes visible."
                        StoryBackground.CHECKMATE -> "The cinematic checkmate tableau. Her abaya settles as the Gentleman stands composed in his three-piece suit."
                        StoryBackground.HONEYCOMB -> "Honeycomb title card with the silhouettes of the Gentleman and Her."
                    }
                }
                .clickable { nextScene() }
        )
        if (!reduceMotion && honeycombTransition.value < 1f) {
            HoneycombTransitionOverlay(honeycombTransition.value)
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { showAudioSettings = true },
                    modifier = Modifier.semantics { contentDescription = "Open story music and ambience settings" }) {
                    Text("MIX", color = Color(0xFFFFE4B1), fontSize = 10.sp)
                }
                TextButton(onClick = { showChapterPicker = true },
                    modifier = Modifier.semantics { contentDescription = "Choose an unlocked story chapter" }) {
                    Text("CHAPTERS", color = Color(0xFFFFE4B1), fontSize = 10.sp)
                }
                TextButton(onClick = {
                    scope.launch { store.setMuted(!progress.audioMuted) }
                }, modifier = Modifier.semantics {
                    contentDescription = if (progress.audioMuted) "Unmute story audio" else "Mute story audio"
                }) {
                    Text(if (progress.audioMuted) "♪ OFF" else "♪ ON", color = Color(0xFFFFE4B1), fontSize = 12.sp)
                }
                TextButton(onClick = ::exitStory, modifier = Modifier.semantics { contentDescription = "Skip story and continue to play" }) {
                    Text("SKIP", color = Color(0xFFFFE4B1), fontSize = 12.sp, letterSpacing = 1.5.sp)
                }
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center
            ) {
                Spacer(Modifier.height(12.dp))
                Column(Modifier.fillMaxWidth().background(Color(0xD91A1718), RoundedCornerShape(16.dp))
                    .border(1.dp, Color(0x66F2A93B), RoundedCornerShape(16.dp)).padding(18.dp)) {
                Text("CHAPTER ${chapter.id} OF 7", color = Color(0xFFF2A93B), fontSize = 9.sp, letterSpacing = 2.sp)
                Text(chapter.title, color = Color(0xFFFFF6E5), fontSize = 23.sp, fontWeight = FontWeight.SemiBold,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Serif)
                if (chapter.id == 2) {
                    Text("NOVEMBER  →  DECEMBER  →  JANUARY  →  FEBRUARY",
                        color = Color(0xFFF2A93B), fontSize = 8.sp, letterSpacing = 1.sp)
                }
                Spacer(Modifier.height(10.dp))
                Text(scene.caption, color = Color(0xFFFFF6E5), fontSize = 15.sp, lineHeight = 23.sp,
                    textAlign = TextAlign.Start)
                if (chapter.id == 6) {
                    Spacer(Modifier.height(12.dp))
                    val frame = cinematicFrames.getOrNull(cinematicFrameIndex)
                    StoryReplayBoard(
                        fen = frame?.fen ?: CINEMATIC_CHECKMATE_FEN,
                        moveLabel = frame?.let { "CINEMATIC MOVE ${it.ply}" } ?: "CINEMATIC CHECKMATE"
                    )
                    Text("A legal cinematic continuation from the queen capture — not a record of the original game's remaining moves.",
                        color = Color(0xFFBDB3A7), fontSize = 10.sp, lineHeight = 14.sp)
                }
                if (chapter.id == 7) {
                    Text("HONEY'S GAMBIT", color = Color(0xFFF2A93B), fontSize = 25.sp,
                        fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
                }
                if (chapter.id == 5) {
                    Spacer(Modifier.height(14.dp))
                    StoryReplayBoard(fen = replayFrames[replayPly].fen, moveLabel = replayFrames[replayPly].san)
                    Spacer(Modifier.height(12.dp))
                    if (!thirdMoveRevealed) {
                        Button(onClick = {
                            scope.launch {
                                for (ply in 5..6) {
                                    var remaining = 850L
                                    while (remaining > 0L) {
                                        if (isResumed) {
                                            val step = minOf(50L, remaining)
                                            kotlinx.coroutines.delay(step)
                                            if (isResumed) remaining -= step
                                        } else {
                                            kotlinx.coroutines.delay(100L)
                                        }
                                    }
                                    replayPly = ply
                                    if (ply == 5) audio.playEffect("story_sfx_queen_slide")
                                    if (ply == 6) {
                                        audio.playEffect("story_sfx_queen_capture_chime")
                                        var exhaleDelay = 350L
                                        while (exhaleDelay > 0L) {
                                            if (isResumed) {
                                                val step = minOf(50L, exhaleDelay)
                                                kotlinx.coroutines.delay(step)
                                                if (isResumed) exhaleDelay -= step
                                            } else kotlinx.coroutines.delay(100L)
                                        }
                                        audio.playEffect("story_sfx_gentle_exhale")
                                    }
                                }
                                thirdMoveRevealed = true
                            }
                        },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { contentDescription = "Watch the third chess move and queen sacrifice" },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF2A93B), contentColor = Color(0xFF3B2412))) {
                            Text("WATCH THE THIRD MOVE", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text("1. e4 e5   2. Qh5 Nc6   3. Qxf7+ Kxf7", color = Color(0xFFFFD58C), fontSize = 12.sp)
                        Text("Her king captures the queen. The game continues beyond this remembered moment.",
                            color = Color(0xFFFFF6E5), fontSize = 11.sp)
                        Button(onClick = { nextScene(forceChapterFiveContinue = true) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { contentDescription = "Continue the story after the queen is captured" },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF2A93B), contentColor = Color(0xFF3B2412))) {
                            Text("CONTINUE", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                }
                Spacer(Modifier.height(12.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = {
                    chapterIndex = 0
                    sceneIndex = 0
                    thirdMoveRevealed = false
                    replayPly = 4
                    audio.restartFromBeginning()
                    scope.launch { store.resetPlayback() }
                }, modifier = Modifier.weight(1f).heightIn(min = 52.dp).semantics { contentDescription = "Replay the story from Chapter 1" },
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF3B2412)),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFFFFF6E5), contentColor = Color(0xFF3B2412))) {
                    Text("Replay", fontWeight = FontWeight.Bold)
                }
                Button(onClick = ::exitStory, modifier = Modifier.weight(1.45f).heightIn(min = 52.dp).semantics { contentDescription = "Continue to play chess" },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF2A93B), contentColor = Color(0xFF3B2412))) {
                    Text("Continue to Play", fontWeight = FontWeight.Bold)
                }
            }
        }
    }


    if (showAudioSettings) {
        AlertDialog(
            onDismissRequest = { showAudioSettings = false },
            containerColor = Color(0xFF211D1B),
            title = { Text("STORY SOUND", color = Color(0xFFF2A93B)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("MUSIC", color = Color(0xFFFFF6E5), fontWeight = FontWeight.Bold)
                    Slider(value = editMusicVolume, onValueChange = { editMusicVolume = it },
                        onValueChangeFinished = { scope.launch { store.setVolumes(editMusicVolume, editAmbienceVolume) } },
                        valueRange = 0f..1f)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Mute music", color = Color(0xFFFFF6E5), modifier = Modifier.weight(1f))
                        Switch(checked = progress.musicMuted, onCheckedChange = {
                            scope.launch { store.setChannelMuted(StoryAudioChannel.MUSIC, it) }
                        })
                    }
                    Divider(color = Color(0x55F2A93B))
                    Text("AMBIENCE & EFFECTS", color = Color(0xFFFFF6E5), fontWeight = FontWeight.Bold)
                    Slider(value = editAmbienceVolume, onValueChange = { editAmbienceVolume = it },
                        onValueChangeFinished = { scope.launch { store.setVolumes(editMusicVolume, editAmbienceVolume) } },
                        valueRange = 0f..1f)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Mute ambience & effects", color = Color(0xFFFFF6E5), modifier = Modifier.weight(1f))
                        Switch(checked = progress.ambienceMuted, onCheckedChange = {
                            scope.launch { store.setChannelMuted(StoryAudioChannel.AMBIENCE_SFX, it) }
                        })
                    }
                    Text("Master mute is controlled by the speaker button at the top of the story.",
                        color = Color(0xFFBDB3A7), fontSize = 11.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { showAudioSettings = false }) { Text("DONE", color = Color(0xFFF2A93B)) }
            }
        )
    }

    if (showChapterPicker) {
        AlertDialog(
            onDismissRequest = { showChapterPicker = false },
            containerColor = Color(0xFF211D1B),
            title = { Text("OUR STORY", color = Color(0xFFF2A93B)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    storyChapters.forEach { item ->
                        val available = item.id in progress.unlockedChapters || item.unlockCondition == UnlockCondition.Always
                        TextButton(
                            onClick = {
                                if (available) {
                                    chapterIndex = item.id - 1
                                    sceneIndex = 0
                                    thirdMoveRevealed = false
                                    replayPly = 4
                                    showChapterPicker = false
                                    if (item.id == 1) audio.restartFromBeginning()
                                    scope.launch { store.setLastChapter(item.id) }
                                }
                            },
                            enabled = available,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (available) "${item.id}. ${item.title}" else "${item.id}. ${item.title}  ·  LOCKED",
                                color = if (available) Color(0xFFFFF6E5) else Color(0xFF827B72)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showChapterPicker = false }) { Text("CLOSE", color = Color(0xFFF2A93B)) }
            }
        )
    }

}


@Composable
private fun HoneycombTransitionOverlay(progress: Float) {
    Canvas(Modifier.fillMaxSize()) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val maxDistance = kotlin.math.sqrt(center.x * center.x + center.y * center.y)
        val baseRadius = size.minDimension * .045f
        for (row in -9..9) for (col in -8..8) {
            val x = col.toFloat() * baseRadius * 1.72f + if (row % 2 == 0) 0f else baseRadius * .86f
            val y = row.toFloat() * baseRadius * 1.5f
            val point = Offset(center.x + x, center.y + y)
            val distance = kotlin.math.sqrt(x * x + y * y) / maxDistance
            val wave = (progress * 1.55f - distance * .9f).coerceIn(0f, 1f)
            val radius = baseRadius * (.35f + progress * .9f)
            val path = Path()
            for (side in 0..5) {
                val angle = Math.PI / 3.0 * side
                val vertex = Offset(
                    point.x + kotlin.math.cos(angle).toFloat() * radius,
                    point.y + kotlin.math.sin(angle).toFloat() * radius
                )
                if (side == 0) path.moveTo(vertex.x, vertex.y) else path.lineTo(vertex.x, vertex.y)
            }
            path.close()
            drawPath(path, Color(0xFFF2A93B).copy(alpha = (1f - progress) * wave * .68f),
                style = Stroke(width = 2f))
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


@Composable
fun StoryAudioSettingsDialog(
    store: StoryProgressStore,
    audio: StoryAudioController,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val progress by store.progress.collectAsState(initial = StoryProgress())
    var musicVolume by remember(progress.musicVolume) { mutableFloatStateOf(progress.musicVolume) }
    var ambienceVolume by remember(progress.ambienceVolume) { mutableFloatStateOf(progress.ambienceVolume) }
    LaunchedEffect(progress.audioMuted) { audio.setMuted(progress.audioMuted) }
    LaunchedEffect(progress.musicMuted) { audio.setMusicMuted(progress.musicMuted) }
    LaunchedEffect(progress.ambienceMuted) { audio.setAmbienceMuted(progress.ambienceMuted) }
    LaunchedEffect(progress.musicVolume) { audio.setMusicVolume(progress.musicVolume) }
    LaunchedEffect(progress.ambienceVolume) { audio.setAmbienceVolume(progress.ambienceVolume) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF211D1B),
        title = { Text("STORY AUDIO SETTINGS", color = Color(0xFFF2A93B)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Master mute", color = Color(0xFFFFF6E5), modifier = Modifier.weight(1f))
                    Switch(checked = progress.audioMuted, onCheckedChange = { scope.launch { store.setMuted(it) } })
                }
                Divider(color = Color(0x55F2A93B))
                Text("MUSIC VOLUME", color = Color(0xFFFFF6E5), fontWeight = FontWeight.Bold)
                Slider(value = musicVolume, onValueChange = { musicVolume = it },
                    onValueChangeFinished = { scope.launch { store.setVolumes(musicVolume, ambienceVolume) } },
                    valueRange = 0f..1f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Mute music", color = Color(0xFFFFF6E5), modifier = Modifier.weight(1f))
                    Switch(checked = progress.musicMuted, onCheckedChange = {
                        scope.launch { store.setChannelMuted(StoryAudioChannel.MUSIC, it) }
                    })
                }
                Divider(color = Color(0x55F2A93B))
                Text("AMBIENCE & EFFECTS VOLUME", color = Color(0xFFFFF6E5), fontWeight = FontWeight.Bold)
                Slider(value = ambienceVolume, onValueChange = { ambienceVolume = it },
                    onValueChangeFinished = { scope.launch { store.setVolumes(musicVolume, ambienceVolume) } },
                    valueRange = 0f..1f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Mute ambience & effects", color = Color(0xFFFFF6E5), modifier = Modifier.weight(1f))
                    Switch(checked = progress.ambienceMuted, onCheckedChange = {
                        scope.launch { store.setChannelMuted(StoryAudioChannel.AMBIENCE_SFX, it) }
                    })
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("DONE", color = Color(0xFFF2A93B)) } }
    )
}
