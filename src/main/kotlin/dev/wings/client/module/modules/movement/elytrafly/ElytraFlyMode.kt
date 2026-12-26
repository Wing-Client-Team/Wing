package dev.wings.client.module.modules.movement


enum class ElytraFlyMode {
    CONTROL,
    BOOST,
    PITCH40,
    BOUNCE,
    HIGHWAY;

    // A getter, so that no flight mode is created before it is first used.
    val flight: ElytraFlight
        get() = when (this) {
            CONTROL -> ControlFlight
            BOOST -> BoostFlight
            PITCH40 -> Pitch40Flight
            BOUNCE -> BounceFlight
            HIGHWAY -> HighwayFlight
        }
}
