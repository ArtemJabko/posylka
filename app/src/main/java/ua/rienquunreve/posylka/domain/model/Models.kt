package ua.rienquunreve.posylka.domain.model

import kotlinx.serialization.Serializable

enum class Carrier(val id: String) {
    NOVA_POSHTA("np"),
    UKRPOSHTA("up"),
    MEEST("meest"),
    CHINA_INTL("cn"),
    UNKNOWN("unknown");

    companion object {
        fun fromId(id: String?): Carrier =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: UNKNOWN
    }
}

@Serializable
enum class DeliveryStage {
    CREATED,
    IN_TRANSIT,
    ARRIVED_BRANCH,
    OUT_FOR_DELIVERY,
    DELIVERED,
    PROBLEM,
    UNKNOWN;

    companion object {
        fun fromName(name: String?): DeliveryStage =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: UNKNOWN
    }
}

@Serializable
data class TrackingEvent(
    val timestampText: String,
    val location: String,
    val description: String,
    val stage: DeliveryStage,
)

data class Parcel(
    val id: Long = 0,
    val trackingNumber: String,
    val carrier: Carrier,
    val title: String,
    val phone: String = "",
    val stage: DeliveryStage = DeliveryStage.UNKNOWN,
    val statusText: String = "",
    val cityFrom: String = "",
    val cityTo: String = "",
    val branchTo: String = "",
    val scheduledDate: String = "",
    val weightKg: String = "",
    val costUah: String = "",
    val codUah: String = "",
    val events: List<TrackingEvent> = emptyList(),
    val archived: Boolean = false,
    val isDemo: Boolean = false,
    val lastUpdatedMs: Long = 0L,
    val lastError: String? = null,
    val createdAtMs: Long = 0L,
) {
    val displayTitle: String
        get() = title.ifBlank { trackingNumber }

    val routeSummary: String
        get() = when {
            cityFrom.isNotBlank() && cityTo.isNotBlank() && !cityFrom.equals(cityTo, ignoreCase = true) ->
                "$cityFrom → $cityTo"
            cityTo.isNotBlank() -> cityTo
            cityFrom.isNotBlank() -> cityFrom
            else -> ""
        }
}

data class TrackingResult(
    val stage: DeliveryStage,
    val statusText: String,
    val cityFrom: String = "",
    val cityTo: String = "",
    val branchTo: String = "",
    val scheduledDate: String = "",
    val weightKg: String = "",
    val costUah: String = "",
    val codUah: String = "",
    val events: List<TrackingEvent> = emptyList(),
    val requiresTokenNote: Boolean = false,
)

data class ParcelStatusChange(
    val parcel: Parcel,
    val previousStage: DeliveryStage,
    val previousStatusText: String,
)

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    NIGHT;

    companion object {
        fun fromName(name: String?): ThemeMode =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: SYSTEM
    }
}
