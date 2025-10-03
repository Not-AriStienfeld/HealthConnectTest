package com.example.healthconnecttest

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BloodGlucoseRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.example.healthconnecttest.ui.theme.HealthConnectTestTheme
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.temporal.ChronoUnit

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HealthConnectTestTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    BloodGlucoseScreen(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
fun BloodGlucoseScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var bloodGlucoseData by remember { mutableStateOf<List<BloodGlucoseRecord>>(emptyList()) }
    var availability by remember { mutableStateOf("Checking...") }

    // The set of permissions required for this screen
    val permissions = setOf(HealthPermission.getReadPermission(BloodGlucoseRecord::class))

    // Create the HealthConnectClient
    val healthConnectClient = remember { HealthConnectClient.getOrCreate(context) }

    val requestPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { grantedPermissions ->
        if (grantedPermissions.containsAll(permissions)) {
            availability = "Permissions Granted. Ready to fetch data."
        } else {
            availability = "Permissions Denied."
        }
    }

    // Check for Health Connect availability when the screen is first composed
    LaunchedEffect(Unit) {
        val availabilityStatus = HealthConnectClient.getSdkStatus(context)
        availability = if (availabilityStatus == HealthConnectClient.SDK_UNAVAILABLE) {
            "Health Connect is not available on this device."
        } else if (availabilityStatus == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED) {
            "Health Connect is not installed or needs an update."
        } else {
            "Health Connect is available."
        }
    }

    fun fetchBloodGlucoseData() {
        coroutineScope.launch {
            try {
                val now = Instant.now()
                // Data from the last 7 days
                val aWeekAgo = now.minus(7, ChronoUnit.DAYS)
                val response = healthConnectClient.readRecords(
                    ReadRecordsRequest(
                        BloodGlucoseRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(aWeekAgo, now)
                    )
                )
                bloodGlucoseData = response.records
            } catch (e: Exception) {
                availability = "Error fetching data: ${e.message}"
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = "Health Connect Status: $availability", style = MaterialTheme.typography.bodyLarge)

        Button(
            onClick = {
                coroutineScope.launch {
                    val granted = healthConnectClient.permissionController.getGrantedPermissions()
                    if (granted.containsAll(permissions)) {
                        fetchBloodGlucoseData()
                    } else {
                        requestPermissionLauncher.launch(permissions)
                    }
                }
            },
            modifier = Modifier.padding(top = 16.dp)
        ) {
            Text("Fetch Blood Glucose Data")
        }

        if (bloodGlucoseData.isNotEmpty()) {
            Text("Last 5 Blood Glucose Readings:", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp))
            bloodGlucoseData.take(5).forEach { record ->
                Text(
                    // FIX 2: Use .inMilligramsPerDeciliter instead of .value
                    text = "Value: ${record.level.inMilligramsPerDeciliter} mg/dL at ${record.time}",
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        } else {
            Text("No data to display. Press the button to fetch.", modifier = Modifier.padding(top = 16.dp))
        }
    }
}
