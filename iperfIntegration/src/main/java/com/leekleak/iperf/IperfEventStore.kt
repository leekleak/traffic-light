package com.leekleak.iperf

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

enum class IperfSide {
    CLIENT, SERVER
}

class IperfEventStore {
    val clientEvents: StateFlow<List<IperfEvent>>
        field = MutableStateFlow(emptyList())

    val serverEvents: StateFlow<List<IperfEvent>>
        field = MutableStateFlow(emptyList())

    private fun fieldFor(side: IperfSide) = when (side) {
        IperfSide.CLIENT -> clientEvents
        IperfSide.SERVER -> serverEvents
    }

    fun clear(side: IperfSide) {
        fieldFor(side).value = emptyList()
    }

    fun add(side: IperfSide, event: IperfEvent) {
        fieldFor(side).update { it + event }
    }

    fun eventsFor(side: IperfSide): StateFlow<List<IperfEvent>> = fieldFor(side)
}
