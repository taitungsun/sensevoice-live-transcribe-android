package io.github.taitungsun.livetranscribe

/** Gives memory freed by the speech model back to the system; see tools/purge.c. */
object Memory {
    private val loaded = runCatching { System.loadLibrary("purge") }.isSuccess

    fun giveBack() {
        if (loaded) purge()
    }

    private external fun purge()
}
