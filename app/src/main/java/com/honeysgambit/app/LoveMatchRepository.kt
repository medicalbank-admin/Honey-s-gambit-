package com.honeysgambit.app

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener
import java.security.SecureRandom
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject
import android.os.Handler
import android.os.Looper

/**
 * Firebase transport for private matches.
 * Chess legality must still be checked locally before publishing a move.
 */
object LoveMatchRepository {
    private const val DATABASE_URL =
        "https://honey-s-gambit-default-rtdb.asia-southeast1.firebasedatabase.app/"
    private val database by lazy { FirebaseDatabase.getInstance(DATABASE_URL).reference }
    private val auth by lazy { FirebaseAuth.getInstance() }
    @Volatile private var serverTimeOffset = 0L
    @Volatile private var clockSyncStarted = false
    fun currentServerTimeMillis(): Long = System.currentTimeMillis() + serverTimeOffset
    fun startClockSync() {
        if (clockSyncStarted) return
        clockSyncStarted = true
        database.child(".info/serverTimeOffset").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) { serverTimeOffset = snapshot.getValue(Long::class.java) ?: 0L }
            override fun onCancelled(error: DatabaseError) { }
        })
    }
    val currentUid: String? get() = auth.currentUser?.takeUnless { it.isAnonymous }?.uid
    val currentEmail: String? get() = auth.currentUser?.takeUnless { it.isAnonymous }?.email

    data class PlayerProfile(
        val name: String = "",
        val gender: String = "",
        val country: String = ""
    ) {
        val initials: String get() = name.trim().split(Regex("\\s+"))
            .filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
            .ifBlank { "HG" }
    }

    fun saveProfile(profile: PlayerProfile, onResult: (Result<Unit>) -> Unit) {
        val uid = currentUid
        if (uid.isNullOrBlank()) {
            onResult(Result.failure(IllegalStateException("Please sign in again to save your profile.")))
            return
        }
        val clean = PlayerProfile(profile.name.trim(), profile.gender.trim(), profile.country.trim())
        if (clean.name.length < 2 || clean.gender.isBlank() || clean.country.length < 2) {
            onResult(Result.failure(IllegalArgumentException("Enter your name, gender and country.")))
            return
        }
        database.child("users").child(uid).child("profile").setValue(
            mapOf("name" to clean.name, "gender" to clean.gender, "country" to clean.country)
        ).addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun loadProfile(uid: String = currentUid.orEmpty(), onResult: (Result<PlayerProfile?>) -> Unit) {
        if (uid.isBlank()) {
            onResult(Result.failure(IllegalStateException("No signed-in player.")))
            return
        }
        database.child("users").child(uid).child("profile").get()
            .addOnSuccessListener { snapshot ->
                if (!snapshot.exists()) onResult(Result.success(null))
                else onResult(Result.success(PlayerProfile(
                    name = snapshot.child("name").getValue(String::class.java).orEmpty(),
                    gender = snapshot.child("gender").getValue(String::class.java).orEmpty(),
                    country = snapshot.child("country").getValue(String::class.java).orEmpty()
                )))
            }.addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun signIn(email: String, password: String, onResult: (Result<Unit>) -> Unit) {
        auth.signInWithEmailAndPassword(email.trim(), password)
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun register(email: String, password: String, profile: PlayerProfile, onResult: (Result<Unit>) -> Unit) {
        auth.createUserWithEmailAndPassword(email.trim(), password)
            .addOnSuccessListener { result ->
                val uid = result.user?.uid
            if (uid.isNullOrBlank()) {
                onResult(Result.failure(IllegalStateException("Account created but player profile could not be identified.")))
                return@addOnSuccessListener
            }
            database.child("users").child(uid).child("profile").setValue(
                mapOf("name" to profile.name.trim(), "gender" to profile.gender, "country" to profile.country.trim())
            ).addOnSuccessListener {
                result.user?.sendEmailVerification()
                    ?.addOnSuccessListener { onResult(Result.success(Unit)) }
                    ?.addOnFailureListener { onResult(Result.failure(it)) }
                    ?: onResult(Result.failure(IllegalStateException("Account was created, but verification email could not be sent.")))
            }.addOnFailureListener { onResult(Result.failure(it)) }
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun signOut() { auth.signOut() }

    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    data class Room(
        val code: String,
        val hostUid: String,
        val guestUid: String,
        val fen: String,
        val turn: String,
        val moveNumber: Long,
        val status: String,
        val timeMinutes: Int,
        val hostColor: String,
        val whiteMillis: Long,
        val blackMillis: Long,
        val turnStartedAt: Long,
        val lastMove: String
    ) {
        val isFull: Boolean get() = guestUid.isNotBlank()
    }

    fun ensureSignedIn(onResult: (Result<String>) -> Unit) {
        val current = auth.currentUser
        if (current != null && !current.isAnonymous) onResult(Result.success(current.uid))
        else onResult(Result.failure(IllegalStateException("Please sign in with your email account first.")))
    }

    fun createRoom(timeMinutes: Int, hostColor: String, onResult: (Result<String>) -> Unit) {
        require(timeMinutes in listOf(1, 3, 5, 10, 15, 30))
        require(hostColor in listOf("WHITE", "BLACK", "RANDOM"))
        ensureSignedIn { signedIn ->
            signedIn.onFailure { onResult(Result.failure(it)); return@ensureSignedIn }
            val uid = signedIn.getOrThrow()

            // Every match receives a fresh room. A saved personal invitation code
            // must never be mistaken for an active room that may have expired.
            createUniqueRoom(uid, timeMinutes, hostColor, 0) { created ->
                created.onFailure { onResult(Result.failure(it)) }
                created.onSuccess { code ->
                    database.child("users").child(uid).child("inviteCode").setValue(code)
                        .addOnSuccessListener { onResult(Result.success(code)) }
                        .addOnFailureListener { onResult(Result.failure(it)) }
                }
            }
        }
    }

    private fun createUniqueRoom(uid: String, timeMinutes: Int, hostColor: String, attempt: Int, onResult: (Result<String>) -> Unit) {
        if (attempt >= 5) {
            onResult(Result.failure(IllegalStateException("Could not reserve a room code. Please try again.")))
            return
        }
        val code = buildString {
            repeat(6) { append(CODE_ALPHABET[SecureRandom().nextInt(CODE_ALPHABET.length)]) }
        }
        val roomRef = database.child("rooms").child(code)
        val roomData = mapOf(
            "hostUid" to uid,
            "guestUid" to "",
            "position" to mapOf(
                "fen" to "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
                "turn" to "WHITE",
                "moveNumber" to 0,
                "lastMove" to "",
                "whiteMillis" to timeMinutes * 60_000L,
                "blackMillis" to timeMinutes * 60_000L,
                "turnStartedAt" to 0L
            ),
            "status" to "WAITING",
            "settings" to mapOf(
                "timeMinutes" to timeMinutes,
                "hostColor" to if (hostColor == "RANDOM") {
                    if (SecureRandom().nextBoolean()) "WHITE" else "BLACK"
                } else hostColor
            ),
            "createdAt" to System.currentTimeMillis()
        )
        roomRef.setValue(roomData)
            .addOnSuccessListener { onResult(Result.success(code)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun joinRoom(rawCode: String, onResult: (Result<String>) -> Unit) {
        val code = rawCode.trim().uppercase()
        if (!code.matches(Regex("[A-HJ-NP-Z2-9]{6}"))) {
            onResult(Result.failure(IllegalArgumentException("Enter the six-character room code.")))
            return
        }
        ensureSignedIn { signedIn ->
            signedIn.onFailure { onResult(Result.failure(it)); return@ensureSignedIn }
            val uid = signedIn.getOrThrow()
            val roomRef = database.child("rooms").child(code)
            var wasAlreadyJoined = false
            roomRef.child("guestUid").runTransaction(object : Transaction.Handler {
                override fun doTransaction(currentData: MutableData): Transaction.Result {
                    wasAlreadyJoined = false
                    val currentGuest = currentData.value as? String
                    if (!currentGuest.isNullOrBlank() && currentGuest != uid) return Transaction.abort()
                    if (currentGuest == uid) {
                        wasAlreadyJoined = true
                        return Transaction.success(currentData)
                    }
                    currentData.value = uid
                    return Transaction.success(currentData)
                }
                override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                    when {
                        error != null -> onResult(Result.failure(error.toException()))
                        committed && wasAlreadyJoined -> onResult(Result.success(code))
                        committed -> {
                            roomRef.child("status").setValue("ACTIVE")
                                .addOnSuccessListener {
                                    roomRef.child("position").child("turnStartedAt").setValue(currentServerTimeMillis())
                                        .addOnSuccessListener { onResult(Result.success(code)) }
                                        .addOnFailureListener { onResult(Result.failure(it)) }
                                }
                                .addOnFailureListener { onResult(Result.failure(it)) }
                        }
                        else -> onResult(Result.failure(IllegalStateException("Room does not exist or is already full.")))
                    }
                }
            }, false)
        }
    }

    /**
     * Submit only the UCI move to the match-authority service. The server reloads
     * the canonical FEN, checks turn/legality, and derives the next FEN itself.
     * Client-supplied FENs and results are never trusted for rated matches.
     */
    fun publishPosition(
        code: String,
        uciMove: String,
        whiteMillis: Long,
        blackMillis: Long,
        onResult: (Result<Unit>) -> Unit
    ) {
        if (!code.matches(Regex("[A-HJ-NP-Z2-9]{6}")) || !uciMove.matches(Regex("[a-h][1-8][a-h][1-8][qrbn]?"))) {
            onResult(Result.failure(IllegalArgumentException("Invalid match code or move.")))
            return
        }
        val baseUrl = BuildConfig.RATING_API_BASE_URL.trim().trimEnd('/')
        if (baseUrl.isBlank()) {
            onResult(Result.failure(IllegalStateException(
                "The secure match server has not been deployed yet. Rated online moves are disabled until setup is complete."
            )))
            return
        }
        val user = auth.currentUser
        if (user == null || user.isAnonymous) {
            onResult(Result.failure(IllegalStateException("Please sign in with your email account first.")))
            return
        }
        user.getIdToken(false)
            .addOnSuccessListener { tokenResult ->
                Thread {
                    var connection: HttpURLConnection? = null
                    val outcome = try {
                        connection = (URL("$baseUrl/match/$code/move").openConnection() as HttpURLConnection).apply {
                            requestMethod = "POST"
                            connectTimeout = 15_000
                            readTimeout = 25_000
                            doOutput = true
                            setRequestProperty("Authorization", "Bearer ${tokenResult.token.orEmpty()}")
                            setRequestProperty("Content-Type", "application/json")
                        }
                        val body = JSONObject()
                            .put("uci", uciMove)
                            .put("whiteMillis", whiteMillis.coerceAtLeast(0L))
                            .put("blackMillis", blackMillis.coerceAtLeast(0L))
                            .toString()
                        connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                        val statusCode = connection.responseCode
                        val responseText = (if (statusCode in 200..299) connection.inputStream else connection.errorStream)
                            ?.bufferedReader()?.use { it.readText() }.orEmpty()
                        if (statusCode in 200..299) Result.success(Unit)
                        else {
                            val message = runCatching { JSONObject(responseText).optString("error") }.getOrNull()
                                ?.takeIf { it.isNotBlank() } ?: "The secure server rejected this move ($statusCode)."
                            Result.failure(IllegalStateException(message))
                        }
                    } catch (error: Exception) {
                        Result.failure(error)
                    } finally {
                        connection?.disconnect()
                    }
                    Handler(Looper.getMainLooper()).post { onResult(outcome) }
                }.start()
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun settleMatch(code: String, onResult: (Result<Unit>) -> Unit = {}) {
        val baseUrl = BuildConfig.RATING_API_BASE_URL.trim().trimEnd('/')
        val user = auth.currentUser
        if (baseUrl.isBlank() || user == null || user.isAnonymous) {
            onResult(Result.failure(IllegalStateException("Secure match settlement is not configured.")))
            return
        }
        user.getIdToken(false)
            .addOnSuccessListener { tokenResult ->
                Thread {
                    var connection: HttpURLConnection? = null
                    val outcome = try {
                        connection = (URL("$baseUrl/match/$code/settle").openConnection() as HttpURLConnection).apply {
                            requestMethod = "POST"
                            connectTimeout = 15_000
                            readTimeout = 20_000
                            setRequestProperty("Authorization", "Bearer ${tokenResult.token.orEmpty()}")
                            setRequestProperty("Content-Type", "application/json")
                        }
                        val statusCode = connection.responseCode
                        val responseText = (if (statusCode in 200..299) connection.inputStream else connection.errorStream)
                            ?.bufferedReader()?.use { it.readText() }.orEmpty()
                        if (statusCode in 200..299) Result.success(Unit)
                        else Result.failure(IllegalStateException(
                            runCatching { JSONObject(responseText).optString("error") }.getOrNull()
                                ?.takeIf { it.isNotBlank() } ?: "Could not settle match ratings."
                        ))
                    } catch (error: Exception) {
                        Result.failure(error)
                    } finally { connection?.disconnect() }
                    Handler(Looper.getMainLooper()).post { onResult(outcome) }
                }.start()
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun observeRoom(code: String, onRoom: (Room?) -> Unit, onError: (String) -> Unit): ValueEventListener {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) { onRoom(null); return }
                val room = Room(
                    code = code,
                    hostUid = snapshot.child("hostUid").getValue(String::class.java).orEmpty(),
                    guestUid = snapshot.child("guestUid").getValue(String::class.java).orEmpty(),
                    fen = snapshot.child("position").child("fen").getValue(String::class.java)
                        ?: snapshot.child("fen").getValue(String::class.java).orEmpty(),
                    turn = snapshot.child("position").child("turn").getValue(String::class.java)
                        ?: snapshot.child("turn").getValue(String::class.java).orEmpty(),
                    moveNumber = snapshot.child("position").child("moveNumber").getValue(Long::class.java) ?: 0L,
                    status = snapshot.child("status").getValue(String::class.java).orEmpty(),
                    timeMinutes = snapshot.child("settings").child("timeMinutes").getValue(Int::class.java) ?: 5,
                    hostColor = snapshot.child("settings").child("hostColor").getValue(String::class.java) ?: "WHITE",
                    whiteMillis = snapshot.child("position").child("whiteMillis").getValue(Long::class.java) ?: 300_000L,
                    blackMillis = snapshot.child("position").child("blackMillis").getValue(Long::class.java) ?: 300_000L,
                    turnStartedAt = snapshot.child("position").child("turnStartedAt").getValue(Long::class.java) ?: 0L,
                    lastMove = snapshot.child("position").child("lastMove").getValue(String::class.java).orEmpty()
                )
                onRoom(room)
            }
            override fun onCancelled(error: DatabaseError) { onError(error.message) }
        }
        database.child("rooms").child(code).addValueEventListener(listener)
        return listener
    }

    fun removeRoomListener(code: String, listener: ValueEventListener) {
        database.child("rooms").child(code).removeEventListener(listener)
    }
}
