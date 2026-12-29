package dev.wings.client.module.modules.player

// Runs things a few ticks later.
object SpeedMineTasks {
    private class Task(val tick: Int, val action: () -> Unit)

    private val tasks = ArrayList<Task>()
    private var tick = 0
    private var isActing = false

    fun startTick() {
        tick++
        isActing = true
    }

    // Counts from the current tick, or from the next one if Speed Mine is done with this one.
    fun later(ticks: Int, action: () -> Unit) {
        tasks += Task(if (isActing) tick + ticks else tick + ticks + 1, action)
    }

    fun endTick() {
        val due = tasks.filter { it.tick <= tick }
        tasks.removeAll(due)
        due.forEach { it.action() }
        isActing = false
    }

    fun clear() {
        tasks.clear()
        isActing = false
    }
}
