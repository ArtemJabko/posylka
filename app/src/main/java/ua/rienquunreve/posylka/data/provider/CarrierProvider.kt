package ua.rienquunreve.posylka.data.provider

import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import ua.rienquunreve.posylka.domain.detect.CarrierDetector
import ua.rienquunreve.posylka.domain.model.Carrier
import ua.rienquunreve.posylka.domain.model.DeliveryStage
import ua.rienquunreve.posylka.domain.model.Parcel
import ua.rienquunreve.posylka.domain.model.TrackingEvent
import ua.rienquunreve.posylka.domain.model.TrackingResult

interface CarrierProvider {
    val carrier: Carrier
    suspend fun track(trackingNumber: String, phone: String, apiToken: String): TrackingResult
}

private val providerJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
}

private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

/**
 * Nova Poshta API v2 tracking provider (`TrackingDocument/getStatusDocuments`).
 * Works out of the box with an empty `apiKey`; providing a personal API key and recipient phone
 * unlocks full warehouse and payment details.
 */
class NovaPoshtaProvider(
    private val client: OkHttpClient,
    private val baseUrl: String = DEFAULT_BASE_URL,
) : CarrierProvider {

    override val carrier: Carrier = Carrier.NOVA_POSHTA

    override suspend fun track(
        trackingNumber: String,
        phone: String,
        apiToken: String,
    ): TrackingResult = withContext(Dispatchers.IO) {
        val bodyJson = buildRequestBody(trackingNumber, phone, apiToken)
        val request = Request.Builder()
            .url(baseUrl)
            .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
            .header("Accept", "application/json")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Nova Poshta HTTP ${response.code}")
            }
            val raw = response.body?.string().orEmpty()
            if (raw.isBlank()) {
                throw IOException("Empty response from Nova Poshta")
            }
            parseResponse(raw)
        }
    }

    fun buildRequestBody(trackingNumber: String, phone: String, apiToken: String): String {
        val normalizedNumber = CarrierDetector.normalize(trackingNumber)
        val normalizedPhone = normalizeUkrainianPhone(phone)
        val payload = buildJsonObject {
            put("apiKey", apiToken.trim())
            put("modelName", "TrackingDocument")
            put("calledMethod", "getStatusDocuments")
            putJsonObject("methodProperties") {
                putJsonArray("Documents") {
                    addJsonObject {
                        put("DocumentNumber", normalizedNumber)
                        put("Phone", normalizedPhone)
                    }
                }
            }
        }
        return payload.toString()
    }

    fun parseResponse(json: String): TrackingResult {
        val root = providerJson.parseToJsonElement(json) as? JsonObject
            ?: return TrackingResult(stage = DeliveryStage.UNKNOWN, statusText = "")

        val dataArray = root["data"] as? JsonArray
        val doc = dataArray?.firstOrNull() as? JsonObject
        if (doc == null) {
            val firstError = (root["errors"] as? JsonArray)
                ?.firstNotNullOfOrNull { it.asCleanString().takeIf(String::isNotBlank) }
                .orEmpty()
            return TrackingResult(stage = DeliveryStage.UNKNOWN, statusText = firstError)
        }

        val statusCode = doc.str("StatusCode")
        val stage = mapStatusCode(statusCode)
        val statusText = doc.str("Status")
        val cityFrom = doc.str("CitySender")
        val cityTo = doc.str("CityRecipient")
        val branchTo = firstNonBlank(
            doc.str("WarehouseRecipient"),
            doc.str("WarehouseRecipientAddress"),
            doc.str("RecipientAddress"),
        )
        val scheduledDate = firstNonBlank(
            doc.str("ScheduledDeliveryDate"),
            doc.str("AdjustedDate"),
            doc.str("ActualDeliveryDate"),
        )
        val weightKg = firstPositiveNumericString(
            doc.str("FactualWeight"),
            doc.str("DocumentWeight"),
            doc.str("CalculatedWeight"),
        )
        val costUah = firstPositiveNumericString(
            doc.str("DocumentCost"),
            doc.str("ExpressWaybillAmountToPay"),
            doc.str("AmountToPay"),
        )
        val codUah = firstPositiveNumericString(
            doc.str("RedeliverySum"),
            doc.str("AfterpaymentOnGoodsCost"),
        )

        val events = buildEvents(
            doc = doc,
            stage = stage,
            statusText = statusText,
            cityFrom = cityFrom,
            cityTo = cityTo,
            branchTo = branchTo,
        )

        return TrackingResult(
            stage = stage,
            statusText = statusText,
            cityFrom = cityFrom,
            cityTo = cityTo,
            branchTo = branchTo,
            scheduledDate = scheduledDate,
            weightKg = weightKg,
            costUah = costUah,
            codUah = codUah,
            events = events,
            requiresTokenNote = false,
        )
    }

    private fun buildEvents(
        doc: JsonObject,
        stage: DeliveryStage,
        statusText: String,
        cityFrom: String,
        cityTo: String,
        branchTo: String,
    ): List<TrackingEvent> {
        val chronological = mutableListOf<TrackingEvent>()

        val dateCreated = doc.str("DateCreated")
        val dateMoving = firstNonBlank(doc.str("DateMoving"), doc.str("DateScan"))
        val actualDeliveryDate = doc.str("ActualDeliveryDate")
        val recipientDateTime = doc.str("RecipientDateTime")
        val trackingUpdateDate = doc.str("TrackingUpdateDate")
        val warehouseSender = doc.str("WarehouseSender")
        val undeliveryReason = firstNonBlank(
            doc.str("UndeliveryReasonsSubtypeDescription"),
            doc.str("UndeliveryReasons"),
        )

        if (dateCreated.isNotBlank()) {
            val desc = when {
                stage == DeliveryStage.CREATED && statusText.isNotBlank() -> statusText
                warehouseSender.isNotBlank() -> warehouseSender
                else -> "Створено відправлення"
            }
            chronological += TrackingEvent(
                timestampText = dateCreated,
                location = cityFrom,
                description = desc,
                stage = DeliveryStage.CREATED,
            )
        }

        if (dateMoving.isNotBlank() && dateMoving != dateCreated && dateMoving != actualDeliveryDate) {
            val desc = if (stage == DeliveryStage.IN_TRANSIT && statusText.isNotBlank()) {
                statusText
            } else {
                "У дорозі"
            }
            chronological += TrackingEvent(
                timestampText = dateMoving,
                location = cityTo.ifBlank { cityFrom },
                description = desc,
                stage = DeliveryStage.IN_TRANSIT,
            )
        }

        if (actualDeliveryDate.isNotBlank() &&
            (stage == DeliveryStage.ARRIVED_BRANCH || stage == DeliveryStage.DELIVERED || stage == DeliveryStage.PROBLEM)
        ) {
            val desc = if (stage == DeliveryStage.ARRIVED_BRANCH && statusText.isNotBlank()) {
                statusText
            } else {
                "Прибуло у відділення"
            }
            chronological += TrackingEvent(
                timestampText = actualDeliveryDate,
                location = branchTo.ifBlank { cityTo },
                description = desc,
                stage = DeliveryStage.ARRIVED_BRANCH,
            )
        }

        if (recipientDateTime.isNotBlank()) {
            val desc = if (stage == DeliveryStage.DELIVERED && statusText.isNotBlank()) {
                statusText
            } else {
                "Відправлення отримано"
            }
            chronological += TrackingEvent(
                timestampText = recipientDateTime,
                location = branchTo.ifBlank { cityTo },
                description = desc,
                stage = DeliveryStage.DELIVERED,
            )
        }

        val hasCurrentStageEvent = chronological.any { it.stage == stage }
        if (!hasCurrentStageEvent && statusText.isNotBlank()) {
            val description = if (stage == DeliveryStage.PROBLEM && undeliveryReason.isNotBlank()) {
                "$statusText ($undeliveryReason)"
            } else {
                statusText
            }
            val timestamp = firstNonBlank(
                trackingUpdateDate,
                doc.str("UndeliveryReasonsDate"),
                dateMoving,
                actualDeliveryDate,
                dateCreated,
            )
            val location = when (stage) {
                DeliveryStage.CREATED -> cityFrom
                DeliveryStage.UNKNOWN -> ""
                else -> firstNonBlank(branchTo, cityTo, cityFrom)
            }
            chronological += TrackingEvent(
                timestampText = timestamp,
                location = location,
                description = description,
                stage = stage,
            )
        }

        return chronological
            .distinctBy { Triple(it.stage, it.timestampText, it.description) }
            .reversed()
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://api.novaposhta.ua/v2.0/json/"

        fun mapStatusCode(statusCode: String): DeliveryStage = when (statusCode.trim()) {
            "1" -> DeliveryStage.CREATED
            "4", "5", "6", "41", "101", "104" -> DeliveryStage.IN_TRANSIT
            "7", "8" -> DeliveryStage.ARRIVED_BRANCH
            "9", "10", "11" -> DeliveryStage.DELIVERED
            "2", "102", "103", "105", "106" -> DeliveryStage.PROBLEM
            "3" -> DeliveryStage.UNKNOWN
            else -> DeliveryStage.UNKNOWN
        }
    }
}

/**
 * Ukrposhta Status Tracking API provider (`GET /status-tracking/0.0.1/statuses?barcode=...`).
 * Requires a user-supplied Bearer token; when absent (or rejected with 401/403), returns a polite
 * `requiresTokenNote = true` result without bypassing API authentication.
 */
class UkrposhtaProvider(
    private val client: OkHttpClient,
    private val baseUrl: String = DEFAULT_BASE_URL,
) : CarrierProvider {

    override val carrier: Carrier = Carrier.UKRPOSHTA

    override suspend fun track(
        trackingNumber: String,
        phone: String,
        apiToken: String,
    ): TrackingResult {
        val token = apiToken.trim()
        if (token.isEmpty()) {
            return TrackingResult(
                stage = DeliveryStage.UNKNOWN,
                statusText = "",
                requiresTokenNote = true,
            )
        }

        return withContext(Dispatchers.IO) {
            val normalized = CarrierDetector.normalize(trackingNumber)
            val url = baseUrl.toHttpUrl()
                .newBuilder()
                .addQueryParameter("barcode", normalized)
                .build()

            val request = Request.Builder()
                .url(url)
                .get()
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.code == 401 || response.code == 403) {
                    return@withContext TrackingResult(
                        stage = DeliveryStage.UNKNOWN,
                        statusText = "",
                        requiresTokenNote = true,
                    )
                }
                if (!response.isSuccessful) {
                    throw IOException("Ukrposhta HTTP ${response.code}")
                }
                val raw = response.body?.string().orEmpty()
                if (raw.isBlank()) {
                    return@withContext TrackingResult(stage = DeliveryStage.UNKNOWN, statusText = "")
                }
                parseResponse(raw)
            }
        }
    }

    fun parseResponse(json: String): TrackingResult {
        val element = providerJson.parseToJsonElement(json)
        val items = when (element) {
            is JsonArray -> element
            is JsonObject -> (element["statuses"] as? JsonArray)
                ?: (element["data"] as? JsonArray)
                ?: JsonArray(emptyList())
            else -> JsonArray(emptyList())
        }

        val parsed = items.mapIndexedNotNull { idx, item ->
            val obj = item as? JsonObject ?: return@mapIndexedNotNull null
            val rawDate = obj.str("date")
            val eventCode = obj.str("event")
            val eventName = obj.str("eventName")
            val eventReason = obj.str("eventReason")
            val locationName = obj.str("name")
            val postalIndex = obj.str("index")
            val step = obj.str("step").toIntOrNull() ?: idx

            val location = buildString {
                if (locationName.isNotBlank()) append(locationName)
                if (postalIndex.isNotBlank() && !locationName.contains(postalIndex)) {
                    if (isNotEmpty()) append(", ")
                    append(postalIndex)
                }
            }
            val description = if (eventReason.isNotBlank() && !eventName.contains(eventReason, ignoreCase = true)) {
                "$eventName ($eventReason)"
            } else {
                eventName
            }
            val stage = mapEventStage(eventCode, eventName)
            RawUkrposhtaItem(
                sortKey = sortableTimestampKey(rawDate),
                step = step,
                event = TrackingEvent(
                    timestampText = formatIsoTimestamp(rawDate),
                    location = location,
                    description = description,
                    stage = stage,
                ),
            )
        }

        if (parsed.isEmpty()) {
            return TrackingResult(stage = DeliveryStage.UNKNOWN, statusText = "")
        }

        val newestFirst = parsed
            .sortedWith(compareByDescending<RawUkrposhtaItem> { it.sortKey }.thenByDescending { it.step })
            .map { it.event }

        val latest = newestFirst.first()
        val oldest = newestFirst.last()
        val cityFrom = oldest.location
        val cityTo = if (newestFirst.size > 1) latest.location else ""
        val branchTo = if (latest.stage == DeliveryStage.ARRIVED_BRANCH || latest.stage == DeliveryStage.DELIVERED) {
            latest.location
        } else {
            ""
        }

        return TrackingResult(
            stage = latest.stage,
            statusText = latest.description,
            cityFrom = cityFrom,
            cityTo = cityTo,
            branchTo = branchTo,
            events = newestFirst,
            requiresTokenNote = false,
        )
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://www.ukrposhta.ua/status-tracking/0.0.1/statuses"

        fun mapEventStage(eventCode: String, eventName: String): DeliveryStage {
            val code = eventCode.trim()
            val text = eventName.lowercase(Locale.ROOT)
            return when {
                code.startsWith("41") ||
                    (text.contains("вруч") && !text.contains("невруч")) ||
                    (text.contains("доставл") && !text.contains("недоставл")) ||
                    text.contains("отриман") ||
                    text.contains("delivered") -> DeliveryStage.DELIVERED

                code.startsWith("31") ||
                    code == "48000" ||
                    text.contains("невруч") ||
                    text.contains("недоставл") ||
                    text.contains("поверн") ||
                    text.contains("відмов") ||
                    text.contains("затрим") ||
                    text.contains("return") ||
                    text.contains("failed") -> DeliveryStage.PROBLEM

                code == "21500" ||
                    code == "21700" ||
                    text.contains("кур'єр") ||
                    text.contains("курʼєр") ||
                    text.contains("передано на доставку") ||
                    text.contains("out for delivery") -> DeliveryStage.OUT_FOR_DELIVERY

                code in setOf("21100", "21200", "21300", "21400", "21600") ||
                    (text.contains("відділен") && (text.contains("надійшл") || text.contains("прибул") || text.contains("очікує"))) ||
                    text.contains("arrived at post office") -> DeliveryStage.ARRIVED_BRANCH

                code in setOf("10100", "10200", "10500", "10600") ||
                    text.contains("прийман") ||
                    text.contains("створ") ||
                    text.contains("оформл") ||
                    text.contains("accepted") ||
                    text.contains("created") -> DeliveryStage.CREATED

                code.startsWith("20") ||
                    code.startsWith("21") ||
                    code.startsWith("30") ||
                    text.contains("пересил") ||
                    text.contains("відправл") ||
                    text.contains("сортув") ||
                    text.contains("транзит") ||
                    text.contains("митн") ||
                    text.contains("дорозі") ||
                    text.contains("transit") ||
                    text.contains("dispatch") -> DeliveryStage.IN_TRANSIT

                text.isNotBlank() -> DeliveryStage.IN_TRANSIT
                else -> DeliveryStage.UNKNOWN
            }
        }
    }
}

/**
 * Meest OpenAPI v3.0 tracking provider (`GET /v3.0/openAPI/parcelTracking/{trackingNumber}`).
 * Requires a user-supplied `token` header; when absent (or rejected with 401/403), returns a polite
 * `requiresTokenNote = true` result without bypassing API authentication.
 */
class MeestProvider(
    private val client: OkHttpClient,
    private val baseUrl: String = DEFAULT_BASE_URL,
) : CarrierProvider {

    override val carrier: Carrier = Carrier.MEEST

    override suspend fun track(
        trackingNumber: String,
        phone: String,
        apiToken: String,
    ): TrackingResult {
        val token = apiToken.trim()
        if (token.isEmpty()) {
            return TrackingResult(
                stage = DeliveryStage.UNKNOWN,
                statusText = "",
                requiresTokenNote = true,
            )
        }

        return withContext(Dispatchers.IO) {
            val normalized = CarrierDetector.normalize(trackingNumber)
            val url = baseUrl.toHttpUrl()
                .newBuilder()
                .addPathSegment(normalized)
                .build()

            val request = Request.Builder()
                .url(url)
                .get()
                .header("token", token)
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.code == 401 || response.code == 403) {
                    return@withContext TrackingResult(
                        stage = DeliveryStage.UNKNOWN,
                        statusText = "",
                        requiresTokenNote = true,
                    )
                }
                if (!response.isSuccessful) {
                    throw IOException("Meest HTTP ${response.code}")
                }
                val raw = response.body?.string().orEmpty()
                if (raw.isBlank()) {
                    return@withContext TrackingResult(stage = DeliveryStage.UNKNOWN, statusText = "")
                }
                parseResponse(raw)
            }
        }
    }

    fun parseResponse(json: String): TrackingResult {
        val root = providerJson.parseToJsonElement(json)
        val rootObj = root as? JsonObject
        val resultElement = rootObj?.get("result")
        val resultObj = resultElement as? JsonObject

        val itemsArray: JsonArray = when {
            resultElement is JsonArray -> resultElement
            resultObj != null -> (resultObj["items"] as? JsonArray)
                ?: (resultObj["events"] as? JsonArray)
                ?: (resultObj["history"] as? JsonArray)
                ?: JsonArray(emptyList())
            rootObj != null -> (rootObj["items"] as? JsonArray)
                ?: (rootObj["events"] as? JsonArray)
                ?: (rootObj["data"] as? JsonArray)
                ?: JsonArray(emptyList())
            root is JsonArray -> root
            else -> JsonArray(emptyList())
        }

        val parsed = itemsArray.mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            val rawDate = firstNonBlank(
                obj.str("date"),
                obj.str("dateTime"),
                obj.str("datetime"),
                obj.str("timestamp"),
            )
            val city = firstNonBlank(obj.str("city"), obj.str("location"), obj.str("branch"))
            val country = obj.str("country")
            val location = buildString {
                if (city.isNotBlank()) append(city)
                if (country.isNotBlank() && !city.contains(country, ignoreCase = true)) {
                    if (isNotEmpty()) append(", ")
                    append(country)
                }
            }
            val description = firstNonBlank(
                obj.str("actionMessage"),
                obj.str("statusUA"),
                obj.str("status"),
                obj.str("description"),
                obj.str("event"),
            )
            val code = firstNonBlank(obj.str("statusCode"), obj.str("code"))
            val stage = mapStage(code, description)

            RawMeestEvent(
                rawDate = rawDate,
                event = TrackingEvent(
                    timestampText = formatIsoTimestamp(rawDate),
                    location = location,
                    description = description,
                    stage = stage,
                ),
            )
        }

        val orderedEvents = if (parsed.size >= 2 &&
            sortableTimestampKey(parsed.first().rawDate) < sortableTimestampKey(parsed.last().rawDate)
        ) {
            parsed.reversed().map { it.event }
        } else {
            parsed.map { it.event }
        }

        val latest = orderedEvents.firstOrNull()
        val oldest = orderedEvents.lastOrNull()

        val cityFrom = firstNonBlank(resultObj?.str("cityFrom").orEmpty(), oldest?.location.orEmpty())
        val cityTo = firstNonBlank(
            resultObj?.str("cityTo").orEmpty(),
            if (orderedEvents.size > 1) latest?.location.orEmpty() else "",
        )
        val branchTo = firstNonBlank(
            resultObj?.str("branch").orEmpty(),
            resultObj?.str("branchTo").orEmpty(),
        )
        val scheduledDate = firstNonBlank(
            resultObj?.str("deliveryDate").orEmpty(),
            resultObj?.str("scheduledDate").orEmpty(),
        )
        val weightKg = firstPositiveNumericString(
            resultObj?.str("weight").orEmpty(),
            resultObj?.str("weightKg").orEmpty(),
        )

        val fallbackMessage = (rootObj?.get("info") as? JsonObject)?.str("message").orEmpty()
        val statusText = latest?.description?.ifBlank { fallbackMessage } ?: fallbackMessage
        val stage = latest?.stage ?: DeliveryStage.UNKNOWN

        return TrackingResult(
            stage = stage,
            statusText = statusText,
            cityFrom = cityFrom,
            cityTo = cityTo,
            branchTo = branchTo,
            scheduledDate = scheduledDate,
            weightKg = weightKg,
            events = orderedEvents,
            requiresTokenNote = false,
        )
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://api.meest.com/v3.0/openAPI/parcelTracking"

        fun mapStage(statusCode: String, description: String): DeliveryStage {
            val code = statusCode.trim()
            val text = description.lowercase(Locale.ROOT)
            return when {
                code in setOf("500", "600", "DELIVERED") ||
                    (text.contains("вруч") && !text.contains("невруч")) ||
                    (text.contains("доставл") && !text.contains("недоставл")) ||
                    text.contains("отриман") ||
                    text.contains("delivered") -> DeliveryStage.DELIVERED

                code in setOf("450", "OUT_FOR_DELIVERY") ||
                    text.contains("кур'єр") ||
                    text.contains("курʼєр") ||
                    text.contains("out for delivery") -> DeliveryStage.OUT_FOR_DELIVERY

                code in setOf("400", "ARRIVED") ||
                    ((text.contains("прибул") || text.contains("надійшл") || text.contains("очікує")) &&
                        (text.contains("відділен") || text.contains("поштомат") || text.contains("пункт"))) ||
                    text.contains("ready for pickup") ||
                    text.contains("arrived at branch") -> DeliveryStage.ARRIVED_BRANCH

                code in setOf("900", "999", "PROBLEM", "RETURNED") ||
                    text.contains("невруч") ||
                    text.contains("поверн") ||
                    text.contains("відмов") ||
                    text.contains("затрим") ||
                    text.contains("скасов") ||
                    text.contains("return") ||
                    text.contains("cancel") ||
                    text.contains("problem") -> DeliveryStage.PROBLEM

                code in setOf("100", "CREATED") ||
                    text.contains("створ") ||
                    text.contains("зареєстр") ||
                    text.contains("оформл") ||
                    text.contains("created") ||
                    text.contains("registered") -> DeliveryStage.CREATED

                text.isNotBlank() -> DeliveryStage.IN_TRANSIT
                else -> DeliveryStage.UNKNOWN
            }
        }
    }
}

/**
 * Cainiao Global tracking provider for AliExpress / Temu / international Chinese shipments
 * (`GET /global/detail.json?mailNos={trackingNumber}&lang=en-US`).
 * Works out of the box without any API key.
 */
class CainiaoProvider(
    private val client: OkHttpClient,
    private val baseUrl: String = DEFAULT_BASE_URL,
) : CarrierProvider {

    override val carrier: Carrier = Carrier.CHINA_INTL

    override suspend fun track(
        trackingNumber: String,
        phone: String,
        apiToken: String,
    ): TrackingResult = withContext(Dispatchers.IO) {
        val normalized = CarrierDetector.normalize(trackingNumber)
        val url = baseUrl.toHttpUrl()
            .newBuilder()
            .addQueryParameter("mailNos", normalized)
            .addQueryParameter("lang", "en-US")
            .build()

        val request = Request.Builder()
            .url(url)
            .get()
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Cainiao HTTP ${response.code}")
            }
            val raw = response.body?.string().orEmpty()
            if (raw.isBlank()) {
                return@withContext TrackingResult(stage = DeliveryStage.UNKNOWN, statusText = "")
            }
            parseResponse(raw)
        }
    }

    fun parseResponse(json: String): TrackingResult {
        val root = providerJson.parseToJsonElement(json) as? JsonObject
            ?: return TrackingResult(stage = DeliveryStage.UNKNOWN, statusText = "")
        val moduleArray = root["module"] as? JsonArray
        val doc = moduleArray?.firstOrNull() as? JsonObject
            ?: return TrackingResult(stage = DeliveryStage.UNKNOWN, statusText = "")

        val rawStatus = doc.str("status")
        val statusDesc = doc.str("statusDesc")
        val originCountry = doc.str("originCountry")
        val destCountry = doc.str("destCountry")
        val latestTrace = doc["latestTrace"] as? JsonObject
        val detailArray = doc["detailList"] as? JsonArray

        val rawEvents = detailArray?.mapIndexedNotNull { idx, item ->
            val obj = item as? JsonObject ?: return@mapIndexedNotNull null
            val rawTime = obj.str("timeStr")
            val desc = firstNonBlank(obj.str("desc"), obj.str("standerdDesc"), obj.str("actionCode"))
            if (desc.isBlank()) return@mapIndexedNotNull null
            val location = firstNonBlank(obj.str("city"), obj.str("country"), obj.str("location"))
            val eventStage = mapStatus(
                status = obj.str("status"),
                description = desc,
                hasDetails = true,
            )
            RawCainiaoEvent(
                rawTime = rawTime,
                order = idx,
                event = TrackingEvent(
                    timestampText = formatIsoTimestamp(rawTime),
                    location = location,
                    description = desc,
                    stage = eventStage,
                ),
            )
        }.orEmpty()

        val events = if (rawEvents.isNotEmpty()) {
            rawEvents
                .sortedWith(
                    compareByDescending<RawCainiaoEvent> { sortableTimestampKey(it.rawTime) }
                        .thenBy { it.order },
                )
                .map { it.event }
        } else {
            val traceDesc = latestTrace?.let {
                firstNonBlank(it.str("desc"), it.str("standerdDesc"))
            }.orEmpty()
            if (traceDesc.isNotBlank()) {
                val traceTime = latestTrace?.str("timeStr").orEmpty()
                listOf(
                    TrackingEvent(
                        timestampText = formatIsoTimestamp(traceTime),
                        location = "",
                        description = traceDesc,
                        stage = mapStatus(rawStatus, traceDesc, hasDetails = true),
                    ),
                )
            } else {
                emptyList()
            }
        }

        val hasDetails = detailArray != null && detailArray.isNotEmpty()
        val stage = mapStatus(
            status = rawStatus,
            description = statusDesc,
            hasDetails = hasDetails,
        )
        val latestTraceDesc = latestTrace?.let {
            firstNonBlank(it.str("desc"), it.str("standerdDesc"))
        }.orEmpty()
        val statusText = firstNonBlank(
            statusDesc,
            latestTraceDesc,
            events.firstOrNull()?.description.orEmpty(),
        )

        return TrackingResult(
            stage = stage,
            statusText = statusText,
            cityFrom = originCountry,
            cityTo = destCountry,
            events = events,
            requiresTokenNote = false,
        )
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://global.cainiao.com/global/detail.json"
        private const val USER_AGENT = "Posylka/1.1 (+https://rienquunreve.com)"

        fun mapStatus(
            status: String,
            description: String = "",
            hasDetails: Boolean = false,
        ): DeliveryStage {
            val code = status.trim().uppercase(Locale.ROOT)
            val text = description.lowercase(Locale.ROOT)
            return when {
                code in setOf("SIGNIN", "DELIVERED") -> DeliveryStage.DELIVERED
                code in setOf("WAIT_PICKUP", "ARRIVE_DEST") -> DeliveryStage.ARRIVED_BRANCH
                code == "DELIVERING" -> DeliveryStage.OUT_FOR_DELIVERY
                code in setOf("ABNORMAL", "FAILED") -> DeliveryStage.PROBLEM
                code in setOf("WAIT_ACCEPT", "CREATED", "ACCEPT") -> DeliveryStage.CREATED
                code == "IN_TRANSIT" -> DeliveryStage.IN_TRANSIT
                hasDetails -> DeliveryStage.IN_TRANSIT
                code.isNotEmpty() || text.isNotBlank() -> DeliveryStage.CREATED
                else -> DeliveryStage.UNKNOWN
            }
        }
    }
}

/**
 * Provides 5 realistic demo parcels (Nova Poshta arrived at branch, Nova Poshta in transit
 * Kyiv -> Lviv, Ukrposhta in transit, Meest delivered, and AliExpress / Temu in transit) for
 * immediate offline preview.
 */
object DemoCarrierProvider {
    private const val HOUR_MS = 3_600_000L
    private const val DAY_MS = 24 * HOUR_MS
    private val DATE_TIME_FMT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.ROOT)
    private val DATE_FMT = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.ROOT)

    fun sampleParcels(nowMs: Long = System.currentTimeMillis()): List<Parcel> {
        val zone = ZoneId.systemDefault()
        fun fmtDateTime(offsetMs: Long): String =
            Instant.ofEpochMilli(nowMs + offsetMs).atZone(zone).format(DATE_TIME_FMT)
        fun fmtDate(offsetMs: Long): String =
            Instant.ofEpochMilli(nowMs + offsetMs).atZone(zone).format(DATE_FMT)

        val npArrived = Parcel(
            trackingNumber = "20450987654321",
            carrier = Carrier.NOVA_POSHTA,
            title = "Книги з «Книгарні Є»",
            stage = DeliveryStage.ARRIVED_BRANCH,
            statusText = "Прибув у відділення",
            cityFrom = "Київ",
            cityTo = "Львів",
            branchTo = "Відділення №12: вул. Городоцька, 100",
            scheduledDate = fmtDate(0),
            weightKg = "1.4",
            costUah = "85",
            codUah = "",
            events = listOf(
                TrackingEvent(
                    timestampText = fmtDateTime(-2 * HOUR_MS),
                    location = "Львів, Відділення №12",
                    description = "Прибув у відділення та очікує на отримання",
                    stage = DeliveryStage.ARRIVED_BRANCH,
                ),
                TrackingEvent(
                    timestampText = fmtDateTime(-16 * HOUR_MS),
                    location = "Термінал Львів",
                    description = "Прямує до відділення призначення",
                    stage = DeliveryStage.IN_TRANSIT,
                ),
                TrackingEvent(
                    timestampText = fmtDateTime(-2 * DAY_MS),
                    location = "Київ",
                    description = "Відправлення створено та передано до Нової пошти",
                    stage = DeliveryStage.CREATED,
                ),
            ),
            isDemo = true,
            lastUpdatedMs = nowMs - 15 * 60_000L,
            createdAtMs = nowMs - 2 * DAY_MS,
        )

        val npInTransit = Parcel(
            trackingNumber = "59001122334455",
            carrier = Carrier.NOVA_POSHTA,
            title = "Кавоварка та фільтри",
            stage = DeliveryStage.IN_TRANSIT,
            statusText = "Прямує до міста Львів",
            cityFrom = "Київ",
            cityTo = "Львів",
            branchTo = "Поштомат №20415: пр. Свободи, 28",
            scheduledDate = fmtDate(DAY_MS),
            weightKg = "2.1",
            costUah = "110",
            codUah = "1850",
            events = listOf(
                TrackingEvent(
                    timestampText = fmtDateTime(-4 * HOUR_MS),
                    location = "Київ, сортувальний термінал",
                    description = "Прямує до міста Львів",
                    stage = DeliveryStage.IN_TRANSIT,
                ),
                TrackingEvent(
                    timestampText = fmtDateTime(-10 * HOUR_MS),
                    location = "Київ, Відділення №45",
                    description = "Прийнято до перевезення",
                    stage = DeliveryStage.IN_TRANSIT,
                ),
                TrackingEvent(
                    timestampText = fmtDateTime(-1 * DAY_MS),
                    location = "Київ",
                    description = "Створено електронну накладну",
                    stage = DeliveryStage.CREATED,
                ),
            ),
            isDemo = true,
            lastUpdatedMs = nowMs - 25 * 60_000L,
            createdAtMs = nowMs - DAY_MS,
        )

        val upInTransit = Parcel(
            trackingNumber = "0500123456789",
            carrier = Carrier.UKRPOSHTA,
            title = "Листівки та кераміка",
            stage = DeliveryStage.IN_TRANSIT,
            statusText = "Надіслано до сортувального центру",
            cityFrom = "Харків",
            cityTo = "Івано-Франківськ",
            branchTo = "Відділення 76018, вул. Незалежності, 6",
            scheduledDate = fmtDate(2 * DAY_MS),
            weightKg = "0.6",
            costUah = "55",
            codUah = "",
            events = listOf(
                TrackingEvent(
                    timestampText = fmtDateTime(-6 * HOUR_MS),
                    location = "КИЇВ ДОПП, 03909",
                    description = "Надіслано до сортувального центру",
                    stage = DeliveryStage.IN_TRANSIT,
                ),
                TrackingEvent(
                    timestampText = fmtDateTime(-28 * HOUR_MS),
                    location = "ХАРКІВ ЦОПП, 61999",
                    description = "Відправлено з сортувального центру",
                    stage = DeliveryStage.IN_TRANSIT,
                ),
                TrackingEvent(
                    timestampText = fmtDateTime(-2 * DAY_MS),
                    location = "ХАРКІВ 57, 61057",
                    description = "Приймання відправлення",
                    stage = DeliveryStage.CREATED,
                ),
            ),
            isDemo = true,
            lastUpdatedMs = nowMs - 35 * 60_000L,
            createdAtMs = nowMs - 2 * DAY_MS,
        )

        val meestDelivered = Parcel(
            trackingNumber = "CV123456789DE",
            carrier = Carrier.MEEST,
            title = "Плівка Kodak 35mm",
            stage = DeliveryStage.DELIVERED,
            statusText = "Відправлення вручено одержувачу",
            cityFrom = "Берлін",
            cityTo = "Київ",
            branchTo = "Meest Пункт №418: вул. Ярославів Вал, 14",
            scheduledDate = "",
            weightKg = "0.4",
            costUah = "240",
            codUah = "",
            events = listOf(
                TrackingEvent(
                    timestampText = fmtDateTime(-1 * DAY_MS),
                    location = "Київ, UA",
                    description = "Відправлення вручено одержувачу",
                    stage = DeliveryStage.DELIVERED,
                ),
                TrackingEvent(
                    timestampText = fmtDateTime(-2 * DAY_MS),
                    location = "Київ, UA",
                    description = "Прибуло до пункту видачі Meest №418",
                    stage = DeliveryStage.ARRIVED_BRANCH,
                ),
                TrackingEvent(
                    timestampText = fmtDateTime(-4 * DAY_MS),
                    location = "Львів, UA",
                    description = "Пройшло митне оформлення",
                    stage = DeliveryStage.IN_TRANSIT,
                ),
                TrackingEvent(
                    timestampText = fmtDateTime(-7 * DAY_MS),
                    location = "Берлін, DE",
                    description = "Відправлено з міжнародного хабу",
                    stage = DeliveryStage.CREATED,
                ),
            ),
            isDemo = true,
            lastUpdatedMs = nowMs - HOUR_MS,
            createdAtMs = nowMs - 7 * DAY_MS,
        )

        val chinaInTransit = Parcel(
            trackingNumber = "LP00648291047218",
            carrier = Carrier.CHINA_INTL,
            title = "USB-C 100W кабель (AliExpress)",
            stage = DeliveryStage.IN_TRANSIT,
            statusText = "Прибуло в країну призначення",
            cityFrom = "China",
            cityTo = "Ukraine",
            branchTo = "",
            scheduledDate = fmtDate(5 * DAY_MS),
            weightKg = "",
            costUah = "",
            codUah = "",
            events = listOf(
                TrackingEvent(
                    timestampText = fmtDateTime(-8 * HOUR_MS),
                    location = "Ukraine",
                    description = "Arrived at destination country",
                    stage = DeliveryStage.IN_TRANSIT,
                ),
                TrackingEvent(
                    timestampText = fmtDateTime(-3 * DAY_MS),
                    location = "Transit hub",
                    description = "Left origin country sorting center",
                    stage = DeliveryStage.IN_TRANSIT,
                ),
                TrackingEvent(
                    timestampText = fmtDateTime(-6 * DAY_MS),
                    location = "China",
                    description = "Accepted by carrier",
                    stage = DeliveryStage.CREATED,
                ),
            ),
            isDemo = true,
            lastUpdatedMs = nowMs - 45 * 60_000L,
            createdAtMs = nowMs - 6 * DAY_MS,
        )

        return listOf(npArrived, npInTransit, upInTransit, meestDelivered, chinaInTransit)
    }

    fun trackSample(trackingNumber: String, nowMs: Long = System.currentTimeMillis()): TrackingResult? {
        val normalized = CarrierDetector.normalize(trackingNumber)
        val parcel = sampleParcels(nowMs).firstOrNull { it.trackingNumber == normalized } ?: return null
        return TrackingResult(
            stage = parcel.stage,
            statusText = parcel.statusText,
            cityFrom = parcel.cityFrom,
            cityTo = parcel.cityTo,
            branchTo = parcel.branchTo,
            scheduledDate = parcel.scheduledDate,
            weightKg = parcel.weightKg,
            costUah = parcel.costUah,
            codUah = parcel.codUah,
            events = parcel.events,
            requiresTokenNote = false,
        )
    }
}

private data class RawUkrposhtaItem(
    val sortKey: String,
    val step: Int,
    val event: TrackingEvent,
)

private data class RawMeestEvent(
    val rawDate: String,
    val event: TrackingEvent,
)

private data class RawCainiaoEvent(
    val rawTime: String,
    val order: Int,
    val event: TrackingEvent,
)

private fun JsonObject.str(key: String): String = this[key].asCleanString()

private fun JsonElement?.asCleanString(): String {
    if (this == null || this is JsonNull) return ""
    return (this as? JsonPrimitive)?.content?.trim().orEmpty()
}

private fun firstNonBlank(vararg values: String): String =
    values.firstOrNull { it.isNotBlank() }.orEmpty()

private fun firstPositiveNumericString(vararg values: String): String {
    for (raw in values) {
        val cleaned = raw.trim().replace(',', '.')
        if (cleaned.isEmpty()) continue
        val number = cleaned.toDoubleOrNull()
        if (number != null && number > 0.0) {
            return if (number == number.toLong().toDouble() && !cleaned.contains('.')) {
                cleaned
            } else {
                raw.trim()
            }
        }
    }
    return ""
}

private fun normalizeUkrainianPhone(raw: String): String {
    val digits = raw.filter(Char::isDigit)
    return when {
        digits.isEmpty() -> ""
        digits.length == 10 && digits.startsWith("0") -> "38$digits"
        else -> digits
    }
}

private fun formatIsoTimestamp(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    // Convert "2026-12-04T09:15:00" or "2026-12-04T09:15:00.000Z" -> "04.12.2026 09:15"
    val isoRegex = Regex("^(\\d{4})-(\\d{2})-(\\d{2})[T ](\\d{2}:\\d{2})(?::\\d{2})?.*$")
    val match = isoRegex.matchEntire(trimmed)
    return if (match != null) {
        val (year, month, day, hm) = match.destructured
        "$day.$month.$year $hm"
    } else {
        trimmed
    }
}

private fun sortableTimestampKey(raw: String): String {
    val trimmed = raw.trim()
    val dmyRegex = Regex("^(\\d{2})[.\\-/](\\d{2})[.\\-/](\\d{4})(.*)$")
    val match = dmyRegex.matchEntire(trimmed)
    return if (match != null) {
        val (day, month, year, rest) = match.destructured
        "$year-$month-$day$rest"
    } else {
        trimmed
    }
}
