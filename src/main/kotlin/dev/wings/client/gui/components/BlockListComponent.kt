package dev.wings.client.gui.components

import dev.wings.client.gui.clickgui.ClickGuiTheme
import dev.wings.client.module.setting.BlockListSetting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.world.level.block.Block
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult

// Left click adds or removes the block the player is looking at. Right click clears the list.
class BlockListComponent(
    setting: BlockListSetting
) : SettingComponent<BlockListSetting>(setting) {
    override val height: Int
        get() = ClickGuiTheme.settingHeight

    override fun render(graphics: GuiGraphicsExtractor, font: Font, mouseX: Int, mouseY: Int) {
        graphics.fill(x + 1, y, x + width - 1, y + height, ClickGuiTheme.settingFill)
        if (isHovered(mouseX, mouseY)) {
            val hover = ClickGuiTheme.withAlpha(ClickGuiTheme.settingHover, 0x14)
            graphics.fill(x + 1, y, x + width - 1, y + height, hover)
        }
        graphics.fill(x, y + height - 1, x + width, y + height, ClickGuiTheme.settingLine)

        val count = setting.value.size.toString()
        val countWidth = font.width(count)
        val textY = baseTextY(font)
        val name = font.plainSubstrByWidth(setting.name, width - countWidth - 12)
        graphics.text(font, name, x + 4, textY, ClickGuiTheme.text, true)
        graphics.text(font, count, x + width - 4 - countWidth, textY, ClickGuiTheme.textEnabled, true)
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, action: ClickAction): Boolean {
        if (!isHovered(mouseX, mouseY)) return false
        when (action) {
            ClickAction.LEFT -> blockInSight()?.let { setting.toggle(it) }
            ClickAction.RIGHT -> setting.set(emptySet())
            else -> return false
        }
        return true
    }

    override fun tooltip(): TooltipInfo {
        val blocks = setting.value.joinToString(", ") { it.name.string }.ifEmpty { "none" }
        return TooltipInfo(
            setting.name,
            "${setting.description} Left click: add or remove the block you look at. Right click: clear. Now: $blocks"
        )
    }

    private fun blockInSight(): Block? {
        val minecraft = Minecraft.getInstance()
        val hit = minecraft.hitResult as? BlockHitResult ?: return null
        if (hit.type != HitResult.Type.BLOCK) return null
        return minecraft.level?.getBlockState(hit.blockPos)?.block
    }
}
