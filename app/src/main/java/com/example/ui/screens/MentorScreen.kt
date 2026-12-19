package com.example.ui.screens

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.validation.InputValidator
import com.example.domain.model.AuthUser
import com.example.domain.model.AvailabilitySlot
import com.example.domain.model.Category
import com.example.domain.model.ConnectionMode
import com.example.domain.model.GrantStatus
import com.example.domain.model.MentorApplicationRecord
import com.example.domain.model.MentorGrantRecord
import com.example.domain.model.Skill
import com.example.ui.components.ConnectionStatusBar
import com.example.ui.components.GrantStatusPill
import com.example.ui.components.NoteCallout
import com.example.ui.components.SkillgrahCard
import com.example.ui.components.SkillgrahPrimaryButton
import com.example.ui.components.SkillgrahSecondaryButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.BrandGold
import com.example.ui.theme.BrandPurple
import com.example.ui.theme.BrandPurpleSoft
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.MutedInk
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.WarmPaper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MentorScreen(
    currentUser: AuthUser?,
    categories: List<Category>,
    skills: List<Skill>,
    myApplications: List<MentorApplicationRecord>,
    myGrants: List<MentorGrantRecord>,
    myAvailability: List<AvailabilitySlot>,
    connectionMode: ConnectionMode,
    pendingOutboxCount: Int,
    isBusy: Boolean,
    onSubmitApplication: (
        name: String,
        email: String,
        phone: String,
        categoryName: String,
        skillTitle: String,
        level: String,
        experience: String,
        consent: Boolean
    ) -> Unit,
    onAddAvailability: (skillId: String, level: String, weekday: String, start: String, end: String, format: String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(currentUser?.displayName.orEmpty()) }
    var email by remember { mutableStateOf(currentUser?.email.orEmpty()) }
    var phone by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(categories.firstOrNull()?.name.orEmpty()) }
    var catMenuExpanded by remember { mutableStateOf(false) }
    var skillTitle by remember { mutableStateOf("") }
    var selectedLevel by remember { mutableStateOf("Beginner") }
    var experience by remember { mutableStateOf("") }
    var consent by remember { mutableStateOf(false) }
    var evidenceStatus by remember { mutableStateOf<String?>(null) }
    var evidenceIsError by remember { mutableStateOf(false) }

    // Zero-permission Android Photo Picker for portfolio/evidence selection
    val evidencePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri)
            var fileName = "selected_evidence"
            var sizeBytes = 0L
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) fileName = cursor.getString(nameIdx) ?: fileName
                    if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
                }
            }
            val validationError = InputValidator.validateEvidenceFile(mime, sizeBytes)
            if (validationError != null) {
                evidenceIsError = true
                evidenceStatus = validationError
            } else {
                evidenceIsError = false
                evidenceStatus = "Validated: $fileName (${sizeBytes / 1024} KB). Upload sends to Flask /evidence endpoint once connected."
            }
        }
    }

    // Availability inputs (strictly gated by active server-approved grants)
    val approvedGrants = remember(myGrants) { myGrants.filter { it.status == GrantStatus.APPROVED } }
    var avWeekday by remember { mutableStateOf("Saturday") }
    var avStart by remember { mutableStateOf("10:00") }
    var avEnd by remember { mutableStateOf("11:30") }
    var avFormat by remember { mutableStateOf("at_home") }
    var selectedGrantIdx by remember { mutableStateOf(0) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(WarmPaper),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Teach on SKILLGRAH", style = MaterialTheme.typography.displayMedium, color = DeepNavy)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "No formal degree is mandatory—anyone with demonstrated skill can apply. Approval is strictly human-reviewed for each exact subject and level.",
                style = MaterialTheme.typography.bodyMedium,
                color = MutedInk
            )
            Spacer(modifier = Modifier.height(10.dp))
            ConnectionStatusBar(
                mode = connectionMode,
                pendingOutboxCount = pendingOutboxCount,
                onOpenSettings = onOpenSettings
            )
        }

        // Clear example of strict subject + level scoping principle
        item {
            NoteCallout(
                text = "Subject + Level rule: Approval for Python — Beginner does NOT approve Python — Intermediate or Graphic Design — Beginner. Every subject and level requires its own application and manual interview.",
                accentColor = BrandPurple
            )
        }

        // My server-verified subject+level grants
        item {
            SkillgrahCard {
                Text("My Subject + Level Grants", style = MaterialTheme.typography.titleLarge, color = DeepNavy)
                Spacer(modifier = Modifier.height(6.dp))
                if (myGrants.isEmpty()) {
                    Text(
                        if (connectionMode == ConnectionMode.CONNECTED_LIVE && currentUser != null)
                            "No server-recorded grants for your account yet."
                        else
                            "Sign in against the live Flask server to inspect verified grants. Local mode never issues approvals.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedInk
                    )
                } else {
                    myGrants.forEach { grant ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${grant.skillTitle} — ${grant.level}", style = MaterialTheme.typography.titleSmall, color = DeepNavy)
                                if (grant.rationale.isNotBlank()) {
                                    Text("Reason: ${grant.rationale}", style = MaterialTheme.typography.bodySmall, color = MutedInk)
                                }
                            }
                            GrantStatusPill(grant.status)
                        }
                    }
                }
            }
        }

        // Application & interview status timeline
        if (myApplications.isNotEmpty()) {
            item {
                Text("Applications & Interviews", style = MaterialTheme.typography.headlineMedium, color = DeepNavy)
            }
            items(myApplications, key = { it.id }) { app ->
                SkillgrahCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${app.skillTitle} — ${app.level}", style = MaterialTheme.typography.titleMedium, color = DeepNavy)
                            Text("Updated ${app.updatedAt}", style = MaterialTheme.typography.bodySmall, color = MutedInk)
                        }
                        GrantStatusPill(app.status)
                    }
                    app.interviewScheduledAt?.let {
                        Spacer(modifier = Modifier.height(6.dp))
                        StatusPill("Interview: $it", BrandPurpleSoft, BrandPurple)
                    }
                    app.decisionRationale?.let {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Reviewer rationale: $it", style = MaterialTheme.typography.bodySmall, color = DeepNavy)
                    }
                }
            }
        }

        // Availability manager — strictly gated on active approved (skill, level) grant
        item {
            SkillgrahCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (approvedGrants.isEmpty()) {
                        Icon(Icons.Outlined.Lock, contentDescription = "Locked", tint = StatusWarning)
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text("Availability Slots", style = MaterialTheme.typography.titleLarge, color = DeepNavy)
                }
                Spacer(modifier = Modifier.height(6.dp))
                if (approvedGrants.isEmpty() || connectionMode != ConnectionMode.CONNECTED_LIVE) {
                    Text(
                        "Locked: You can publish availability only for a subject and level with an active server-approved grant from Flask.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusWarning
                    )
                } else {
                    val safeIdx = selectedGrantIdx.coerceIn(0, approvedGrants.lastIndex)
                    val chosenGrant = approvedGrants[safeIdx]
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        approvedGrants.forEachIndexed { idx, g ->
                            FilterChip(
                                selected = idx == safeIdx,
                                onClick = { selectedGrantIdx = idx },
                                label = { Text("${g.skillTitle} (${g.level})") }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(value = avWeekday, onValueChange = { avWeekday = it }, label = { Text("Weekday") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = avStart, onValueChange = { avStart = it }, label = { Text("Start") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = avEnd, onValueChange = { avEnd = it }, label = { Text("End") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("at_home", "trainer_location", "online").forEach { fmt ->
                            FilterChip(selected = avFormat == fmt, onClick = { avFormat = fmt }, label = { Text(fmt.replace('_', ' ')) })
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    SkillgrahPrimaryButton(
                        text = "Add Slot for ${chosenGrant.level}",
                        enabled = !isBusy,
                        onClick = { onAddAvailability(chosenGrant.skillId, chosenGrant.level, avWeekday, avStart, avEnd, avFormat) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (myAvailability.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    myAvailability.forEach { slot ->
                        Text("${slot.skillTitle} (${slot.level}) · ${slot.weekdayLabel} ${slot.startTime}–${slot.endTime} · ${slot.format}", style = MaterialTheme.typography.bodySmall, color = DeepNavy)
                    }
                }
            }
        }

        // Apply separately for one exact (skill, level)
        item {
            SkillgrahCard {
                Text("Apply to teach a skill & level", style = MaterialTheme.typography.headlineMedium, color = DeepNavy)
                Text(
                    "Each application covers one exact subject and level. Reviewed manually by an administrator.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedInk
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Indian mobile number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                ExposedDropdownMenuBox(
                    expanded = catMenuExpanded,
                    onExpandedChange = { catMenuExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedCategory.ifBlank { categories.firstOrNull()?.name.orEmpty() },
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(catMenuExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = catMenuExpanded,
                        onDismissRequest = { catMenuExpanded = false }
                    ) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.name) },
                                onClick = {
                                    selectedCategory = cat.name
                                    catMenuExpanded = false
                                }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = skillTitle,
                    onValueChange = { skillTitle = it },
                    label = { Text("Exact skill you want to teach") },
                    placeholder = { Text("e.g. Introduction to Python") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("mentor_skill_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text("Requested level", style = MaterialTheme.typography.labelMedium, color = MutedInk)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Beginner", "Intermediate", "Advanced").forEach { lvl ->
                        FilterChip(
                            selected = selectedLevel == lvl,
                            onClick = { selectedLevel = lvl },
                            label = { Text(lvl) },
                            modifier = Modifier.testTag("mentor_level_chip_$lvl")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = experience,
                    onValueChange = { experience = it },
                    label = { Text("Demonstrated experience & examples") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                SkillgrahSecondaryButton(
                    text = "Attach portfolio image (Photo Picker)",
                    onClick = {
                        evidencePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                evidenceStatus?.let {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.AttachFile, contentDescription = null, tint = if (evidenceIsError) StatusDanger else StatusSuccess)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(it, style = MaterialTheme.typography.bodySmall, color = if (evidenceIsError) StatusDanger else StatusSuccess)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    Checkbox(checked = consent, onCheckedChange = { consent = it })
                    Text(
                        "I confirm my details are accurate and understand approval is manual and never automatic.",
                        style = MaterialTheme.typography.bodySmall,
                        color = DeepNavy
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                SkillgrahPrimaryButton(
                    text = "Submit Application to Flask",
                    useGold = true,
                    enabled = !isBusy && connectionMode == ConnectionMode.CONNECTED_LIVE,
                    onClick = {
                        val catName = selectedCategory.ifBlank { categories.firstOrNull()?.name.orEmpty() }
                        onSubmitApplication(name, email, phone, catName, skillTitle, selectedLevel, experience, consent)
                    },
                    modifier = Modifier.fillMaxWidth().testTag("mentor_submit_button")
                )
                if (connectionMode != ConnectionMode.CONNECTED_LIVE) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Connect to the live Flask server to submit an application for human review.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusWarning
                    )
                }
            }
        }

        // Disabled Earnings card (honest product state)
        item {
            SkillgrahCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Payments, contentDescription = null, tint = MutedInk)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Mentor Earnings", style = MaterialTheme.typography.titleLarge, color = DeepNavy)
                    }
                    StatusPill("Disabled", StatusSuccessBg.copy(alpha = 0f), MutedInk)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Payouts and earnings remain disabled until SKILLGRAH payment gateway rules and pricing are formally configured.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedInk
                )
            }
        }
    }
}
