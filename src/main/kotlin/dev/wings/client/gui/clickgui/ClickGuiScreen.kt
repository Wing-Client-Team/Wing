package dev.wings.client.gui.clickgui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import dev.wings.client.gui.ClickGuiSettings
import dev.wings.client.gui.clickgui.tabs.ModulesTab
import dev.wings.client.gui.compose.WingScreen
import dev.wings.client.module.Module
import dev.wings.client.module.ModuleRegistery
import dev.wings.client.module.ModuleTags
import kotlin.math.abs

class ClickGuiScreen : WingScreen(ModulesTab) {
    private val panels = mutableStateListOf<CategoryPanel>()

    private var draggedPanel by mutableStateOf<CategoryPanel?>(null)
    private var dragOffsetX = 0
    private var dragOffsetY = 0
    private var dragStartX = 0
    private var dragStartY = 0
    private var dragMoved = false
    private var pointerX = 0
    private var pointerY = 0
    private var collisionEnabled = ClickGuiSettings.panelCollision.value

    override fun onTabInit() {
        ModuleRegistery.initialize()

        draggedPanel = null
        collisionEnabled = ClickGuiSettings.panelCollision.value

        panels.clear()
        ModuleRegistery.populatedTags().forEach { tag ->
            panels += CategoryPanel(
                tag,
                ModuleRegistery.modules(tag),
                expandedModules,
                tag in collapsedCategories
            )
        }

        if (width != lastWidth || height != lastHeight) {
            savedPositions.clear()
            lastWidth = width
            lastHeight = height
        }

        if (savedPositions.isEmpty() || savedPositions.keys != panels.map { it.tag }.toSet()) {
            layoutDefault()
        } else {
            panels.forEach { panel ->
                savedPositions[panel.tag]?.let { position ->
                    panel.x = position.x
                    panel.y = position.y
                }
            }
            layoutPanels()
            clampPanels()
        }

        separatePanels()
        savePositions()
    }

    @Composable
    override fun Content() {
        LaunchedEffect(ClickGuiSettings.panelCollision.value) {
            syncCollisionSetting()
        }

        // Panel drags are followed here, on a node that does not move, so the
        // mouse position stays in screen coordinates.
        Box(
            Modifier.fillMaxSize().pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val position = event.changes.firstOrNull()?.position ?: continue
                        pointerX = (position.x / density).toInt()
                        pointerY = (position.y / density).toInt()

                        if (draggedPanel != null && event.type != PointerEventType.Press) {
                            if (event.buttons.isPrimaryPressed) {
                                dragPanel()
                            } else {
                                releasePanel()
                            }
                        }
                    }
                }
            }
        ) {
            panels.forEach { panel ->
                key(panel.tag) {
                    CategoryPanelView(
                        panel,
                        panel.height,
                        Modifier.offset(panel.x.dp, panel.y.dp),
                        onPress = { bringToFront(panel) },
                        onHeaderPress = {
                            draggedPanel = panel
                            dragOffsetX = pointerX - panel.x
                            dragOffsetY = pointerY - panel.y
                            dragStartX = pointerX
                            dragStartY = pointerY
                            dragMoved = false
                        },
                        onContentUsed = {
                            syncCollisionSetting()
                            resolveOrRelocate(panel)
                            savePositions()
                        }
                    )
                }
            }
        }
    }

    private fun dragPanel() {
        val panel = draggedPanel ?: return
        if (!dragMoved) {
            if (abs(pointerX - dragStartX) <= 2 && abs(pointerY - dragStartY) <= 2) {
                return
            }
            dragMoved = true
        }
        val previous = snapshotPositions()
        val oldX = panel.x
        val oldY = panel.y

        panel.x = (pointerX - dragOffsetX)
            .coerceIn(0, maxOf(0, width - panel.width))
        panel.y = pointerY - dragOffsetY
        placePanel(panel)

        if (!resolveCollisions(panel)) {
            val targetX = panel.x
            val targetY = panel.y
            val slides = if (abs(targetX - oldX) >= abs(targetY - oldY)) {
                listOf(targetX to oldY, oldX to targetY, oldX to oldY)
            } else {
                listOf(oldX to targetY, targetX to oldY, oldX to oldY)
            }

            var resolved = false
            for ((x, y) in slides.distinct()) {
                if (x == targetX && y == targetY) {
                    continue
                }

                panel.x = x
                panel.y = y
                placePanel(panel)
                if (resolveCollisions(panel)) {
                    resolved = true
                    break
                }
            }

            if (!resolved) {
                restorePositions(previous)
            }
        }
    }

    private fun releasePanel() {
        val panel = draggedPanel ?: return
        val moved = dragMoved
        draggedPanel = null
        dragMoved = false
        if (!moved) {
            togglePanelCollapsed(panel)
        } else {
            savePositions()
        }
    }

    private fun togglePanelCollapsed(panel: CategoryPanel) {
        panel.toggleCollapsed()
        if (panel.collapsed) {
            collapsedCategories.add(panel.tag)
        } else {
            collapsedCategories.remove(panel.tag)
        }
        panel.layout(height)
        syncCollisionSetting()
        resolveOrRelocate(panel)
        savePositions()
    }

    override fun tooltipsAllowed(): Boolean = draggedPanel == null

    override fun onTabRemoved() {
        savePositions()
    }

    private fun bringToFront(panel: CategoryPanel) {
        if (panels.remove(panel)) {
            panels.add(panel)
        }
    }

    private fun layoutDefault() {
        if (panels.isEmpty()) {
            return
        }

        var x = ClickGuiTheme.marginX
        var y = contentTop
        var rowHeight = 0

        panels.forEach { panel ->
            if (x > ClickGuiTheme.marginX && x + panel.width > width - ClickGuiTheme.marginX) {
                x = ClickGuiTheme.marginX
                y += rowHeight + ClickGuiTheme.panelGap
                rowHeight = 0
            }

            panel.x = x
            panel.y = y
            panel.layout(height)
            rowHeight = maxOf(rowHeight, panel.height)
            x += panel.width + ClickGuiTheme.panelGap
        }

        clampPanels()
    }

    private fun layoutPanels() {
        panels.forEach { panel -> panel.layout(height) }
    }

    private fun syncCollisionSetting() {
        val enabled = ClickGuiSettings.panelCollision.value
        if (enabled == collisionEnabled) {
            return
        }

        collisionEnabled = enabled
        if (enabled) {
            separatePanels()
        } else {
            clearHeightLimits()
            layoutPanels()
        }
        savePositions()
    }

    private fun clearHeightLimits() {
        panels.forEach { panel -> panel.heightLimit = Int.MAX_VALUE }
    }

    // Tries to push every overlapping panel out of the anchor's way, then falls
    // back to relocating panels into free space. On failure everything is put
    // back where it was.
    private fun resolveCollisions(anchor: CategoryPanel): Boolean {
        if (!ClickGuiSettings.panelCollision.value || panels.size < 2) {
            return true
        }

        clampPanels()
        val snapshot = snapshotPositions()

        if (pushAwayFrom(anchor)) {
            return true
        }
        restorePositions(snapshot)

        val others = panels.filter { it !== anchor }
        val orders = listOf(
            others.sortedByDescending { overlaps(it, anchor) },
            others,
            others.sortedByDescending { it.naturalHeight }
        )

        for (order in orders) {
            if (relocateAll(listOf(anchor) + order)) {
                return true
            }
            restorePositions(snapshot)
        }

        restorePositions(snapshot)
        return false
    }

    private fun pushAwayFrom(anchor: CategoryPanel): Boolean {
        for (other in panels) {
            if (other === anchor || !overlaps(anchor, other)) {
                continue
            }

            var pushed = false
            for (direction in pushDirections(anchor, other)) {
                val directionSnapshot = snapshotPositions()
                if (pushChain(other, anchor, direction, mutableSetOf())) {
                    pushed = true
                    break
                }
                restorePositions(directionSnapshot)
            }

            if (!pushed) {
                return false
            }
        }

        return !hasOverlap()
    }

    // Used after the layout is loaded or a panel changes size. If pushing is
    // not enough, the panel is moved to the nearest free spot instead.
    private fun resolveOrRelocate(anchor: CategoryPanel) {
        if (!ClickGuiSettings.panelCollision.value) {
            return
        }

        if (resolveCollisions(anchor)) {
            return
        }

        val snapshot = snapshotPositions()
        val others = panels.filter { it !== anchor }
        if (moveToFreeSpot(anchor, others)) {
            return
        }

        restorePositions(snapshot)
        separatePanels()
    }

    private fun separatePanels() {
        if (!ClickGuiSettings.panelCollision.value || panels.size < 2) {
            return
        }

        clampPanels()
        val snapshot = snapshotPositions()
        val orders = listOf(
            panels.asReversed().toList(),
            panels.toList(),
            panels.sortedByDescending { it.naturalHeight },
            panels.sortedBy { it.naturalHeight }
        )

        for (order in orders) {
            if (relocateAll(order)) {
                return
            }
            restorePositions(snapshot)
        }

        // Last resort for a layout that is too tangled to separate greedily.
        restorePositions(snapshot)
        layoutPackedGrid()
    }

    private fun relocateAll(order: List<CategoryPanel>): Boolean {
        val placed = mutableListOf<CategoryPanel>()
        for (panel in order) {
            if (placed.none { other -> overlaps(panel, other) }) {
                placed += panel
                continue
            }

            if (!moveToFreeSpot(panel, placed)) {
                return false
            }
            placed += panel
        }

        return !hasOverlap()
    }

    private fun layoutPackedGrid() {
        if (panels.isEmpty()) {
            return
        }

        clearHeightLimits()

        val gap = ClickGuiTheme.panelGap
        val cellWidth = panels.maxOf { it.width }
        val columns = ((width + gap) / (cellWidth + gap)).coerceAtLeast(1)
        val rows = (panels.size + columns - 1) / columns
        val gridWidth = columns * cellWidth + (columns - 1) * gap
        val startX = if (gridWidth <= width) (width - gridWidth) / 2 else 0

        val minimumHeight = panels[0].minimumHeight
        val availableHeight = (height - ClickGuiTheme.bottomMargin - contentTop)
            .coerceAtLeast(minimumHeight)
        val rowBudget = ((availableHeight - gap * (rows - 1)) / rows)
            .coerceAtLeast(minimumHeight)

        val rowHeights = IntArray(rows) { row ->
            val maxNatural = panels.withIndex()
                .filter { (index, _) -> index / columns == row }
                .maxOf { (_, panel) -> panel.naturalHeight }
            maxNatural.coerceAtMost(rowBudget)
        }

        val rowTops = IntArray(rows)
        var top = contentTop
        for (row in 0 until rows) {
            rowTops[row] = top
            top += rowHeights[row] + gap
        }

        panels.forEachIndexed { index, panel ->
            val row = index / columns
            val column = index % columns
            panel.heightLimit = rowHeights[row]
            panel.x = startX + column * (cellWidth + gap)
            panel.y = rowTops[row]
            panel.layout(height)
        }
    }

    private fun pushDirections(fixed: CategoryPanel, mover: CategoryPanel): List<PushDirection> {
        val overlapX = minOf(fixed.x + fixed.width, mover.x + mover.width) -
            maxOf(fixed.x, mover.x)
        val overlapY = minOf(fixed.y + fixed.height, mover.y + mover.height) -
            maxOf(fixed.y, mover.y)

        val horizontal = PushDirection(
            PushAxis.HORIZONTAL,
            if (mover.x + mover.width / 2f >= fixed.x + fixed.width / 2f) 1 else -1
        )
        val vertical = PushDirection(
            PushAxis.VERTICAL,
            if (mover.y + mover.height / 2f >= fixed.y + fixed.height / 2f) 1 else -1
        )

        return if (overlapX <= overlapY) {
            listOf(horizontal, vertical)
        } else {
            listOf(vertical, horizontal)
        }
    }

    // Pushes one panel away from the panel behind it, then cascades in the same
    // direction. Moving only one way avoids the back-and-forth jitter.
    private fun pushChain(
        panel: CategoryPanel,
        pusher: CategoryPanel,
        direction: PushDirection,
        visited: MutableSet<CategoryPanel>
    ): Boolean {
        if (!visited.add(panel)) {
            return false
        }

        val oldX = panel.x
        val oldY = panel.y

        when (direction.axis) {
            PushAxis.HORIZONTAL -> {
                panel.x = if (direction.sign > 0) {
                    pusher.x + pusher.width
                } else {
                    pusher.x - panel.width
                }
            }

            PushAxis.VERTICAL -> {
                panel.y = if (direction.sign > 0) {
                    pusher.y + pusher.height
                } else {
                    pusher.y - panel.height
                }
            }
        }

        placePanel(panel)

        if (overlaps(panel, pusher)) {
            panel.x = oldX
            panel.y = oldY
            panel.layout(height)
            return false
        }

        for (other in panels) {
            if (other === panel || other === pusher || !overlaps(panel, other)) {
                continue
            }

            if (!pushChain(other, panel, direction, visited)) {
                panel.x = oldX
                panel.y = oldY
                panel.layout(height)
                return false
            }
        }
        return true
    }

    private fun moveToFreeSpot(panel: CategoryPanel, placed: List<CategoryPanel>): Boolean {
        val originalX = panel.x
        val originalY = panel.y

        val maxX = maxOf(0, width - panel.width)
        val maxY = maxOf(contentTop, height - panel.minimumHeight)
        val xs = linkedSetOf(0, maxX, minOf(ClickGuiTheme.marginX, maxX))
        val ys = linkedSetOf(
            contentTop,
            maxY,
            maxOf(contentTop, height - panel.naturalHeight)
        )

        placed.forEach { other ->
            xs += other.x.coerceIn(0, maxX)
            xs += (other.x + other.width).coerceIn(0, maxX)
            xs += (other.x - panel.width).coerceIn(0, maxX)
            xs += (other.x + other.width - panel.width).coerceIn(0, maxX)
            ys += other.y
            ys += other.y + other.height
            ys += other.y - panel.height
            ys += other.y - panel.naturalHeight
            ys += other.y - panel.minimumHeight
            ys += other.y + other.height - panel.height
            ys += other.y + other.height - panel.naturalHeight
            ys += other.y + other.height - panel.minimumHeight
        }

        val candidates = xs.flatMap { x -> ys.map { y -> x to y } }
            .sortedWith(
                compareBy<Pair<Int, Int>> { (x, y) ->
                    abs(x - originalX) + abs(y - originalY)
                }.thenBy { it.first }.thenBy { it.second }
            )

        for ((x, y) in candidates) {
            panel.x = x
            panel.y = y
            placePanel(panel)

            if (placed.none { other -> overlaps(panel, other) }) {
                return true
            }
        }

        panel.x = originalX
        panel.y = originalY
        panel.layout(height)
        return false
    }

    private fun placePanel(panel: CategoryPanel) {
        panel.x = panel.x.coerceIn(0, maxOf(0, width - panel.width))
        panel.layout(height)
        panel.y = panel.y.coerceIn(
            contentTop,
            maxOf(contentTop, height - panel.height)
        )
        panel.layout(height)
    }

    private fun overlaps(first: CategoryPanel, second: CategoryPanel): Boolean {
        return first.x < second.x + second.width &&
            second.x < first.x + first.width &&
            first.y < second.y + second.height &&
            second.y < first.y + first.height
    }

    private fun hasOverlap(): Boolean {
        for (i in panels.indices) {
            for (j in i + 1 until panels.size) {
                if (overlaps(panels[i], panels[j])) {
                    return true
                }
            }
        }
        return false
    }

    private fun snapshotPositions(): List<PanelSnapshot> {
        return panels.map { panel ->
            PanelSnapshot(panel, panel.x, panel.y, panel.heightLimit)
        }
    }

    private fun restorePositions(snapshot: List<PanelSnapshot>) {
        snapshot.forEach { entry ->
            entry.panel.heightLimit = entry.heightLimit
            entry.panel.x = entry.x
            entry.panel.y = entry.y
            entry.panel.layout(height)
        }
    }

    private fun clampPanels() {
        panels.forEach { panel -> placePanel(panel) }
    }

    private fun savePositions() {
        panels.forEach { panel ->
            savedPositions[panel.tag] = PanelPosition(panel.x, panel.y)
        }
    }

    private enum class PushAxis {
        HORIZONTAL,
        VERTICAL
    }

    private data class PushDirection(val axis: PushAxis, val sign: Int)

    private data class PanelSnapshot(
        val panel: CategoryPanel,
        val x: Int,
        val y: Int,
        val heightLimit: Int
    )

    private data class PanelPosition(val x: Int, val y: Int)

    companion object {
        private val savedPositions = mutableMapOf<ModuleTags, PanelPosition>()
        private val expandedModules = mutableStateSetOf<Module>()
        private val collapsedCategories = mutableStateSetOf<ModuleTags>()
        private var lastWidth = -1
        private var lastHeight = -1

        fun resetLayout() {
            savedPositions.clear()
            collapsedCategories.clear()
            lastWidth = -1
            lastHeight = -1
        }
    }
}
