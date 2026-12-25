package com.openstore.manager

import android.app.Application
import com.openstore.manager.data.local.PreferencesRepository
import com.openstore.manager.data.local.SecretKeyStorage
import com.openstore.manager.data.local.SecureKeyStore
import com.openstore.manager.data.remote.GeminiAdvisorRepository
import com.openstore.manager.data.remote.GeminiApiService
import com.openstore.manager.data.remote.GitHubApiService
import com.openstore.manager.data.remote.GitHubReleaseRepository
import com.openstore.manager.data.remote.VirusTotalApiService
import com.openstore.manager.data.remote.VirusTotalRepository
import com.openstore.manager.data.shizuku.ShizukuManager
import com.openstore.manager.data.telemetry.DeviceTelemetryRepository
import com.openstore.manager.data.telemetry.NetworkTelemetryRepository
import com.openstore.manager.domain.usecase.AnalyzePackageSafetyUseCase
import com.openstore.manager.domain.usecase.ReplaceAppPipelineUseCase
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

class AppContainer(private val application: Application) {

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()

    private val contentType = "application/json".toMediaType()

    private val gitHubApi: GitHubApiService = Retrofit.Builder()
        .baseUrl("https://api.github.com/")
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory(contentType))
        .build()
        .create(GitHubApiService::class.java)

    private val virusTotalApi: VirusTotalApiService = Retrofit.Builder()
        .baseUrl("https://www.virustotal.com/api/v3/")
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory(contentType))
        .build()
        .create(VirusTotalApiService::class.java)

    private val geminiApi: GeminiApiService = Retrofit.Builder()
        .baseUrl("https://generativelanguage.googleapis.com/")
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory(contentType))
        .build()
        .create(GeminiApiService::class.java)

    val shizukuManager = ShizukuManager(application)
    val preferencesRepository = PreferencesRepository(application, json)
    val secretKeyStorage: SecretKeyStorage = SecureKeyStore(application)

    val gitHubReleaseRepository = GitHubReleaseRepository(application, gitHubApi, okHttpClient)
    val virusTotalRepository = VirusTotalRepository(virusTotalApi)
    val geminiAdvisorRepository = GeminiAdvisorRepository(geminiApi)

    val deviceTelemetryRepository = DeviceTelemetryRepository(application, shizukuManager)
    val networkTelemetryRepository = NetworkTelemetryRepository(application, shizukuManager)

    val replaceAppPipelineUseCase = ReplaceAppPipelineUseCase(
        context = application,
        gitHubRepo = gitHubReleaseRepository,
        virusTotalRepo = virusTotalRepository,
        shizukuManager = shizukuManager,
        preferencesRepository = preferencesRepository,
        secretKeyStorage = secretKeyStorage
    )

    val analyzePackageSafetyUseCase = AnalyzePackageSafetyUseCase(
        geminiRepo = geminiAdvisorRepository,
        preferencesRepository = preferencesRepository,
        secretKeyStorage = secretKeyStorage
    )
}

class OpenStoreApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.shizukuManager.initialize()
    }

    override fun onTerminate() {
        container.shizukuManager.release()
        super.onTerminate()
    }
}
