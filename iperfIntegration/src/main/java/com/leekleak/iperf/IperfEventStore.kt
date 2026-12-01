package com.leekleak.iperf

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

class IperfEventStore {
    val events: StateFlow<List<IperfEvent>>
        field = MutableStateFlow(emptyList())

    fun add(event: IperfEvent) {
        events.update { it + event }
    }

    fun clear() {
        events.value = emptyList()
    }
}
