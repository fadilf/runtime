package com.fadileledath.runtimeinsights

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.fadileledath.runtimeinsights.ui.RuntimeInsightsApp

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels { MainViewModel.Factory(this) }
    private val exportDocument = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let(viewModel::exportTo)
    }
    private val importDocument = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::importFrom)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        UsageCollectionWorker.schedule(this)
        setContent {
            RuntimeInsightsApp(viewModel,
                openUsageAccess = { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
                createExport = { exportDocument.launch("runtime-usage-${java.time.LocalDate.now()}.json") },
                chooseImport = { importDocument.launch(arrayOf("application/json", "text/json")) },
            )
        }
    }
    override fun onResume() { super.onResume(); viewModel.refresh() }
}
