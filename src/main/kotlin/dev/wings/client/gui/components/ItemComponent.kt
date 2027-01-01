package dev.wings.client.gui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.gui.compose.drawHeight
import dev.wings.client.gui.compose.drawWidth
import dev.wings.client.gui.compose.fill
import dev.wings.client.gui.compose.wingMouse
import dev.wings.client.module.setting.ItemSetting
import net.minecraft.client.Minecraft
import net.minecraft.world.item.ItemStack

// Left click takes the item in your main hand and
// right click clears it.
@Composable
fun ItemComponent(setting: ItemSetting) {
    val value = setting.item?.let { ItemStack(it).hoverName.string } ?: "None"

    ControlRow(
        label = setting.name,
        tooltip = setting.tooltip(),
        modifier = Modifier.wingMouse { press ->
            if (press.secondary) {
                setting.reset()
            } else {
                Minecraft.getInstance().player?.let { player ->
                    setting.pick(player.mainHandItem.item)
                }
            }
            true
        },
        value = value
    ) {
        fill(1f, 0f, drawWidth - 1, drawHeight, ClickGuiTheme.settingFill)
    }
}
