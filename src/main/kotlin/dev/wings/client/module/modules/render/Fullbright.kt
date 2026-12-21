package dev.wings.client.module.modules.render

import dev.wings.client.module.Module
import dev.wings.client.module.ModuleTags

object Fullbright : Module(
    name = "Fullbright",
    description = "Lights up the world without changing the actual light level.",
    category = ModuleTags.RENDER
)
