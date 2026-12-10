package com.honeysgambit.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

private val ReviewEspresso = Color(0xFF2B1B14)
private val ReviewHoney = Color(0xFFD6A84F)
private val ReviewIvory = Color(0xFFFFF8E9)

private fun MoveClassification.reviewColor(): Color = when (this) {
    MoveClassification.BRILLIANT -> Color(0xFF36A6D6)
    MoveClassification.GREAT -> Color(0xFF25A6A0)
    MoveClassification.BEST -> Color(0xFF36A657)
    MoveClassification.EXCELLENT -> Color(0xFF78A94B)
    MoveClassification.GOOD -> Color(0xFF8A9A70)
    MoveClassification.BOOK -> Color(0xFF9A8B72)
    MoveClassification.INACCURACY -> Color(0xFFE0A12F)
    MoveClassification.MISTAKE -> Color(0xFFE47735)
    MoveClassification.BLUNDER -> Color(0xFFD84B4B)
}

@Composable
fun GameReviewScreen(
    result: GameReviewResult,
    whiteName: String,
    blackName: String,
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize().background(ReviewEspresso).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← Back to game", color = ReviewHoney) }
            Spacer(Modifier.weight(1f))
            Text("GAME REVIEW", color = ReviewHoney, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            AccuracyCard(whiteName, result.accuracy.whitePercent, "White", Modifier.weight(1f))
            AccuracyCard(blackName, result.accuracy.blackPercent, "Black", Modifier.weight(1f))
        }

        Text("Evaluation", color = ReviewIvory, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        EvaluationGraph(result.evaluationGraphCp, Modifier.fillMaxWidth().height(150.dp))

        Text("Moves", color = ReviewIvory, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            val pairs = result.reviewedMoves.groupBy { it.input.moveNumber }.toSortedMap()
            items(pairs.entries.toList()) { entry ->
                val white = entry.value.firstOrNull { it.input.side == ChessSide.WHITE }
                val black = entry.value.firstOrNull { it.input.side == ChessSide.BLACK }
                MovePairRow(entry.key, white, black)
            }
        }
    }
}

@Composable
private fun AccuracyCard(name: String, accuracy: Double, side: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF3A2920))
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(side, color = ReviewHoney, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(name, color = ReviewIvory, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(String.format("%.1f%%", accuracy), color = Color(0xFF8BCB72), fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
            Text("Accuracy", color = ReviewIvory.copy(alpha = 0.65f), fontSize = 11.sp)
        }
    }
}

@Composable
private fun EvaluationGraph(values: List<Int>, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF3A2920))
    ) {
        if (values.size < 2) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Evaluation appears after engine review", color = ReviewIvory.copy(alpha = 0.7f))
            }
        } else {
            Canvas(Modifier.fillMaxSize().padding(12.dp)) {
                val midY = size.height / 2f
                val maxEval = 1200f
                drawLine(Color.White.copy(alpha = 0.25f), Offset(0f, midY), Offset(size.width, midY), 1.dp.toPx())
                val path = Path()
                values.forEachIndexed { index, cp ->
                    val x = if (values.size == 1) 0f else size.width * index / (values.size - 1)
                    val normalized = (cp / maxEval).coerceIn(-1f, 1f)
                    val y = midY - normalized * (size.height * 0.44f)
                    if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, ReviewHoney, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
            }
        }
    }
}

@Composable
private fun MovePairRow(moveNumber: Int, white: ReviewedMove?, black: ReviewedMove?) {
    Row(
        modifier = Modifier.fillMaxWidth().background(Color(0xFF3A2920), RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("$moveNumber.", color = ReviewHoney, modifier = Modifier.size(width = 34.dp, height = 22.dp), fontWeight = FontWeight.Bold)
        MoveCell(white, Modifier.weight(1f))
        MoveCell(black, Modifier.weight(1f))
    }
}

@Composable
private fun MoveCell(move: ReviewedMove?, modifier: Modifier = Modifier) {
    Row(modifier = modifier.padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (move == null) {
            Text("—", color = ReviewIvory.copy(alpha = 0.4f))
        } else {
            Text(move.input.san, color = move.classification.reviewColor(), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.size(5.dp))
            Text(move.classification.symbol, color = move.classification.reviewColor(), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}
