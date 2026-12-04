package ua.rienquunreve.posylka.data.repo

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ua.rienquunreve.posylka.BuildConfig
import ua.rienquunreve.posylka.data.db.ParcelDao
import ua.rienquunreve.posylka.data.db.toDomain
import ua.rienquunreve.posylka.data.db.toEntity
import ua.rienquunreve.posylka.data.provider.CarrierProvider
import ua.rienquunreve.posylka.data.provider.DemoCarrierProvider
import ua.rienquunreve.posylka.domain.detect.CarrierDetector
import ua.rienquunreve.posylka.domain.model.Carrier
import ua.rienquunreve.posylka.domain.model.DeliveryStage
import ua.rienquunreve.posylka.domain.model.Parcel
import ua.rienquunreve.posylka.domain.model.ParcelStatusChange

private fun buildConfigTokenFor(carrier: Carrier): String = when (carrier) {
    Carrier.NOVA_POSHTA -> BuildConfig.NOVA_POSHTA_API_KEY
    Carrier.UKRPOSHTA -> BuildConfig.UKRPOSHTA_BEARER_TOKEN
    Carrier.MEEST -> BuildConfig.MEEST_API_TOKEN
    Carrier.CHINA_INTL, Carrier.UNKNOWN -> ""
}

class ParcelsRepository(
    private val dao: ParcelDao,
    private val providers: Map<Carrier, CarrierProvider>,
    private val tokenProvider: (Carrier) -> String = ::buildConfigTokenFor,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    val activeParcels: Flow<List<Parcel>> =
        dao.observeActive().map { list -> list.map { it.toDomain() } }

    val archivedParcels: Flow<List<Parcel>> =
        dao.observeArchived().map { list -> list.map { it.toDomain() } }

    fun observeParcel(id: Long): Flow<Parcel?> =
        dao.observeById(id).map { it?.toDomain() }

    suspend fun getParcel(id: Long): Parcel? =
        dao.getById(id)?.toDomain()

    suspend fun getActiveParcels(): List<Parcel> =
        dao.getActive().map { it.toDomain() }

    suspend fun findByTrackingNumber(trackingNumber: String): Parcel? {
        val normalized = CarrierDetector.normalize(trackingNumber)
        if (normalized.isEmpty()) return null
        return dao.getByTrackingNumber(normalized)?.toDomain()
    }

    suspend fun addParcel(
        trackingNumber: String,
        title: String,
        carrier: Carrier? = null,
        phone: String = "",
    ): Long {
        val normalized = CarrierDetector.normalize(trackingNumber)
        val resolvedCarrier = carrier?.takeUnless { it == Carrier.UNKNOWN }
            ?: CarrierDetector.detect(normalized)
        val now = clock()
        val parcel = Parcel(
            trackingNumber = normalized,
            carrier = resolvedCarrier,
            title = title.trim(),
            phone = phone.trim(),
            createdAtMs = now,
            lastUpdatedMs = 0L,
        )
        return dao.insert(parcel.toEntity())
    }

    suspend fun updateDetails(
        id: Long,
        title: String,
        phone: String,
        carrier: Carrier,
    ) {
        val existing = dao.getById(id)?.toDomain() ?: return
        val updated = existing.copy(
            title = title.trim(),
            phone = phone.trim(),
            carrier = carrier,
        )
        dao.update(updated.toEntity())
    }

    suspend fun updateParcel(parcel: Parcel) {
        dao.update(parcel.toEntity())
    }

    suspend fun setArchived(id: Long, archived: Boolean) {
        val existing = dao.getById(id)?.toDomain() ?: return
        dao.update(existing.copy(archived = archived).toEntity())
    }

    suspend fun deleteParcel(id: Long) {
        dao.delete(id)
    }

    suspend fun clearDemoParcels() {
        dao.deleteDemoParcels()
    }

    /**
     * Fetches the latest tracking state for a single parcel and persists it in Room.
     * Returns the updated [Parcel], or `null` if the parcel does not exist.
     */
    suspend fun refreshParcel(id: Long): Parcel? {
        val existing = dao.getById(id)?.toDomain() ?: return null
        val now = clock()

        if (existing.isDemo) {
            val refreshedDemo = existing.copy(lastUpdatedMs = now, lastError = null)
            dao.update(refreshedDemo.toEntity())
            return refreshedDemo
        }

        val effectiveCarrier = if (existing.carrier == Carrier.UNKNOWN) {
            CarrierDetector.detect(existing.trackingNumber)
        } else {
            existing.carrier
        }
        val provider = providers[effectiveCarrier]
        if (provider == null) {
            val unsupported = existing.copy(
                carrier = effectiveCarrier,
                lastUpdatedMs = now,
                lastError = ERROR_UNKNOWN_CARRIER,
            )
            dao.update(unsupported.toEntity())
            return unsupported
        }

        val token = tokenProvider(effectiveCarrier)

        return try {
            val result = provider.track(
                trackingNumber = existing.trackingNumber,
                phone = existing.phone,
                apiToken = token,
            )
            val updated = if (result.requiresTokenNote) {
                existing.copy(
                    carrier = effectiveCarrier,
                    lastUpdatedMs = now,
                    lastError = ERROR_TOKEN_REQUIRED,
                )
            } else {
                existing.copy(
                    carrier = effectiveCarrier,
                    stage = result.stage,
                    statusText = result.statusText.ifBlank { existing.statusText },
                    cityFrom = result.cityFrom.ifBlank { existing.cityFrom },
                    cityTo = result.cityTo.ifBlank { existing.cityTo },
                    branchTo = result.branchTo.ifBlank { existing.branchTo },
                    scheduledDate = result.scheduledDate.ifBlank { existing.scheduledDate },
                    weightKg = result.weightKg.ifBlank { existing.weightKg },
                    costUah = result.costUah.ifBlank { existing.costUah },
                    codUah = result.codUah.ifBlank { existing.codUah },
                    events = result.events.ifEmpty { existing.events },
                    lastUpdatedMs = now,
                    lastError = null,
                )
            }
            dao.update(updated.toEntity())
            updated
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val failed = existing.copy(
                carrier = effectiveCarrier,
                lastUpdatedMs = now,
                lastError = e.message?.takeIf(String::isNotBlank) ?: e::class.simpleName ?: "Network error",
            )
            dao.update(failed.toEntity())
            failed
        }
    }

    /**
     * Refreshes every active non-demo parcel and returns only those whose delivery stage or
     * status text meaningfully changed without an error, ready for background notifications.
     */
    suspend fun refreshAllActive(): List<ParcelStatusChange> {
        val active = dao.getActive().map { it.toDomain() }
        val changes = mutableListOf<ParcelStatusChange>()

        for (existing in active) {
            if (existing.isDemo) continue
            val updated = refreshParcel(existing.id) ?: continue
            if (updated.lastError != null) continue

            val stageChanged = updated.stage != existing.stage
            val statusChanged = updated.stage != DeliveryStage.UNKNOWN &&
                updated.statusText.isNotBlank() &&
                updated.statusText != existing.statusText

            if (stageChanged || statusChanged) {
                changes += ParcelStatusChange(
                    parcel = updated,
                    previousStage = existing.stage,
                    previousStatusText = existing.statusText,
                )
            }
        }

        return changes
    }

    /**
     * Inserts the 4 realistic Ukrainian demo parcels if they are not already present.
     * Returns the number of newly inserted demo parcels.
     */
    suspend fun seedDemoParcels(): Int {
        var inserted = 0
        for (demo in DemoCarrierProvider.sampleParcels(clock())) {
            val existing = dao.getByTrackingNumber(demo.trackingNumber)
            if (existing == null) {
                dao.insert(demo.toEntity())
                inserted++
            }
        }
        return inserted
    }

    companion object {
        const val ERROR_TOKEN_REQUIRED = "TOKEN_REQUIRED"
        const val ERROR_UNKNOWN_CARRIER = "UNKNOWN_CARRIER"
    }
}
