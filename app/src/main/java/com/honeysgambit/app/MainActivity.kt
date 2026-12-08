package com.honeysgambit.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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

private fun pieceGlyph(piece: Piece): String = when (piece.name) {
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(17, 18, 15)
        window.navigationBarColor = android.graphics.Color.rgb(17, 18, 15)
        setContent { HoneyGambitApp() }
    }
}

@Composable
private fun HoneyGambitApp() {
    val chess = remember { Board() }
    var positionVersion by remember { mutableIntStateOf(0) }
    var selected by remember { mutableIntStateOf(-1) }
    var flipped by remember { mutableStateOf(false) }
    var moves by remember { mutableIntStateOf(0) }
    var selectedMinutes by remember { mutableIntStateOf(5) }
    var clockMenuExpanded by remember { mutableStateOf(false) }
    var whiteSeconds by remember { mutableIntStateOf(300) }
    var blackSeconds by remember { mutableIntStateOf(300) }
    var flagFall by remember { mutableStateOf(false) }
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
    val whiteTurn = chess.sideToMove.name == "WHITE"
    val gameOver = chess.isMated || chess.isStaleMate || chess.isDraw || flagFall

    fun resetGame() {
        chess.loadFromFen("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1")
        selected = -1
        moves = 0
        whiteSeconds = selectedMinutes * 60
        blackSeconds = selectedMinutes * 60
        flagFall = false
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
            Column(
                modifier = Modifier.fillMaxSize().statusBarsPadding()
                    .navigationBarsPadding().padding(horizontal = 18.dp),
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
                    IconButton(onClick = { resetGame() }) {
                        Icon(Icons.Default.Refresh, "New game", tint = Gold)
                    }
                }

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
                        Text("Local two-player", color = Color.Gray, fontSize = 10.sp)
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
                                val isLight = (row + col) % 2 == 0
                                val squareColor = when {
                                    selected == index -> Color(0xFFD3B15E)
                                    isLight -> LightSquare
                                    else -> DarkSquare
                                }
                                Box(
                                    Modifier.weight(1f).aspectRatio(1f).padding(0.5.dp)
                                        .background(squareColor)
                                        .clickable(enabled = !gameOver) {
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
                                        Box(
                                            Modifier.size(10.dp).background(Color(0xFF554A32), RoundedCornerShape(50))
                                        )
                                    }
                                    if (piece != Piece.NONE) {
                                        Text(
                                            pieceGlyph(piece),
                                            color = if (piece.name.startsWith("WHITE")) Color.White else Color(0xFF24231F),
                                            fontSize = 29.sp
                                        )
                                    }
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
                Box(Modifier.fillMaxWidth().weight(1f).background(Panel, RoundedCornerShape(9.dp)).padding(14.dp), contentAlignment = Alignment.Center) {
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
