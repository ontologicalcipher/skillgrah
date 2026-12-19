package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AuthUser
import com.example.domain.model.Category
import com.example.domain.model.ConnectionMode
import com.example.domain.model.PublicMentor
import com.example.domain.model.Skill
import com.example.domain.model.SyncState
import com.example.ui.ExploreFilterState
import com.example.ui.components.ConnectionStatusBar
import com.example.ui.components.NoteCallout
import com.example.ui.components.SkillgrahCard
import com.example.ui.components.SkillgrahHorizontalLogo
import com.example.ui.components.SkillgrahPrimaryButton
import com.example.ui.components.SkillgrahSecondaryButton
import com.example.ui.components.StatusPill
import com.example.ui.components.categoryIconFor
import com.example.ui.theme.BorderLine
import com.example.ui.theme.BrandGold
import com.example.ui.theme.BrandGoldSoft
import com.example.ui.theme.BrandPurple
import com.example.ui.theme.BrandPurpleSoft
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.HeroMutedText
import com.example.ui.theme.MutedInk
import com.example.ui.theme.SoftSurface
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.WarmPaper

@Composable
fun HomeScreen(
    categories: List<Category>,
    skills: List<Skill>,
    connectionMode: ConnectionMode,
    pendingOutboxCount: Int,
    onExploreAll: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onOpenMentor: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(WarmPaper),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        // Deep Navy editorial hero matching website index.html
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DeepNavy)
                    .padding(horizontal = 20.dp, vertical = 28.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SkillgrahHorizontalLogo(height = 32.dp, onLightTile = true)
                    StatusPill(
                        label = if (connectionMode == ConnectionMode.CONNECTED_LIVE) "LIVE" else "INDORE",
                        bgColor = Color(0xFF2E2B5C),
                        fgColor = BrandGold,
                        borderColor = BrandGold.copy(alpha = 0.4f)
                    )
                }
                Spacer(modifier = Modifier.height(26.dp))
                Text(
                    text = stringResource(id = R.string.tagline),
                    style = MaterialTheme.typography.displayLarge,
                    color = SoftSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "SKILLGRAH connects learners with human-vetted mentors for practical skills—verified separately for each exact subject and level.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = HeroMutedText
                )
                Spacer(modifier = Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SkillgrahPrimaryButton(
                        text = "Explore Skills",
                        onClick = onExploreAll,
                        useGold = true,
                        modifier = Modifier.testTag("home_explore_button")
                    )
                    OutlinedButton(
                        onClick = onOpenMentor,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, HeroMutedText.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = SoftSurface),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp),
                        modifier = Modifier.testTag("home_mentor_button")
                    ) {
                        Text("Become a Mentor", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        Box(
                            modifier = Modifier
                                .border(1.dp, Color(0xFF777A72), RoundedCornerShape(3.dp))
                                .clickable { onSelectCategory(cat.slug) }
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftSurface
                            )
                        }
                    }
                }
            }
        }

        item {
            ConnectionStatusBar(
                mode = connectionMode,
                pendingOutboxCount = pendingOutboxCount,
                onOpenSettings = onOpenSettings,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
            )
        }

        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    text = "Seven places to start",
                    style = MaterialTheme.typography.headlineMedium,
                    color = DeepNavy
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(id = R.string.launch_location),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedInk
                )
            }
        }

        items(categories, key = { it.slug }) { cat ->
            val count = skills.count { it.categorySlug == cat.slug }
            SkillgrahCard(
                onClick = { onSelectCategory(cat.slug) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("category_card_${cat.slug}")
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = categoryIconFor(cat.slug),
                        contentDescription = null,
                        tint = BrandPurple,
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(cat.name, style = MaterialTheme.typography.titleLarge, color = DeepNavy)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(cat.blurb, style = MaterialTheme.typography.bodyMedium, color = MutedInk)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "See $count skill${if (count == 1) "" else "s"} →",
                            style = MaterialTheme.typography.labelLarge,
                            color = BrandPurple
                        )
                    }
                }
            }
        }

        // How SKILLGRAH works (honest 4-step list)
        item {
            Surface(
                color = SoftSurface,
                border = BorderStroke(1.dp, BorderLine),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("How SKILLGRAH works", style = MaterialTheme.typography.headlineMedium, color = DeepNavy)
                    Spacer(modifier = Modifier.height(14.dp))
                    val steps = listOf(
                        "01" to ("Discover" to "Browse categories or filter by level, format, and duration."),
                        "02" to ("Compare" to "Check clear outcomes, prerequisites, and server-approved mentors."),
                        "03" to ("Enquire or Request" to "Submit an enquiry for a reference code, or book an approved slot when connected."),
                        "04" to ("Human-Verified Teaching" to "Every mentor passes a manual interview per exact subject and level.")
                    )
                    steps.forEach { (num, pair) ->
                        HorizontalDivider(color = BrandPurple, thickness = 1.5.dp, modifier = Modifier.width(36.dp))
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(num, style = MaterialTheme.typography.labelMedium, color = BrandPurple)
                        Text(pair.first, style = MaterialTheme.typography.titleMedium, color = DeepNavy)
                        Text(pair.second, style = MaterialTheme.typography.bodyMedium, color = MutedInk)
                        Spacer(modifier = Modifier.height(14.dp))
                    }
                }
            }
        }

        // Trust & safety honesty block
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp)) {
                Text("Trust and safety", style = MaterialTheme.typography.headlineMedium, color = DeepNavy)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Anyone can apply to teach without a mandatory degree. Approval is strictly human-reviewed for each exact subject and level—never automatic and never blanket permission. We do not show invented ratings, reviews, or unverified background-check claims.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = DeepNavy
                )
                Spacer(modifier = Modifier.height(12.dp))
                NoteCallout(
                    text = "Payment collection, email/SMS notifications, and legal safeguarding policies remain in Demo / Placeholder state until formally configured and reviewed by legal counsel.",
                    accentColor = BrandGold
                )
            }
        }

        // FAQ Accordion
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Text("Frequently asked questions", style = MaterialTheme.typography.headlineMedium, color = DeepNavy)
                Spacer(modifier = Modifier.height(8.dp))
                FaqItem(
                    "Does approval for Python Beginner allow teaching Python Intermediate?",
                    "No. Mentor grants are strictly scoped to one exact subject and level. Each additional level or subject requires its own application and manual interview."
                )
                FaqItem(
                    "Are offline Demo Preview records real bookings or approvals?",
                    "No. Only the Flask backend is authoritative for accounts, mentor approvals, grants, and bookings. Unconnected Demo Preview is strictly read-only."
                )
                FaqItem(
                    "How does SKILLGRAH protect minors?",
                    "Minors require guardian consent before participation, and a minor's phone number, email, or exact location are never exposed publicly."
                )
            }
        }
    }
}

@Composable
private fun FaqItem(question: String, answer: String) {
    var expanded by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
            .padding(vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = question,
                style = MaterialTheme.typography.titleSmall,
                color = DeepNavy,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = DeepNavy
            )
        }
        AnimatedVisibility(visible = expanded) {
            Text(
                text = answer,
                style = MaterialTheme.typography.bodyMedium,
                color = MutedInk,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = BorderLine)
    }
}

@Composable
fun ExploreScreen(
    categories: List<Category>,
    skills: List<Skill>,
    filter: ExploreFilterState,
    connectionMode: ConnectionMode,
    pendingOutboxCount: Int,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onLevelChange: (String) -> Unit,
    onFormatChange: (String) -> Unit,
    onDurationChange: (String) -> Unit,
    onClearFilters: () -> Unit,
    onSelectSkill: (Skill) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(WarmPaper),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Explore skills", style = MaterialTheme.typography.displayMedium, color = DeepNavy)
            Spacer(modifier = Modifier.height(8.dp))
            ConnectionStatusBar(
                mode = connectionMode,
                pendingOutboxCount = pendingOutboxCount,
                onOpenSettings = onOpenSettings
            )
        }

        item {
            OutlinedTextField(
                value = filter.query,
                onValueChange = onQueryChange,
                label = { Text("Search skills") },
                placeholder = { Text("e.g. Python, cooking") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (filter.query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("explore_search_input")
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Category", style = MaterialTheme.typography.labelMedium, color = MutedInk)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filter.categorySlug.isBlank(),
                        onClick = { onCategoryChange("") },
                        label = { Text("All") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandPurpleSoft,
                            selectedLabelColor = BrandPurple
                        )
                    )
                    categories.forEach { cat ->
                        FilterChip(
                            selected = filter.categorySlug == cat.slug,
                            onClick = { onCategoryChange(if (filter.categorySlug == cat.slug) "" else cat.slug) },
                            label = { Text(cat.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandPurpleSoft,
                                selectedLabelColor = BrandPurple
                            )
                        )
                    }
                }

                Text("Level & Format", style = MaterialTheme.typography.labelMedium, color = MutedInk)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Beginner", "Intermediate", "Advanced").forEach { lvl ->
                        FilterChip(
                            selected = filter.level == lvl,
                            onClick = { onLevelChange(if (filter.level == lvl) "" else lvl) },
                            label = { Text(lvl) }
                        )
                    }
                    listOf("Home", "Online").forEach { fmt ->
                        FilterChip(
                            selected = filter.format == fmt,
                            onClick = { onFormatChange(if (filter.format == fmt) "" else fmt) },
                            label = { Text(fmt) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "under-5" to "Under 5 hrs",
                        "5-20" to "5–20 hrs",
                        "over-20" to "Over 20 hrs"
                    ).forEach { (key, lbl) ->
                        FilterChip(
                            selected = filter.duration == key,
                            onClick = { onDurationChange(if (filter.duration == key) "" else key) },
                            label = { Text(lbl) }
                        )
                    }
                }
            }
        }

        // Active removable filter chips
        val hasAnyFilter = filter.query.isNotBlank() || filter.categorySlug.isNotBlank() ||
            filter.level.isNotBlank() || filter.format.isNotBlank() || filter.duration.isNotBlank()
        if (hasAnyFilter) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${skills.size} skill${if (skills.size == 1) "" else "s"} found",
                        style = MaterialTheme.typography.titleSmall,
                        color = DeepNavy
                    )
                    SkillgrahSecondaryButton(
                        text = "Clear filters",
                        onClick = onClearFilters,
                        modifier = Modifier.testTag("clear_filters_button")
                    )
                }
            }
        } else {
            item {
                Text(
                    "${skills.size} skill${if (skills.size == 1) "" else "s"} in catalogue",
                    style = MaterialTheme.typography.titleSmall,
                    color = DeepNavy
                )
            }
        }

        if (skills.isEmpty()) {
            item {
                NoteCallout(
                    text = "No skills match these filters. Skills with unspecified durations remain visible when no duration filter is active."
                )
            }
        } else {
            items(skills, key = { it.id }) { skill ->
                SkillgrahCard(
                    onClick = { onSelectSkill(skill) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("skill_card_${skill.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = skill.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = DeepNavy,
                            modifier = Modifier.weight(1f)
                        )
                        StatusPill(
                            label = when (skill.syncState) {
                                SyncState.SYNCED -> "LIVE"
                                SyncState.CACHED -> "CACHED"
                                SyncState.DEMO_ONLY -> "DEMO"
                                SyncState.PENDING_SYNC -> "PENDING"
                            },
                            bgColor = if (skill.syncState == SyncState.SYNCED) StatusSuccessBg else BrandGoldSoft,
                            fgColor = if (skill.syncState == SyncState.SYNCED) StatusSuccess else DeepNavy
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(skill.summary, style = MaterialTheme.typography.bodyMedium, color = MutedInk)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(skill.level, BrandPurpleSoft, BrandPurple)
                        skill.formats.forEach { fmt ->
                            StatusPill(fmt, WarmPaper, DeepNavy, BorderLine)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(skill.durationLabel(), style = MaterialTheme.typography.bodySmall, color = MutedInk)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkillDetailScreen(
    skill: Skill,
    publicMentors: List<PublicMentor>,
    savedMentorIds: Set<Int>,
    currentUser: AuthUser?,
    connectionMode: ConnectionMode,
    isBusy: Boolean,
    onBack: () -> Unit,
    onToggleSaveMentor: (PublicMentor) -> Unit,
    onSubmitEnquiry: (name: String, contact: String, format: String, location: String, message: String) -> Unit,
    onCreateBooking: (mentorId: Int, format: String, slotLabel: String, note: String) -> Unit,
    onReportTarget: (label: String) -> Unit,
    modifier: Modifier = Modifier
) {
    // STRICT enforcement: only display mentors actively approved for THIS exact (skill.id, skill.level)
    val eligibleMentors = remember(publicMentors, skill) {
        publicMentors.filter { it.isApprovedFor(skill.id, skill.level) }
    }

    var enqName by remember { mutableStateOf(currentUser?.displayName.orEmpty()) }
    var enqContact by remember { mutableStateOf(currentUser?.email.orEmpty()) }
    var enqFormat by remember { mutableStateOf("either") }
    var enqLocation by remember { mutableStateOf("Indore") }
    var enqMessage by remember { mutableStateOf("") }
    var formatMenuExpanded by remember { mutableStateOf(false) }

    var selectedMentorForBooking by remember { mutableStateOf<PublicMentor?>(null) }
    var bookingSlot by remember { mutableStateOf("Sat 10:00–11:00") }
    var bookingNote by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(WarmPaper),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = DeepNavy)
                }
                Text("Skill details", style = MaterialTheme.typography.titleMedium, color = DeepNavy)
            }
        }

        item {
            SkillgrahCard {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(skill.level, BrandPurpleSoft, BrandPurple)
                    skill.formats.forEach { StatusPill(it, WarmPaper, DeepNavy, BorderLine) }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(skill.title, style = MaterialTheme.typography.headlineLarge, color = DeepNavy)
                Spacer(modifier = Modifier.height(8.dp))
                Text(skill.summary, style = MaterialTheme.typography.bodyLarge, color = MutedInk)
                Spacer(modifier = Modifier.height(12.dp))
                Text("Learning outcomes", style = MaterialTheme.typography.titleMedium, color = DeepNavy)
                Spacer(modifier = Modifier.height(6.dp))
                skill.outcomes.forEach { outcome ->
                    Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(vertical = 2.dp)) {
                        Icon(
                            Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = StatusSuccess,
                            modifier = Modifier.size(18.dp).padding(top = 2.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(outcome, style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text("Prerequisites: ${skill.prerequisites}", style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
                Text(skill.durationLabel(), style = MaterialTheme.typography.bodySmall, color = MutedInk)
            }
        }

        // Approved mentors scoped to exact (skill_id, level)
        item {
            Text(
                "Approved mentors (${skill.level})",
                style = MaterialTheme.typography.headlineMedium,
                color = DeepNavy
            )
            if (eligibleMentors.isEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                NoteCallout(
                    text = if (connectionMode == ConnectionMode.DEMO_PREVIEW) {
                        "No live mentors are shown in Demo Preview. Connect the Flask backend to view mentors verified for ${skill.title} — ${skill.level}."
                    } else {
                        "No mentors currently hold an active server-approved grant for ${skill.title} — ${skill.level}. Grants for other skills or levels do not qualify."
                    }
                )
            }
        }

        items(eligibleMentors, key = { it.id }) { mentor ->
            val isSaved = mentor.id in savedMentorIds
            val grant = mentor.grants.first { it.skillId == skill.id && it.level.equals(skill.level, true) }
            SkillgrahCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.VerifiedUser, contentDescription = "Verified grant", tint = StatusSuccess, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(mentor.displayName, style = MaterialTheme.typography.titleLarge, color = DeepNavy)
                        }
                        Text(mentor.city, style = MaterialTheme.typography.bodySmall, color = MutedInk)
                    }
                    Row {
                        IconButton(onClick = { onToggleSaveMentor(mentor) }) {
                            Icon(
                                if (isSaved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = if (isSaved) "Remove saved mentor" else "Save mentor",
                                tint = BrandPurple
                            )
                        }
                        IconButton(onClick = { onReportTarget("Mentor: ${mentor.displayName}") }) {
                            Icon(Icons.Outlined.Flag, contentDescription = "Report mentor", tint = MutedInk)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(mentor.bio, style = MaterialTheme.typography.bodyMedium, color = DeepNavy)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill("Approved: ${grant.level}", StatusSuccessBg, StatusSuccess)
                    grant.formats.forEach { StatusPill(it.replace('_', ' '), WarmPaper, DeepNavy, BorderLine) }
                }
                Spacer(modifier = Modifier.height(10.dp))
                SkillgrahPrimaryButton(
                    text = "Request Booking (Demo Payment)",
                    enabled = connectionMode == ConnectionMode.CONNECTED_LIVE && currentUser != null,
                    onClick = { selectedMentorForBooking = mentor },
                    useGold = true
                )
                if (connectionMode != ConnectionMode.CONNECTED_LIVE || currentUser == null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Requires live Flask connection and signed-in learner account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusWarning
                    )
                }
            }
        }

        if (selectedMentorForBooking != null) {
            val target = selectedMentorForBooking!!
            item {
                SkillgrahCard(backgroundColor = BrandGoldSoft.copy(alpha = 0.45f)) {
                    Text("Request session with ${target.displayName}", style = MaterialTheme.typography.titleLarge, color = DeepNavy)
                    Text(
                        "Payment is in Demo Mode only. No card numbers or CVV are collected.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusWarning
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = bookingSlot,
                        onValueChange = { bookingSlot = it },
                        label = { Text("Preferred slot") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = bookingNote,
                        onValueChange = { bookingNote = it },
                        label = { Text("Learning goal (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SkillgrahPrimaryButton(
                            text = "Confirm Demo Request",
                            enabled = !isBusy,
                            onClick = {
                                onCreateBooking(target.id, enqFormat, bookingSlot, bookingNote)
                                selectedMentorForBooking = null
                            }
                        )
                        SkillgrahSecondaryButton(
                            text = "Cancel",
                            onClick = { selectedMentorForBooking = null }
                        )
                    }
                }
            }
        }

        // Send Enquiry form (exact parity with Flask /api/enquiries)
        item {
            SkillgrahCard {
                Text("Send an enquiry", style = MaterialTheme.typography.headlineMedium, color = DeepNavy)
                Text(
                    text = if (connectionMode == ConnectionMode.CONNECTED_LIVE)
                        "An enquiry returns a trackable reference code from Flask. It is not a confirmed booking."
                    else
                        "While offline/unconnected, enquiries save to your Pending Outbox (no reference is issued until synced to Flask).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedInk
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = enqName,
                    onValueChange = { enqName = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("enquiry_name_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = enqContact,
                    onValueChange = { enqContact = it },
                    label = { Text("Phone or email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("enquiry_contact_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                ExposedDropdownMenuBox(
                    expanded = formatMenuExpanded,
                    onExpandedChange = { formatMenuExpanded = it }
                ) {
                    OutlinedTextField(
                        value = enqFormat.replaceFirstChar { it.uppercase() },
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Preferred format") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(formatMenuExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = formatMenuExpanded,
                        onDismissRequest = { formatMenuExpanded = false }
                    ) {
                        listOf("either", "home", "online").forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(opt.replaceFirstChar { it.uppercase() }) },
                                onClick = {
                                    enqFormat = opt
                                    formatMenuExpanded = false
                                }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = enqLocation,
                    onValueChange = { enqLocation = it },
                    label = { Text("Area (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = enqMessage,
                    onValueChange = { enqMessage = it },
                    label = { Text("Message (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                SkillgrahPrimaryButton(
                    text = if (connectionMode == ConnectionMode.CONNECTED_LIVE) "Send enquiry" else "Queue enquiry draft",
                    enabled = !isBusy,
                    useGold = true,
                    onClick = { onSubmitEnquiry(enqName, enqContact, enqFormat, enqLocation, enqMessage) },
                    modifier = Modifier.fillMaxWidth().testTag("enquiry_submit_button")
                )
            }
        }
    }
}
