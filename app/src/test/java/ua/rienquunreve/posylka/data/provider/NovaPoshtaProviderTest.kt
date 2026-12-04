package ua.rienquunreve.posylka.data.provider

import com.google.common.truth.Truth.assertThat
import java.io.IOException
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Test
import ua.rienquunreve.posylka.domain.model.DeliveryStage
import ua.rienquunreve.posylka.domain.model.TrackingEvent

class NovaPoshtaProviderTest {

    private val client = OkHttpClient()
    private val provider = NovaPoshtaProvider(client)

    @Test
    fun parseResponse_realFixtureNovaPoshtaSample_parsesNotFoundStatusAndZeroNumericFields() {
        val fixtureJson = loadFixture("fixtures/novaposhta_sample.json")

        val result = provider.parseResponse(fixtureJson)

        assertThat(result.stage).isEqualTo(DeliveryStage.UNKNOWN)
        assertThat(result.statusText).isEqualTo("Номер не знайдено")
        assertThat(result.cityFrom).isEmpty()
        assertThat(result.cityTo).isEmpty()
        assertThat(result.branchTo).isEmpty()
        assertThat(result.scheduledDate).isEmpty()
        assertThat(result.weightKg).isEmpty()
        assertThat(result.costUah).isEmpty()
        assertThat(result.codUah).isEmpty()
        assertThat(result.requiresTokenNote).isFalse()
        assertThat(result.events).containsExactly(
            TrackingEvent(
                timestampText = "",
                location = "",
                description = "Номер не знайдено",
                stage = DeliveryStage.UNKNOWN,
            ),
        )
    }

    @Test
    fun parseResponse_statusCode1Created_parsesMetadataAndCreatedEvent() {
        val payload = """
            {
              "success": true,
              "data": [
                {
                  "Number": "20450987654321",
                  "StatusCode": "1",
                  "Status": "Нова пошта очікує надходження від відправника",
                  "CitySender": "Київ",
                  "CityRecipient": "Львів",
                  "WarehouseSender": "Відділення №45: вул. Саксаганського, 10",
                  "WarehouseRecipient": "Відділення №12: вул. Городоцька, 100",
                  "ScheduledDeliveryDate": "06.12.2026",
                  "DateCreated": "04.12.2026 10:15:00",
                  "FactualWeight": "",
                  "DocumentWeight": "1.2",
                  "DocumentCost": "85",
                  "RedeliverySum": "0"
                }
              ],
              "errors": []
            }
        """.trimIndent()

        val result = provider.parseResponse(payload)

        assertThat(result.stage).isEqualTo(DeliveryStage.CREATED)
        assertThat(result.statusText).isEqualTo("Нова пошта очікує надходження від відправника")
        assertThat(result.cityFrom).isEqualTo("Київ")
        assertThat(result.cityTo).isEqualTo("Львів")
        assertThat(result.branchTo).isEqualTo("Відділення №12: вул. Городоцька, 100")
        assertThat(result.scheduledDate).isEqualTo("06.12.2026")
        assertThat(result.weightKg).isEqualTo("1.2")
        assertThat(result.costUah).isEqualTo("85")
        assertThat(result.codUah).isEmpty()
        assertThat(result.requiresTokenNote).isFalse()
        assertThat(result.events).containsExactly(
            TrackingEvent(
                timestampText = "04.12.2026 10:15:00",
                location = "Київ",
                description = "Нова пошта очікує надходження від відправника",
                stage = DeliveryStage.CREATED,
            ),
        )
    }

    @Test
    fun parseResponse_statusCode5InTransit_parsesWeightCostCodAndNewestFirstEvents() {
        val payload = """
            {
              "success": true,
              "data": [
                {
                  "Number": "59001122334455",
                  "StatusCode": "5",
                  "Status": "Відправлення прямує до міста Львів",
                  "CitySender": "Київ",
                  "CityRecipient": "Львів",
                  "WarehouseSender": "Відділення №15: вул. Хрещатик, 22",
                  "WarehouseRecipient": "Поштомат №20415: пр. Свободи, 28",
                  "ScheduledDeliveryDate": "05.12.2026",
                  "DateCreated": "03.12.2026 14:20:00",
                  "DateMoving": "04.12.2026 06:40:00",
                  "FactualWeight": "2.1",
                  "DocumentWeight": "2.0",
                  "DocumentCost": "110",
                  "AfterpaymentOnGoodsCost": "1850"
                }
              ],
              "errors": []
            }
        """.trimIndent()

        val result = provider.parseResponse(payload)

        assertThat(result.stage).isEqualTo(DeliveryStage.IN_TRANSIT)
        assertThat(result.statusText).isEqualTo("Відправлення прямує до міста Львів")
        assertThat(result.cityFrom).isEqualTo("Київ")
        assertThat(result.cityTo).isEqualTo("Львів")
        assertThat(result.branchTo).isEqualTo("Поштомат №20415: пр. Свободи, 28")
        assertThat(result.scheduledDate).isEqualTo("05.12.2026")
        assertThat(result.weightKg).isEqualTo("2.1")
        assertThat(result.costUah).isEqualTo("110")
        assertThat(result.codUah).isEqualTo("1850")
        assertThat(result.requiresTokenNote).isFalse()
        assertThat(result.events).containsExactly(
            TrackingEvent(
                timestampText = "04.12.2026 06:40:00",
                location = "Львів",
                description = "Відправлення прямує до міста Львів",
                stage = DeliveryStage.IN_TRANSIT,
            ),
            TrackingEvent(
                timestampText = "03.12.2026 14:20:00",
                location = "Київ",
                description = "Відділення №15: вул. Хрещатик, 22",
                stage = DeliveryStage.CREATED,
            ),
        ).inOrder()
    }

    @Test
    fun parseResponse_statusCode7ArrivedAtBranch_parsesBranchAndThreeEvents() {
        val payload = """
            {
              "success": true,
              "data": [
                {
                  "Number": "20450987654321",
                  "StatusCode": "7",
                  "Status": "Прибув у відділення",
                  "CitySender": "Київ",
                  "CityRecipient": "Львів",
                  "WarehouseSender": "Відділення №15",
                  "WarehouseRecipient": "Відділення №12: вул. Городоцька, 100",
                  "ScheduledDeliveryDate": "04.12.2026",
                  "DateCreated": "02.12.2026 11:00:00",
                  "DateMoving": "03.12.2026 03:15:00",
                  "ActualDeliveryDate": "04.12.2026 09:30:00",
                  "FactualWeight": "1.4",
                  "DocumentCost": "85",
                  "RedeliverySum": "650"
                }
              ],
              "errors": []
            }
        """.trimIndent()

        val result = provider.parseResponse(payload)

        assertThat(result.stage).isEqualTo(DeliveryStage.ARRIVED_BRANCH)
        assertThat(result.statusText).isEqualTo("Прибув у відділення")
        assertThat(result.cityFrom).isEqualTo("Київ")
        assertThat(result.cityTo).isEqualTo("Львів")
        assertThat(result.branchTo).isEqualTo("Відділення №12: вул. Городоцька, 100")
        assertThat(result.scheduledDate).isEqualTo("04.12.2026")
        assertThat(result.weightKg).isEqualTo("1.4")
        assertThat(result.costUah).isEqualTo("85")
        assertThat(result.codUah).isEqualTo("650")
        assertThat(result.events).containsExactly(
            TrackingEvent(
                timestampText = "04.12.2026 09:30:00",
                location = "Відділення №12: вул. Городоцька, 100",
                description = "Прибув у відділення",
                stage = DeliveryStage.ARRIVED_BRANCH,
            ),
            TrackingEvent(
                timestampText = "03.12.2026 03:15:00",
                location = "Львів",
                description = "У дорозі",
                stage = DeliveryStage.IN_TRANSIT,
            ),
            TrackingEvent(
                timestampText = "02.12.2026 11:00:00",
                location = "Київ",
                description = "Відділення №15",
                stage = DeliveryStage.CREATED,
            ),
        ).inOrder()
    }

    @Test
    fun parseResponse_statusCode9Delivered_parsesFallbackFieldsAndFullTimeline() {
        val payload = """
            {
              "success": true,
              "data": [
                {
                  "Number": "20450987654321",
                  "StatusCode": "9",
                  "Status": "Відправлення отримано",
                  "CitySender": "Одеса",
                  "CityRecipient": "Дніпро",
                  "WarehouseSender": "",
                  "WarehouseRecipient": "",
                  "WarehouseRecipientAddress": "м. Дніпро, вул. Титова, 20",
                  "DateCreated": "01.12.2026 09:00:00",
                  "DateScan": "02.12.2026 05:20:00",
                  "ActualDeliveryDate": "03.12.2026 10:05:00",
                  "RecipientDateTime": "03.12.2026 15:42:00",
                  "CalculatedWeight": "3.5",
                  "ExpressWaybillAmountToPay": "140",
                  "RedeliverySum": ""
                }
              ],
              "errors": []
            }
        """.trimIndent()

        val result = provider.parseResponse(payload)

        assertThat(result.stage).isEqualTo(DeliveryStage.DELIVERED)
        assertThat(result.statusText).isEqualTo("Відправлення отримано")
        assertThat(result.cityFrom).isEqualTo("Одеса")
        assertThat(result.cityTo).isEqualTo("Дніпро")
        assertThat(result.branchTo).isEqualTo("м. Дніпро, вул. Титова, 20")
        assertThat(result.scheduledDate).isEqualTo("03.12.2026 10:05:00")
        assertThat(result.weightKg).isEqualTo("3.5")
        assertThat(result.costUah).isEqualTo("140")
        assertThat(result.codUah).isEmpty()
        assertThat(result.events).containsExactly(
            TrackingEvent(
                timestampText = "03.12.2026 15:42:00",
                location = "м. Дніпро, вул. Титова, 20",
                description = "Відправлення отримано",
                stage = DeliveryStage.DELIVERED,
            ),
            TrackingEvent(
                timestampText = "03.12.2026 10:05:00",
                location = "м. Дніпро, вул. Титова, 20",
                description = "Прибуло у відділення",
                stage = DeliveryStage.ARRIVED_BRANCH,
            ),
            TrackingEvent(
                timestampText = "02.12.2026 05:20:00",
                location = "Дніпро",
                description = "У дорозі",
                stage = DeliveryStage.IN_TRANSIT,
            ),
            TrackingEvent(
                timestampText = "01.12.2026 09:00:00",
                location = "Одеса",
                description = "Створено відправлення",
                stage = DeliveryStage.CREATED,
            ),
        ).inOrder()
    }

    @Test
    fun parseResponse_statusCode103ProblemWithReason_appendsUndeliveryReason() {
        val payload = """
            {
              "success": true,
              "data": [
                {
                  "Number": "20450987654321",
                  "StatusCode": "103",
                  "Status": "Одержувач відмовився від отримання відправлення",
                  "CitySender": "Київ",
                  "CityRecipient": "Львів",
                  "WarehouseRecipient": "Відділення №12: вул. Городоцька, 100",
                  "DateCreated": "01.12.2026 10:00:00",
                  "TrackingUpdateDate": "04.12.2026 12:30:00",
                  "UndeliveryReasonsSubtypeDescription": "Пошкоджене пакування"
                }
              ],
              "errors": []
            }
        """.trimIndent()

        val result = provider.parseResponse(payload)

        assertThat(result.stage).isEqualTo(DeliveryStage.PROBLEM)
        assertThat(result.events).hasSize(2)
        assertThat(result.events.first()).isEqualTo(
            TrackingEvent(
                timestampText = "04.12.2026 12:30:00",
                location = "Відділення №12: вул. Городоцька, 100",
                description = "Одержувач відмовився від отримання відправлення (Пошкоджене пакування)",
                stage = DeliveryStage.PROBLEM,
            ),
        )
    }

    @Test
    fun parseResponse_emptyDataWithErrors_returnsUnknownWithFirstError() {
        val payload = """
            {
              "success": false,
              "data": [],
              "errors": ["Invalid document number"]
            }
        """.trimIndent()

        val result = provider.parseResponse(payload)

        assertThat(result.stage).isEqualTo(DeliveryStage.UNKNOWN)
        assertThat(result.statusText).isEqualTo("Invalid document number")
        assertThat(result.events).isEmpty()
    }

    @Test
    fun mapStatusCode_mapsAllDocumentedNovaPoshtaCodes() {
        assertThat(NovaPoshtaProvider.mapStatusCode("1")).isEqualTo(DeliveryStage.CREATED)
        listOf("4", "5", "6", "41", "101", "104").forEach { code ->
            assertThat(NovaPoshtaProvider.mapStatusCode(code)).isEqualTo(DeliveryStage.IN_TRANSIT)
        }
        listOf("7", "8").forEach { code ->
            assertThat(NovaPoshtaProvider.mapStatusCode(code))
                .isEqualTo(DeliveryStage.ARRIVED_BRANCH)
        }
        listOf("9", "10", "11").forEach { code ->
            assertThat(NovaPoshtaProvider.mapStatusCode(code)).isEqualTo(DeliveryStage.DELIVERED)
        }
        listOf("2", "102", "103", "105", "106").forEach { code ->
            assertThat(NovaPoshtaProvider.mapStatusCode(code)).isEqualTo(DeliveryStage.PROBLEM)
        }
        listOf("3", "999", "").forEach { code ->
            assertThat(NovaPoshtaProvider.mapStatusCode(code)).isEqualTo(DeliveryStage.UNKNOWN)
        }
    }

    @Test
    fun track_withMockWebServer_sendsExactPostJsonBodyAndHandlesEmptyApiKey() {
        withMockServer { server ->
            val responseBody = """
                {
                  "success": true,
                  "data": [
                    {
                      "Number": "20450987654321",
                      "StatusCode": "7",
                      "Status": "Прибув у відділення",
                      "CitySender": "Київ",
                      "CityRecipient": "Львів",
                      "WarehouseRecipient": "Відділення №12",
                      "ActualDeliveryDate": "04.12.2026 09:30:00",
                      "FactualWeight": "1.4",
                      "DocumentCost": "85"
                    }
                  ],
                  "errors": []
                }
            """.trimIndent()
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .addHeader("Content-Type", "application/json; charset=utf-8")
                    .setBody(responseBody),
            )

            val mockProvider = NovaPoshtaProvider(
                client = client,
                baseUrl = server.url("/v2.0/json/").toString(),
            )

            val result = mockProvider.track(
                trackingNumber = "2045-0987-6543-21",
                phone = "067 123-45-67",
                apiToken = "   ",
            )

            val recorded = server.takeRequest()
            assertThat(recorded.method).isEqualTo("POST")
            assertThat(recorded.path).isEqualTo("/v2.0/json/")
            assertThat(recorded.getHeader("Accept")).isEqualTo("application/json")
            assertThat(recorded.getHeader("Content-Type")).contains("application/json")
            assertThat(recorded.body.readUtf8()).isEqualTo(
                """{"apiKey":"","modelName":"TrackingDocument","calledMethod":"getStatusDocuments","methodProperties":{"Documents":[{"DocumentNumber":"20450987654321","Phone":"380671234567"}]}}""",
            )

            assertThat(result.stage).isEqualTo(DeliveryStage.ARRIVED_BRANCH)
            assertThat(result.statusText).isEqualTo("Прибув у відділення")
            assertThat(result.branchTo).isEqualTo("Відділення №12")
            assertThat(result.weightKg).isEqualTo("1.4")
            assertThat(result.costUah).isEqualTo("85")
            assertThat(result.requiresTokenNote).isFalse()
        }
    }

    @Test
    fun track_withMockWebServer_passesTrimmedApiKeyAndParsesRealFixture() {
        withMockServer { server ->
            val fixtureJson = loadFixture("fixtures/novaposhta_sample.json")
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .addHeader("Content-Type", "application/json; charset=utf-8")
                    .setBody(fixtureJson),
            )

            val mockProvider = NovaPoshtaProvider(
                client = client,
                baseUrl = server.url("/v2.0/json/").toString(),
            )

            val result = mockProvider.track(
                trackingNumber = "20450000000000",
                phone = "+38 (099) 111-22-33",
                apiToken = "  secret-np-key  ",
            )

            val recorded = server.takeRequest()
            assertThat(recorded.body.readUtf8()).isEqualTo(
                """{"apiKey":"secret-np-key","modelName":"TrackingDocument","calledMethod":"getStatusDocuments","methodProperties":{"Documents":[{"DocumentNumber":"20450000000000","Phone":"380991112233"}]}}""",
            )
            assertThat(result.stage).isEqualTo(DeliveryStage.UNKNOWN)
            assertThat(result.statusText).isEqualTo("Номер не знайдено")
            assertThat(result.requiresTokenNote).isFalse()
        }
    }

    @Test
    fun track_withMockWebServer_httpErrorThrowsIoException() {
        withMockServer { server ->
            server.enqueue(MockResponse().setResponseCode(500).setBody("Internal Server Error"))

            val mockProvider = NovaPoshtaProvider(
                client = client,
                baseUrl = server.url("/v2.0/json/").toString(),
            )

            val error = runCatching {
                mockProvider.track(trackingNumber = "20450987654321", phone = "", apiToken = "")
            }.exceptionOrNull()

            assertThat(error).isInstanceOf(IOException::class.java)
            assertThat(error).hasMessageThat().contains("500")
        }
    }

    @Test
    fun ukrposhtaProvider_blankToken_returnsGracefulRequiresTokenNoteWithoutNetworkCall() {
        withMockServer { server ->
            val ukrposhtaProvider = UkrposhtaProvider(
                client = client,
                baseUrl = server.url("/status-tracking/0.0.1/statuses").toString(),
            )

            val emptyTokenResult = ukrposhtaProvider.track(
                trackingNumber = "0500123456789",
                phone = "",
                apiToken = "",
            )
            val whitespaceTokenResult = ukrposhtaProvider.track(
                trackingNumber = "RA123456789UA",
                phone = "",
                apiToken = "   ",
            )

            listOf(emptyTokenResult, whitespaceTokenResult).forEach { result ->
                assertThat(result.requiresTokenNote).isTrue()
                assertThat(result.stage).isEqualTo(DeliveryStage.UNKNOWN)
                assertThat(result.statusText).isEmpty()
                assertThat(result.events).isEmpty()
            }
            assertThat(server.requestCount).isEqualTo(0)
        }
    }

    @Test
    fun meestProvider_blankToken_returnsGracefulRequiresTokenNoteWithoutNetworkCall() {
        withMockServer { server ->
            val meestProvider = MeestProvider(
                client = client,
                baseUrl = server.url("/v3.0/openAPI/parcelTracking").toString(),
            )

            val emptyTokenResult = meestProvider.track(
                trackingNumber = "CV123456789DE",
                phone = "",
                apiToken = "",
            )
            val whitespaceTokenResult = meestProvider.track(
                trackingNumber = "MYCV12345678",
                phone = "",
                apiToken = "\t  ",
            )

            listOf(emptyTokenResult, whitespaceTokenResult).forEach { result ->
                assertThat(result.requiresTokenNote).isTrue()
                assertThat(result.stage).isEqualTo(DeliveryStage.UNKNOWN)
                assertThat(result.statusText).isEmpty()
                assertThat(result.events).isEmpty()
            }
            assertThat(server.requestCount).isEqualTo(0)
        }
    }

    @Test
    fun ukrposhtaAndMeestProviders_unauthorizedResponses_returnGracefulRequiresTokenNote() {
        withMockServer { server ->
            server.enqueue(MockResponse().setResponseCode(401))
            server.enqueue(MockResponse().setResponseCode(403))

            val ukrposhtaProvider = UkrposhtaProvider(
                client = client,
                baseUrl = server.url("/status-tracking/0.0.1/statuses").toString(),
            )
            val meestProvider = MeestProvider(
                client = client,
                baseUrl = server.url("/v3.0/openAPI/parcelTracking").toString(),
            )

            val upResult = ukrposhtaProvider.track(
                trackingNumber = "0500 1234 56789",
                phone = "",
                apiToken = "expired-up-token",
            )
            val meestResult = meestProvider.track(
                trackingNumber = "cv-123456789-de",
                phone = "",
                apiToken = "expired-meest-token",
            )

            val upRequest = server.takeRequest()
            assertThat(upRequest.method).isEqualTo("GET")
            assertThat(upRequest.path).isEqualTo("/status-tracking/0.0.1/statuses?barcode=0500123456789")
            assertThat(upRequest.getHeader("Authorization")).isEqualTo("Bearer expired-up-token")
            assertThat(upResult.requiresTokenNote).isTrue()
            assertThat(upResult.stage).isEqualTo(DeliveryStage.UNKNOWN)

            val meestRequest = server.takeRequest()
            assertThat(meestRequest.method).isEqualTo("GET")
            assertThat(meestRequest.path).isEqualTo("/v3.0/openAPI/parcelTracking/CV123456789DE")
            assertThat(meestRequest.getHeader("token")).isEqualTo("expired-meest-token")
            assertThat(meestResult.requiresTokenNote).isTrue()
            assertThat(meestResult.stage).isEqualTo(DeliveryStage.UNKNOWN)
        }
    }

    private fun loadFixture(resourcePath: String): String {
        val stream = requireNotNull(javaClass.classLoader?.getResourceAsStream(resourcePath)) {
            "Missing test fixture: $resourcePath"
        }
        return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    private fun withMockServer(block: suspend (MockWebServer) -> Unit) {
        val server = MockWebServer()
        server.start()
        try {
            runBlocking { block(server) }
        } finally {
            server.shutdown()
        }
    }
}
