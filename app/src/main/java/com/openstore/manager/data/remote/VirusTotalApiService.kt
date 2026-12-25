package com.openstore.manager.data.remote

import com.openstore.manager.domain.model.VirusTotalReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import java.io.File

@Serializable
data class VtFileResponse(
    val data: VtFileData? = null
)

@Serializable
data class VtFileData(
    val id: String = "",
    val attributes: VtFileAttributes? = null
)

@Serializable
data class VtFileAttributes(
    @SerialName("last_analysis_stats") val lastAnalysisStats: VtAnalysisStats? = null,
    val status: String? = null,
    val stats: VtAnalysisStats? = null
)

@Serializable
data class VtAnalysisStats(
    val malicious: Int = 0,
    val suspicious: Int = 0,
    val harmless: Int = 0,
    val undetected: Int = 0
)

interface VirusTotalApiService {
    @GET("files/{hash}")
    suspend fun getFileReport(
        @Path("hash") sha256: String,
        @Header("x-apikey") apiKey: String
    ): Response<VtFileResponse>

    @Multipart
    @POST("files")
    suspend fun uploadFile(
        @Header("x-apikey") apiKey: String,
        @Part file: MultipartBody.Part
    ): Response<VtFileResponse>

    @GET("analyses/{id}")
    suspend fun getAnalysis(
        @Path("id") analysisId: String,
        @Header("x-apikey") apiKey: String
    ): Response<VtFileResponse>
}

class VirusTotalRepository(private val api: VirusTotalApiService) {

    companion object {
        // Standard EICAR test file SHA-256 used only to validate API key auth cleanly
        private const val EICAR_SHA256 = "275a021bbfb6489e54d471899f7db9d1663fc695ec2fe2a2c4538aabf651fd0f"
        private const val MAX_DIRECT_UPLOAD_BYTES = 32L * 1024L * 1024L
    }

    suspend fun testApiKey(apiKey: String): Result<String> = withContext(Dispatchers.IO) {
        val clean = apiKey.trim()
        if (clean.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Enter a VirusTotal v3 API key first."))
        }
        try {
            val response = api.getFileReport(EICAR_SHA256, clean)
            when (response.code()) {
                200, 404 -> Result.success("VirusTotal v3 key verified (HTTP ${response.code()}).")
                401, 403 -> Result.failure(IllegalStateException("Invalid VirusTotal API key (HTTP ${response.code()})."))
                429 -> Result.failure(IllegalStateException("VirusTotal quota/rate limit exceeded (HTTP 429)."))
                else -> Result.failure(IllegalStateException("VirusTotal returned HTTP ${response.code()}."))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("Network error contacting VirusTotal: ${t.message ?: "Offline"}"))
        }
    }

    suspend fun scanApk(
        apiKey: String,
        sha256: String,
        apkFile: File?,
        allowUploadIfUnknown: Boolean = true
    ): Result<VirusTotalReport> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("VirusTotal API key not configured."))
        }

        try {
            val lookup = api.getFileReport(sha256, cleanKey)
            when (lookup.code()) {
                200 -> {
                    val stats = lookup.body()?.data?.attributes?.lastAnalysisStats ?: VtAnalysisStats()
                    return@withContext Result.success(
                        VirusTotalReport(
                            sha256 = sha256,
                            malicious = stats.malicious,
                            suspicious = stats.suspicious,
                            harmless = stats.harmless,
                            undetected = stats.undetected,
                            foundInDatabase = true
                        )
                    )
                }

                401, 403 -> return@withContext Result.failure(
                    IllegalStateException("VirusTotal rejected API key (HTTP ${lookup.code()}).")
                )

                429 -> return@withContext Result.failure(
                    IllegalStateException("VirusTotal API rate limit reached (4 req/min on free tier).")
                )

                404 -> {
                    if (!allowUploadIfUnknown || apkFile == null || !apkFile.exists() || apkFile.length() > MAX_DIRECT_UPLOAD_BYTES) {
                        return@withContext Result.success(
                            VirusTotalReport(
                                sha256 = sha256,
                                malicious = 0,
                                suspicious = 0,
                                harmless = 0,
                                undetected = 0,
                                foundInDatabase = false
                            )
                        )
                    }
                    return@withContext uploadAndPoll(cleanKey, sha256, apkFile)
                }

                else -> return@withContext Result.failure(
                    IllegalStateException("VirusTotal hash check failed (HTTP ${lookup.code()}).")
                )
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("VirusTotal scan network error: ${t.message ?: "Offline"}"))
        }
    }

    private suspend fun uploadAndPoll(
        apiKey: String,
        sha256: String,
        apkFile: File
    ): Result<VirusTotalReport> {
        val part = MultipartBody.Part.createFormData(
            name = "file",
            filename = apkFile.name,
            body = apkFile.asRequestBody("application/vnd.android.package-archive".toMediaType())
        )
        val uploadResp = api.uploadFile(apiKey, part)
        if (!uploadResp.isSuccessful) {
            return Result.failure(IllegalStateException("VirusTotal upload failed (HTTP ${uploadResp.code()})."))
        }
        val analysisId = uploadResp.body()?.data?.id
            ?: return Result.failure(IllegalStateException("VirusTotal upload returned no analysis ID."))

        repeat(6) {
            delay(4_000L)
            val pollResp = api.getAnalysis(analysisId, apiKey)
            if (pollResp.isSuccessful) {
                val attrs = pollResp.body()?.data?.attributes
                if (attrs?.status == "completed") {
                    val stats = attrs.stats ?: VtAnalysisStats()
                    return Result.success(
                        VirusTotalReport(
                            sha256 = sha256,
                            malicious = stats.malicious,
                            suspicious = stats.suspicious,
                            harmless = stats.harmless,
                            undetected = stats.undetected,
                            foundInDatabase = true
                        )
                    )
                }
            }
        }

        // Analysis still queued on VT servers; return non-blocking pending report with permalink
        return Result.success(
            VirusTotalReport(
                sha256 = sha256,
                malicious = 0,
                suspicious = 0,
                harmless = 0,
                undetected = 0,
                foundInDatabase = false
            )
        )
    }
}
