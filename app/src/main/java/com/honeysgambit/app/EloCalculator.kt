package com.honeysgambit.app

import kotlin.math.pow

/**
 * Elo utilities for Honey's Gambit.
 *
 * This implements the standard Elo expected-score and rating-update equations.
 * The default K policy is configurable and intentionally follows the app's
 * requested tiers; it is not a substitute for the FIDE rating regulations.
 */
object EloCalculator {

    data class KFactorPolicy(
        val provisionalGames: Int = 30,
        val provisionalK: Int = 40,
        val establishedK: Int = 20,
        val expertRatingThreshold: Int = 2400,
        val expertK: Int = 10
    ) {
        init {
            require(provisionalGames >= 0)
            require(provisionalK > 0 && establishedK > 0 && expertK > 0)
        }

        fun forPlayer(rating: Int, ratedGames: Int): Int = when {
            rating >= expertRatingThreshold -> expertK
            ratedGames < provisionalGames -> provisionalK
            else -> establishedK
        }
    }

    const val DEFAULT_RATING_FLOOR = 100

    fun expectedScore(playerRating: Int, opponentRating: Int): Double =
        1.0 / (1.0 + 10.0.pow((opponentRating - playerRating) / 400.0))

    fun kFactor(
        currentRating: Int,
        ratedGames: Int,
        policy: KFactorPolicy = KFactorPolicy()
    ): Int = policy.forPlayer(currentRating, ratedGames)

    fun calculateNewRating(
        currentRating: Int,
        opponentRating: Int,
        actualScore: Double,
        kFactor: Int,
        ratingFloor: Int = DEFAULT_RATING_FLOOR
    ): Int {
        require(actualScore in 0.0..1.0) { "Actual score must be 0.0, 0.5, or 1.0." }
        require(kFactor > 0) { "K-factor must be positive." }
        require(ratingFloor >= 0) { "Rating floor cannot be negative." }
        val updated = currentRating + kFactor * (actualScore - expectedScore(currentRating, opponentRating))
        return updated.toInt().coerceAtLeast(ratingFloor)
    }

    fun scoreForResult(result: GameResult): Double = when (result) {
        GameResult.WHITE_WIN -> 1.0
        GameResult.DRAW -> 0.5
        GameResult.BLACK_WIN -> 0.0
    }

    enum class GameResult { WHITE_WIN, DRAW, BLACK_WIN }
}
