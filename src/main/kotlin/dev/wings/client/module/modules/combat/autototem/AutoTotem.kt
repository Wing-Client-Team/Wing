package dev.wings.client.module.modules.combat

import dev.wings.client.Wing
import dev.wings.client.module.Module
import dev.wings.client.module.ModuleTags
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.EnumSetting
import dev.wings.client.module.setting.ItemSetting
import dev.wings.client.module.setting.NumberSetting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.component.DataComponents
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

    private val clickTimer = CrystalTimer()
    private var popTime: Long? = null
    private var reportedDeath = false
    private var frameHasTick = false

    init {
        subModule(TotemGappleBind)
    }

    override fun onEnable() = reset()

    override fun onDisable() = reset()

    private fun reset() {
        TotemInventory.forget()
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
        val self = Minecraft.getInstance().player ?: return
        // The server ignores clicks from the dead and from spectators.
        if (Minecraft.getInstance().level == null || !self.isAlive || self.isSpectator) return
        reportedDeath = false
        TotemDanger.scan(self)
        if (mayAct(self) && clickTimer.passed(delay.value)) switch(self)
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
        if (TotemDanger.isInDanger(self)) return AutoTotemItem.TOTEM
        val chosen = item.value
        val safe = CrystalDamage.health(self) > health.value && self.fallDistance < TOTEM_FALL &&
            TotemInventory.has(self, itemFor(chosen))
        return TotemGappleBind.apply(self, if (safe) chosen else AutoTotemItem.TOTEM) ?: AutoTotemItem.TOTEM
    }

    private fun switch(self: LocalPlayer) {
        val wantedItem = itemFor(wanted(self)) ?: return
        if (self.offhandItem.`is`(wantedItem)) return
        val storage = Minecraft.getInstance().gui.screen().let { it is ContainerScreen || it is ShulkerBoxScreen }
        if (storage && !containers.value) return
        if (TotemInventory.moveToOffhand(self, wantedItem, frameHasTick)) {
            clickTimer.restart()
            isSwitching = true
        }
    }

    // Called by the mixin when the server says a totem popped. The next one goes in right away.
    fun onTotemPop(entity: Entity) {
        val self = Minecraft.getInstance().player ?: return
        if (!enabled || entity !== self || !mayAct(self)) return
        // The server only tells us about the used totem later.
        if (!self.mainHandItem.`is`(Items.TOTEM_OF_UNDYING) && self.offhandItem.`is`(Items.TOTEM_OF_UNDYING)) {
            self.offhandItem.shrink(1)
        }
        popTime = System.currentTimeMillis()
        switch(self)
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
        val ping = CrystalConnection.ping(self)
        if (ping <= sincePop) return
        val reason = Component.literal(" Possible death reasons: Damage override/Lag spike.*").withStyle {
            it.withHoverEvent(HoverEvent.ShowText(Component.literal("More info in the game log.")))
        }
        val times = Component.literal("[!] Since last pop: ${sincePop}ms. Latency: ${ping}ms.")
        self.sendSystemMessage(times.append(reason))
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
        // Before the apple has arrived there is nothing to eat, so the block is used as usual.
        if (!self.offhandItem.has(DataComponents.FOOD)) return false
        Minecraft.getInstance().gameMode?.useItem(self, InteractionHand.OFF_HAND)
        return true
    }

    internal fun isShield(mode: AutoTotemItem): Boolean = itemFor(mode) is ShieldItem
}
