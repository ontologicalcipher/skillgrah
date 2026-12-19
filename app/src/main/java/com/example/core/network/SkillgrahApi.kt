package com.example.core.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Retrofit contract for the authoritative SKILLGRAH Flask backend.
 * Preserves existing website API endpoints verbatim and defines proposed /api/v1/ extensions.
 */
interface SkillgrahApi {

    // --- Existing Flask routes (unchanged contracts) ---

    @GET("healthz")
    suspend fun healthz(): Response<HealthDto>

    @GET("api/categories")
    suspend fun getCategories(): Response<List<CategoryDto>>

    @GET("api/skills")
    suspend fun getSkills(
        @Query("category") category: String? = null,
        @Query("q") query: String? = null
    ): Response<List<SkillDto>>

    @GET("api/skills/{slug}")
    suspend fun getSkill(@Path("slug") slug: String): Response<SkillDto>

    @GET("api/trainers")
    suspend fun getPublicTrainers(): Response<List<PublicTrainerDto>>

    @POST("api/enquiries")
    suspend fun submitEnquiry(@Body body: EnquiryRequestDto): Response<EnquiryResponseDto>

    @POST("api/enquiries/{ref}/status")
    suspend fun lookupEnquiryStatus(
        @Path("ref") reference: String,
        @Body body: EnquiryStatusRequestDto
    ): Response<EnquiryStatusResponseDto>

    @POST("api/trainer-applications")
    suspend fun submitLegacyTrainerApplication(
        @Body body: LegacyTrainerApplicationRequestDto
    ): Response<MessageResponseDto>

    @POST("api/contact")
    suspend fun submitContact(@Body body: ContactRequestDto): Response<MessageResponseDto>

    // --- Proposed /api/v1/ Flask extensions (migration 0003) ---

    @POST("api/v1/auth/register")
    suspend fun register(@Body body: RegisterRequestDto): Response<AuthSessionResponseDto>

    @POST("api/v1/auth/login")
    suspend fun login(@Body body: LoginRequestDto): Response<AuthSessionResponseDto>

    @POST("api/v1/auth/logout")
    suspend fun logout(): Response<MessageResponseDto>

    @GET("api/v1/auth/me")
    suspend fun getMe(): Response<AuthUserDto>

    @POST("api/v1/auth/password-reset-request")
    suspend fun requestPasswordReset(@Body body: EmailRequestDto): Response<MessageResponseDto>

    @POST("api/v1/auth/email-verification-request")
    suspend fun requestEmailVerification(@Body body: EmailRequestDto): Response<MessageResponseDto>

    @GET("api/v1/mentors")
    suspend fun getMentorsBySkillAndLevel(
        @Query("skill_id") skillId: String? = null,
        @Query("level") level: String? = null
    ): Response<List<PublicTrainerDto>>

    @POST("api/v1/guardian-consent")
    suspend fun submitGuardianConsent(@Body body: GuardianConsentRequestDto): Response<MessageResponseDto>

    @POST("api/v1/safety-reports")
    suspend fun submitSafetyReport(@Body body: SafetyReportRequestDto): Response<MessageResponseDto>

    @GET("api/v1/notifications")
    suspend fun getNotifications(): Response<List<NotificationDto>>

    @GET("api/v1/mentor/applications")
    suspend fun getMyMentorApplications(): Response<List<MentorApplicationDto>>

    @GET("api/v1/mentor/grants")
    suspend fun getMyMentorGrants(): Response<List<MentorGrantDto>>

    @GET("api/v1/mentor/availability")
    suspend fun getMyAvailability(): Response<List<AvailabilitySlotDto>>

    @POST("api/v1/mentor/availability")
    suspend fun addAvailability(@Body body: AvailabilitySlotDto): Response<AvailabilitySlotDto>

    @DELETE("api/v1/mentor/availability/{id}")
    suspend fun deleteAvailability(@Path("id") id: Int): Response<MessageResponseDto>

    @GET("api/v1/bookings")
    suspend fun getBookings(): Response<List<BookingDto>>

    @POST("api/v1/bookings")
    suspend fun createBooking(@Body body: CreateBookingRequestDto): Response<BookingDto>

    @POST("api/v1/bookings/{id}/transition")
    suspend fun transitionBooking(
        @Path("id") id: Int,
        @Body body: BookingTransitionRequestDto
    ): Response<BookingDto>

    // --- Admin endpoints (enforced server-side with role='admin') ---

    @GET("api/v1/admin/overview")
    suspend fun getAdminOverview(): Response<AdminOverviewDto>

    @GET("api/v1/admin/applications")
    suspend fun getAdminApplications(): Response<List<MentorApplicationDto>>

    @GET("api/v1/admin/grants")
    suspend fun getAdminGrants(): Response<List<MentorGrantDto>>

    @POST("api/v1/admin/interviews")
    suspend fun scheduleInterview(@Body body: ScheduleInterviewRequestDto): Response<MessageResponseDto>

    @POST("api/v1/admin/interviews/{id}/evaluate")
    suspend fun evaluateInterview(
        @Path("id") interviewId: Int,
        @Body body: InterviewEvaluationRequestDto
    ): Response<MessageResponseDto>

    @POST("api/v1/admin/grants/{id}/decision")
    suspend fun updateGrantDecision(
        @Path("id") grantId: Int,
        @Body body: GrantDecisionRequestDto
    ): Response<MessageResponseDto>

    @GET("api/v1/admin/audit-logs")
    suspend fun getAuditLogs(): Response<List<AuditLogDto>>

    @GET("api/v1/admin/enquiries")
    suspend fun getAdminEnquiries(): Response<List<EnquiryAdminDto>>

    @POST("api/v1/admin/enquiries/{id}/status")
    suspend fun updateEnquiryStatus(
        @Path("id") id: Int,
        @Body body: EnquiryStatusUpdateDto
    ): Response<MessageResponseDto>

    @GET("api/v1/admin/reports")
    suspend fun getAdminSafetyReports(): Response<List<SafetyReportAdminDto>>
}
