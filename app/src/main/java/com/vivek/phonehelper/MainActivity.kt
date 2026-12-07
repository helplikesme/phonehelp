package com.vivek.phonehelper

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.vivek.phonehelper.ui.PhoneHelperApp
import com.vivek.phonehelper.ui.PhoneHelperViewModel
import com.vivek.phonehelper.ui.theme.PhoneHelperTheme

class MainActivity : ComponentActivity() {

    private val viewModel: PhoneHelperViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PhoneHelperTheme {
                val state by viewModel.uiState.collectAsState()
                val deleteLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.StartIntentSenderForResult()
                ) { result ->
                    viewModel.onSystemDeleteConfirmed(result.resultCode == Activity.RESULT_OK)
                }

                LaunchedEffect(state.pendingDeleteSender) {
                    val sender = state.pendingDeleteSender ?: return@LaunchedEffect
                    deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
                }

                PhoneHelperApp(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshAll()
    }
}
