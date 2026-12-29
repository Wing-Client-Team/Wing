package dev.wings.client.shared

class Timer {
    private var start: Long? = null

    fun restart() {
        start = System.nanoTime()
    }

    // Makes the timer count as finished.
    fun clear() {
        start = null
    }

    fun passed(milliseconds: Double): Boolean {
        return (System.nanoTime() - (start ?: return true)) / 1_000_000.0 >= milliseconds
    }
}
