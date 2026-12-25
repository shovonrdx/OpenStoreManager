package com.openstore.manager.data.remote

import android.content.Context
import android.os.Build
import com.openstore.manager.domain.model.FossAppEntry
import com.openstore.manager.domain.model.ReleaseInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import java.io.File
import java.security.MessageDigest
import java.time.Instant

@Serializable
data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String? = null,
    @SerialName("published_at") val publishedAt: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    val body: String? = null,
    val assets: List<GitHubAssetDto> = emptyList()
)

@Serializable
data class GitHubAssetDto(
    val name: String = "",
    @SerialName("browser_download_url") val downloadUrl: String = "",
    val size: Long = 0L,
    @SerialName("content_type") val contentType: String = "",
    val digest: String? = null
)

interface GitHubApiService {
    @GET("repos/{owner}/{repo}/releases/latest")
    suspend fun getLatestRelease(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Header("Accept") accept: String = "application/vnd.github+json",
        @Header("User-Agent") userAgent: String = "OpenStoreManager-Android/1.0"
    ): Response<GitHubReleaseDto>
}

data class DownloadedApk(
    val file: File,
    val sha256: String,
    val expectedSha256: String?,
    val checksumVerified: Boolean?
)

class GitHubReleaseRepository(
    private val context: Context,
    private val api: GitHubApiService,
    private val httpClient: OkHttpClient
) {
    private val releaseCache = mutableMapOf<String, ReleaseInfo>()

    suspend fun fetchLatestRelease(app: FossAppEntry, forceRefresh: Boolean = false): Result<ReleaseInfo> =
        withContext(Dispatchers.IO) {
            if (!forceRefresh) {
                releaseCache[app.id]?.let { return@withContext Result.success(it) }
            }
            try {
                val response = api.getLatestRelease(app.githubOwner, app.githubRepo)
                if (!response.isSuccessful) {
                    val remaining = response.headers()["X-RateLimit-Remaining"]
                    val resetEpoch = response.headers()["X-RateLimit-Reset"]?.toLongOrNull()
                    if (response.code() == 403 || response.code() == 429 || remaining == "0") {
                        val resetHint = resetEpoch?.let {
                            val mins = ((it - Instant.now().epochSecond) / 60).coerceAtLeast(1)
                            " Resets in ~${mins}m."
                        } ?: ""
                        return@withContext Result.failure(
                            IllegalStateException("GitHub API rate limit reached (HTTP ${response.code()}).$resetHint")
                        )
                    }
                    return@withContext Result.failure(
                        IllegalStateException("GitHub release lookup failed (HTTP ${response.code()})")
                    )
                }

                val dto = response.body()
                    ?: return@withContext Result.failure(IllegalStateException("Empty GitHub release payload"))

                val apkAsset = selectBestApkAsset(dto.assets, app.preferredAssetRegex)
                    ?: return@withContext Result.failure(
                        IllegalStateException("No downloadable .apk asset found in release ${dto.tagName}")
                    )

                val expectedSha = extractExpectedSha256(apkAsset, dto.assets, dto.body)
                val info = ReleaseInfo(
                    tagName = dto.tagName,
                    releaseName = dto.name?.ifBlank { dto.tagName } ?: dto.tagName,
                    publishedAt = dto.publishedAt?.take(10) ?: "",
                    apkName = apkAsset.name,
                    apkDownloadUrl = apkAsset.downloadUrl,
                    apkSizeBytes = apkAsset.size,
                    expectedSha256 = expectedSha,
                    htmlUrl = dto.htmlUrl
                )
                releaseCache[app.id] = info
                Result.success(info)
            } catch (t: Throwable) {
                Result.failure(IllegalStateException("Network error contacting GitHub: ${t.message ?: "Offline"}", t))
            }
        }

    suspend fun downloadApk(
        app: FossAppEntry,
        release: ReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<DownloadedApk> = withContext(Dispatchers.IO) {
        try {
            val apkDir = File(context.cacheDir, "apks").apply { mkdirs() }
            val safeFileName = "${app.id}-${release.tagName.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.apk"
            val targetFile = File(apkDir, safeFileName)

            val request = Request.Builder()
                .url(release.apkDownloadUrl)
                .header("User-Agent", "OpenStoreManager-Android/1.0")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("APK download failed (HTTP ${response.code})")
                    )
                }
                val body = response.body
                    ?: return@withContext Result.failure(IllegalStateException("Empty APK response body"))
                val totalBytes = body.contentLength().takeIf { it > 0L } ?: release.apkSizeBytes
                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L

                body.byteStream().use { input ->
                    targetFile.outputStream().use { output ->
                        val buffer = ByteArray(32 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded, totalBytes)
                        }
                        output.flush()
                    }
                }

                val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
                val expected = release.expectedSha256?.lowercase()
                val verified = expected?.let { it == sha256 }
                if (verified == false) {
                    targetFile.delete()
                    return@withContext Result.failure(
                        SecurityException("SHA-256 mismatch! Expected $expected but got $sha256")
                    )
                }

                Result.success(
                    DownloadedApk(
                        file = targetFile,
                        sha256 = sha256,
                        expectedSha256 = expected,
                        checksumVerified = verified
                    )
                )
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("APK download failed: ${t.message ?: "Offline"}", t))
        }
    }

    internal fun selectBestApkAsset(
        assets: List<GitHubAssetDto>,
        preferredRegex: String
    ): GitHubAssetDto? {
        val apkAssets = assets.filter { asset ->
            asset.name.endsWith(".apk", ignoreCase = true) &&
                !asset.name.contains("debug", ignoreCase = true) &&
                !asset.name.contains("wear", ignoreCase = true)
        }
        if (apkAssets.isEmpty()) return null

        val primaryAbi = runCatching { Build.SUPPORTED_ABIS.firstOrNull() }.getOrNull().orEmpty()
        val abiMatch = apkAssets.firstOrNull {
            primaryAbi.isNotBlank() && it.name.contains(primaryAbi, ignoreCase = true)
        }
        val universalMatch = apkAssets.firstOrNull {
            it.name.contains("universal", ignoreCase = true) ||
                it.name.contains("foss", ignoreCase = true)
        }

        val regex = runCatching { Regex(preferredRegex) }.getOrNull()
        val preferredMatch = regex?.let { r -> apkAssets.firstOrNull { r.matches(it.name) } }

        return preferredMatch ?: universalMatch ?: abiMatch ?: apkAssets.first()
    }

    internal fun extractExpectedSha256(
        apkAsset: GitHubAssetDto,
        allAssets: List<GitHubAssetDto>,
        releaseBody: String?
    ): String? {
        // 1. GitHub Releases API native digest field ("sha256:<64-hex>")
        apkAsset.digest?.let { raw ->
            val clean = raw.removePrefix("sha256:").trim()
            if (clean.matches(Regex("^[a-fA-F0-9]{64}$"))) return clean.lowercase()
        }

        // 2. Release body SHA-256 line referencing the APK filename
        if (!releaseBody.isNullOrBlank()) {
            val escapedName = Regex.escape(apkAsset.name)
            val nearbyPattern = Regex("([a-fA-F0-9]{64})[^\\n]*$escapedName|$escapedName[^\\n]*([a-fA-F0-9]{64})")
            val match = nearbyPattern.find(releaseBody)
            val hash = match?.groupValues?.drop(1)?.firstOrNull { it.length == 64 }
            if (hash != null) return hash.lowercase()
        }

        // 3. Companion .sha256 asset if small enough (avoid extra call during listing; checked if inline)
        val hasCompanion = allAssets.any { it.name.equals("${apkAsset.name}.sha256", ignoreCase = true) }
        if (hasCompanion) {
            return null
        }
        return null
    }
}
