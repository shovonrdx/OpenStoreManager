package com.openstore.manager.data.remote

import com.openstore.manager.core.safety.BootloopGuard
import com.openstore.manager.domain.model.DebloatRisk
import com.openstore.manager.domain.model.VirusTotalReport
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class RemoteApisTest {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Test
    fun `parses Gemini Interactions v1 steps response and enforces BootloopGuard`() {
        val response = GeminiInteractionResponse(
            id = "int_123",
            status = "completed",
            steps = listOf(
                GeminiStepDto(
                    type = "model_output",
                    content = listOf(
                        GeminiContentDto(
                            type = "text",
                            text = """
                                {
                                  "risk": "SAFE_TO_REPLACE",
                                  "summary": "Preinstalled OEM music player.",
                                  "recommendation": "Install Auxio first, then disable for user 0.",
                                  "dependencies": []
                                }
                            """.trimIndent()
                        )
                    )
                )
            )
        )

        val text = GeminiResponseParser.extractOutputText(response)
        val verdict = BootloopGuard.enforceOnVerdict(
            GeminiResponseParser.parseDebloatVerdict("com.sec.android.app.music", text)
        )
        assertEquals(DebloatRisk.SAFE_TO_REPLACE, verdict.risk)
        assertFalse(verdict.lockedByGuard)
        assertTrue(verdict.summary.contains("music player", ignoreCase = true))
    }

    @Test
    fun `virusTotal repository detects malicious verdicts from mock v3 response`() = runTest {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "data": {
                        "id": "abc123",
                        "attributes": {
                          "last_analysis_stats": {
                            "malicious": 3,
                            "suspicious": 1,
                            "harmless": 0,
                            "undetected": 60
                          }
                        }
                      }
                    }
                    """.trimIndent()
                )
        )
        server.start()
        try {
            val api = Retrofit.Builder()
                .baseUrl(server.url("/"))
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(VirusTotalApiService::class.java)

            val repo = VirusTotalRepository(api)
            val result = repo.scanApk(
                apiKey = "test-key",
                sha256 = "0".repeat(64),
                apkFile = null,
                allowUploadIfUnknown = false
            )
            assertTrue(result.isSuccess)
            val report: VirusTotalReport = result.getOrThrow()
            assertTrue(report.hasThreat)
            assertEquals(3, report.malicious)
            assertEquals(1, report.suspicious)
            assertEquals(64, report.totalEngines)
        } finally {
            server.shutdown()
        }
    }
}
