/* While this template provides a good starting point for using Wear Compose, you can always
 * take a look at https://github.com/android/wear-os-samples/tree/main/ComposeStarter to find the
 * most up to date changes to the libraries and their usages.
 */

package com.example.application1.presentation

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.tooling.preview.devices.WearDevices
import com.example.application1.R
import com.example.application1.presentation.theme.Application1Theme
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CompactChip
import com.example.application1.HeartRateService

class MainActivity : ComponentActivity() {

    companion object {
        private const val TAG = "MainActivity"
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        Log.d(TAG, "Permission result: $allGranted")
        if (!allGranted) {
            val deniedPermissions = permissions.filter { !it.value }.keys
            Log.d(TAG, "Denied permissions: $deniedPermissions")
        }
    }

    private fun requestPermissions() {
        val missingPermissions = PermissionHelper.getMissingPermissions(this)
        if (missingPermissions.isNotEmpty()) {
            Log.d(TAG, "Requesting permissions: ${missingPermissions.joinToString()}")
            permissionLauncher.launch(missingPermissions)
        } else {
            Log.d(TAG, "All permissions already granted")
        }
    }

    private fun startHeartRateService() {
        Log.d(TAG, "Starting HeartRateService")
        val intent = Intent(this, HeartRateService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private fun stopHeartRateService() {
        Log.d(TAG, "Stopping HeartRateService")
        val intent = Intent(this, HeartRateService::class.java)
        stopService(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()

        super.onCreate(savedInstanceState)

        setTheme(android.R.style.Theme_DeviceDefault)

        setContent {
            val serviceRunning = remember { mutableStateOf(false) }
            val permissionGranted = remember { mutableStateOf(PermissionHelper.hasAllPermissions(this@MainActivity)) }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .padding(12.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Heart Rate Monitor",
                    fontSize = 16.sp,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                )

                // 권한 요청 버튼
                CompactChip(
                    onClick = {
                        requestPermissions()
                        permissionGranted.value = true
                    },
                    label = {
                        Text(
                            text = "Request Permissions",
                            fontSize = 12.sp
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    colors = ChipDefaults.primaryChipColors()
                )

                Spacer(modifier = Modifier.height(8.dp))

                // 서비스 시작/중지 버튼
                CompactChip(
                    onClick = {
                        if (serviceRunning.value) {
                            stopHeartRateService()
                            serviceRunning.value = false
                        } else {
                            if (permissionGranted.value) {
                                startHeartRateService()
                                serviceRunning.value = true
                            } else {
                                Log.d(TAG, "Permissions not granted")
                            }
                        }
                    },
                    label = {
                        Text(
                            text = if (serviceRunning.value) "Stop" else "Start",
                            fontSize = 12.sp
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = if (serviceRunning.value) {
                        ChipDefaults.secondaryChipColors()
                    } else {
                        ChipDefaults.primaryChipColors()
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Status: ${if (serviceRunning.value) "Running" else "Stopped"}",
                    fontSize = 10.sp,
                    color = if (serviceRunning.value) Color.Green else Color.Red,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}