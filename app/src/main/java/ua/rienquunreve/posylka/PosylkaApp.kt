package ua.rienquunreve.posylka

import android.app.Application
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import ua.rienquunreve.posylka.notify.ParcelNotifier
import ua.rienquunreve.posylka.sync.ParcelSyncWorker

class PosylkaApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        ParcelNotifier.smallIconRes = R.drawable.ic_notif_parcel
        ParcelNotifier.ensureChannel(this)

        appScope.launch {
            val currentSettings = runCatching { container.settings.current() }.getOrNull()
            updateSyncSchedule(
                enabled = currentSettings?.notificationsEnabled ?: true,
                intervalMinutes = currentSettings?.syncIntervalMinutes
                    ?: ParcelSyncWorker.DEFAULT_INTERVAL_MINUTES,
            )
        }
    }

    fun updateSyncSchedule(enabled: Boolean, intervalMinutes: Int) {
        if (enabled) {
            ParcelNotifier.ensureChannel(this)
        }
        ParcelSyncWorker.schedule(
            context = this,
            intervalMinutes = intervalMinutes,
        )
    }
}

val Context.posylkaApp: PosylkaApp
    get() = applicationContext as PosylkaApp

val Context.container: AppContainer
    get() = posylkaApp.container
