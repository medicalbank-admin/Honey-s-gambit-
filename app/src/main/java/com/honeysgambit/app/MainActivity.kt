package com.honeysgambit.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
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

private val Night = Color(0xFF11120F)
private val Panel = Color(0xFF1B1C17)
private val Gold = Color(0xFFC8A96B)
private val Ivory = Color(0xFFE9E0CE)
private val LightSquare = Color(0xFFE7DDC8)
private val DarkSquare = Color(0xFF9A886B)

private data class Chessman(val glyph: String, val white: Boolean)
private fun startingBoard(): List<Chessman?> {
    val back = listOf("♜","♞","♝","♛","♚","♝","♞","♜")
    return buildList {
        back.forEach { add(Chessman(it, false)) }
        repeat(8) { add(Chessman("♟", false)) }
        repeat(32) { add(null) }
        repeat(8) { add(Chessman("♙", true)) }
        listOf("♖","♘","♗","♕","♔","♗","♘","♖").forEach { add(Chessman(it, true)) }
    }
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
    var board by remember { mutableStateOf(startingBoard()) }
    var selected by remember { mutableIntStateOf(-1) }
    var whiteTurn by remember { mutableStateOf(true) }
    var flipped by remember { mutableStateOf(false) }
    var moves by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("White to move") }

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
                    IconButton(onClick = {
                        board = startingBoard(); selected = -1; whiteTurn = true; moves = 0; message = "White to move"
                    }) { Icon(Icons.Default.Refresh, "New game", tint = Gold) }
                }

                Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(14.dp)).padding(14.dp)) {
                    Text("THE ART OF THE GAME", color = Gold, fontSize = 9.sp, letterSpacing = 2.sp)
                    Text("Every move tells a story.", color = Ivory, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
                    Text("A little strategy. A little romance. A timeless game.", color = Color(0xFFAAA69A), fontSize = 11.sp)
                }
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(9.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (whiteTurn) "♚" else "♔", color = Gold, fontSize = 25.sp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (whiteTurn) "Black player" else "White player", color = Ivory, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                        Text("Your chess room", color = Color.Gray, fontSize = 10.sp)
                    }
                    Text(message.uppercase(), color = Gold, fontSize = 9.sp, letterSpacing = 1.sp)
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
                                val index = if (!flipped) row * 8 + col else (7-row) * 8 + (7-col)
                                val piece = board[index]
                                val isLight = (row + col) % 2 == 0
                                val squareColor = when {
                                    selected == index -> Color(0xFFD3B15E)
                                    isLight -> LightSquare
                                    else -> DarkSquare
                                }
                                Box(
                                    Modifier.weight(1f).aspectRatio(1f).padding(0.5.dp)
                                        .background(squareColor)
                                        .clickable {
                                            if (selected == -1) {
                                                if (piece != null && piece.white == whiteTurn) selected = index
                                            } else if (selected == index) {
                                                selected = -1
                                            } else {
                                                val moving = board[selected]
                                                if (piece != null && piece.white == whiteTurn) {
                                                    selected = index
                                                } else if (moving != null) {
                                                    val next = board.toMutableList()
                                                    next[index] = moving
                                                    next[selected] = null
                                                    board = next
                                                    selected = -1
                                                    whiteTurn = !whiteTurn
                                                    moves++
                                                    message = if (whiteTurn) "White to move" else "Black to move"
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (piece != null) Text(piece.glyph, color = if (piece.white) Color.White else Color(0xFF24231F), fontSize = 29.sp)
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
                    OutlinedButton(onClick = { selected = -1; flipped = !flipped }, modifier = Modifier.weight(1f), border = ButtonDefaults.outlinedButtonBorder.copy(brush = androidx.compose.ui.graphics.SolidColor(Gold))) {
                        Icon(Icons.Default.SwapVert, null, tint = Gold); Spacer(Modifier.width(5.dp)); Text("Flip board", color = Ivory, fontSize = 11.sp)
                    }
                    Button(onClick = { board = startingBoard(); selected = -1; whiteTurn = true; moves = 0; message = "White to move" }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Night)) {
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
                    Text(if (moves == 0) "Your story begins with the first move." else "Moves played: $moves", color = Color(0xFFAAA69A), fontSize = 12.sp, textAlign = TextAlign.Center)
                }
                Text("© 2026 HONEY'S GAMBIT  ·  MADE FOR THE LOVE OF THE GAME", color = Color(0xFF77756B), fontSize = 8.sp, letterSpacing = 1.sp, modifier = Modifier.padding(vertical = 14.dp))
            }
        }
    }
}
