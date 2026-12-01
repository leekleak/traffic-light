package com.leekleak.iperf.di

import android.content.Context
import androidx.room3.Room
import com.leekleak.core.ui.navigation.LocalNavigator
import com.leekleak.iperf.IPerf3Provider
import com.leekleak.iperf.IperfEventStore
import com.leekleak.iperf.IperfNetworkMonitor
import com.leekleak.iperf.data.IPerfEntryDao
import com.leekleak.iperf.data.IPerfEntryDatabase
import com.leekleak.iperf.ui.client.IperfClientVM
import com.leekleak.iperf.ui.logs.IperfLogScreen
import com.leekleak.iperf.ui.logs.IperfLogScreenKey
import com.leekleak.iperf.ui.IperfScreenVM
import com.leekleak.iperf.ui.server.IperfServerVM
import org.koin.compose.koinInject
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.dsl.navigation3.navigation
import org.koin.plugin.module.dsl.single
import org.koin.plugin.module.dsl.viewModel

@OptIn(KoinExperimentalAPI::class)
val iperfModule = module {
    single<IPerf3Provider>()
    single<IperfNetworkMonitor>()
    single<IperfEventStore>()

    single<IPerfEntryDatabase> {
        Room.databaseBuilder(
            get<Context>(),
            IPerfEntryDatabase::class.java,
            "iperf_servers"
        )
            .addMigrations()
            .build()
    }
    single<IPerfEntryDao> { get<IPerfEntryDatabase>().iPerfEntryDao() }

    viewModel<IperfScreenVM>()
    viewModel<IperfClientVM>()
    viewModel<IperfServerVM>()

    navigation<IperfLogScreenKey> { key ->
        IperfLogScreen(LocalNavigator.current, koinInject<IperfEventStore>().eventsFor(key.side))
    }
}
