package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.AppContainer
import com.example.core.firebase.configureAppCheck
import com.example.ui.SkillgrahAiViewModel
import com.example.ui.SkillgrahViewModel
import com.example.ui.navigation.SkillgrahApp
import com.example.ui.theme.SkillgrahTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must run before setContent, ViewModels, or any Firebase operation.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        val container = AppContainer(applicationContext)
        setContent {
            SkillgrahTheme {
                val vm: SkillgrahViewModel = viewModel(
                    factory = SkillgrahViewModel.Factory(container)
                )
                val aiVm: SkillgrahAiViewModel = viewModel(
                    factory = SkillgrahAiViewModel.Factory(container.aiService)
                )
                SkillgrahApp(
                    viewModel = vm,
                    aiViewModel = aiVm,
                    firestoreRepo = container.firestoreRepo
                )
            }
        }
    }
}
