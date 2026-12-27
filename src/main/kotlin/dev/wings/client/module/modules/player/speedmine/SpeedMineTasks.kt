package dev.wings.client.module.modules.player

// Runs things a few ticks later.
object SpeedMineTasks {
    private class Task(val tick: Int, val action: () -> Unit)

    private val tasks = ArrayList<Task>()
    private var tick = 0

    fun startTick() {
        tick++
    }

    fun later(ticks: Int, action: () -> Unit) {
        tasks += Task(tick + ticks, action)
    }

    fun endTick() {
        val due = tasks.filter { it.tick <= tick }
        tasks.removeAll(due)
        due.forEach { it.action() }
    }

    fun clear() = tasks.clear()
}
