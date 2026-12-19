package com.example.data.repository

import com.example.core.network.ApiClientFactory
import com.example.core.network.AvailabilitySlotDto
import com.example.core.network.BookingTransitionRequestDto
import com.example.core.network.CreateBookingRequestDto
import com.example.core.network.EmailRequestDto
import com.example.core.network.GrantDecisionRequestDto
import com.example.core.network.GuardianConsentRequestDto
import com.example.core.network.InterviewEvaluationRequestDto
import com.example.core.network.LoginRequestDto
import com.example.core.network.RegisterRequestDto
import com.example.core.network.ScheduleInterviewRequestDto
import com.example.core.network.EnquiryStatusUpdateDto
import com.example.core.security.SecureTokenStore
import com.example.core.validation.InputValidator
import com.example.domain.model.AdminOverview
import com.example.domain.model.AuditLogEntry
import com.example.domain.model.AuthUser
import com.example.domain.model.AvailabilitySlot
import com.example.domain.model.BookingRecord
import com.example.domain.model.BookingStatus
import com.example.domain.model.BookingStatusEvent
import com.example.domain.model.EnquiryRecord
import com.example.domain.model.GrantStatus
import com.example.domain.model.InterviewRubric
import com.example.domain.model.MentorApplicationRecord
import com.example.domain.model.MentorGrantRecord
import com.example.domain.model.NotificationItem
import com.example.domain.model.SafetyReportRecord
import com.example.domain.model.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Authoritative Flask-backed repository for authentication, role-scoped workflows,
 * subject+level mentor verification, bookings, and admin actions.
 * NO local auth bypass, NO hardcoded admin credentials, NO offline approvals.
 */
class AuthAndWorkflowRepository(
    private val apiFactory: ApiClientFactory,
    private val tokenStore: SecureTokenStore
) {
    private val _currentUser = MutableStateFlow<AuthUser?>(null)
    val currentUser: StateFlow<AuthUser?> = _currentUser.asStateFlow()

    fun clearLocalSession() {
        tokenStore.clearToken()
        _currentUser.value = null
    }

    suspend fun restoreSession(): ApiResult<AuthUser> = withContext(Dispatchers.IO) {
        if (tokenStore.getToken().isNullOrBlank()) {
            return@withContext ApiResult.ServerRequired("Not signed in.")
        }
        val api = apiFactory.createOrNull()
            ?: return@withContext ApiResult.ServerRequired("Flask server URL is not configured.")
        return@withContext try {
            val resp = api.getMe()
            val body = resp.body()
            if (resp.isSuccessful && body != null) {
                val user = AuthUser(
                    id = body.id,
                    email = body.email,
                    displayName = body.displayName,
                    role = UserRole.fromApi(body.role),
                    emailVerified = body.emailVerified,
                    isMinor = body.isMinor,
                    guardianConsentVerified = body.guardianConsentVerified,
                    sessionVersion = body.sessionVersion
                )
                _currentUser.value = user
                ApiResult.Success(user)
            } else {
                if (resp.code() == 401) clearLocalSession()
                ApiResult.Error("Session expired or server unavailable.", resp.code())
            }
        } catch (e: IOException) {
            ApiResult.Error("Cannot verify active session while offline.")
        }
    }

    suspend fun register(
        email: String,
        password: String,
        displayName: String,
        role: UserRole,
        isMinor: Boolean
    ): ApiResult<AuthUser> = withContext(Dispatchers.IO) {
        // Hard client-side guard echoing strict Flask server-side policy
        if (!InputValidator.isAllowedPublicRegistrationRole(role.apiValue)) {
            return@withContext ApiResult.Error("Admin accounts cannot be created through public registration.")
        }
        val api = apiFactory.createOrNull()
            ?: return@withContext ApiResult.ServerRequired(
                "Account registration requires a connected SKILLGRAH Flask server. Demo Preview cannot create accounts."
            )
        return@withContext try {
            val resp = api.register(
                RegisterRequestDto(email.trim(), password, displayName.trim(), role.apiValue, isMinor)
            )
            val body = resp.body()
            if (resp.isSuccessful && body != null) {
                tokenStore.saveToken(body.token)
                val user = AuthUser(
                    id = body.user.id,
                    email = body.user.email,
                    displayName = body.user.displayName,
                    role = UserRole.fromApi(body.user.role),
                    emailVerified = body.user.emailVerified,
                    isMinor = body.user.isMinor,
                    guardianConsentVerified = body.user.guardianConsentVerified,
                    sessionVersion = body.user.sessionVersion
                )
                _currentUser.value = user
                ApiResult.Success(user, "Account registered on Flask.")
            } else {
                ApiResult.Error("Registration failed (HTTP ${resp.code()}).", resp.code())
            }
        } catch (e: IOException) {
            ApiResult.Error("Offline: cannot register account without reaching Flask.")
        }
    }

    suspend fun login(email: String, password: String): ApiResult<AuthUser> = withContext(Dispatchers.IO) {
        val api = apiFactory.createOrNull()
            ?: return@withContext ApiResult.ServerRequired(
                "Sign-in requires a connected SKILLGRAH Flask server. Configure the server URL in Settings."
            )
        return@withContext try {
            val resp = api.login(LoginRequestDto(email.trim(), password))
            val body = resp.body()
            if (resp.isSuccessful && body != null) {
                tokenStore.saveToken(body.token)
                val user = AuthUser(
                    id = body.user.id,
                    email = body.user.email,
                    displayName = body.user.displayName,
                    role = UserRole.fromApi(body.user.role),
                    emailVerified = body.user.emailVerified,
                    isMinor = body.user.isMinor,
                    guardianConsentVerified = body.user.guardianConsentVerified,
                    sessionVersion = body.user.sessionVersion
                )
                _currentUser.value = user
                ApiResult.Success(user, "Signed in via Flask.")
            } else {
                ApiResult.Error("Invalid email or password (HTTP ${resp.code()}).", resp.code())
            }
        } catch (e: IOException) {
            ApiResult.Error("Offline: Flask backend could not be reached.")
        }
    }

    suspend fun logout(): ApiResult<String> = withContext(Dispatchers.IO) {
        val api = apiFactory.createOrNull()
        val remoteMessage = if (api != null) {
            runCatching { api.logout() }.fold(
                onSuccess = { if (it.isSuccessful) "Signed out and server session revoked." else "Local session cleared; confirm server revocation." },
                onFailure = { "Local token cleared (server unreachable for revocation)." }
            )
        } else {
            "Local token cleared."
        }
        clearLocalSession()
        ApiResult.Success(remoteMessage)
    }

    suspend fun requestPasswordReset(email: String): ApiResult<String> = withContext(Dispatchers.IO) {
        val api = apiFactory.createOrNull()
            ?: return@withContext ApiResult.ServerRequired("Password reset requires a live Flask server with email configured.")
        return@withContext try {
            val resp = api.requestPasswordReset(EmailRequestDto(email.trim()))
            if (resp.isSuccessful) ApiResult.Success(resp.body()?.message ?: "If an account exists, reset instructions were queued.")
            else ApiResult.Error("Password reset request failed (HTTP ${resp.code()}).", resp.code())
        } catch (e: IOException) {
            ApiResult.Error("Offline: cannot request password reset.")
        }
    }

    suspend fun requestEmailVerification(email: String): ApiResult<String> = withContext(Dispatchers.IO) {
        val api = apiFactory.createOrNull()
            ?: return@withContext ApiResult.ServerRequired("Email verification requires a live Flask server.")
        return@withContext try {
            val resp = api.requestEmailVerification(EmailRequestDto(email.trim()))
            if (resp.isSuccessful) ApiResult.Success(resp.body()?.message ?: "Verification email request sent.")
            else ApiResult.Error("Request failed (HTTP ${resp.code()}).", resp.code())
        } catch (e: IOException) {
            ApiResult.Error("Offline: cannot send verification request.")
        }
    }

    suspend fun submitGuardianConsent(
        guardianName: String,
        guardianContact: String,
        scope: String,
        confirmed: Boolean
    ): ApiResult<String> = withContext(Dispatchers.IO) {
        val api = apiFactory.createOrNull()
            ?: return@withContext ApiResult.ServerRequired("Guardian consent must be recorded on the authoritative Flask server.")
        return@withContext try {
            val resp = api.submitGuardianConsent(
                GuardianConsentRequestDto(guardianName.trim(), guardianContact.trim(), scope.trim(), confirmed)
            )
            if (resp.isSuccessful) ApiResult.Success(resp.body()?.message ?: "Guardian consent recorded for review.")
            else ApiResult.Error("Could not record guardian consent (HTTP ${resp.code()}).", resp.code())
        } catch (e: IOException) {
            ApiResult.Error("Offline: guardian consent requires live server acknowledgement.")
        }
    }

    suspend fun fetchNotifications(): ApiResult<List<NotificationItem>> = withContext(Dispatchers.IO) {
        val api = apiFactory.createOrNull()
            ?: return@withContext ApiResult.ServerRequired("Connect to Flask to load notifications.")
        return@withContext try {
            val resp = api.getNotifications()
            if (resp.isSuccessful) {
                ApiResult.Success(resp.body().orEmpty().map { NotificationItem(it.id, it.title, it.message, it.createdAt, it.isRead) })
            } else {
                ApiResult.Error("Could not load notifications (HTTP ${resp.code()}).", resp.code())
            }
        } catch (e: IOException) {
            ApiResult.Error("Offline: notifications unavailable.")
        }
    }

    suspend fun fetchMyMentorApplications(): ApiResult<List<MentorApplicationRecord>> = withContext(Dispatchers.IO) {
        val api = apiFactory.createOrNull()
            ?: return@withContext ApiResult.ServerRequired("Connect to Flask to load your mentor applications.")
        return@withContext try {
            val resp = api.getMyMentorApplications()
            if (resp.isSuccessful) {
                ApiResult.Success(resp.body().orEmpty().map {
                    MentorApplicationRecord(
                        it.id, it.applicantName, it.skillId, it.skillTitle, it.level,
                        it.categoryName, it.experience, it.evidenceFileName,
                        GrantStatus.fromApi(it.status), it.interviewScheduledAt,
                        it.interviewNote, it.decisionRationale, it.updatedAt
                    )
                })
            } else {
                ApiResult.Error("Could not load applications (HTTP ${resp.code()}).", resp.code())
            }
        } catch (e: IOException) {
            ApiResult.Error("Offline: mentor applications require connectivity.")
        }
    }

    suspend fun fetchMyMentorGrants(): ApiResult<List<MentorGrantRecord>> = withContext(Dispatchers.IO) {
        val api = apiFactory.createOrNull()
            ?: return@withContext ApiResult.ServerRequired("Connect to Flask to inspect server-verified (subject, level) grants.")
        return@withContext try {
            val resp = api.getMyMentorGrants()
            if (resp.isSuccessful) {
                ApiResult.Success(resp.body().orEmpty().map {
                    MentorGrantRecord(
                        it.id, it.mentorUserId, it.mentorName, it.skillId, it.skillTitle,
                        it.level, GrantStatus.fromApi(it.status), it.rationale, it.grantedByEmail, it.updatedAt
                    )
                })
            } else {
                ApiResult.Error("Could not load grants (HTTP ${resp.code()}).", resp.code())
            }
        } catch (e: IOException) {
            ApiResult.Error("Offline: grants cannot be verified locally.")
        }
    }

    suspend fun fetchMyAvailability(): ApiResult<List<AvailabilitySlot>> = withContext(Dispatchers.IO) {
        val api = apiFactory.createOrNull()
            ?: return@withContext ApiResult.ServerRequired("Connect to Flask to manage availability.")
        return@withContext try {
            val resp = api.getMyAvailability()
            if (resp.isSuccessful) {
                ApiResult.Success(resp.body().orEmpty().map {
                    AvailabilitySlot(it.id, it.skillId, it.skillTitle, it.level, it.weekdayLabel, it.startTime, it.endTime, it.format)
                })
            } else ApiResult.Error("Failed to load availability (HTTP ${resp.code()}).", resp.code())
        } catch (e: IOException) {
            ApiResult.Error("Offline: availability unavailable.")
        }
    }

    suspend fun addAvailability(slot: AvailabilitySlotDto): ApiResult<AvailabilitySlot> = withContext(Dispatchers.IO) {
        val api = apiFactory.createOrNull()
            ?: return@withContext ApiResult.ServerRequired("Availability updates must be validated by Flask against your active (subject, level) grant.")
        return@withContext try {
            val resp = api.addAvailability(slot)
            val body = resp.body()
            if (resp.isSuccessful && body != null) {
                ApiResult.Success(
                    AvailabilitySlot(body.id, body.skillId, body.skillTitle, body.level, body.weekdayLabel, body.startTime, body.endTime, body.format)
                )
            } else ApiResult.Error("Server rejected slot — confirm you hold an active approved grant for this exact subject and level (HTTP ${resp.code()}).", resp.code())
        } catch (e: IOException) {
            ApiResult.Error("Offline: cannot publish availability.")
        }
    }

    suspend fun fetchBookings(): ApiResult<List<BookingRecord>> = withContext(Dispatchers.IO) {
        val api = apiFactory.createOrNull()
            ?: return@withContext ApiResult.ServerRequired("Connect to Flask to view server-verified bookings.")
        return@withContext try {
            val resp = api.getBookings()
            if (resp.isSuccessful) {
                ApiResult.Success(resp.body().orEmpty().map { b ->
                    BookingRecord(
                        b.id, b.reference, b.skillId, b.skillTitle, b.level,
                        b.mentorName, b.learnerName, b.format, b.slotLabel,
                        BookingStatus.fromApi(b.status), b.paymentMode, b.updatedAt,
                        b.history.map { BookingStatusEvent(it.oldStatus, it.newStatus, it.changedBy, it.note, it.createdAt) }
                    )
                })
            } else ApiResult.Error("Could not load bookings (HTTP ${resp.code()}).", resp.code())
        } catch (e: IOException) {
            ApiResult.Error("Offline: bookings unavailable.")
        }
    }

    suspend fun createBooking(request: CreateBookingRequestDto): ApiResult<String> = withContext(Dispatchers.IO) {
        val api = apiFactory.createOrNull()
            ?: return@withContext ApiResult.ServerRequired("Bookings require a live Flask server to validate the mentor's active (subject, level) grant.")
        return@withContext try {
            val resp = api.createBooking(request)
            if (resp.isSuccessful) {
                val ref = resp.body()?.reference ?: "issued"
                ApiResult.Success("Booking requested (Ref: $ref). Payment remains in Demo Mode.")
            } else {
                ApiResult.Error("Booking rejected by server (HTTP ${resp.code()}).", resp.code())
            }
        } catch (e: IOException) {
            ApiResult.Error("Offline: booking could not be created.")
        }
    }

    suspend fun transitionBooking(id: Int, targetStatus: BookingStatus, reason: String): ApiResult<String> =
        withContext(Dispatchers.IO) {
            val api = apiFactory.createOrNull()
                ?: return@withContext ApiResult.ServerRequired("Booking updates require a live Flask connection.")
            return@withContext try {
                val resp = api.transitionBooking(id, BookingTransitionRequestDto(targetStatus.apiValue, reason.trim()))
                if (resp.isSuccessful) ApiResult.Success("Booking updated to ${targetStatus.displayLabel}.")
                else ApiResult.Error("Transition rejected (HTTP ${resp.code()}).", resp.code())
            } catch (e: IOException) {
                ApiResult.Error("Offline: could not update booking.")
            }
        }

    // --- Admin operations (strictly server-enforced role='admin') ---

    suspend fun fetchAdminOverview(): ApiResult<AdminOverview> = withContext(Dispatchers.IO) {
        val api = apiFactory.createOrNull()
            ?: return@withContext ApiResult.ServerRequired("Admin portal requires an authenticated Flask server connection.")
        return@withContext try {
            val resp = api.getAdminOverview()
            val b = resp.body()
            if (resp.isSuccessful && b != null) {
                ApiResult.Success(AdminOverview(b.newEnquiries, b.pendingApplications, b.publishedSkills, b.activeMentors, b.openSafetyReports, b.contactMessages))
            } else ApiResult.Error("Admin access denied or unavailable (HTTP ${resp.code()}).", resp.code())
        } catch (e: IOException) {
            ApiResult.Error("Offline: admin dashboard unavailable.")
        }
    }

    suspend fun fetchAdminApplications(): ApiResult<List<MentorApplicationRecord>> = withContext(Dispatchers.IO) {
        val api = apiFactory.createOrNull() ?: return@withContext ApiResult.ServerRequired("Connect to Flask as Admin.")
        return@withContext try {
            val resp = api.getAdminApplications()
            if (resp.isSuccessful) {
                ApiResult.Success(resp.body().orEmpty().map {
                    MentorApplicationRecord(
                        it.id, it.applicantName, it.skillId, it.skillTitle, it.level,
                        it.categoryName, it.experience, it.evidenceFileName,
                        GrantStatus.fromApi(it.status), it.interviewScheduledAt,
                        it.interviewNote, it.decisionRationale, it.updatedAt
                    )
                })
            } else ApiResult.Error("Unauthorized or failed (HTTP ${resp.code()}).", resp.code())
        } catch (e: IOException) {
            ApiResult.Error("Offline.")
        }
    }

    suspend fun fetchAdminGrants(): ApiResult<List<MentorGrantRecord>> = withContext(Dispatchers.IO) {
        val api = apiFactory.createOrNull() ?: return@withContext ApiResult.ServerRequired("Connect to Flask as Admin.")
        return@withContext try {
            val resp = api.getAdminGrants()
            if (resp.isSuccessful) {
                ApiResult.Success(resp.body().orEmpty().map {
                    MentorGrantRecord(
                        it.id, it.mentorUserId, it.mentorName, it.skillId, it.skillTitle,
                        it.level, GrantStatus.fromApi(it.status), it.rationale, it.grantedByEmail, it.updatedAt
                    )
                })
            } else ApiResult.Error("Unauthorized or failed (HTTP ${resp.code()}).", resp.code())
        } catch (e: IOException) {
            ApiResult.Error("Offline.")
        }
    }

    suspend fun scheduleInterview(applicationId: Int, scheduledUtc: String, note: String): ApiResult<String> =
        withContext(Dispatchers.IO) {
            val api = apiFactory.createOrNull() ?: return@withContext ApiResult.ServerRequired("Connect to Flask as Admin.")
            return@withContext try {
                val resp = api.scheduleInterview(ScheduleInterviewRequestDto(applicationId, scheduledUtc.trim(), note.trim()))
                if (resp.isSuccessful) ApiResult.Success(resp.body()?.message ?: "Interview scheduled.")
                else ApiResult.Error("Failed (HTTP ${resp.code()}).", resp.code())
            } catch (e: IOException) {
                ApiResult.Error("Offline.")
            }
        }

    suspend fun submitInterviewEvaluation(interviewId: Int, rubric: InterviewRubric): ApiResult<String> =
        withContext(Dispatchers.IO) {
            if (!rubric.isValid()) return@withContext ApiResult.Error("Complete all 5 rubric scores (1–5) and record a rationale of at least 10 characters.")
            val api = apiFactory.createOrNull() ?: return@withContext ApiResult.ServerRequired("Evaluation decisions must be saved on Flask with append-only audit logs.")
            return@withContext try {
                val resp = api.evaluateInterview(
                    interviewId,
                    InterviewEvaluationRequestDto(
                        rubric.practicalCompetence,
                        rubric.subjectUnderstanding,
                        rubric.communication,
                        rubric.teachingAbility,
                        rubric.safetyAndSuitability,
                        rubric.evidenceSummary.trim(),
                        rubric.outcome.apiValue,
                        rubric.rationale.trim()
                    )
                )
                if (resp.isSuccessful) ApiResult.Success(resp.body()?.message ?: "Evaluation recorded in audit log.")
                else ApiResult.Error("Server rejected evaluation (HTTP ${resp.code()}).", resp.code())
            } catch (e: IOException) {
                ApiResult.Error("Offline.")
            }
        }

    suspend fun updateGrantDecision(grantId: Int, status: GrantStatus, reason: String): ApiResult<String> =
        withContext(Dispatchers.IO) {
            if (reason.trim().length < 5) return@withContext ApiResult.Error("A recorded rationale (minimum 5 characters) is mandatory for every grant decision.")
            val api = apiFactory.createOrNull() ?: return@withContext ApiResult.ServerRequired("Grant changes can only be performed on the live Flask server.")
            return@withContext try {
                val resp = api.updateGrantDecision(grantId, GrantDecisionRequestDto(status.apiValue, reason.trim()))
                if (resp.isSuccessful) ApiResult.Success(resp.body()?.message ?: "Grant updated to ${status.displayLabel} with audit entry.")
                else ApiResult.Error("Failed (HTTP ${resp.code()}).", resp.code())
            } catch (e: IOException) {
                ApiResult.Error("Offline.")
            }
        }

    suspend fun fetchAuditLogs(): ApiResult<List<AuditLogEntry>> = withContext(Dispatchers.IO) {
        val api = apiFactory.createOrNull() ?: return@withContext ApiResult.ServerRequired("Connect to Flask as Admin.")
        return@withContext try {
            val resp = api.getAuditLogs()
            if (resp.isSuccessful) {
                ApiResult.Success(resp.body().orEmpty().map {
                    AuditLogEntry(it.id, it.actorEmail, it.action, it.targetLabel, it.oldState, it.newState, it.reason, it.createdAt)
                })
            } else ApiResult.Error("Unauthorized or failed (HTTP ${resp.code()}).", resp.code())
        } catch (e: IOException) {
            ApiResult.Error("Offline.")
        }
    }

    suspend fun fetchAdminEnquiries(): ApiResult<List<EnquiryRecord>> = withContext(Dispatchers.IO) {
        val api = apiFactory.createOrNull() ?: return@withContext ApiResult.ServerRequired("Connect to Flask as Admin.")
        return@withContext try {
            val resp = api.getAdminEnquiries()
            if (resp.isSuccessful) {
                ApiResult.Success(resp.body().orEmpty().map {
                    EnquiryRecord(it.id, it.reference, it.skillTitle, it.learnerName, it.format, it.location, it.message, it.status, it.createdAt)
                })
            } else ApiResult.Error("Unauthorized or failed (HTTP ${resp.code()}).", resp.code())
        } catch (e: IOException) {
            ApiResult.Error("Offline.")
        }
    }

    suspend fun updateAdminEnquiryStatus(id: Int, status: String, note: String): ApiResult<String> =
        withContext(Dispatchers.IO) {
            val api = apiFactory.createOrNull() ?: return@withContext ApiResult.ServerRequired("Connect to Flask as Admin.")
            return@withContext try {
                val resp = api.updateEnquiryStatus(id, EnquiryStatusUpdateDto(status, note.trim()))
                if (resp.isSuccessful) ApiResult.Success("Enquiry updated to $status.")
                else ApiResult.Error("Failed (HTTP ${resp.code()}).", resp.code())
            } catch (e: IOException) {
                ApiResult.Error("Offline.")
            }
        }

    suspend fun fetchAdminSafetyReports(): ApiResult<List<SafetyReportRecord>> = withContext(Dispatchers.IO) {
        val api = apiFactory.createOrNull() ?: return@withContext ApiResult.ServerRequired("Connect to Flask as Admin.")
        return@withContext try {
            val resp = api.getAdminSafetyReports()
            if (resp.isSuccessful) {
                ApiResult.Success(resp.body().orEmpty().map {
                    SafetyReportRecord(it.id, it.category, it.targetLabel, it.description, it.status, it.createdAt)
                })
            } else ApiResult.Error("Unauthorized or failed (HTTP ${resp.code()}).", resp.code())
        } catch (e: IOException) {
            ApiResult.Error("Offline.")
        }
    }
}
