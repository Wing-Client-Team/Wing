package dev.wings.client.gui.components

import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.module.setting.ItemSetting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.world.item.ItemStack

// Left click takes the item in your main hand and
// right click clears it.
class ItemComponent(
    setting: ItemSetting
) : SettingComponent<ItemSetting>(setting) {
    override val height: Int
        get() = ClickGuiTheme.settingHeight

    override fun render(
        graphics: GuiGraphicsExtractor,
        font: Font,
        mouseX: Int,
        mouseY: Int
    ) {
        graphics.fill(x + 1, y, x + width - 1, y + height, ClickGuiTheme.settingFill)
        if (isHovered(mouseX, mouseY)) {
            val hover = ClickGuiTheme.withAlpha(ClickGuiTheme.settingHover, 0x14)
            graphics.fill(x + 1, y, x + width - 1, y + height, hover)
        }
        graphics.fill(x, y + height - 1, x + width, y + height, ClickGuiTheme.settingLine)

        val full = setting.item?.let { ItemStack(it).hoverName.string } ?: "None"
        val valueText = font.plainSubstrByWidth(full, width - font.width(setting.name) - 12)
        val textY = baseTextY(font)
        graphics.text(font, setting.name, x + 4, textY, ClickGuiTheme.text, true)
        graphics.text(font, valueText, x + width - 4 - font.width(valueText), textY, ClickGuiTheme.textEnabled, true)
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, action: ClickAction): Boolean {
        if (!isHovered(mouseX, mouseY)) {
            return false
        }

        when (action) {
            ClickAction.LEFT -> Minecraft.getInstance().player?.let { setting.pick(it.mainHandItem.item) }
            ClickAction.RIGHT -> setting.reset()
            else -> return false
        }
        return true
    }
}
