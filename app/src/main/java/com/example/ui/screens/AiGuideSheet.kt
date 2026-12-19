package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.firebase.AiUiState
import com.example.domain.model.Skill
import com.example.ui.AiPlanUiState
import com.example.ui.components.NoteCallout
import com.example.ui.components.SkillgrahCard
import com.example.ui.components.SkillgrahEmblemBadge
import com.example.ui.components.SkillgrahPrimaryButton
import com.example.ui.components.SkillgrahSecondaryButton
import com.example.ui.theme.BrandPurple
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.MutedInk
import com.example.ui.theme.SoftSurface
import com.example.ui.theme.StatusDanger

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiGuideSheet(
    skills: List<Skill>,
    guidanceState: AiUiState,
    planState: AiPlanUiState,
    onAskGuide: (String) -> Unit,
    onBuildPlan: (String) -> Unit,
    onOpenSkill: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var prompt by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SoftSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SkillgrahEmblemBadge(size = 38.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = BrandPurple,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "SKILLGRAH Learning Guide",
                            style = MaterialTheme.typography.titleLarge,
                            color = DeepNavy
                        )
                    }
                    Text(
                        "Powered by Firebase AI Logic (Gemini)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedInk
                    )
                }
                TextButton(onClick = onDismiss) { Text("Close") }
            }

            NoteCallout(
                text = "Ask for skill suggestions or a 1-week starter plan. Guidance never invents mentor ratings, reviews, or background checks.",
                accentColor = BrandPurple
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = false,
                    onClick = { prompt = "I want to learn practical coding from scratch at home." },
                    label = { Text("First coding steps") }
                )
                FilterChip(
                    selected = false,
                    onClick = { prompt = "Suggest beginner skills for home cooking and budgeting." },
                    label = { Text("Life & money skills") }
                )
            }

            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("What would you like to learn or teach?") },
                placeholder = { Text("e.g., I have 30 minutes a day to learn Python basics") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth().testTag("ai_prompt_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SkillgrahPrimaryButton(
                    text = "Ask Guide",
                    onClick = { onAskGuide(prompt) },
                    enabled = guidanceState !is AiUiState.Loading,
                    modifier = Modifier.weight(1f).testTag("ai_ask_button")
                )
                SkillgrahSecondaryButton(
                    text = "1-Week Plan",
                    onClick = { onBuildPlan(prompt) },
                    enabled = planState !is AiPlanUiState.Loading,
                    modifier = Modifier.weight(1f).testTag("ai_plan_button")
                )
            }

            when (guidanceState) {
                is AiUiState.Idle -> Unit
                is AiUiState.Loading -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = BrandPurple, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Thinking with Gemini...", style = MaterialTheme.typography.bodyMedium, color = MutedInk)
                    }
                }
                is AiUiState.Streaming -> {
                    SkillgrahCard {
                        Text(guidanceState.text, style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
                    }
                }
                is AiUiState.Success -> {
                    SkillgrahCard {
                        Text("Guide reply", style = MaterialTheme.typography.labelLarge, color = BrandPurple)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(guidanceState.text, style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
                    }
                }
                is AiUiState.Error -> {
                    NoteCallout(text = guidanceState.message, accentColor = StatusDanger)
                }
            }

            when (planState) {
                is AiPlanUiState.Idle -> Unit
                is AiPlanUiState.Loading -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = BrandPurple, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Building structured weekly plan...", style = MaterialTheme.typography.bodyMedium, color = MutedInk)
                    }
                }
                is AiPlanUiState.Success -> {
                    val plan = planState.plan
                    SkillgrahCard {
                        Text(plan.headline, style = MaterialTheme.typography.titleMedium, color = DeepNavy)
                        if (plan.starterSteps.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            plan.starterSteps.forEachIndexed { idx, step ->
                                Text("${idx + 1}. $step", style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
                            }
                        }
                        if (plan.recommendedSkillIds.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Recommended from catalogue", style = MaterialTheme.typography.labelMedium, color = MutedInk)
                            Spacer(modifier = Modifier.height(4.dp))
                            plan.recommendedSkillIds.forEach { id ->
                                val match = skills.firstOrNull { it.id == id }
                                if (match != null) {
                                    TextButton(onClick = {
                                        onDismiss()
                                        onOpenSkill(match.id)
                                    }) {
                                        Text("${match.title} (${match.level})")
                                    }
                                }
                            }
                        }
                    }
                }
                is AiPlanUiState.Error -> {
                    NoteCallout(text = planState.message, accentColor = StatusDanger)
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}
