package com.leekleak.trafficlight.services.overlay

import org.koin.dsl.module
import org.koin.plugin.module.dsl.factory

val overlayModule = module {
    factory<OverlayWindow>()
    factory<SpeedGraphOverlayContent>()
    factory<SplitOverlayContent>()
}
