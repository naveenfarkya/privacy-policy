package com.example

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.example.data.remote.configureAppCheck
import com.example.domain.LibraryReferralManager
import com.example.ui.StudySpaceApp
import com.example.ui.theme.StudySpaceTheme
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability

class MainActivity : ComponentActivity() {

    private var appUpdateManager: AppUpdateManager? = null

    private val inAppUpdateLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode != RESULT_OK) {
            Log.d(TAG, "In-app update flow ended with resultCode=${result.resultCode}")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        LibraryReferralManager.captureFromIntent(this, intent)
        LibraryReferralManager.fetchPlayInstallReferrerIfNeeded(this)
        checkForPlayStoreInAppUpdate()
        enableEdgeToEdge()
        setContent {
            StudySpaceTheme {
                StudySpaceApp()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeStalledInAppUpdateIfNeeded()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        LibraryReferralManager.captureFromIntent(this, intent)
    }

    private fun checkForPlayStoreInAppUpdate() {
        runCatching {
            val manager = AppUpdateManagerFactory.create(this)
            appUpdateManager = manager
            manager.appUpdateInfo.addOnSuccessListener { info ->
                if (info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE) {
                    val updateType = when {
                        info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
                        info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> AppUpdateType.FLEXIBLE
                        else -> null
                    }
                    if (updateType != null) {
                        runCatching {
                            manager.startUpdateFlowForResult(
                                info,
                                inAppUpdateLauncher,
                                AppUpdateOptions.newBuilder(updateType).build()
                            )
                        }
                    }
                }
            }.addOnFailureListener { err ->
                // Expected on local emulators or sideloaded builds not installed from Play Store
                Log.d(TAG, "Play In-App Update check skipped: ${err.localizedMessage}")
            }
        }
    }

    private fun resumeStalledInAppUpdateIfNeeded() {
        val manager = appUpdateManager ?: return
        runCatching {
            manager.appUpdateInfo.addOnSuccessListener { info ->
                if (info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS) {
                    runCatching {
                        manager.startUpdateFlowForResult(
                            info,
                            inAppUpdateLauncher,
                            AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build()
                        )
                    }
                }
            }.addOnFailureListener { err ->
                Log.d(TAG, "Play In-App Update resume skipped: ${err.localizedMessage}")
            }
        }
    }

    companion object {
        private const val TAG = "MainActivity"
    }
}
