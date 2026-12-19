package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.database.SavedMentorRefEntity
import com.example.core.firebase.FsUserProfile
import com.example.core.firebase.GoogleSignInButton
import com.example.domain.model.AuthUser
import com.example.domain.model.ConnectionMode
import com.example.domain.model.NotificationItem
import com.example.domain.model.PendingOutboxItem
import com.example.domain.model.UserRole
import com.example.ui.CloudUiState
import com.example.ui.components.ConnectionStatusBar
import com.example.ui.components.NoteCallout
import com.example.ui.components.SkillgrahCard
import com.example.ui.components.SkillgrahEmblemBadge
import com.example.ui.components.SkillgrahPrimaryButton
import com.example.ui.components.SkillgrahSecondaryButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.BrandGoldSoft
import com.example.ui.theme.BrandPurple
import com.example.ui.theme.BrandPurpleSoft
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.MutedInk
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.WarmPaper
import com.google.firebase.auth.FirebaseUser

@Composable
fun ProfileAndAuthScreen(
    currentUser: AuthUser?,
    firebaseUser: FirebaseUser?,
    cloudProfileState: CloudUiState<FsUserProfile?>?,
    cloudErrorMessage: String?,
    connectionMode: ConnectionMode,
    pendingOutbox: List<PendingOutboxItem>,
    savedMentors: List<SavedMentorRefEntity>,
    notifications: List<NotificationItem>,
    serverUrlInput: String,
    isBusy: Boolean,
    onGoogleAuthSuccess: () -> Unit,
    onGoogleAuthError: (String) -> Unit,
    onGoogleSignOut: () -> Unit,
    onLogin: (email: String, password: String) -> Unit,
    onRegister: (email: String, password: String, name: String, role: UserRole, isMinor: Boolean) -> Unit,
    onLogout: () -> Unit,
    onRequestPasswordReset: (email: String) -> Unit,
    onRequestEmailVerification: () -> Unit,
    onSubmitGuardianConsent: (name: String, contact: String, scope: String, confirmed: Boolean) -> Unit,
    onSubmitContact: (name: String, email: String, message: String) -> Unit,
    onSubmitSafetyReport: (category: String, targetType: String, targetLabel: String, desc: String) -> Unit,
    onSaveServerUrl: (String) -> Unit,
    onFlushOutbox: () -> Unit,
    onDiscardOutbox: (Long) -> Unit,
    onOpenAdminConsole: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Login, 1=Register, 2=Reset
    var loginEmail by remember { mutableStateOf("") }
    var loginPass by remember { mutableStateOf("") }
    var regName by remember { mutableStateOf("") }
    var regEmail by remember { mutableStateOf("") }
    var regPass by remember { mutableStateOf("") }
    // Strictly Learner or Mentor ONLY — never Admin
    var regRole by remember { mutableStateOf(UserRole.LEARNER) }
    var regIsMinor by remember { mutableStateOf(false) }
    var resetEmail by remember { mutableStateOf("") }

    // Guardian consent state
    var gName by remember { mutableStateOf("") }
    var gContact by remember { mutableStateOf("") }
    var gScope by remember { mutableStateOf("Supervised learning sessions and platform enquiries") }
    var gConfirmed by remember { mutableStateOf(false) }

    // Contact & Support state
    var cName by remember { mutableStateOf(currentUser?.displayName ?: firebaseUser?.displayName.orEmpty()) }
    var cEmail by remember { mutableStateOf(currentUser?.email ?: firebaseUser?.email.orEmpty()) }
    var cMsg by remember { mutableStateOf("") }

    // Safety Report state
    var sCategory by remember { mutableStateOf("Conduct or safety") }
    var sTarget by remember { mutableStateOf("") }
    var sDesc by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(WarmPaper),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SkillgrahEmblemBadge(size = 42.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        currentUser?.displayName ?: firebaseUser?.displayName ?: "Account & Safety",
                        style = MaterialTheme.typography.headlineMedium,
                        color = DeepNavy
                    )
                    Text(
                        when {
                            currentUser != null -> "${currentUser.role.displayLabel} · ${currentUser.email}"
                            firebaseUser != null -> "Google Cloud · ${firebaseUser.email.orEmpty()}"
                            else -> "Google cloud sign-in, Flask sync & guardian safety"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedInk
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            ConnectionStatusBar(
                mode = connectionMode,
                pendingOutboxCount = pendingOutbox.size,
                onOpenSettings = onOpenSettings
            )
        }

        // Firebase Cloud Account (Google Sign-In via Credential Manager)
        item {
            SkillgrahCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.CloudDone, contentDescription = null, tint = BrandPurple)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Cloud Account (Firebase)", style = MaterialTheme.typography.titleLarge, color = DeepNavy)
                }
                Spacer(modifier = Modifier.height(6.dp))
                if (firebaseUser == null) {
                    Text(
                        "Sign in with Google to sync saved mentors, enquiries, mentor applications, and safety reports securely with Cloud Firestore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedInk
                    )
                    if (!cloudErrorMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        NoteCallout(text = cloudErrorMessage, accentColor = StatusDanger)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    GoogleSignInButton(
                        onAuthSuccess = onGoogleAuthSuccess,
                        onAuthError = onGoogleAuthError,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill("Google signed in", StatusSuccessBg, StatusSuccess)
                        val roleText = (cloudProfileState as? CloudUiState.Success)?.data?.role
                        if (!roleText.isNullOrBlank()) {
                            StatusPill(roleText.replaceFirstChar(Char::uppercase), BrandPurpleSoft, BrandPurple)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "${firebaseUser.displayName ?: "Member"} · ${firebaseUser.email.orEmpty()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = DeepNavy
                    )
                    if (cloudProfileState is CloudUiState.Error) {
                        Spacer(modifier = Modifier.height(6.dp))
                        NoteCallout(text = cloudProfileState.message, accentColor = StatusDanger)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    SkillgrahSecondaryButton(
                        text = "Sign out of Google",
                        onClick = onGoogleSignOut,
                        modifier = Modifier.fillMaxWidth().testTag("google_sign_out_button")
                    )
                }
            }
        }

        if (currentUser == null) {
            item {
                SkillgrahCard {
                    TabRow(selectedTabIndex = selectedTab) {
                        Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Sign in") })
                        Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Register") })
                        Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Reset") })
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    if (connectionMode != ConnectionMode.CONNECTED_LIVE) {
                        NoteCallout(
                            text = "Sign-in and registration require a connected SKILLGRAH Flask server. No local passwords, fake accounts, or hardcoded admin logins exist in this app.",
                            accentColor = StatusWarning
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                    when (selectedTab) {
                        0 -> {
                            OutlinedTextField(
                                value = loginEmail,
                                onValueChange = { loginEmail = it },
                                label = { Text("Email") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("login_email_input")
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = loginPass,
                                onValueChange = { loginPass = it },
                                label = { Text("Password") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth().testTag("login_password_input")
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            SkillgrahPrimaryButton(
                                text = "Sign in via Flask",
                                enabled = !isBusy && connectionMode == ConnectionMode.CONNECTED_LIVE,
                                onClick = { onLogin(loginEmail, loginPass) },
                                modifier = Modifier.fillMaxWidth().testTag("login_submit_button")
                            )
                        }
                        1 -> {
                            Text("Account type (Admin cannot self-register)", style = MaterialTheme.typography.labelMedium, color = MutedInk)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = regRole == UserRole.LEARNER,
                                    onClick = { regRole = UserRole.LEARNER },
                                    label = { Text("Learner") },
                                    modifier = Modifier.testTag("role_chip_learner")
                                )
                                FilterChip(
                                    selected = regRole == UserRole.MENTOR,
                                    onClick = { regRole = UserRole.MENTOR },
                                    label = { Text("Mentor Applicant") },
                                    modifier = Modifier.testTag("role_chip_mentor")
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(value = regName, onValueChange = { regName = it }, label = { Text("Full name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(value = regEmail, onValueChange = { regEmail = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = regPass,
                                onValueChange = { regPass = it },
                                label = { Text("Password (min 12 characters)") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (regRole == UserRole.LEARNER) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = regIsMinor, onCheckedChange = { regIsMinor = it })
                                    Text("Learner is under 18 (requires guardian consent; contact stays private)", style = MaterialTheme.typography.bodySmall, color = DeepNavy)
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            SkillgrahPrimaryButton(
                                text = "Create Account on Flask",
                                enabled = !isBusy && connectionMode == ConnectionMode.CONNECTED_LIVE,
                                onClick = { onRegister(regEmail, regPass, regName, regRole, regIsMinor) },
                                modifier = Modifier.fillMaxWidth().testTag("register_submit_button")
                            )
                        }
                        else -> {
                            OutlinedTextField(value = resetEmail, onValueChange = { resetEmail = it }, label = { Text("Registered email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Spacer(modifier = Modifier.height(10.dp))
                            SkillgrahSecondaryButton(
                                text = "Request password reset",
                                enabled = !isBusy && connectionMode == ConnectionMode.CONNECTED_LIVE,
                                onClick = { onRequestPasswordReset(resetEmail) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        } else {
            // Signed-in account overview
            item {
                SkillgrahCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(currentUser.role.displayLabel, BrandPurpleSoft, BrandPurple)
                        StatusPill(
                            if (currentUser.emailVerified) "Email verified" else "Email unverified",
                            if (currentUser.emailVerified) StatusSuccessBg else StatusWarningBg,
                            if (currentUser.emailVerified) StatusSuccess else StatusWarning
                        )
                    }
                    if (currentUser.isMinor) {
                        Spacer(modifier = Modifier.height(8.dp))
                        StatusPill(
                            if (currentUser.guardianConsentVerified) "Minor · Guardian consent recorded" else "Minor · Guardian consent needed",
                            if (currentUser.guardianConsentVerified) StatusSuccessBg else StatusDangerBg,
                            if (currentUser.guardianConsentVerified) StatusSuccess else StatusDanger
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!currentUser.emailVerified) {
                            SkillgrahSecondaryButton("Verify email", onClick = onRequestEmailVerification, enabled = !isBusy)
                        }
                        SkillgrahPrimaryButton("Log out", onClick = onLogout, enabled = !isBusy, modifier = Modifier.testTag("logout_button"))
                    }
                    if (currentUser.role == UserRole.ADMIN) {
                        Spacer(modifier = Modifier.height(12.dp))
                        SkillgrahPrimaryButton(
                            text = "Open Admin Console",
                            useGold = true,
                            onClick = onOpenAdminConsole,
                            modifier = Modifier.fillMaxWidth().testTag("open_admin_console_button")
                        )
                    }
                }
            }

            // Notifications inbox
            item {
                SkillgrahCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Notifications, contentDescription = null, tint = BrandPurple)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Notifications", style = MaterialTheme.typography.titleLarge, color = DeepNavy)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    if (notifications.isEmpty()) {
                        Text("No notifications from Flask yet.", style = MaterialTheme.typography.bodySmall, color = MutedInk)
                    } else {
                        notifications.forEach { n ->
                            Text(n.title, style = MaterialTheme.typography.titleSmall, color = DeepNavy)
                            Text("${n.message} · ${n.createdAt}", style = MaterialTheme.typography.bodySmall, color = MutedInk)
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }
            }
        }

        // Guardian consent card (always visible for transparency & minor safety)
        item {
            SkillgrahCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Security, contentDescription = null, tint = BrandPurple)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Guardian Consent & Minor Safety", style = MaterialTheme.typography.titleLarge, color = DeepNavy)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Minors' phone numbers, emails, and exact addresses are never exposed publicly. Consent records require live Flask acknowledgement and legal policy review.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedInk
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(value = gName, onValueChange = { gName = it }, label = { Text("Parent / Guardian full name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = gContact, onValueChange = { gContact = it }, label = { Text("Guardian email or Indian mobile") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = gScope, onValueChange = { gScope = it }, label = { Text("Consent scope") }, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = gConfirmed, onCheckedChange = { gConfirmed = it })
                    Text("I am the legal parent/guardian and consent to supervised participation.", style = MaterialTheme.typography.bodySmall, color = DeepNavy)
                }
                SkillgrahSecondaryButton(
                    text = "Submit Guardian Consent",
                    enabled = !isBusy && currentUser != null && connectionMode == ConnectionMode.CONNECTED_LIVE,
                    onClick = { onSubmitGuardianConsent(gName, gContact, gScope, gConfirmed) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Pending Outbox Queue (strictly labelled Pending Sync)
        item {
            SkillgrahCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pending Outbox (${pendingOutbox.size})", style = MaterialTheme.typography.titleLarge, color = DeepNavy)
                    IconButton(onClick = onFlushOutbox, enabled = !isBusy && pendingOutbox.isNotEmpty()) {
                        Icon(Icons.Outlined.Sync, contentDescription = "Retry sync", tint = BrandPurple)
                    }
                }
                if (pendingOutbox.isEmpty()) {
                    Text("No queued offline drafts.", style = MaterialTheme.typography.bodySmall, color = MutedInk)
                } else {
                    pendingOutbox.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                StatusPill("Pending sync", BrandGoldSoft, DeepNavy)
                                Text(item.summary, style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
                                item.lastError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = StatusDanger) }
                            }
                            IconButton(onClick = { onDiscardOutbox(item.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Discard draft", tint = StatusDanger)
                            }
                        }
                    }
                }
            }
        }

        // Saved mentors (local bookmark references only)
        if (savedMentors.isNotEmpty()) {
            item {
                SkillgrahCard {
                    Text("Saved Mentors (Bookmarks)", style = MaterialTheme.typography.titleLarge, color = DeepNavy)
                    Spacer(modifier = Modifier.height(6.dp))
                    savedMentors.forEach { m ->
                        Text("${m.displayName} · ${m.city}", style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
                    }
                }
            }
        }

        // Safety & Incident Reporting
        item {
            SkillgrahCard {
                Text("Report a Safety or Policy Concern", style = MaterialTheme.typography.titleLarge, color = DeepNavy)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Conduct or safety", "Unapproved teaching", "Privacy").forEach { cat ->
                        FilterChip(selected = sCategory == cat, onClick = { sCategory = cat }, label = { Text(cat) })
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = sTarget, onValueChange = { sTarget = it }, label = { Text("Person, skill, or booking ref") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = sDesc, onValueChange = { sDesc = it }, label = { Text("What happened? (min 10 chars)") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(10.dp))
                SkillgrahPrimaryButton(
                    text = if (connectionMode == ConnectionMode.CONNECTED_LIVE) "Submit Report to Team" else "Queue Safety Report Draft",
                    enabled = !isBusy,
                    onClick = {
                        onSubmitSafetyReport(sCategory, "general", sTarget, sDesc)
                        sDesc = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Contact & Support
        item {
            SkillgrahCard {
                Text("Contact & Support", style = MaterialTheme.typography.titleLarge, color = DeepNavy)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = cName, onValueChange = { cName = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = cEmail, onValueChange = { cEmail = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = cMsg, onValueChange = { cMsg = it }, label = { Text("Message") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(10.dp))
                SkillgrahSecondaryButton(
                    text = "Send message",
                    enabled = !isBusy,
                    onClick = {
                        onSubmitContact(cName, cEmail, cMsg)
                        cMsg = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Legal placeholders
        item {
            NoteCallout(
                text = "Privacy Policy & Terms: ${stringResource(id = R.string.legal_placeholder)}",
                accentColor = BrandPurple
            )
        }
    }
}
