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

class CainiaoProviderTest {

    private val client = OkHttpClient()
    private val provider = CainiaoProvider(client)

    @Test
    fun parseResponse_inTransitPayload_parsesOriginDestinationAndNewestFirstEvents() {
        val payload = """
            {
              "module": [
                {
                  "mailNo": "LP00600000000000",
                  "mailNoSource": "EXTERNAL",
                  "status": "IN_TRANSIT",
                  "statusDesc": "In transit",
                  "originCountry": "China",
                  "destCountry": "Ukraine",
                  "latestTrace": {
                    "timeStr": "2026-12-03 14:20:00",
                    "desc": "Arrived at destination country",
                    "standerdDesc": "Arrived at destination country"
                  },
                  "detailList": [
                    {
                      "timeStr": "2026-12-01 09:00:00",
                      "desc": "Accepted by carrier",
                      "standerdDesc": "Accepted",
                      "status": "WAIT_ACCEPT",
                      "actionCode": "ACCEPT"
                    },
                    {
                      "timeStr": "2026-12-03 14:20:00",
                      "desc": "Arrived at destination country",
                      "standerdDesc": "Arrived at destination country",
                      "status": "IN_TRANSIT",
                      "actionCode": "ARRIVE_DEST_COUNTRY"
                    }
                  ]
                }
              ],
              "success": true
            }
        """.trimIndent()

        val result = provider.parseResponse(payload)

        assertThat(result.stage).isEqualTo(DeliveryStage.IN_TRANSIT)
        assertThat(result.statusText).isEqualTo("In transit")
        assertThat(result.cityFrom).isEqualTo("China")
        assertThat(result.cityTo).isEqualTo("Ukraine")
        assertThat(result.requiresTokenNote).isFalse()
        assertThat(result.events).containsExactly(
            TrackingEvent(
                timestampText = "03.12.2026 14:20",
                location = "",
                description = "Arrived at destination country",
                stage = DeliveryStage.IN_TRANSIT,
            ),
            TrackingEvent(
                timestampText = "01.12.2026 09:00",
                location = "",
                description = "Accepted by carrier",
                stage = DeliveryStage.CREATED,
            ),
        ).inOrder()
    }

    @Test
    fun parseResponse_emptyDetailListAndWaitAccept_mapsToCreated() {
        val payload = """
            {
              "module": [
                {
                  "mailNo": "AENM12345678",
                  "status": "WAIT_ACCEPT",
                  "statusDesc": "Order information received",
                  "originCountry": "China",
                  "destCountry": "Ukraine",
                  "detailList": []
                }
              ],
              "success": true
            }
        """.trimIndent()

        val result = provider.parseResponse(payload)

        assertThat(result.stage).isEqualTo(DeliveryStage.CREATED)
        assertThat(result.statusText).isEqualTo("Order information received")
        assertThat(result.events).isEmpty()
        assertThat(result.requiresTokenNote).isFalse()
    }

    @Test
    fun mapStatus_mapsAllDocumentedCainiaoStatuses() {
        assertThat(CainiaoProvider.mapStatus("SIGNIN")).isEqualTo(DeliveryStage.DELIVERED)
        assertThat(CainiaoProvider.mapStatus("DELIVERED")).isEqualTo(DeliveryStage.DELIVERED)
        assertThat(CainiaoProvider.mapStatus("WAIT_PICKUP")).isEqualTo(DeliveryStage.ARRIVED_BRANCH)
        assertThat(CainiaoProvider.mapStatus("ARRIVE_DEST")).isEqualTo(DeliveryStage.ARRIVED_BRANCH)
        assertThat(CainiaoProvider.mapStatus("DELIVERING")).isEqualTo(DeliveryStage.OUT_FOR_DELIVERY)
        assertThat(CainiaoProvider.mapStatus("ABNORMAL")).isEqualTo(DeliveryStage.PROBLEM)
        assertThat(CainiaoProvider.mapStatus("FAILED")).isEqualTo(DeliveryStage.PROBLEM)
        assertThat(CainiaoProvider.mapStatus("CUSTOM", hasDetails = true)).isEqualTo(DeliveryStage.IN_TRANSIT)
        assertThat(CainiaoProvider.mapStatus("WAIT_ACCEPT", hasDetails = false)).isEqualTo(DeliveryStage.CREATED)
    }

    @Test
    fun track_withMockWebServer_sendsGetWithoutApiKeyAndParsesDelivered() {
        withMockServer { server ->
            val responseBody = """
                {
                  "module": [
                    {
                      "mailNo": "LP00648291047218",
                      "status": "SIGNIN",
                      "statusDesc": "Delivered",
                      "originCountry": "China",
                      "destCountry": "Ukraine",
                      "detailList": [
                        {
                          "timeStr": "2026-12-04 11:30:00",
                          "desc": "Signed by recipient",
                          "status": "SIGNIN"
                        }
                      ]
                    }
                  ],
                  "success": true
                }
            """.trimIndent()
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .addHeader("Content-Type", "application/json; charset=utf-8")
                    .setBody(responseBody),
            )

            val mockProvider = CainiaoProvider(
                client = client,
                baseUrl = server.url("/global/detail.json").toString(),
            )

            val result = mockProvider.track(
                trackingNumber = "lp-00648291047218",
                phone = "",
                apiToken = "",
            )

            val recorded = server.takeRequest()
            assertThat(recorded.method).isEqualTo("GET")
            assertThat(recorded.path).isEqualTo("/global/detail.json?mailNos=LP00648291047218&lang=en-US")
            assertThat(recorded.getHeader("Accept")).isEqualTo("application/json")
            assertThat(recorded.getHeader("User-Agent")).contains("Posylka/1.1")

            assertThat(result.stage).isEqualTo(DeliveryStage.DELIVERED)
            assertThat(result.statusText).isEqualTo("Delivered")
            assertThat(result.cityFrom).isEqualTo("China")
            assertThat(result.cityTo).isEqualTo("Ukraine")
            assertThat(result.requiresTokenNote).isFalse()
            assertThat(result.events).hasSize(1)
        }
    }

    @Test
    fun track_withMockWebServer_httpErrorThrowsIoException() {
        withMockServer { server ->
            server.enqueue(MockResponse().setResponseCode(503).setBody("Service Unavailable"))

            val mockProvider = CainiaoProvider(
                client = client,
                baseUrl = server.url("/global/detail.json").toString(),
            )

            val error = runCatching {
                mockProvider.track(trackingNumber = "LP00648291047218", phone = "", apiToken = "")
            }.exceptionOrNull()

            assertThat(error).isInstanceOf(IOException::class.java)
            assertThat(error).hasMessageThat().contains("503")
        }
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
