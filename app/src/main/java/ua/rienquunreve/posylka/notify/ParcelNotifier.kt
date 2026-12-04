package ua.rienquunreve.posylka.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ua.rienquunreve.posylka.R
import ua.rienquunreve.posylka.domain.model.Carrier
import ua.rienquunreve.posylka.domain.model.DeliveryStage
import ua.rienquunreve.posylka.domain.model.Parcel
import ua.rienquunreve.posylka.domain.model.ParcelStatusChange

/**
 * Creates the `parcel_updates` notification channel and posts warm localized status-change
 * notifications that open `MainActivity` focused on the updated parcel.
 */
class ParcelNotifier(context: Context) {
    private val appContext: Context = context.applicationContext

    /** Ensures the `parcel_updates` notification channel exists. Safe to call repeatedly. */
    fun ensureChannel() {
        ensureChannel(appContext)
    }

    /** Returns `true` when the app can post notifications (including `POST_NOTIFICATIONS` on API 33+). */
    fun hasNotificationPermission(): Boolean = hasNotificationPermission(appContext)

    /**
     * Posts a warm localized status-change notification for [parcel].
     *
     * Example title: `"📦 Навушники — Прибуло у відділення"` with branch/city details in the body.
     * Returns `true` if the notification was dispatched, or `false` if notification permission is missing
     * or notifications are disabled at the system level.
     */
    fun notifyStatusChange(parcel: Parcel): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }

        val manager = NotificationManagerCompat.from(appContext)
        if (!manager.areNotificationsEnabled()) {
            return false
        }

        ensureChannel(appContext)

        val stageHeadline = resolveStageHeadline(parcel)
        val title = appContext.getString(
            R.string.posylka_notif_status_title,
            parcel.displayTitle,
            stageHeadline,
        )
        val location = buildLocationLine(parcel)
        val statusDetail = parcel.statusText
            .trim()
            .takeIf { it.isNotBlank() && !it.equals(stageHeadline, ignoreCase = true) }

        val shortBody = when {
            location.isNotBlank() && statusDetail != null -> {
                if (parcel.stage == DeliveryStage.ARRIVED_BRANCH || parcel.stage == DeliveryStage.DELIVERED) {
                    location
                } else {
                    "$location · $statusDetail"
                }
            }
            location.isNotBlank() -> location
            statusDetail != null -> statusDetail
            else -> appContext.getString(R.string.posylka_notif_body_fallback, parcel.trackingNumber)
        }

        val expandedBody = if (location.isNotBlank() && statusDetail != null) {
            "$location\n$statusDetail"
        } else {
            shortBody
        }

        val carrierName = appContext.getString(carrierNameRes(parcel.carrier))
        val notificationId = notificationIdFor(parcel)
        val contentIntent = buildContentIntent(parcel.id, notificationId)

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(resolveSmallIcon())
            .setColor(ACCENT_TERRACOTTA)
            .setSubText(carrierName)
            .setContentTitle(title)
            .setContentText(shortBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedBody))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setContentIntent(contentIntent)
            .build()

        manager.notify(notificationId, notification)
        return true
    }

    /** Convenience overload for notifying directly from a [ParcelStatusChange]. */
    fun notifyStatusChange(change: ParcelStatusChange): Boolean = notifyStatusChange(change.parcel)

    /** Posts notifications for each status change and returns how many were dispatched. */
    fun notifyStatusChanges(changes: List<ParcelStatusChange>): Int {
        var sent = 0
        for (change in changes) {
            if (notifyStatusChange(change.parcel)) {
                sent++
            }
        }
        return sent
    }

    /** Dismisses any active notification for the given [parcelId]. */
    fun cancel(parcelId: Long) {
        NotificationManagerCompat.from(appContext).cancel(notificationIdFor(parcelId))
    }

    /** Dismisses all active notifications posted by the app. */
    fun cancelAll() {
        NotificationManagerCompat.from(appContext).cancelAll()
    }

    private fun resolveStageHeadline(parcel: Parcel): String {
        if (parcel.stage == DeliveryStage.UNKNOWN && parcel.statusText.isNotBlank()) {
            return parcel.statusText.trim()
        }
        return appContext.getString(stageLabelRes(parcel.stage))
    }

    private fun buildLocationLine(parcel: Parcel): String {
        val branch = parcel.branchTo.trim()
        val cityTo = parcel.cityTo.trim()
        val route = parcel.routeSummary.trim()
        val latestEventLocation = parcel.events.firstOrNull()?.location?.trim().orEmpty()

        val branchWithCity = when {
            branch.isNotBlank() && cityTo.isNotBlank() && !branch.contains(cityTo, ignoreCase = true) ->
                "$cityTo · $branch"
            branch.isNotBlank() -> branch
            else -> ""
        }

        return when (parcel.stage) {
            DeliveryStage.ARRIVED_BRANCH,
            DeliveryStage.OUT_FOR_DELIVERY,
            DeliveryStage.DELIVERED,
            -> firstNonBlank(branchWithCity, route, latestEventLocation)

            DeliveryStage.CREATED,
            DeliveryStage.IN_TRANSIT,
            DeliveryStage.PROBLEM,
            DeliveryStage.UNKNOWN,
            -> firstNonBlank(route, latestEventLocation, branchWithCity)
        }
    }

    private fun buildContentIntent(parcelId: Long, requestCode: Int): PendingIntent {
        val launchIntent = (appContext.packageManager.getLaunchIntentForPackage(appContext.packageName)
            ?: Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                setClassName(appContext.packageName, MAIN_ACTIVITY_CLASS_NAME)
            }).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (parcelId > 0L) {
                putExtra(EXTRA_PARCEL_ID, parcelId)
            }
        }
        return PendingIntent.getActivity(
            appContext,
            requestCode,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun resolveSmallIcon(): Int {
        smallIconRes?.let { return it }
        val appIcon = appContext.applicationInfo.icon
        return if (appIcon != 0) appIcon else android.R.drawable.ic_dialog_info
    }

    companion object {
        const val CHANNEL_ID = "parcel_updates"
        const val EXTRA_PARCEL_ID = "extra_parcel_id"

        private const val MAIN_ACTIVITY_CLASS_NAME = "ua.rienquunreve.posylka.MainActivity"
        private const val NOTIFICATION_ID_BASE = 20_000
        private const val ACCENT_TERRACOTTA = 0xFFB77A60.toInt()

        /**
         * Optional monochrome notification small icon drawable resource configured at app startup.
         * Falls back to the application icon when unset.
         */
        @Volatile
        @DrawableRes
        var smallIconRes: Int? = null

        /** Ensures the `parcel_updates` notification channel exists. */
        fun ensureChannel(context: Context) {
            val appContext = context.applicationContext
            val manager = appContext.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                appContext.getString(R.string.posylka_notif_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = appContext.getString(R.string.posylka_notif_channel_desc)
                enableLights(true)
                lightColor = ACCENT_TERRACOTTA
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }

        /** Checks `POST_NOTIFICATIONS` on Android 13+ (API 33+) and system notification toggle. */
        fun hasNotificationPermission(context: Context): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return false
            }
            return NotificationManagerCompat.from(context).areNotificationsEnabled()
        }

        /** Computes a stable per-parcel notification ID. */
        fun notificationIdFor(parcel: Parcel): Int =
            if (parcel.id > 0L) {
                notificationIdFor(parcel.id)
            } else {
                NOTIFICATION_ID_BASE + (parcel.trackingNumber.hashCode() and 0x7FFF)
            }

        /** Computes a stable notification ID for [parcelId]. */
        fun notificationIdFor(parcelId: Long): Int =
            NOTIFICATION_ID_BASE + (parcelId and 0x7FFFL).toInt()

        @StringRes
        fun stageLabelRes(stage: DeliveryStage): Int = when (stage) {
            DeliveryStage.CREATED -> R.string.posylka_notif_stage_created
            DeliveryStage.IN_TRANSIT -> R.string.posylka_notif_stage_in_transit
            DeliveryStage.ARRIVED_BRANCH -> R.string.posylka_notif_stage_arrived_branch
            DeliveryStage.OUT_FOR_DELIVERY -> R.string.posylka_notif_stage_out_for_delivery
            DeliveryStage.DELIVERED -> R.string.posylka_notif_stage_delivered
            DeliveryStage.PROBLEM -> R.string.posylka_notif_stage_problem
            DeliveryStage.UNKNOWN -> R.string.posylka_notif_stage_updated
        }

        @StringRes
        fun carrierNameRes(carrier: Carrier): Int = when (carrier) {
            Carrier.NOVA_POSHTA -> R.string.posylka_carrier_nova_poshta
            Carrier.UKRPOSHTA -> R.string.posylka_carrier_ukrposhta
            Carrier.MEEST -> R.string.posylka_carrier_meest
            Carrier.CHINA_INTL -> R.string.posylka_carrier_china_intl
            Carrier.UNKNOWN -> R.string.posylka_carrier_unknown
        }

        private fun firstNonBlank(vararg values: String): String =
            values.firstOrNull { it.isNotBlank() }.orEmpty()
    }
}
