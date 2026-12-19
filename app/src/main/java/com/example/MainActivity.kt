package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.AppContainer
import com.example.ui.SkillgrahViewModel
import com.example.ui.navigation.SkillgrahApp
import com.example.ui.theme.SkillgrahTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = AppContainer(applicationContext)
        setContent {
            SkillgrahTheme {
                val vm: SkillgrahViewModel = viewModel(
                    factory = SkillgrahViewModel.Factory(container)
                )
                SkillgrahApp(viewModel = vm)
            }
        }
    }
}
