package app.winkgram.data.tdlib

/**
 * Detects the official TDLib Java/JNI runtime. No fake responses are produced when
 * native binaries or generated Java bindings are absent.
 */
object TdLibRuntime {
    data class Status(val available: Boolean, val detail: String)

    fun inspect(): Status = try {
        System.loadLibrary("tdjni")
        Class.forName("org.drinkless.tdlib.Client")
        Class.forName("org.drinkless.tdlib.TdApi")
        Status(true, "Official TDLib JNI runtime loaded")
    } catch (error: Throwable) {
        Status(false, "TDLib native runtime is not packaged for this build")
    }
}
