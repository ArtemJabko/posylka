package ua.rienquunreve.posylka.data.db

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import ua.rienquunreve.posylka.domain.model.Carrier
import ua.rienquunreve.posylka.domain.model.DeliveryStage
import ua.rienquunreve.posylka.domain.model.Parcel
import ua.rienquunreve.posylka.domain.model.TrackingEvent

private val dbJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

private val eventsSerializer = ListSerializer(TrackingEvent.serializer())

@Entity(tableName = "parcels")
data class ParcelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "tracking_number") val trackingNumber: String,
    @ColumnInfo(name = "carrier_id") val carrierId: String,
    val title: String,
    val phone: String = "",
    val stage: String = DeliveryStage.UNKNOWN.name,
    @ColumnInfo(name = "status_text") val statusText: String = "",
    @ColumnInfo(name = "city_from") val cityFrom: String = "",
    @ColumnInfo(name = "city_to") val cityTo: String = "",
    @ColumnInfo(name = "branch_to") val branchTo: String = "",
    @ColumnInfo(name = "scheduled_date") val scheduledDate: String = "",
    @ColumnInfo(name = "weight_kg") val weightKg: String = "",
    @ColumnInfo(name = "cost_uah") val costUah: String = "",
    @ColumnInfo(name = "cod_uah") val codUah: String = "",
    @ColumnInfo(name = "events_json") val eventsJson: String = "[]",
    val archived: Boolean = false,
    @ColumnInfo(name = "is_demo") val isDemo: Boolean = false,
    @ColumnInfo(name = "last_updated_ms") val lastUpdatedMs: Long = 0L,
    @ColumnInfo(name = "last_error") val lastError: String? = null,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long = 0L,
)

fun ParcelEntity.toDomain(): Parcel {
    val decodedEvents: List<TrackingEvent> = runCatching {
        if (eventsJson.isBlank()) emptyList() else dbJson.decodeFromString(eventsSerializer, eventsJson)
    }.getOrDefault(emptyList())

    return Parcel(
        id = id,
        trackingNumber = trackingNumber,
        carrier = Carrier.fromId(carrierId),
        title = title,
        phone = phone,
        stage = DeliveryStage.fromName(stage),
        statusText = statusText,
        cityFrom = cityFrom,
        cityTo = cityTo,
        branchTo = branchTo,
        scheduledDate = scheduledDate,
        weightKg = weightKg,
        costUah = costUah,
        codUah = codUah,
        events = decodedEvents,
        archived = archived,
        isDemo = isDemo,
        lastUpdatedMs = lastUpdatedMs,
        lastError = lastError,
        createdAtMs = createdAtMs,
    )
}

fun Parcel.toEntity(): ParcelEntity = ParcelEntity(
    id = id,
    trackingNumber = trackingNumber,
    carrierId = carrier.id,
    title = title,
    phone = phone,
    stage = stage.name,
    statusText = statusText,
    cityFrom = cityFrom,
    cityTo = cityTo,
    branchTo = branchTo,
    scheduledDate = scheduledDate,
    weightKg = weightKg,
    costUah = costUah,
    codUah = codUah,
    eventsJson = dbJson.encodeToString(eventsSerializer, events),
    archived = archived,
    isDemo = isDemo,
    lastUpdatedMs = lastUpdatedMs,
    lastError = lastError,
    createdAtMs = createdAtMs,
)

@Dao
interface ParcelDao {
    @Query(
        """
        SELECT * FROM parcels
        WHERE archived = 0
        ORDER BY
            CASE stage
                WHEN 'ARRIVED_BRANCH' THEN 0
                WHEN 'OUT_FOR_DELIVERY' THEN 1
                WHEN 'PROBLEM' THEN 2
                WHEN 'IN_TRANSIT' THEN 3
                WHEN 'CREATED' THEN 4
                WHEN 'UNKNOWN' THEN 5
                ELSE 6
            END,
            last_updated_ms DESC,
            created_at_ms DESC
        """,
    )
    fun observeActive(): Flow<List<ParcelEntity>>

    @Query("SELECT * FROM parcels WHERE archived = 1 ORDER BY last_updated_ms DESC, created_at_ms DESC")
    fun observeArchived(): Flow<List<ParcelEntity>>

    @Query("SELECT * FROM parcels WHERE id = :id")
    fun observeById(id: Long): Flow<ParcelEntity?>

    @Query("SELECT * FROM parcels WHERE archived = 0 ORDER BY last_updated_ms DESC, created_at_ms DESC")
    suspend fun getActive(): List<ParcelEntity>

    @Query("SELECT * FROM parcels WHERE id = :id")
    suspend fun getById(id: Long): ParcelEntity?

    @Query("SELECT * FROM parcels WHERE tracking_number = :trackingNumber LIMIT 1")
    suspend fun getByTrackingNumber(trackingNumber: String): ParcelEntity?

    @Query("SELECT COUNT(*) FROM parcels")
    suspend fun countAll(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ParcelEntity): Long

    @Update
    suspend fun update(entity: ParcelEntity)

    @Query("DELETE FROM parcels WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM parcels WHERE is_demo = 1")
    suspend fun deleteDemoParcels()
}

@Database(
    entities = [ParcelEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class PosylkaDatabase : RoomDatabase() {
    abstract fun parcelDao(): ParcelDao
}
