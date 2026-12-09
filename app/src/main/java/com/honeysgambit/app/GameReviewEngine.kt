package com.honeysgambit.app

import kotlin.math.exp
import kotlin.math.max

enum class ChessSide { WHITE, BLACK }

enum class MoveClassification(val label: String, val symbol: String) {
    BRILLIANT("Brilliant", "!!"),
    GREAT("Great", "!"),
    BEST("Best", "★"),
    EXCELLENT("Excellent", "✓"),
    GOOD("Good", "•"),
    BOOK("Book", "▤"),
    INACCURACY("Inaccuracy", "?!"),
    MISTAKE("Mistake", "?"),
    BLUNDER("Blunder", "??")
}

data class EnginePositionEvaluation(
    /** Centipawns from White's perspective: positive favors White, negative favors Black. */
    val evaluationCpWhite: Int,
    /** Best move in UCI notation, for example e2e4 or e7e8q. */
    val bestMoveUci: String,
    /** Optional strong alternatives supplied by an engine MultiPV search. */
    val greatMovesUci: Set<String> = emptySet()
)

/** Adapt the existing JNI Stockfish wrapper to this small interface. */
fun interface StockfishAnalyzer {
    fun analyze(fen: String): EnginePositionEvaluation
}

data class ReviewMoveInput(
    val moveNumber: Int,
    val side: ChessSide,
    val san: String,
    val uci: String,
    val fenBefore: String,
    val fenAfter: String,
    val isBookMove: Boolean = false,
    /** Piece values: pawn=1, knight/bishop=3, rook=5, queen=9, king=0. */
    val movingPieceValue: Int = 0,
    val capturedPieceValue: Int = 0,
    /** True only if the opponent can legally capture the sacrificed piece immediately. */
    val opponentCanCaptureSacrifice: Boolean = false
)

data class ReviewedMove(
    val input: ReviewMoveInput,
    val evalBeforeWhiteCp: Int,
    val evalAfterWhiteCp: Int,
    val bestMoveUci: String,
    val centipawnLoss: Int,
    val winProbabilityLoss: Double,
    val classification: MoveClassification
)

data class PlayerAccuracy(
    val whitePercent: Double,
    val blackPercent: Double
)

data class GameReviewResult(
    val reviewedMoves: List<ReviewedMove>,
    /** Evaluation after each position, White's point of view, in centipawns. */
    val evaluationGraphCp: List<Int>,
    val accuracy: PlayerAccuracy
)

class GameReviewEngine(
    private val stockfish: StockfishAnalyzer,
    private val brilliantEnabled: Boolean = true
) {
    fun reviewGame(moves: List<ReviewMoveInput>): GameReviewResult {
        val reviewed = moves.map { move ->
            val before = stockfish.analyze(move.fenBefore)
            val after = stockfish.analyze(move.fenAfter)

            // Stockfish evaluations are White-relative. Convert both positions
            // to the perspective of the player who made this move.
            val sign = if (move.side == ChessSide.WHITE) 1 else -1
            val evalBeforeForMover = before.evaluationCpWhite * sign
            val evalAfterForMover = after.evaluationCpWhite * sign
            val cpl = max(0, evalBeforeForMover - evalAfterForMover)
            val best = normalizeUci(move.uci) == normalizeUci(before.bestMoveUci)
            val great = before.greatMovesUci.any { normalizeUci(it) == normalizeUci(move.uci) }

            val sacrifice = brilliantEnabled &&
                best &&
                move.movingPieceValue > move.capturedPieceValue &&
                move.opponentCanCaptureSacrifice

            val classification = when {
                move.isBookMove -> MoveClassification.BOOK
                sacrifice -> MoveClassification.BRILLIANT
                best -> MoveClassification.BEST
                great -> MoveClassification.GREAT
                cpl <= 20 -> MoveClassification.EXCELLENT
                cpl <= 50 -> MoveClassification.GOOD
                cpl <= 100 -> MoveClassification.INACCURACY
                cpl <= 300 -> MoveClassification.MISTAKE
                else -> MoveClassification.BLUNDER
            }

            val winBefore = winProbability(evalBeforeForMover)
            val winAfter = winProbability(evalAfterForMover)
            ReviewedMove(
                input = move,
                evalBeforeWhiteCp = before.evaluationCpWhite,
                evalAfterWhiteCp = after.evaluationCpWhite,
                bestMoveUci = before.bestMoveUci,
                centipawnLoss = cpl,
                winProbabilityLoss = max(0.0, winBefore - winAfter),
                classification = classification
            )
        }

        val whiteLosses = reviewed.filter { it.input.side == ChessSide.WHITE }
            .map { it.winProbabilityLoss }
        val blackLosses = reviewed.filter { it.input.side == ChessSide.BLACK }
            .map { it.winProbabilityLoss }

        fun accuracy(losses: List<Double>): Double =
            if (losses.isEmpty()) 100.0
            else (100.0 - losses.average()).coerceIn(0.0, 100.0)

        val graph = if (reviewed.isEmpty()) emptyList()
            else listOf(reviewed.first().evalBeforeWhiteCp) + reviewed.map { it.evalAfterWhiteCp }

        return GameReviewResult(
            reviewedMoves = reviewed,
            evaluationGraphCp = graph,
            accuracy = PlayerAccuracy(accuracy(whiteLosses), accuracy(blackLosses))
        )
    }

    companion object {
        /**
         * Returns estimated winning probability on a 0..100 scale from the
         * side-to-move's perspective. This is a simplified display model,
         * not Chess.com's proprietary accuracy algorithm.
         */
        fun winProbability(evalCpForPlayer: Int): Double {
            val value = 50.0 + 50.0 * (2.0 / (1.0 + exp(-0.00368208 * evalCpForPlayer)) - 1.0)
            return value.coerceIn(0.0, 100.0)
        }

        private fun normalizeUci(uci: String): String = uci.trim().lowercase()
    }
}
