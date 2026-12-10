package com.honeysgambit.app

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.paint
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Square

private val PlayIvory = Color(0xFFFCF8F2)
private val PlayEspresso = Color(0xFF2C1E16)
private val PlayTaupe = Color(0xFF8A7A70)
private val PlayGold = Color(0xFFE8A34A)
private val PlayRose = Color(0xFFC79A96)
private val PlayCream = Color(0xFFF5EBDD)
private val PlaySage = Color(0xFF7A8B74)

@Composable
fun GamePlayScreen(
    board: Board,
    whiteName: String,
    whiteInitials: String,
    blackName: String,
    blackInitials: String,
    whiteSeconds: Int,
    blackSeconds: Int,
    whiteToMove: Boolean,
    flipped: Boolean,
    selectedIndex: Int,
    legalDestinations: Set<Square>,
    lastMoveSquares: Set<Square>,
    checkedKingSquare: Square?,
    isCheck: Boolean,
    engineThinking: Boolean = false,
    gameFinished: Boolean,
    gameOverHeading: String,
    gameOverResult: String,
    moveHistory: List<String>,
    whiteCountry: String,
    blackCountry: String,
    whiteCapturedPieces: String,
    blackCapturedPieces: String,
    whiteMaterialAdvantage: Int,
    blackMaterialAdvantage: Int,
    allowBoardInput: Boolean,
    moveCount: Int,
    onSquareTap: (Int) -> Unit,
    onFlipBoard: () -> Unit,
    onUndo: () -> Unit,
    onResign: () -> Unit,
    onOfferDraw: () -> Unit,
    onReturnToDashboard: () -> Unit,
    onReview: () -> Unit,
    onRematch: () -> Unit,
    onNewFiveMinute: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize()
            .paint(painterResource(R.drawable.wood_bg), contentScale = ContentScale.Crop)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PlayerCard(
            name = if (flipped) whiteName else blackName,
            initials = if (flipped) whiteInitials else blackInitials,
            clock = if (flipped) whiteSeconds else blackSeconds,
            active = if (flipped) whiteToMove else !whiteToMove,
            modifier = Modifier.fillMaxWidth(),
            countryFlag = countryFlagFor(if (flipped) whiteCountry else blackCountry),
            capturedPieces = if (flipped) whiteCapturedPieces else blackCapturedPieces,
            materialAdvantage = if (flipped) whiteMaterialAdvantage else blackMaterialAdvantage
        )

        Row(
            modifier = Modifier.fillMaxWidth().height(24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (engineThinking && !gameFinished) {
                Text("STOCKFISH IS THINKING…", color = PlayGold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
            } else if (isCheck && !gameFinished) {
                Text(
                    "CHECK!",
                    color = Color(0xFFB65C43),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.5.sp
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val boardSide = minOf(maxWidth, maxHeight)
            ChessBoardView(
                board = board,
                modifier = Modifier.size(boardSide),
                flipped = flipped,
                selectedIndex = selectedIndex,
                legalDestinations = legalDestinations,
                lastMoveSquares = lastMoveSquares,
                checkedKingSquare = if (isCheck) checkedKingSquare else null,
                inputEnabled = allowBoardInput && !gameFinished,
                onSquareTap = onSquareTap
            )
        }

        PlayerCard(
            name = if (flipped) blackName else whiteName,
            initials = if (flipped) blackInitials else whiteInitials,
            clock = if (flipped) blackSeconds else whiteSeconds,
            active = if (flipped) !whiteToMove else whiteToMove,
            modifier = Modifier.fillMaxWidth(),
            countryFlag = countryFlagFor(if (flipped) blackCountry else whiteCountry),
            capturedPieces = if (flipped) blackCapturedPieces else whiteCapturedPieces,
            materialAdvantage = if (flipped) blackMaterialAdvantage else whiteMaterialAdvantage
        )

        Row(
            modifier = Modifier.fillMaxWidth().height(58.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GameAction("Flip board", Icons.Default.SwapVert, onFlipBoard)
            GameAction("Undo", Icons.Default.Undo, onUndo, enabled = moveCount > 0)
            GameAction("Draw", Icons.Default.FavoriteBorder, onOfferDraw)
            GameAction("Resign", Icons.Default.Flag, onResign)
        }
    }

    if (gameFinished) {
        GameOverDialog(
            heading = gameOverHeading,
            result = gameOverResult,
            onRematch = onRematch,
            onNewFiveMinute = onNewFiveMinute,
            onReturnToDashboard = onReturnToDashboard,
            onReview = onReview,
            moveHistory = moveHistory
        )
    }
}

@Composable
private fun GameAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.size(43.dp).clip(CircleShape).background(Color.White)
                .border(1.dp, Color(0xFFE9DED3), CircleShape)
        ) {
            Icon(icon, contentDescription = label, tint = if (enabled) PlayEspresso else PlayTaupe.copy(alpha = .4f))
        }
        Text(label, color = PlayTaupe, fontSize = 9.sp, maxLines = 1)
    }
}

@Composable
private fun ChessBoardView(
    board: Board,
    modifier: Modifier,
    flipped: Boolean,
    selectedIndex: Int,
    legalDestinations: Set<Square>,
    lastMoveSquares: Set<Square>,
    checkedKingSquare: Square?,
    inputEnabled: Boolean,
    onSquareTap: (Int) -> Unit
) {
    Column(modifier.clip(RoundedCornerShape(5.dp)).border(1.dp, PlayEspresso.copy(alpha = .18f), RoundedCornerShape(5.dp))) {
        repeat(8) { row ->
            Row(Modifier.fillMaxWidth().weight(1f)) {
                repeat(8) { col ->
                    val displayIndex = row * 8 + col
                    val index = if (!flipped) displayIndex else (7 - row) * 8 + (7 - col)
                    val square = boardSquare(index)
                    val piece = board.getPiece(square)
                    val light = (row + col) % 2 == 0
                    val selected = selectedIndex == index
                    val previous = square in lastMoveSquares
                    val checked = square == checkedKingSquare
                    val base = when {
                        selected -> Color(0xFFE8C477)
                        previous -> if (light) Color(0xFFE8D7A9) else Color(0xFFB6AD78)
                        light -> PlayCream
                        else -> PlaySage
                    }
                    Box(
                        Modifier.weight(1f).fillMaxHeight()
                            .background(base)
                            .then(if (inputEnabled) Modifier.clickable { onSquareTap(index) } else Modifier),
                        contentAlignment = Alignment.Center
                    ) {
                        if (checked) {
                            val pulse = rememberInfiniteTransition(label = "checkGlow")
                            val alpha by pulse.animateFloat(
                                initialValue = .30f,
                                targetValue = .78f,
                                animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse),
                                label = "checkGlowAlpha"
                            )
                            Box(
                                Modifier.fillMaxSize().background(
                                    Brush.radialGradient(
                                        colors = listOf(Color(0xFFFF5B43).copy(alpha = alpha), Color(0xFFFF5B43).copy(alpha = .12f), Color.Transparent)
                                    )
                                )
                            )
                        }
                        if (square in legalDestinations) {
                            Box(
                                Modifier.size(if (piece == Piece.NONE) 12.dp else 29.dp)
                                    .border(2.dp, PlayEspresso.copy(alpha = .48f), CircleShape)
                            )
                        }
                        if (piece != Piece.NONE) {
                            Text(
                                pieceGlyphForGameplay(piece),
                                color = if (piece.name.startsWith("WHITE")) Color(0xFFFFF9EC) else Color(0xFF29231F),
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                lineHeight = 34.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun boardSquare(index: Int): Square {
    val row = index / 8
    val col = index % 8
    return Square.valueOf("${('A'.code + col).toChar()}${8 - row}")
}

private fun pieceGlyphForGameplay(piece: Piece): String = when (piece.name) {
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

private fun countryFlagFor(country: String): String = when (country.trim().lowercase()) {
    "pakistan" -> "🇵🇰"
    "india" -> "🇮🇳"
    "united states", "usa" -> "🇺🇸"
    "united kingdom", "uk" -> "🇬🇧"
    "canada" -> "🇨🇦"
    "australia" -> "🇦🇺"
    "turkey", "türkiye" -> "🇹🇷"
    "saudi arabia" -> "🇸🇦"
    "united arab emirates", "uae" -> "🇦🇪"
    else -> "🌍"
}
