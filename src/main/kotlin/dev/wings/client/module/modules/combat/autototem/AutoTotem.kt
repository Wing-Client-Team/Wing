package dev.wings.client.module.modules.combat

import dev.wings.client.Wing
import dev.wings.client.module.Module
import dev.wings.client.module.ModuleTags
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.EnumSetting
import dev.wings.client.module.setting.ItemSetting
import dev.wings.client.module.setting.NumberSetting
import dev.wings.client.shared.InventoryClicks
import dev.wings.client.shared.Players
import dev.wings.client.shared.ServerState
import dev.wings.client.shared.Timer
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen
import net.minecraft.client.player.LocalPlayer
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.boss.enderdragon.EndCrystal
import net.minecraft.world.item.Item
import net.minecraft.world.item.Items
import net.minecraft.world.item.ShieldItem

enum class AutoTotemItem { TOTEM, CRYSTAL, GAPPLE, CUSTOM }

object AutoTotem : Module(
    name = "Auto Totem",
    description = "Keeps a totem in your offhand, or something else while you are safe.",
    category = ModuleTags.COMBAT
) {
    private const val ADAPTIVE = 2.0
    private const val TOTEM_FALL = 16.0
    private const val AFTER_POP = 750.0

    val item = setting(
        EnumSetting("Item", AutoTotemItem.TOTEM, AutoTotemItem.entries, "What to hold while you are safe.")
    )
    val delay = setting(NumberSetting("Delay", 25.0, 0.0, 500.0, 1.0, "ms", "Shortest time between switches."))
    val health = setting(
        NumberSetting(
            "Health", 16.0, ADAPTIVE, 36.0, 0.5, "hp",
            "Hold a totem at this health or less. At 2 it is adaptive: only when a crystal could kill you."
        )
    )
    val lethal = setting(BooleanSetting("Lethal", true, "Hold a totem while a crystal nearby could kill you."))
        .apply { visibleIf = { health.value > ADAPTIVE } }
    val modern = setting(BooleanSetting("1.17+", true, "Switch with one click, in any screen."))
    val containers = setting(BooleanSetting("Containers", true, "Also switch while a chest or shulker box is open."))
    val crapple = setting(BooleanSetting("Crapple", false, "Use normal golden apples, not enchanted ones."))
        .apply { visibleIf = { item.value == AutoTotemItem.GAPPLE || TotemGappleBind.enabled } }
    val custom = setting(ItemSetting("Custom", "The item for Custom. Click to take the one in your hand."))

    // Whether we clicked since this frame started. Other modules wait while this is true.
    var isSwitching = false
        private set
        get() = enabled && field

    private val clickTimer = Timer()
    private val popGuard = Timer()
    private var popTime: Long? = null
    private var reportedDeath = false
    private var frameHasTick = false

    init {
        InventoryClicks.addGuard { !TotemInstant.isWaiting() && TotemInstant.withdraw() }
        subModule(TotemGappleBind)
    }

    override fun onEnable() = reset()

    override fun onDisable() = reset()

    private fun reset() {
        TotemInventory.forget()
        TotemInstant.drop()
        popGuard.clear()
        isSwitching = false
    }

    fun itemFor(mode: AutoTotemItem): Item? = when (mode) {
        AutoTotemItem.TOTEM -> Items.TOTEM_OF_UNDYING
        AutoTotemItem.CRYSTAL -> Items.END_CRYSTAL
        AutoTotemItem.GAPPLE -> if (crapple.value) Items.GOLDEN_APPLE else Items.ENCHANTED_GOLDEN_APPLE
        AutoTotemItem.CUSTOM -> custom.item
    }

    // Called by the mixin every frame, after the server's packets and before this frame's ticks.
    fun onFrame(hasTick: Boolean) {
        isSwitching = false
        frameHasTick = hasTick
        if (!enabled) return
        val self = Minecraft.getInstance().player
        // The server ignores clicks from the dead and from spectators.
        if (self == null || Minecraft.getInstance().level == null || !self.isAlive || self.isSpectator) {
            TotemInstant.drop()
            return
        }
        reportedDeath = false
        TotemDanger.scan(self)
        // A totem was already clicked in for a pop we have yet to handle.
        if (TotemInstant.isWaiting()) return
        val clicked = mayAct(self) && clickTimer.passed(delay.value) && switch(self)
        // After a click the slots have only just changed, so the next one is picked a frame later.
        TotemInstant.offer(if (clicked) null else nextPopClick(self))
    }

    // The click for the network thread to send if a totem pops before our next frame.
    private fun nextPopClick(self: LocalPlayer): TotemInstant.Click? {
        val menu = self.inventoryMenu
        // Only the plain inventory, as other screens can change under us. Sprinting needs extra packets.
        if (!modern.value || !mayAct(self) || isForcingSuicide() || self.containerMenu !== menu) return null
        if (!menu.carried.isEmpty || self.isSprinting || self.mainHandItem.`is`(Items.TOTEM_OF_UNDYING)) return null
        if (!self.offhandItem.`is`(Items.TOTEM_OF_UNDYING)) return null
        val slot = TotemInventory.source(self, Items.TOTEM_OF_UNDYING) ?: return null
        return TotemInventory.popClick(self, slot)
    }

    // Stays out of the way while Force Suicide wants us dead, and in screens old servers don't allow.
    private fun mayAct(self: LocalPlayer): Boolean {
        if (isForcingSuicide() && item.value == AutoTotemItem.TOTEM) return false
        val screen = Minecraft.getInstance().gui.screen()
        // The creative inventory numbers its slots differently.
        if (screen is CreativeModeInventoryScreen) return false
        return modern.value || (self.containerMenu === self.inventoryMenu && screen !is ContainerScreen)
    }

    private fun isForcingSuicide(): Boolean = AutoCrystal.enabled && CrystalTargeting.forceSuicide.value

    private fun wanted(self: LocalPlayer): AutoTotemItem {
        if (isForcingSuicide() && item.value != AutoTotemItem.TOTEM) return AutoTotemItem.CRYSTAL
        // The new health arrives after the pop, so the old one would look safe.
        if (!popGuard.passed(AFTER_POP) || TotemDanger.isInDanger(self)) return AutoTotemItem.TOTEM
        val chosen = item.value
        val safe = Players.health(self) > health.value && self.fallDistance < TOTEM_FALL &&
            TotemInventory.has(self, itemFor(chosen))
        return TotemGappleBind.apply(self, if (safe) chosen else AutoTotemItem.TOTEM) ?: AutoTotemItem.TOTEM
    }

    // Returns true if we clicked.
    private fun switch(self: LocalPlayer): Boolean {
        val wantedItem = itemFor(wanted(self)) ?: return false
        if (self.offhandItem.`is`(wantedItem)) return false
        val storage = Minecraft.getInstance().gui.screen().let { it is ContainerScreen || it is ShulkerBoxScreen }
        if (storage && !containers.value || !TotemInstant.withdraw()) return false
        if (!TotemInventory.moveToOffhand(self, wantedItem, frameHasTick)) return false
        switched()
        return true
    }

    private fun switched() {
        clickTimer.restart()
        isSwitching = true
    }

    // Called by the mixin when the server says a totem popped. The next one goes in right away.
    fun onTotemPop(entity: Entity) {
        val self = Minecraft.getInstance().player ?: return
        if (entity !== self) return
        // A click already sent has to be applied here too, even if we were turned off meanwhile.
        val sent = TotemInstant.take()?.takeIf { it.selfId == self.id }
        if (sent == null && (!enabled || !mayAct(self))) return
        // The server only tells us about the used totem later.
        if (!self.mainHandItem.`is`(Items.TOTEM_OF_UNDYING) && self.offhandItem.`is`(Items.TOTEM_OF_UNDYING)) {
            self.offhandItem.shrink(1)
        }
        popTime = System.currentTimeMillis()
        popGuard.restart()
        if (sent == null) {
            switch(self)
            return
        }
        // The server ignores a click for a screen that has closed, so we ignore it too.
        if (sent.containerId != self.containerMenu.containerId) return
        TotemInventory.applySent(self, sent.slot)
        switched()
    }

    // Called by the mixin as soon as the server tells us about a new entity.
    fun onSpawn(entity: Entity) {
        val self = Minecraft.getInstance().player ?: return
        if (!enabled || entity !is EndCrystal || !self.isAlive) return
        // Switches without waiting for the next frame.
        if (TotemDanger.onCrystal(self, entity) && mayAct(self)) switch(self)
    }

    // Dying with a totem in the offhand means the server never saw it there.
    fun onDeath() {
        val self = Minecraft.getInstance().player ?: return
        if (!enabled || reportedDeath || !self.offhandItem.`is`(Items.TOTEM_OF_UNDYING)) return
        val sincePop = System.currentTimeMillis() - (popTime ?: return)
        val ping = ServerState.ping(self)
        if (ping <= sincePop) return
        val reason = Component.literal(" Possible death reasons: Damage override/Lag spike.*").withStyle {
            it.withHoverEvent(HoverEvent.ShowText(Component.literal("More info in the game log.")))
        }
        val message = Component.literal("[!] ").withStyle(ChatFormatting.YELLOW)
        val times = Component.literal("Since last pop: ${sincePop}ms. Latency: ${ping}ms.").withStyle(ChatFormatting.WHITE)
        self.sendSystemMessage(message.append(times.append(reason)))
        Wing.logger.info(
            "*Death was most likely caused by you taking damage before the server receives the update slot " +
                "packet, making you die holding a totem client-side."
        )
        reportedDeath = true
    }

    // Called by the mixin before a block is right clicked. True if we ate from the offhand instead.
    fun onUseBlock(self: LocalPlayer, hand: InteractionHand): Boolean {
        if (!enabled || hand != InteractionHand.MAIN_HAND) return false
        if (TotemGappleBind.apply(self, null) != AutoTotemItem.GAPPLE) return false
        Minecraft.getInstance().gameMode?.useItem(self, InteractionHand.OFF_HAND)
        return true
    }

    internal fun isShield(mode: AutoTotemItem): Boolean = itemFor(mode) is ShieldItem
}
