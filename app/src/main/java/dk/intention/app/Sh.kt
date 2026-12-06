package dk.intention.app

import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import kotlin.coroutines.resume

/** Thin wrapper around Shizuku: state checks and running `pm suspend/unsuspend` as the shell user. */
object Sh {
    const val SHIZUKU_PKG = "moe.shizuku.privileged.api"
    private const val TAG = "Intention"

    enum class State { NOT_RUNNING, NO_PERMISSION, READY }

    fun state(): State = try {
        when {
            !Shizuku.pingBinder() -> State.NOT_RUNNING
            Shizuku.isPreV11() -> State.NOT_RUNNING
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> State.READY
            else -> State.NO_PERMISSION
        }
    } catch (t: Throwable) {
        State.NOT_RUNNING
    }

    fun ready(): Boolean = state() == State.READY

    // Shizuku.newProcess is private in API 13 but still the simplest way to run a shell command.
    private val newProcess by lazy {
        Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java,
        ).apply { isAccessible = true }
    }

    fun exec(vararg cmd: String): Pair<Int, String> = try {
        val args: Array<String> = arrayOf(*cmd)
        val p = newProcess.invoke(null, args, null, null) as Process
        val out = p.inputStream.bufferedReader().readText()
        val err = p.errorStream.bufferedReader().readText()
        p.waitFor() to (out + err).trim()
    } catch (t: Throwable) {
        -1 to (t.message ?: t.toString())
    }

    /** Suspended apps are greyed out and the system refuses to start them – no flash of the app. */
    fun setSuspended(pkg: String, suspended: Boolean): Boolean {
        val verb = if (suspended) "suspend" else "unsuspend"
        val (code, out) = exec("pm", verb, pkg)
        Log.d(TAG, "pm $verb $pkg -> $code $out")
        return code == 0
    }

    /** Waits for the Shizuku binder to arrive (it is sent shortly after our process starts). */
    suspend fun awaitBinder(timeoutMs: Long): Boolean {
        if (Shizuku.pingBinder()) return true
        var listener: Shizuku.OnBinderReceivedListener? = null
        val result = withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine<Boolean> { cont ->
                val l = Shizuku.OnBinderReceivedListener { if (cont.isActive) cont.resume(true) }
                listener = l
                Shizuku.addBinderReceivedListenerSticky(l)
            }
        } ?: false
        listener?.let { l -> Handler(Looper.getMainLooper()).post { Shizuku.removeBinderReceivedListener(l) } }
        return result
    }
}
