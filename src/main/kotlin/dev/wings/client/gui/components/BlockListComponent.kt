package dev.wings.client.gui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.compose.drawHeight
import dev.wings.client.gui.compose.drawWidth
import dev.wings.client.gui.compose.fill
import dev.wings.client.gui.compose.wingMouse
import dev.wings.client.module.setting.BlockListSetting
import net.minecraft.client.Minecraft
import net.minecraft.world.level.block.Block
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult

// Left click adds or removes the block the player is looking at. Right click clears the list.
@Composable
fun BlockListComponent(setting: BlockListSetting) {
    val blocks = setting.value.joinToString(", ") { it.name.string }.ifEmpty { "none" }
    val tooltip = TooltipInfo(
        setting.name,
        "${setting.description} Left click: add or remove the block you look at. Right click: clear. Now: $blocks"
    )

    ControlRow(
        label = setting.name,
        tooltip = tooltip,
        modifier = Modifier.wingMouse { press ->
            if (press.secondary) {
                setting.set(emptySet())
            } else {
                blockInSight()?.let { setting.toggle(it) }
            }
            true
        },
        value = setting.value.size.toString()
    ) {
        fill(1f, 0f, drawWidth - 1, drawHeight, ClickGuiTheme.settingFill)
    }
}

private fun blockInSight(): Block? {
    val minecraft = Minecraft.getInstance()
    val hit = minecraft.hitResult as? BlockHitResult ?: return null
    if (hit.type != HitResult.Type.BLOCK) return null
    return minecraft.level?.getBlockState(hit.blockPos)?.block
}
