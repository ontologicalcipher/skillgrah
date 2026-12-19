package com.example.core.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

// --- Existing Flask public endpoints (exact compatibility) ---

@JsonClass(generateAdapter = true)
data class HealthDto(
    val status: String,
    val database: String
)

@JsonClass(generateAdapter = true)
data class CategoryDto(
    val slug: String,
    val name: String,
    val blurb: String = ""
)

@JsonClass(generateAdapter = true)
data class SkillDto(
    val id: String,
    val cat: String,
    val title: String,
    val level: String,
    val format: List<String> = emptyList(),
    val summary: String = "",
    val outcomes: List<String> = emptyList(),
    val prereq: String = "None",
    @Json(name = "duration_hours_min") val durationHoursMin: Double? = null,
    @Json(name = "duration_hours_max") val durationHoursMax: Double? = null
)

@JsonClass(generateAdapter = true)
data class LegacyTrainerSkillDto(
    val id: String,
    val title: String,
    val level: String? = null,
    val formats: List<String> = emptyList(),
    val status: String? = null
)

@JsonClass(generateAdapter = true)
data class PublicTrainerDto(
    val id: Int,
    @Json(name = "display_name") val displayName: String,
    val bio: String = "",
    val city: String = "",
    val skills: List<LegacyTrainerSkillDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class EnquiryRequestDto(
    @Json(name = "skill_id") val skillId: String,
    val name: String,
    val contact: String,
    val format: String = "either",
    val location: String = "",
    val message: String = ""
)

@JsonClass(generateAdapter = true)
data class EnquiryResponseDto(
    val reference: String? = null,
    val status: String? = null,
    val message: String? = null,
    val error: String? = null
)

@JsonClass(generateAdapter = true)
data class EnquiryStatusRequestDto(
    val contact: String
)

@JsonClass(generateAdapter = true)
data class EnquiryStatusResponseDto(
    val status: String? = null,
    @Json(name = "updated_at") val updatedAt: String? = null,
    val error: String? = null
)

@JsonClass(generateAdapter = true)
data class LegacyTrainerApplicationRequestDto(
    val name: String,
    val email: String,
    val phone: String,
    val category: String,
    val skill: String,
    val level: String = "Beginner",
    val experience: String,
    val consent: Boolean
)

@JsonClass(generateAdapter = true)
data class ContactRequestDto(
    val name: String,
    val email: String,
    val message: String
)

@JsonClass(generateAdapter = true)
data class MessageResponseDto(
    val status: String? = null,
    val message: String? = null,
    val error: String? = null
)

// --- Proposed v1 Flask API additions (0003 migration blueprint) ---

@JsonClass(generateAdapter = true)
data class RegisterRequestDto(
    val email: String,
    val password: String,
    @Json(name = "display_name") val displayName: String,
    val role: String, // Strictly 'learner' or 'trainer' (mentor). Server rejects 'admin'.
    @Json(name = "is_minor") val isMinor: Boolean = false
)

@JsonClass(generateAdapter = true)
data class LoginRequestDto(
    val email: String,
    val password: String
)

@JsonClass(generateAdapter = true)
data class AuthUserDto(
    val id: Int,
    val email: String,
    @Json(name = "display_name") val displayName: String,
    val role: String,
    @Json(name = "email_verified") val emailVerified: Boolean = false,
    @Json(name = "is_minor") val isMinor: Boolean = false,
    @Json(name = "guardian_consent_verified") val guardianConsentVerified: Boolean = false,
    @Json(name = "session_version") val sessionVersion: Int = 0
)

@JsonClass(generateAdapter = true)
data class AuthSessionResponseDto(
    val token: String,
    val user: AuthUserDto
)

@JsonClass(generateAdapter = true)
data class EmailRequestDto(
    val email: String
)

@JsonClass(generateAdapter = true)
data class GuardianConsentRequestDto(
    @Json(name = "guardian_name") val guardianName: String,
    @Json(name = "guardian_contact") val guardianContact: String,
    @Json(name = "consent_scope") val consentScope: String,
    @Json(name = "confirmed") val confirmed: Boolean
)

@JsonClass(generateAdapter = true)
data class SafetyReportRequestDto(
    val category: String,
    @Json(name = "target_type") val targetType: String,
    @Json(name = "target_label") val targetLabel: String,
    val description: String
)

@JsonClass(generateAdapter = true)
data class MentorApplicationDto(
    val id: Int,
    @Json(name = "applicant_name") val applicantName: String,
    @Json(name = "skill_id") val skillId: String,
    @Json(name = "skill_title") val skillTitle: String,
    val level: String,
    @Json(name = "category_name") val categoryName: String = "",
    val experience: String,
    @Json(name = "evidence_file_name") val evidenceFileName: String? = null,
    val status: String,
    @Json(name = "interview_scheduled_at") val interviewScheduledAt: String? = null,
    @Json(name = "interview_note") val interviewNote: String? = null,
    @Json(name = "decision_rationale") val decisionRationale: String? = null,
    @Json(name = "updated_at") val updatedAt: String
)

@JsonClass(generateAdapter = true)
data class MentorGrantDto(
    val id: Int,
    @Json(name = "mentor_user_id") val mentorUserId: Int,
    @Json(name = "mentor_name") val mentorName: String,
    @Json(name = "skill_id") val skillId: String,
    @Json(name = "skill_title") val skillTitle: String,
    val level: String,
    val status: String,
    val rationale: String = "",
    @Json(name = "granted_by_email") val grantedByEmail: String? = null,
    @Json(name = "updated_at") val updatedAt: String
)

@JsonClass(generateAdapter = true)
data class AvailabilitySlotDto(
    val id: Int = 0,
    @Json(name = "skill_id") val skillId: String,
    @Json(name = "skill_title") val skillTitle: String = "",
    val level: String,
    @Json(name = "weekday_label") val weekdayLabel: String,
    @Json(name = "start_time") val startTime: String,
    @Json(name = "end_time") val endTime: String,
    val format: String
)

@JsonClass(generateAdapter = true)
data class BookingEventDto(
    @Json(name = "old_status") val oldStatus: String? = null,
    @Json(name = "new_status") val newStatus: String,
    @Json(name = "changed_by") val changedBy: String = "",
    val note: String = "",
    @Json(name = "created_at") val createdAt: String
)

@JsonClass(generateAdapter = true)
data class BookingDto(
    val id: Int,
    val reference: String,
    @Json(name = "skill_id") val skillId: String,
    @Json(name = "skill_title") val skillTitle: String,
    val level: String,
    @Json(name = "mentor_name") val mentorName: String,
    @Json(name = "learner_name") val learnerName: String,
    val format: String,
    @Json(name = "slot_label") val slotLabel: String,
    val status: String,
    @Json(name = "payment_mode") val paymentMode: String = "demo",
    @Json(name = "updated_at") val updatedAt: String,
    val history: List<BookingEventDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CreateBookingRequestDto(
    @Json(name = "mentor_id") val mentorId: Int,
    @Json(name = "skill_id") val skillId: String,
    val level: String,
    val format: String,
    @Json(name = "slot_label") val slotLabel: String,
    @Json(name = "note") val note: String = ""
)

@JsonClass(generateAdapter = true)
data class BookingTransitionRequestDto(
    val status: String,
    val reason: String
)

@JsonClass(generateAdapter = true)
data class AdminOverviewDto(
    @Json(name = "new_enquiries") val newEnquiries: Int = 0,
    @Json(name = "pending_applications") val pendingApplications: Int = 0,
    @Json(name = "published_skills") val publishedSkills: Int = 0,
    @Json(name = "active_mentors") val activeMentors: Int = 0,
    @Json(name = "open_safety_reports") val openSafetyReports: Int = 0,
    @Json(name = "contact_messages") val contactMessages: Int = 0
)

@JsonClass(generateAdapter = true)
data class ScheduleInterviewRequestDto(
    @Json(name = "application_id") val applicationId: Int,
    @Json(name = "scheduled_at_utc") val scheduledAtUtc: String,
    val note: String = ""
)

@JsonClass(generateAdapter = true)
data class InterviewEvaluationRequestDto(
    @Json(name = "practical_competence") val practicalCompetence: Int,
    @Json(name = "subject_understanding") val subjectUnderstanding: Int,
    val communication: Int,
    @Json(name = "teaching_ability") val teachingAbility: Int,
    @Json(name = "safety_and_suitability") val safetyAndSuitability: Int,
    @Json(name = "evidence_summary") val evidenceSummary: String,
    val outcome: String, // approved | rejected
    val rationale: String
)

@JsonClass(generateAdapter = true)
data class GrantDecisionRequestDto(
    val status: String, // approved | rejected | suspended | revoked
    val reason: String
)

@JsonClass(generateAdapter = true)
data class AuditLogDto(
    val id: Int,
    @Json(name = "actor_email") val actorEmail: String,
    val action: String,
    @Json(name = "target_label") val targetLabel: String,
    @Json(name = "old_state") val oldState: String? = null,
    @Json(name = "new_state") val newState: String? = null,
    val reason: String,
    @Json(name = "created_at") val createdAt: String
)

@JsonClass(generateAdapter = true)
data class EnquiryAdminDto(
    val id: Int,
    val reference: String,
    @Json(name = "skill_title") val skillTitle: String,
    @Json(name = "learner_name") val learnerName: String,
    val format: String,
    val location: String? = null,
    val message: String? = null,
    val status: String,
    @Json(name = "created_at") val createdAt: String
)

@JsonClass(generateAdapter = true)
data class EnquiryStatusUpdateDto(
    val status: String,
    val note: String = ""
)

@JsonClass(generateAdapter = true)
data class SafetyReportAdminDto(
    val id: Int,
    val category: String,
    @Json(name = "target_label") val targetLabel: String,
    val description: String,
    val status: String,
    @Json(name = "created_at") val createdAt: String
)

@JsonClass(generateAdapter = true)
data class NotificationDto(
    val id: Int,
    val title: String,
    val message: String,
    @Json(name = "created_at") val createdAt: String,
    @Json(name = "is_read") val isRead: Boolean = false
)
