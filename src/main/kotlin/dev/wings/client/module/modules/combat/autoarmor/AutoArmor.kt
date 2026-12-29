package dev.wings.client.module.modules.combat

import dev.wings.client.module.Module
import dev.wings.client.module.ModuleTags
import dev.wings.client.module.modules.movement.ElytraFly
import dev.wings.client.module.modules.movement.ElytraGlide
import dev.wings.client.module.setting.NumberSetting
import dev.wings.client.shared.Friends
import dev.wings.client.shared.Holes
import dev.wings.client.shared.InventoryClicks
import dev.wings.client.shared.ItemInfo
import dev.wings.client.shared.Shared
import dev.wings.client.shared.Timer
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.item.ItemStack

object AutoArmor : Module(
    name = "Auto Armor",
    description = "Wears the best armor in your inventory.",
    category = ModuleTags.COMBAT
) {
    private const val GLIDE_AFTER_CLICK = 300.0
    private const val GLIDE_AFTER_FLIGHT = 500.0
    private const val SAFE_AFTER = 500.0
    private const val GROUND_DISTANCE = 0.1

    // Armor slots in the order we look at them, with their place in the inventory screen.
    private val SLOTS = listOf(
        EquipmentSlot.HEAD to InventoryClicks.HEAD,
        EquipmentSlot.CHEST to InventoryClicks.CHEST,
        EquipmentSlot.LEGS to InventoryClicks.LEGS,
        EquipmentSlot.FEET to InventoryClicks.FEET
    )

    val delay = setting(NumberSetting("Delay", 50.0, 0.0, 500.0, 1.0, "ms", "Shortest time between changes."))

    // What to click next. Without a source, the slot is emptied.
    private data class Plan(val slot: Int, val source: Int?)

    private var plan: Plan? = null
    private val clickTimer = Timer()
    private val flightTimer = Timer()
    private val holeTimer = Timer()
    private var inHole = false

    init {
        subModule(ArmorPreferences)
        subModule(ArmorSafe)
        subModule(ArmorInRange)
        listOf(ArmorPreferences.blast, ArmorPreferences.elytra, ArmorPreferences.turtleShell).forEach {
            it.onChange { clickTimer.clear() }
        }
        Shared.onAfterSend(::tick)
    }

    override fun onEnable() {
        plan = null
    }

    private fun tick(self: LocalPlayer) {
        if (!enabled) return
        updateHole(self)
        if (!self.isAlive || self.isSpectator || isOtherContainerOpen()) return
        // Doesn't wait for the delay, as a long one would stop it from ever happening.
        keepGliding(self)
        if (!InventoryClicks.canClick(self) || !clickTimer.passed(delay.value)) return
        if (ArmorInRange.enabled && !isPlayerNearby(self)) return

        // Decided one tick and clicked the next, but only if it is still right by then.
        val planned = plan
        val best = findPlan(self)
        if (planned == null || planned != best) {
            plan = best
        } else if (click(self, planned)) {
            plan = null
            clickTimer.restart()
        }
    }

    private fun updateHole(self: LocalPlayer) {
        val now = Holes.isInHole(self.connection.level, self)
        if (now != inHole) holeTimer.restart()
        inHole = now
    }

    private fun isOtherContainerOpen(): Boolean {
        val screen = Minecraft.getInstance().gui.screen()
        return screen is AbstractContainerScreen<*> && screen !is InventoryScreen
    }

    // Taking an elytra off ends the flight, so start again once one is back on.
    private fun keepGliding(self: LocalPlayer) {
        if (self.isFallFlying) {
            flightTimer.restart()
            return
        }
        if (clickTimer.passed(GLIDE_AFTER_CLICK) || flightTimer.passed(GLIDE_AFTER_FLIGHT)) return
        if (self.onClimbable() || !ItemInfo.isElytra(self.getItemBySlot(EquipmentSlot.CHEST))) return
        val below = self.boundingBox.expandTowards(0.0, -GROUND_DISTANCE, 0.0)
        if (!self.level().noBlockCollision(self, below)) return
        // Makes the same checks as the server.
        if (self.tryToStartFallFlying()) ElytraGlide.start(self)
    }

    private fun isPlayerNearby(self: LocalPlayer): Boolean = self.connection.level.players().any {
        it !== self && it.isAlive && !it.isSpectator && it.distanceTo(self) <= ArmorInRange.range.value &&
            !(ArmorInRange.allowFriends.value && Friends.isFriend(it))
    }

    private fun isHeadBare(): Boolean {
        if (!ArmorPreferences.noHelmet.value) return false
        return !ArmorPreferences.onlySafe.value || inHole && holeTimer.passed(SAFE_AFTER)
    }

    // Only one slot at a time.
    private fun findPlan(self: LocalPlayer): Plan? {
        val bareHead = isHeadBare()
        // Elytra Fly is on, so it wants another elytra rather than a chestplate.
        val needsElytra = ElytraFly.enabled && ItemInfo.isElytra(self.getItemBySlot(EquipmentSlot.CHEST))
        val needs = ArmorNeeds(bareHead, needsElytra)
        for ((slot, menuSlot) in SLOTS) {
            val worn = self.getItemBySlot(slot)
            if (ArmorScore.isBound(worn)) continue
            if (slot == EquipmentSlot.CHEST && ArmorElytra.isTaken(self, worn)) continue
            val source = findBetter(self, slot, ArmorScore.of(self, worn, slot, needs), needs) ?: continue
            return Plan(menuSlot, InventoryClicks.menuSlot(source))
        }
        val helmet = self.getItemBySlot(EquipmentSlot.HEAD)
        if (!bareHead || helmet.isEmpty || ArmorScore.isBound(helmet) || !hasRoom(self, helmet)) return null
        return Plan(InventoryClicks.HEAD, null)
    }

    // From the left of the hotbar. The first one wins if two are as good.
    private fun findBetter(self: LocalPlayer, slot: EquipmentSlot, worn: Double, needs: ArmorNeeds): Int? {
        var best = worn
        var found: Int? = null
        for (index in 0 until Inventory.INVENTORY_SIZE) {
            val score = ArmorScore.of(self, self.inventory.getItem(index), slot, needs)
            if (score <= best) continue
            best = score
            found = index
        }
        return found
    }

    private fun hasRoom(self: LocalPlayer, stack: ItemStack): Boolean = (0 until Inventory.INVENTORY_SIZE).any {
        val other = self.inventory.getItem(it)
        other.isEmpty || other.count < other.maxStackSize && ItemStack.isSameItemSameComponents(other, stack)
    }

    private fun click(self: LocalPlayer, plan: Plan): Boolean {
        val source = plan.source ?: return InventoryClicks.quickMove(self, plan.slot)
        return InventoryClicks.move(self, source, plan.slot)
    }
}
