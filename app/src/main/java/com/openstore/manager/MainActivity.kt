package com.openstore.manager

import android.app.role.RoleManager
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.openstore.manager.core.theme.OpenStoreTheme
import com.openstore.manager.data.local.AppPreferences
import com.openstore.manager.data.vpn.LocalDnsVpnService
import com.openstore.manager.ui.dashboard.DashboardViewModel
import com.openstore.manager.ui.navigation.OpenStoreNavHost
import com.openstore.manager.ui.netmanager.NetManagerViewModel
import com.openstore.manager.ui.openstore.OpenStoreViewModel
import com.openstore.manager.ui.settings.SettingsViewModel
import java.io.File

class MainActivity : ComponentActivity() {

    private lateinit var netManagerViewModel: NetManagerViewModel

    private val roleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { /* Role change handled by system RoleManager */ }

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            startLocalDnsVpnService()
            netManagerViewModel.onLocalVpnToggled(true, "Local DNS Shield VPN started.")
        } else {
            netManagerViewModel.onLocalVpnToggled(false, "VPN permission declined by user.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as OpenStoreApplication).container

        val dashboardViewModel = ViewModelProvider(
            this,
            DashboardViewModel.Factory(
                telemetryRepository = container.deviceTelemetryRepository,
                shizukuManager = container.shizukuManager
            )
        )[DashboardViewModel::class.java]

        val openStoreViewModel = ViewModelProvider(
            this,
            OpenStoreViewModel.Factory(
                context = applicationContext,
                gitHubRepo = container.gitHubReleaseRepository,
                shizukuManager = container.shizukuManager,
                preferencesRepository = container.preferencesRepository,
                replaceUseCase = container.replaceAppPipelineUseCase
            )
        )[OpenStoreViewModel::class.java]

        netManagerViewModel = ViewModelProvider(
            this,
            NetManagerViewModel.Factory(
                networkRepo = container.networkTelemetryRepository,
                shizukuManager = container.shizukuManager,
                preferencesRepository = container.preferencesRepository
            )
        )[NetManagerViewModel::class.java]

        val settingsViewModel = ViewModelProvider(
            this,
            SettingsViewModel.Factory(
                context = applicationContext,
                preferencesRepository = container.preferencesRepository,
                secretKeyStorage = container.secretKeyStorage,
                virusTotalRepo = container.virusTotalRepository,
                shizukuManager = container.shizukuManager,
                analyzePackageSafetyUseCase = container.analyzePackageSafetyUseCase
            )
        )[SettingsViewModel::class.java]

        setContent {
            val prefs by container.preferencesRepository.preferences
                .collectAsStateWithLifecycle(initialValue = AppPreferences())

            OpenStoreTheme(themeMode = prefs.themeMode) {
                OpenStoreNavHost(
                    dashboardViewModel = dashboardViewModel,
                    openStoreViewModel = openStoreViewModel,
                    netManagerViewModel = netManagerViewModel,
                    settingsViewModel = settingsViewModel,
                    onOpenShizukuGuide = ::openShizukuSetup,
                    onManualInstallApk = ::launchSystemApkInstaller,
                    onRequestRoleManually = ::requestDefaultRole,
                    onToggleLocalVpn = ::toggleLocalDnsVpn
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        (application as OpenStoreApplication).container.shizukuManager.refreshStatus()
    }

    private fun openShizukuSetup() {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/guide/setup/"))
        runCatching { startActivity(intent) }
    }

    private fun launchSystemApkInstaller(apkFile: File) {
        runCatching {
            val apkUri = FileProvider.getUriForFile(
                this,
                "${BuildConfig.APPLICATION_ID}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        }
    }

    private fun requestDefaultRole(roleName: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(roleName) && !roleManager.isRoleHeld(roleName)) {
                runCatching {
                    roleLauncher.launch(roleManager.createRequestRoleIntent(roleName))
                }
            }
        }
    }

    private fun toggleLocalDnsVpn(enable: Boolean) {
        if (!enable) {
            val stopIntent = Intent(this, LocalDnsVpnService::class.java).apply {
                action = LocalDnsVpnService.ACTION_STOP
            }
            startService(stopIntent)
            netManagerViewModel.onLocalVpnToggled(false, "Local DNS Shield VPN stopped.")
            return
        }

        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent != null) {
            vpnPermissionLauncher.launch(prepareIntent)
        } else {
            startLocalDnsVpnService()
            netManagerViewModel.onLocalVpnToggled(true, "Local DNS Shield VPN active.")
        }
    }

    private fun startLocalDnsVpnService() {
        val startIntent = Intent(this, LocalDnsVpnService::class.java).apply {
            action = LocalDnsVpnService.ACTION_START
        }
        startService(startIntent)
    }
}
