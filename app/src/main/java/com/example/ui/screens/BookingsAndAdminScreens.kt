package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.unit.dp
import com.example.domain.model.AdminOverview
import com.example.domain.model.AuditLogEntry
import com.example.domain.model.AuthUser
import com.example.domain.model.BookingRecord
import com.example.domain.model.BookingStatus
import com.example.domain.model.ConnectionMode
import com.example.domain.model.EnquiryRecord
import com.example.domain.model.GrantStatus
import com.example.domain.model.InterviewRubric
import com.example.domain.model.MentorApplicationRecord
import com.example.domain.model.MentorGrantRecord
import com.example.domain.model.SafetyReportRecord
import com.example.domain.model.UserRole
import com.example.ui.components.ConnectionStatusBar
import com.example.ui.components.GrantStatusPill
import com.example.ui.components.NoteCallout
import com.example.ui.components.SkillgrahCard
import com.example.ui.components.SkillgrahPrimaryButton
import com.example.ui.components.SkillgrahSecondaryButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.BorderLine
import com.example.ui.theme.BrandGold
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

@Composable
fun BookingsScreen(
    currentUser: AuthUser?,
    bookings: List<BookingRecord>,
    enquiryStatusResult: String?,
    connectionMode: ConnectionMode,
    pendingOutboxCount: Int,
    isBusy: Boolean,
    onLookupEnquiryStatus: (reference: String, contact: String) -> Unit,
    onTransitionBooking: (bookingId: Int, target: BookingStatus, reason: String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var lookupRef by remember { mutableStateOf("") }
    var lookupContact by remember { mutableStateOf("") }
    var reasonDraft by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(WarmPaper),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Bookings & Enquiries", style = MaterialTheme.typography.displayMedium, color = DeepNavy)
            Spacer(modifier = Modifier.height(8.dp))
            ConnectionStatusBar(
                mode = connectionMode,
                pendingOutboxCount = pendingOutboxCount,
                onOpenSettings = onOpenSettings
            )
        }

        item {
            NoteCallout(
                text = "Payment Demo Mode: No card numbers, CVV, or real payments are collected. Every booking is strictly validated on Flask against the mentor's active approved (subject, level) grant.",
                accentColor = BrandGold
            )
        }

        // Enquiry status lookup (exact website parity: POST /api/enquiries/<ref>/status)
        item {
            SkillgrahCard {
                Text("Check an enquiry status", style = MaterialTheme.typography.titleLarge, color = DeepNavy)
                Text(
                    "Enter the reference returned by Flask and the matching email or Indian mobile number.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedInk
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(value = lookupRef, onValueChange = { lookupRef = it }, label = { Text("Enquiry reference") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = lookupContact, onValueChange = { lookupContact = it }, label = { Text("Phone or email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(10.dp))
                SkillgrahSecondaryButton(
                    text = "Check status",
                    enabled = !isBusy,
                    onClick = { onLookupEnquiryStatus(lookupRef, lookupContact) },
                    modifier = Modifier.fillMaxWidth().testTag("enquiry_lookup_button")
                )
                enquiryStatusResult?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
                }
            }
        }

        item {
            Text("Your bookings", style = MaterialTheme.typography.headlineMedium, color = DeepNavy)
        }

        if (currentUser == null || connectionMode != ConnectionMode.CONNECTED_LIVE) {
            item {
                NoteCallout(
                    text = "Sign in to a live SKILLGRAH Flask server to view or update server-verified bookings."
                )
            }
        } else if (bookings.isEmpty()) {
            item {
                NoteCallout(text = "No bookings recorded on Flask for your account yet.")
            }
        } else {
            items(bookings, key = { it.id }) { booking ->
                SkillgrahCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${booking.skillTitle} — ${booking.level}", style = MaterialTheme.typography.titleMedium, color = DeepNavy)
                            Text("Ref ${booking.reference} · ${booking.slotLabel}", style = MaterialTheme.typography.bodySmall, color = MutedInk)
                        }
                        StatusPill(booking.status.displayLabel, BrandPurpleSoft, BrandPurple)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Mentor: ${booking.mentorName} · Learner: ${booking.learnerName}", style = MaterialTheme.typography.bodySmall, color = DeepNavy)
                    StatusPill("Payment: ${booking.paymentMode.uppercase()} MODE", BrandGoldSoft, DeepNavy)
                    if (booking.history.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(color = BorderLine)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Status history", style = MaterialTheme.typography.labelMedium, color = MutedInk)
                        booking.history.forEach { ev ->
                            Text("${ev.createdAt}: ${ev.oldStatus ?: "created"} → ${ev.newStatus} (${ev.note})", style = MaterialTheme.typography.bodySmall, color = MutedInk)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = reasonDraft,
                        onValueChange = { reasonDraft = it },
                        label = { Text("Reason for cancel/reschedule") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SkillgrahSecondaryButton(
                            text = "Cancel",
                            enabled = !isBusy,
                            onClick = {
                                val target = if (currentUser.role == UserRole.MENTOR) BookingStatus.CANCELLED_BY_MENTOR else BookingStatus.CANCELLED_BY_LEARNER
                                onTransitionBooking(booking.id, target, reasonDraft)
                            }
                        )
                        SkillgrahSecondaryButton(
                            text = "Reschedule",
                            enabled = !isBusy,
                            onClick = { onTransitionBooking(booking.id, BookingStatus.RESCHEDULED, reasonDraft) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AdminConsoleScreen(
    currentUser: AuthUser?,
    connectionMode: ConnectionMode,
    overview: AdminOverview?,
    applications: List<MentorApplicationRecord>,
    grants: List<MentorGrantRecord>,
    enquiries: List<EnquiryRecord>,
    safetyReports: List<SafetyReportRecord>,
    auditLogs: List<AuditLogEntry>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onScheduleInterview: (appId: Int, utc: String, note: String) -> Unit,
    onEvaluateInterview: (interviewId: Int, rubric: InterviewRubric) -> Unit,
    onUpdateGrantDecision: (grantId: Int, status: GrantStatus, reason: String) -> Unit,
    onUpdateEnquiryStatus: (enquiryId: Int, status: String, note: String) -> Unit,
    modifier: Modifier = Modifier
) {
    // Defense-in-depth UI check (authoritative enforcement ALWAYS happens on Flask)
    val authorized = currentUser?.role == UserRole.ADMIN && connectionMode == ConnectionMode.CONNECTED_LIVE

    var activeSection by remember { mutableIntStateOf(0) }
    var interviewUtc by remember { mutableStateOf("2026-12-22T10:00Z") }
    var interviewNote by remember { mutableStateOf("") }
    var grantReason by remember { mutableStateOf("") }
    var rubricPractical by remember { mutableIntStateOf(4) }
    var rubricSubject by remember { mutableIntStateOf(4) }
    var rubricComm by remember { mutableIntStateOf(4) }
    var rubricTeach by remember { mutableIntStateOf(4) }
    var rubricSafety by remember { mutableIntStateOf(4) }
    var rubricEvidence by remember { mutableStateOf("") }
    var rubricRationale by remember { mutableStateOf("") }
    var rubricOutcome by remember { mutableStateOf(GrantStatus.APPROVED) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(WarmPaper),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = DeepNavy)
                }
                Text("Admin Console", style = MaterialTheme.typography.headlineLarge, color = DeepNavy)
            }
        }

        if (!authorized) {
            item {
                SkillgrahCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Lock, contentDescription = "Protected", tint = StatusDanger)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Protected Administrator Area", style = MaterialTheme.typography.titleLarge, color = DeepNavy)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Server-verified administrator sign-in via the live Flask backend is required. Admin accounts cannot be self-registered and no credentials are embedded in this app.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedInk
                    )
                }
            }
            return@LazyColumn
        }

        item {
            val sections = listOf("Overview", "Applications", "Grants", "Enquiries", "Reports", "Audit Log")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                sections.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = activeSection == idx,
                        onClick = { activeSection = idx },
                        label = { Text(label) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            SkillgrahSecondaryButton("Refresh from Flask", onClick = onRefresh, enabled = !isBusy)
        }

        when (activeSection) {
            0 -> item {
                val stats = listOf(
                    "New enquiries" to (overview?.newEnquiries ?: 0),
                    "Pending applications" to (overview?.pendingApplications ?: 0),
                    "Published skills" to (overview?.publishedSkills ?: 0),
                    "Active mentors" to (overview?.activeMentors ?: 0),
                    "Open safety reports" to (overview?.openSafetyReports ?: 0),
                    "Contact messages" to (overview?.contactMessages ?: 0)
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    stats.forEach { (label, count) ->
                        SkillgrahCard {
                            Text(count.toString(), style = MaterialTheme.typography.headlineLarge, color = DeepNavy)
                            Text(label, style = MaterialTheme.typography.bodyMedium, color = MutedInk)
                        }
                    }
                }
            }

            1 -> items(applications, key = { it.id }) { app ->
                SkillgrahCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.applicantName, style = MaterialTheme.typography.titleLarge, color = DeepNavy)
                            Text("${app.skillTitle} — ${app.level}", style = MaterialTheme.typography.bodyMedium, color = BrandPurple)
                        }
                        GrantStatusPill(app.status)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(app.experience, style = MaterialTheme.typography.bodySmall, color = MutedInk)
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(value = interviewUtc, onValueChange = { interviewUtc = it }, label = { Text("Interview UTC (ISO-8601)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(value = interviewNote, onValueChange = { interviewNote = it }, label = { Text("Schedule note") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(6.dp))
                    SkillgrahSecondaryButton(
                        text = "Schedule manual interview",
                        enabled = !isBusy,
                        onClick = { onScheduleInterview(app.id, interviewUtc, interviewNote) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Manual Interview Rubric (1–5)", style = MaterialTheme.typography.titleSmall, color = DeepNavy)
                    RubricSlider("Practical competence", rubricPractical) { rubricPractical = it }
                    RubricSlider("Subject understanding", rubricSubject) { rubricSubject = it }
                    RubricSlider("Communication", rubricComm) { rubricComm = it }
                    RubricSlider("Teaching ability", rubricTeach) { rubricTeach = it }
                    RubricSlider("Safety & suitability", rubricSafety) { rubricSafety = it }
                    OutlinedTextField(value = rubricEvidence, onValueChange = { rubricEvidence = it }, label = { Text("Evidence summary") }, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(value = rubricRationale, onValueChange = { rubricRationale = it }, label = { Text("Mandatory decision rationale (min 10 chars)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                        FilterChip(selected = rubricOutcome == GrantStatus.APPROVED, onClick = { rubricOutcome = GrantStatus.APPROVED }, label = { Text("Approve exact grant") })
                        FilterChip(selected = rubricOutcome == GrantStatus.REJECTED, onClick = { rubricOutcome = GrantStatus.REJECTED }, label = { Text("Reject") })
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    SkillgrahPrimaryButton(
                        text = "Record Interview Decision",
                        useGold = true,
                        enabled = !isBusy,
                        onClick = {
                            onEvaluateInterview(
                                app.id,
                                InterviewRubric(
                                    rubricPractical, rubricSubject, rubricComm, rubricTeach, rubricSafety,
                                    rubricEvidence, rubricRationale, rubricOutcome
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            2 -> items(grants, key = { it.id }) { g ->
                SkillgrahCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(g.mentorName, style = MaterialTheme.typography.titleMedium, color = DeepNavy)
                            Text("${g.skillTitle} — ${g.level}", style = MaterialTheme.typography.bodyMedium, color = BrandPurple)
                        }
                        GrantStatusPill(g.status)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Current rationale: ${g.rationale}", style = MaterialTheme.typography.bodySmall, color = MutedInk)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(value = grantReason, onValueChange = { grantReason = it }, label = { Text("Reason for change (mandatory)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SkillgrahSecondaryButton("Approve", enabled = !isBusy, onClick = { onUpdateGrantDecision(g.id, GrantStatus.APPROVED, grantReason) })
                        SkillgrahSecondaryButton("Suspend", enabled = !isBusy, onClick = { onUpdateGrantDecision(g.id, GrantStatus.SUSPENDED, grantReason) })
                        SkillgrahSecondaryButton("Revoke", enabled = !isBusy, onClick = { onUpdateGrantDecision(g.id, GrantStatus.REVOKED, grantReason) })
                    }
                }
            }

            3 -> items(enquiries, key = { it.id }) { e ->
                SkillgrahCard {
                    Text("${e.skillTitle} · ${e.learnerName}", style = MaterialTheme.typography.titleMedium, color = DeepNavy)
                    Text("Ref ${e.reference} · ${e.format} · ${e.status}", style = MaterialTheme.typography.bodySmall, color = MutedInk)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("contacted", "matched", "closed").forEach { st ->
                            SkillgrahSecondaryButton(st, enabled = !isBusy, onClick = { onUpdateEnquiryStatus(e.id, st, "Updated via Android Admin Console") })
                        }
                    }
                }
            }

            4 -> items(safetyReports, key = { it.id }) { r ->
                SkillgrahCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(r.category, style = MaterialTheme.typography.titleMedium, color = DeepNavy)
                        StatusPill(r.status, StatusDangerBg, StatusDanger)
                    }
                    Text("Target: ${r.targetLabel}", style = MaterialTheme.typography.bodySmall, color = MutedInk)
                    Text(r.description, style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
                }
            }

            5 -> items(auditLogs, key = { it.id }) { log ->
                SkillgrahCard {
                    Text("${log.action} · ${log.targetLabel}", style = MaterialTheme.typography.titleSmall, color = DeepNavy)
                    Text("${log.oldState ?: "none"} → ${log.newState ?: "none"} · by ${log.actorEmail}", style = MaterialTheme.typography.bodySmall, color = BrandPurple)
                    Text("Reason: ${log.reason}", style = MaterialTheme.typography.bodySmall, color = DeepNavy)
                    Text(log.createdAt, style = MaterialTheme.typography.bodySmall, color = MutedInk)
                }
            }
        }
    }
}

@Composable
private fun RubricSlider(label: String, value: Int, onChange: (Int) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = DeepNavy)
            Text("$value / 5", style = MaterialTheme.typography.labelMedium, color = BrandPurple)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toInt().coerceIn(1, 5)) },
            valueRange = 1f..5f,
            steps = 3
        )
    }
}
