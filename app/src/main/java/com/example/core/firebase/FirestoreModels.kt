package com.example.core.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class FsUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: String = "learner",
    val minorFlag: Boolean = false,
    val guardianConsentVerified: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsSavedMentor(
    @DocumentId val id: String = "",
    val mentorId: String = "",
    val displayName: String = "",
    val city: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsNotification(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val readFlag: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsGuardianConsent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val guardianName: String = "",
    val guardianContact: String = "",
    val scope: String = "",
    val confirmedFlag: Boolean = false,
    val status: String = "submitted",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsCategory(
    @DocumentId val id: String = "",
    val slug: String = "",
    val name: String = "",
    val blurb: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsSkill(
    @DocumentId val id: String = "",
    val categorySlug: String = "",
    val title: String = "",
    val level: String = "Beginner",
    val formats: List<String> = emptyList(),
    val summary: String = "",
    val outcomes: List<String> = emptyList(),
    val prerequisites: String = "None",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsPublicMentor(
    @DocumentId val id: String = "",
    val displayName: String = "",
    val bio: String = "",
    val city: String = "",
    val approvedSkillKeys: List<String> = emptyList(),
    val activeFlag: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsMentorApplication(
    @DocumentId val id: String = "",
    val userId: String = "",
    val applicantName: String = "",
    val skillId: String = "",
    val skillTitle: String = "",
    val level: String = "Beginner",
    val categoryName: String = "",
    val experience: String = "",
    val status: String = "pending",
    val interviewScheduledAt: String? = null,
    val interviewNote: String? = null,
    val decisionRationale: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsMentorGrant(
    @DocumentId val id: String = "",
    val mentorUserId: String = "",
    val mentorName: String = "",
    val skillId: String = "",
    val skillTitle: String = "",
    val level: String = "Beginner",
    val status: String = "pending",
    val rationale: String = "",
    val grantedByEmail: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsAvailabilitySlot(
    @DocumentId val id: String = "",
    val mentorUserId: String = "",
    val grantId: String = "",
    val skillId: String = "",
    val skillTitle: String = "",
    val level: String = "Beginner",
    val weekdayLabel: String = "",
    val startTime: String = "",
    val endTime: String = "",
    val format: String = "Home",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsEnquiry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val reference: String = "",
    val skillId: String = "",
    val skillTitle: String = "",
    val learnerName: String = "",
    val contact: String = "",
    val format: String = "home",
    val location: String? = null,
    val message: String? = null,
    val status: String = "new",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsBooking(
    @DocumentId val id: String = "",
    val learnerId: String = "",
    val mentorUserId: String = "",
    val reference: String = "",
    val skillId: String = "",
    val skillTitle: String = "",
    val level: String = "Beginner",
    val mentorName: String = "",
    val learnerName: String = "",
    val format: String = "Home",
    val slotLabel: String = "",
    val status: String = "requested",
    val paymentMode: String = "demo",
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsSafetyReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "",
    val targetType: String = "",
    val targetLabel: String = "",
    val description: String = "",
    val status: String = "open",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsContactMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val message: String = "",
    val status: String = "new",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FsAuditLog(
    @DocumentId val id: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val targetLabel: String = "",
    val oldState: String? = null,
    val newState: String? = null,
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
