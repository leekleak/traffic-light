package com.leekleak.iperf.ui

import androidx.appstate.transform.transform
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.leekleak.iperf.IPerf3Provider
import com.leekleak.iperf.IperfNetworkMonitor
import kotlinx.coroutines.Dispatchers

data class IperfScreenUIState(
    val showServer: Boolean = false,
    val myIp: String? = null,
)

class IperfScreenVM(
    private val networkMonitor: IperfNetworkMonitor,
    private val iPerf3Provider: IPerf3Provider,
) : ViewModel() {
    private val showServer = mutableStateOf(false)

    private val backgroundObserver = LifecycleEventObserver { _, event ->
        if (event == Lifecycle.Event.ON_STOP) stopIfRunning()
    }

    init {
        ProcessLifecycleOwner.get().lifecycle.addObserver(backgroundObserver)
    }

    fun setShowServer(show: Boolean) {
        if (showServer.value == show) return
        stopIfRunning()
        showServer.value = show
    }

    private fun stopIfRunning() {
        if (iPerf3Provider.running.value) iPerf3Provider.stopTest()
    }

    override fun onCleared() {
        ProcessLifecycleOwner.get().lifecycle.removeObserver(backgroundObserver)
        stopIfRunning()
    }

    val uiState: State<IperfScreenUIState> = transform(
        initialValue = IperfScreenUIState(),
        scope = viewModelScope,
        dispatcher = Dispatchers.Main,
    ) {
        val isServerShown by showServer
        val myIp by networkMonitor.myIp

        IperfScreenUIState(
            showServer = isServerShown,
            myIp = myIp,
        )
    }
}
