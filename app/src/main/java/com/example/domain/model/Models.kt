package com.example.domain.model

enum class UserRole(val apiValue: String, val displayLabel: String) {
    LEARNER("learner", "Learner"),
    // Maps legacy Flask backend 'trainer' role to user-facing 'Mentor' vocabulary
    MENTOR("trainer", "Mentor"),
    ADMIN("admin", "Administrator");

    companion object {
        fun fromApi(raw: String?): UserRole = when (raw?.lowercase()) {
            "trainer", "mentor" -> MENTOR
            "admin" -> ADMIN
            else -> LEARNER
        }
    }
}

enum class GrantStatus(val apiValue: String, val displayLabel: String) {
    PENDING("pending", "Pending"),
    UNDER_REVIEW("under_review", "Under review"),
    INTERVIEW_SCHEDULED("interview_scheduled", "Interview scheduled"),
    APPROVED("approved", "Approved"),
    REJECTED("rejected", "Rejected"),
    SUSPENDED("suspended", "Suspended"),
    REVOKED("revoked", "Revoked");

    companion object {
        fun fromApi(raw: String?): GrantStatus =
            entries.firstOrNull { it.apiValue.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class BookingStatus(val apiValue: String, val displayLabel: String) {
    REQUESTED("requested", "Requested"),
    CONFIRMED("confirmed", "Confirmed"),
    RESCHEDULED("rescheduled", "Rescheduled"),
    COMPLETED("completed", "Completed"),
    CANCELLED_BY_LEARNER("cancelled_by_learner", "Cancelled by learner"),
    CANCELLED_BY_MENTOR("cancelled_by_mentor", "Cancelled by mentor"),
    DISPUTED("disputed", "Disputed");

    companion object {
        fun fromApi(raw: String?): BookingStatus =
            entries.firstOrNull { it.apiValue.equals(raw, ignoreCase = true) } ?: REQUESTED
    }
}

enum class ConnectionMode {
    /** Authoritative live Flask server verified via /healthz. */
    CONNECTED_LIVE,
    /** Flask base URL configured, currently unreachable; showing cached read-only data. */
    OFFLINE_CACHED,
    /** No Flask base URL configured; isolated read-only Demo Preview (never server-verified). */
    DEMO_PREVIEW
}

enum class SyncState(val label: String) {
    SYNCED("Server-verified"),
    CACHED("Cached"),
    PENDING_SYNC("Pending sync"),
    DEMO_ONLY("Demo preview only")
}

data class Category(
    val slug: String,
    val name: String,
    val blurb: String,
    val syncState: SyncState = SyncState.CACHED
)

data class Skill(
    val id: String,
    val categorySlug: String,
    val title: String,
    val level: String,
    val formats: List<String>,
    val summary: String,
    val outcomes: List<String>,
    val prerequisites: String,
    val durationHoursMin: Double?,
    val durationHoursMax: Double?,
    val syncState: SyncState = SyncState.CACHED
) {
    fun durationLabel(): String = when {
        durationHoursMin != null && durationHoursMax != null ->
            "${trimNum(durationHoursMin)}–${trimNum(durationHoursMax)} typical total learning hours"
        durationHoursMin != null -> "At least ${trimNum(durationHoursMin)} typical total learning hours"
        durationHoursMax != null -> "Up to ${trimNum(durationHoursMax)} typical total learning hours"
        else -> "Duration: Not specified"
    }

    private fun trimNum(value: Double): String =
        if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
}

data class PublicMentorSkillGrant(
    val skillId: String,
    val skillTitle: String,
    val level: String,
    val formats: List<String>,
    val status: GrantStatus = GrantStatus.APPROVED
)

data class PublicMentor(
    val id: Int,
    val displayName: String,
    val bio: String,
    val city: String,
    val grants: List<PublicMentorSkillGrant>,
    val syncState: SyncState = SyncState.CACHED
) {
    fun isApprovedFor(skillId: String, level: String): Boolean =
        grants.any {
            it.skillId == skillId &&
                it.level.equals(level, ignoreCase = true) &&
                it.status == GrantStatus.APPROVED
        }
}

data class AuthUser(
    val id: Int,
    val email: String,
    val displayName: String,
    val role: UserRole,
    val emailVerified: Boolean,
    val isMinor: Boolean,
    val guardianConsentVerified: Boolean,
    val sessionVersion: Int
)

data class MentorApplicationRecord(
    val id: Int,
    val applicantName: String,
    val skillId: String,
    val skillTitle: String,
    val level: String,
    val categoryName: String,
    val experience: String,
    val evidenceFileName: String?,
    val status: GrantStatus,
    val interviewScheduledAt: String?,
    val interviewNote: String?,
    val decisionRationale: String?,
    val updatedAt: String
)

data class InterviewRubric(
    val practicalCompetence: Int,
    val subjectUnderstanding: Int,
    val communication: Int,
    val teachingAbility: Int,
    val safetyAndSuitability: Int,
    val evidenceSummary: String,
    val rationale: String,
    val outcome: GrantStatus
) {
    fun isValid(): Boolean {
        val scores = listOf(
            practicalCompetence,
            subjectUnderstanding,
            communication,
            teachingAbility,
            safetyAndSuitability
        )
        return scores.all { it in 1..5 } &&
            rationale.trim().length >= 10 &&
            outcome in setOf(GrantStatus.APPROVED, GrantStatus.REJECTED)
    }
}

data class MentorGrantRecord(
    val id: Int,
    val mentorUserId: Int,
    val mentorName: String,
    val skillId: String,
    val skillTitle: String,
    val level: String,
    val status: GrantStatus,
    val rationale: String,
    val grantedByEmail: String?,
    val updatedAt: String
)

data class AvailabilitySlot(
    val id: Int,
    val skillId: String,
    val skillTitle: String,
    val level: String,
    val weekdayLabel: String,
    val startTime: String,
    val endTime: String,
    val format: String
)

data class BookingStatusEvent(
    val oldStatus: String?,
    val newStatus: String,
    val changedBy: String,
    val note: String,
    val createdAt: String
)

data class BookingRecord(
    val id: Int,
    val reference: String,
    val skillId: String,
    val skillTitle: String,
    val level: String,
    val mentorName: String,
    val learnerName: String,
    val format: String,
    val slotLabel: String,
    val status: BookingStatus,
    val paymentMode: String,
    val updatedAt: String,
    val history: List<BookingStatusEvent> = emptyList()
)

data class AuditLogEntry(
    val id: Int,
    val actorEmail: String,
    val action: String,
    val targetLabel: String,
    val oldState: String?,
    val newState: String?,
    val reason: String,
    val createdAt: String
)

data class EnquiryRecord(
    val id: Int,
    val reference: String,
    val skillTitle: String,
    val learnerName: String,
    val format: String,
    val location: String?,
    val message: String?,
    val status: String,
    val createdAt: String
)

data class SafetyReportRecord(
    val id: Int,
    val category: String,
    val targetLabel: String,
    val description: String,
    val status: String,
    val createdAt: String
)

data class NotificationItem(
    val id: Int,
    val title: String,
    val message: String,
    val createdAt: String,
    val isRead: Boolean
)

data class PendingOutboxItem(
    val id: Long,
    val type: String, // enquiry, contact, safety_report
    val summary: String,
    val payloadJson: String,
    val createdAtMs: Long,
    val lastError: String?
)

data class AdminOverview(
    val newEnquiries: Int,
    val pendingApplications: Int,
    val publishedSkills: Int,
    val activeMentors: Int,
    val openSafetyReports: Int,
    val contactMessages: Int
)

/** Read-only official SKILLGRAH catalogue seed parity for Demo Preview when unconfigured. */
object OfficialCatalogSeed {
    val categories: List<Category> = listOf(
        Category("technology", "Technology & Computers", "Use computers confidently, from everyday tools to first steps in coding.", SyncState.DEMO_ONLY),
        Category("creative", "Creative & Design", "Draw, design, edit and make things people want to look at.", SyncState.DEMO_ONLY),
        Category("life-skills", "Practical Life Skills", "Cooking, repairs, organisation and other skills for running your own life.", SyncState.DEMO_ONLY),
        Category("communication", "Communication & Languages", "Speak, write and present clearly in the languages you need.", SyncState.DEMO_ONLY),
        Category("business", "Entrepreneurship & Business", "Turn an idea into something that earns, and learn how to run it.", SyncState.DEMO_ONLY),
        Category("science", "Science & Experiments", "Hands-on experiments that explain how the world works.", SyncState.DEMO_ONLY),
        Category("finance", "Financial Literacy", "Budgeting, saving and understanding money decisions.", SyncState.DEMO_ONLY)
    )

    val skills: List<Skill> = listOf(
        Skill("computer-basics", "technology", "Computer basics", "Beginner", listOf("Home", "Online"), "Files, internet, email and everyday software.", listOf("Manage files and folders", "Use email and web safely", "Write and format a document"), "None", null, null, SyncState.DEMO_ONLY),
        Skill("intro-python", "technology", "Introduction to Python", "Beginner", listOf("Home", "Online"), "Write your first programs and understand how code works.", listOf("Write programs with variables and loops", "Read and fix simple errors", "Build one small project"), "Basic computer use", null, null, SyncState.DEMO_ONLY),
        Skill("graphic-design", "creative", "Graphic design fundamentals", "Beginner", listOf("Home", "Online"), "Layout, colour and type for posters and social posts.", listOf("Apply colour and typography rules", "Design a poster", "Export files for print and web"), "None", null, null, SyncState.DEMO_ONLY),
        Skill("sketching", "creative", "Sketching and drawing", "Beginner", listOf("Home"), "Observation, shading and composition with pencil.", listOf("Draw from observation", "Shade form and light", "Complete a portfolio sheet"), "None", null, null, SyncState.DEMO_ONLY),
        Skill("home-cooking", "life-skills", "Everyday home cooking", "Beginner", listOf("Home"), "Planning and cooking balanced meals safely.", listOf("Use knives and stove safely", "Cook five core dishes", "Plan a weekly menu"), "None", null, null, SyncState.DEMO_ONLY),
        Skill("basic-repairs", "life-skills", "Basic home repairs", "Beginner", listOf("Home"), "Fix common household problems with simple tools.", listOf("Choose the right tools", "Fix leaks, hinges and fittings", "Know when to call a professional"), "None", null, null, SyncState.DEMO_ONLY),
        Skill("spoken-english", "communication", "Spoken English", "Beginner", listOf("Home", "Online"), "Build fluency and confidence in conversation.", listOf("Hold everyday conversations", "Improve pronunciation", "Introduce yourself in interviews"), "Basic reading ability", null, null, SyncState.DEMO_ONLY),
        Skill("public-speaking", "communication", "Public speaking", "Intermediate", listOf("Home", "Online"), "Structure and deliver talks with confidence.", listOf("Structure a short talk", "Control pace and nerves", "Deliver a 5-minute presentation"), "Comfort in one language", null, null, SyncState.DEMO_ONLY),
        Skill("business-basics", "business", "Starting a small business", "Beginner", listOf("Home", "Online"), "Test an idea, price it and find first customers.", listOf("Validate an idea cheaply", "Set a price", "Write a one-page plan"), "None", null, null, SyncState.DEMO_ONLY),
        Skill("marketing-basics", "business", "Marketing for small businesses", "Intermediate", listOf("Online"), "Reach customers with simple, low-cost channels.", listOf("Define a target customer", "Plan a month of content", "Track what works"), "A business or idea", null, null, SyncState.DEMO_ONLY),
        Skill("home-science", "science", "Home science experiments", "Beginner", listOf("Home"), "Safe experiments using household materials.", listOf("Run and record an experiment", "Form and test a hypothesis", "Explain results in plain words"), "None", null, null, SyncState.DEMO_ONLY),
        Skill("electronics-intro", "science", "Electronics for beginners", "Intermediate", listOf("Home"), "Circuits, components and a first working project.", listOf("Read a simple circuit diagram", "Build a working circuit", "Use a multimeter"), "Basic arithmetic", null, null, SyncState.DEMO_ONLY),
        Skill("budgeting", "finance", "Personal budgeting", "Beginner", listOf("Home", "Online"), "Track money and build a budget that works.", listOf("Track income and spending", "Build a monthly budget", "Set a savings goal"), "None", null, null, SyncState.DEMO_ONLY),
        Skill("investing-intro", "finance", "Introduction to saving and investing", "Intermediate", listOf("Online"), "How savings, interest and risk work.", listOf("Explain interest and inflation", "Compare savings options", "Spot common scams"), "Basic arithmetic", null, null, SyncState.DEMO_ONLY)
    )
}
