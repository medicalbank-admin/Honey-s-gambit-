package com.honeysgambit.app

import android.content.Context
import app.chesswow.engine.StockfishNative
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Stockfish 19 UCI adapter. The neural network is downloaded once to app-private
 * storage and SHA-256 prefix-verified before the engine is allowed to use it.
 */
class AndroidStockfishAnalyzer(context: Context) : StockfishAnalyzer {
    private val appContext = context.applicationContext
    private val lock = Any()
    private val executor = Executors.newSingleThreadExecutor()
    @Volatile private var ready = false

    override fun analyze(fen: String): EnginePositionEvaluation = synchronized(lock) {
        check(ensureReady()) { "Stockfish could not be started. Check your internet connection and try again." }
        send("setoption name MultiPV value 3")
        send("position fen $fen")
        send("go depth 13")
        var bestMove = ""
        var bestScore = 0
        val alternatives = linkedSetOf<String>()
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(25)
        while (System.nanoTime() < deadline) {
            val line = receiveLine() ?: break
            if (line.startsWith("info ") && line.contains(" score ")) {
                val tokens = line.split(Regex("\\s+"))
                val multipvIndex = tokens.indexOf("multipv")
                val pvIndex = tokens.indexOf("pv")
                val scoreIndex = tokens.indexOf("score")
                if (scoreIndex >= 0 && pvIndex >= 0 && pvIndex + 1 < tokens.size) {
                    val scoreType = tokens.getOrNull(scoreIndex + 1)
                    val rawScore = tokens.getOrNull(scoreIndex + 2)?.toIntOrNull()
                    val move = tokens[pvIndex + 1]
                    if (rawScore != null && (multipvIndex < 0 || tokens.getOrNull(multipvIndex + 1) == "1")) {
                        bestScore = if (scoreType == "mate") {
                            if (rawScore > 0) 100000 - rawScore else -100000 - rawScore
                        } else rawScore
                    }
                    if (multipvIndex >= 0 && tokens.getOrNull(multipvIndex + 1) != "1") alternatives.add(move)
                }
            }
            if (line.startsWith("bestmove ")) {
                bestMove = line.split(Regex("\\s+")).getOrNull(1).orEmpty()
                break
            }
        }
        check(bestMove.isNotBlank()) { "Stockfish analysis timed out or returned no best move." }
        val sideToMoveIsWhite = fen.trim().split(Regex("\\s+")).getOrNull(1) != "b"
        val whiteScore = if (sideToMoveIsWhite) bestScore else -bestScore
        EnginePositionEvaluation(whiteScore, bestMove, alternatives)
    }

    private fun ensureReady(): Boolean {
        if (ready && StockfishNative.nativeIsRunning()) return true
        return try {
            val network = ensureNetwork()
            if (!StockfishNative.nativeStart()) return false
            send("uci")
            await("uciok", 20)
            send("setoption name EvalFile value ${network.absolutePath}")
            send("setoption name Threads value 2")
            send("setoption name Hash value 64")
            send("isready")
            await("readyok", 60)
            ready = true
            true
        } catch (_: Exception) {
            ready = false
            false
        }
    }

    private fun ensureNetwork(): File {
        val name = "nn-1a298aa575a0.nnue"
        val target = File(appContext.filesDir, name)
        if (target.exists() && target.length() > 10_000_000 && shaPrefix(target) == "1a298aa575a0") return target
        val temp = File(appContext.cacheDir, "$name.part")
        val connection = (URL("https://tests.stockfishchess.org/api/nn/$name").openConnection() as HttpURLConnection)
        connection.connectTimeout = 20_000
        connection.readTimeout = 90_000
        connection.instanceFollowRedirects = true
        try {
            connection.inputStream.use { input -> temp.outputStream().use { output -> input.copyTo(output) } }
        } finally { connection.disconnect() }
        check(temp.length() > 10_000_000 && shaPrefix(temp) == "1a298aa575a0") {
            temp.delete()
            "Stockfish neural network download failed verification."
        }
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
        return target
    }

    private fun shaPrefix(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }.take(12)
    }

    private fun send(command: String) = StockfishNative.nativeSend(command.toByteArray(Charsets.UTF_8))
    private fun receiveLine(): String? = StockfishNative.nativeReceive()?.toString(Charsets.UTF_8)

    private fun await(expected: String, timeoutSeconds: Long) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds)
        while (System.nanoTime() < deadline) {
            val line = receiveLine() ?: error("Stockfish engine stopped.")
            if (line == expected) return
        }
        error("Stockfish did not respond with $expected.")
    }
}
