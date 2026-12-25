package com.openstore.manager.data.shizuku

import android.os.ParcelFileDescriptor
import android.os.Process
import androidx.annotation.Keep
import com.openstore.manager.shizuku.IShellUserService
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

/**
 * Shizuku UserService running in a standalone privileged process (UID 2000 ADB shell or UID 0).
 * Executes strictly parameterized argv arrays via ProcessBuilder — never shell interpolation.
 */
@Keep
class ShellUserService : IShellUserService.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    override fun getUid(): Int = Process.myUid()

    override fun exec(argv: Array<out String>?, timeoutMs: Long): Array<String> {
        if (argv.isNullOrEmpty()) {
            return arrayOf("-1", "", "Empty command argv")
        }
        return runProcess(argv.toList(), inputFd = null, timeoutMs = timeoutMs.coerceIn(1_000L, 120_000L))
    }

    override fun execWithInput(
        argv: Array<out String>?,
        inputFd: ParcelFileDescriptor?,
        timeoutMs: Long
    ): Array<String> {
        if (argv.isNullOrEmpty()) {
            inputFd?.close()
            return arrayOf("-1", "", "Empty command argv")
        }
        return runProcess(argv.toList(), inputFd = inputFd, timeoutMs = timeoutMs.coerceIn(5_000L, 180_000L))
    }

    private fun runProcess(
        argv: List<String>,
        inputFd: ParcelFileDescriptor?,
        timeoutMs: Long
    ): Array<String> {
        var process: java.lang.Process? = null
        return try {
            process = ProcessBuilder(argv).start()

            val stdoutBuffer = ByteArrayOutputStream()
            val stderrBuffer = ByteArrayOutputStream()

            val outThread = Thread {
                runCatching { process.inputStream.copyTo(stdoutBuffer) }
            }.apply { start() }

            val errThread = Thread {
                runCatching { process.errorStream.copyTo(stderrBuffer) }
            }.apply { start() }

            if (inputFd != null) {
                ParcelFileDescriptor.AutoCloseInputStream(inputFd).use { input ->
                    process.outputStream.use { stdin ->
                        input.copyTo(stdin, bufferSize = 64 * 1024)
                        stdin.flush()
                    }
                }
            } else {
                runCatching { process.outputStream.close() }
            }

            val completed = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            if (!completed) {
                process.destroyForcibly()
                outThread.join(1_000L)
                errThread.join(1_000L)
                return arrayOf("-2", stdoutBuffer.toString("UTF-8"), "Command timed out after ${timeoutMs}ms")
            }

            outThread.join(2_000L)
            errThread.join(2_000L)

            arrayOf(
                process.exitValue().toString(),
                stdoutBuffer.toString("UTF-8"),
                stderrBuffer.toString("UTF-8")
            )
        } catch (t: Throwable) {
            process?.destroyForcibly()
            arrayOf("-1", "", t.message ?: t.javaClass.simpleName)
        } finally {
            runCatching { inputFd?.close() }
        }
    }
}
