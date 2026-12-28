package dev.wings.client.module.modules.combat

import dev.wings.client.module.Module
import dev.wings.client.module.setting.BooleanSetting
import dev.wings.client.module.setting.NumberSetting

// A group of Auto Armor settings.
abstract class ArmorGroup(name: String, description: String, toggleable: Boolean = false) : Module(
    name = name,
    description = description,
    toggleable = toggleable,
    showKeybind = false,
    configKey = "Auto Armor/$name"
) {
    protected fun toggle(name: String, default: Boolean, description: String) =
        setting(BooleanSetting(name, default, description))
}

object ArmorPreferences : ArmorGroup("Preferences", "Which armor is better.") {
    val bindingCurse = toggle("Binding Curse", false, "Also wear armor you can't take off again.")
    val blast = toggle("Blast", false, "Prefer Blast Protection to Protection. Leggings always do.")
    val thorns = toggle("Thorns", false, "Allow Thorns. If off, armor with it counts as worse.")
    val elytra = toggle("Elytra", false, "Prefer an elytra to a chestplate.")
    val turtleShell = toggle("Turtle Shell", false, "Prefer a turtle shell to other helmets.")
    val noHelmet = toggle("No Helmet", false, "Take your helmet off and keep it off.")
    val onlySafe = toggle("Only Safe", false, "No Helmet only works after half a second in a hole.")
        .apply { visibleIf = { noHelmet.value } }
}

object ArmorSafe : ArmorGroup("Safe", "Don't wear armor that is about to break.", toggleable = true) {
    val amount = setting(
        NumberSetting("Safe Amount", 5.0, 1.0, 100.0, 1.0, "%", "Don't wear armor with less durability than this.")
    )
}

object ArmorInRange : ArmorGroup("In Range", "Only work while a player is nearby.", toggleable = true) {
    val range = setting(NumberSetting("Range", 8.0, 1.0, 16.0, 0.1, "b", "How close the player has to be."))
    val allowFriends = toggle("Allow Friends", true, "Don't count friends as nearby players.")
}
