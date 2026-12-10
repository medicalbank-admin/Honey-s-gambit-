package app.chesswow.engine

/**
 * JNI contract for the pinned Stockfish 19 Android bridge.
 * Keep this package/class/method naming in sync with android/jni_bridge.cpp.
 */
internal object StockfishNative {
    init { System.loadLibrary("chesswow_stockfish") }

    external fun nativeStart(): Boolean
    external fun nativeSend(line: ByteArray)
    external fun nativeReceive(): ByteArray?
    external fun nativeIsRunning(): Boolean
}
