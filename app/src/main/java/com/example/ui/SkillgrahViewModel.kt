package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.AppContainer
import com.example.core.database.SavedMentorRefEntity
import com.example.core.network.AvailabilitySlotDto
import com.example.core.network.ContactRequestDto
import com.example.core.network.CreateBookingRequestDto
import com.example.core.network.EnquiryRequestDto
import com.example.core.network.LegacyTrainerApplicationRequestDto
import com.example.core.network.SafetyReportRequestDto
import com.example.core.validation.InputValidator
import com.example.data.repository.ApiResult
import com.example.domain.model.AdminOverview
import com.example.domain.model.AuditLogEntry
import com.example.domain.model.AuthUser
import com.example.domain.model.AvailabilitySlot
import com.example.domain.model.BookingRecord
import com.example.domain.model.BookingStatus
import com.example.domain.model.Category
import com.example.domain.model.ConnectionMode
import com.example.domain.model.EnquiryRecord
import com.example.domain.model.GrantStatus
import com.example.domain.model.InterviewRubric
import com.example.domain.model.MentorApplicationRecord
import com.example.domain.model.MentorGrantRecord
import com.example.domain.model.NotificationItem
import com.example.domain.model.PendingOutboxItem
import com.example.domain.model.PublicMentor
import com.example.domain.model.SafetyReportRecord
import com.example.domain.model.Skill
import com.example.domain.model.UserRole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class StatusMessage(
    val text: String,
    val isError: Boolean = false,
    val isWarning: Boolean = false
)

data class ExploreFilterState(
    val query: String = "",
    val categorySlug: String = "",
    val level: String = "",
    val format: String = "",
    val duration: String = "" // "", "under-5", "5-20", "over-20"
)

class SkillgrahViewModel(private val container: AppContainer) : ViewModel() {

    private val catalogRepo = container.catalogRepo
    private val authRepo = container.authRepo
    private val tokenStore = container.tokenStore

    val connectionMode: StateFlow<ConnectionMode> = catalogRepo.connectionMode
    val lastSyncMs: StateFlow<Long> = catalogRepo.lastSyncMs
    val currentUser: StateFlow<AuthUser?> = authRepo.currentUser

    val categories: StateFlow<List<Category>> = catalogRepo.observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val skills: StateFlow<List<Skill>> = catalogRepo.observeSkills()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val publicMentors: StateFlow<List<PublicMentor>> = catalogRepo.observePublicMentors()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedMentors: StateFlow<List<SavedMentorRefEntity>> = catalogRepo.observeSavedMentorRefs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingOutbox: StateFlow<List<PendingOutboxItem>> = catalogRepo.observeOutbox()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _filter = MutableStateFlow(ExploreFilterState())
    val filter: StateFlow<ExploreFilterState> = _filter.asStateFlow()

    val filteredSkills: StateFlow<List<Skill>> = combine(skills, _filter) { all, f ->
        all.filter { s ->
            val textMatch = f.query.isBlank() ||
                (s.title + " " + s.summary).contains(f.query.trim(), ignoreCase = true)
            val catMatch = f.categorySlug.isBlank() || s.categorySlug == f.categorySlug
            val levelMatch = f.level.isBlank() || s.level.equals(f.level, ignoreCase = true)
            val formatMatch = f.format.isBlank() || s.formats.any { it.equals(f.format, ignoreCase = true) }
            val durationMatch = if (f.duration.isBlank()) {
                true // Unspecified durations remain visible when no duration filter is active
            } else {
                val lo = s.durationHoursMin
                val hi = s.durationHoursMax
                if (lo == null && hi == null) false
                else {
                    val est = if (lo != null && hi != null) (lo + hi) / 2.0 else (lo ?: hi ?: 0.0)
                    when (f.duration) {
                        "under-5" -> est < 5.0
                        "5-20" -> est in 5.0..20.0
                        "over-20" -> est > 20.0
                        else -> true
                    }
                }
            }
            textMatch && catMatch && levelMatch && formatMatch && durationMatch
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _serverUrlInput = MutableStateFlow(tokenStore.getServerBaseUrl())
    val serverUrlInput: StateFlow<String> = _serverUrlInput.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusBanner = MutableStateFlow<StatusMessage?>(null)
    val statusBanner: StateFlow<StatusMessage?> = _statusBanner.asStateFlow()

    private val _enquiryStatusResult = MutableStateFlow<String?>(null)
    val enquiryStatusResult: StateFlow<String?> = _enquiryStatusResult.asStateFlow()

    private val _notifications = MutableStateFlow<List<NotificationItem>>(emptyList())
    val notifications: StateFlow<List<NotificationItem>> = _notifications.asStateFlow()

    private val _myApplications = MutableStateFlow<List<MentorApplicationRecord>>(emptyList())
    val myApplications: StateFlow<List<MentorApplicationRecord>> = _myApplications.asStateFlow()

    private val _myGrants = MutableStateFlow<List<MentorGrantRecord>>(emptyList())
    val myGrants: StateFlow<List<MentorGrantRecord>> = _myGrants.asStateFlow()

    private val _myAvailability = MutableStateFlow<List<AvailabilitySlot>>(emptyList())
    val myAvailability: StateFlow<List<AvailabilitySlot>> = _myAvailability.asStateFlow()

    private val _bookings = MutableStateFlow<List<BookingRecord>>(emptyList())
    val bookings: StateFlow<List<BookingRecord>> = _bookings.asStateFlow()

    private val _adminOverview = MutableStateFlow<AdminOverview?>(null)
    val adminOverview: StateFlow<AdminOverview?> = _adminOverview.asStateFlow()

    private val _adminApplications = MutableStateFlow<List<MentorApplicationRecord>>(emptyList())
    val adminApplications: StateFlow<List<MentorApplicationRecord>> = _adminApplications.asStateFlow()

    private val _adminGrants = MutableStateFlow<List<MentorGrantRecord>>(emptyList())
    val adminGrants: StateFlow<List<MentorGrantRecord>> = _adminGrants.asStateFlow()

    private val _auditLogs = MutableStateFlow<List<AuditLogEntry>>(emptyList())
    val auditLogs: StateFlow<List<AuditLogEntry>> = _auditLogs.asStateFlow()

    private val _adminEnquiries = MutableStateFlow<List<EnquiryRecord>>(emptyList())
    val adminEnquiries: StateFlow<List<EnquiryRecord>> = _adminEnquiries.asStateFlow()

    private val _adminSafetyReports = MutableStateFlow<List<SafetyReportRecord>>(emptyList())
    val adminSafetyReports: StateFlow<List<SafetyReportRecord>> = _adminSafetyReports.asStateFlow()

    init {
        if (tokenStore.getServerBaseUrl().isNotBlank()) {
            viewModelScope.launch {
                catalogRepo.checkHealthAndSyncCatalog()
                authRepo.restoreSession()
            }
        }
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun updateFilterQuery(q: String) {
        _filter.value = _filter.value.copy(query = q)
    }

    fun updateFilterCategory(slug: String) {
        _filter.value = _filter.value.copy(categorySlug = slug)
    }

    fun updateFilterLevel(level: String) {
        _filter.value = _filter.value.copy(level = level)
    }

    fun updateFilterFormat(format: String) {
        _filter.value = _filter.value.copy(format = format)
    }

    fun updateFilterDuration(duration: String) {
        _filter.value = _filter.value.copy(duration = duration)
    }

    fun clearFilters() {
        _filter.value = ExploreFilterState()
    }

    fun saveServerUrlAndSync(rawUrl: String) {
        val cleaned = rawUrl.trim().trimEnd('/')
        if (!tokenStore.isValidServerUrl(cleaned)) {
            _statusBanner.value = StatusMessage(
                "Invalid URL. Use HTTPS (or http://localhost / http://10.0.2.2 for local Flask testing).",
                isError = true
            )
            return
        }
        tokenStore.saveServerBaseUrl(cleaned)
        _serverUrlInput.value = cleaned
        container.apiFactory.invalidate()
        viewModelScope.launch {
            _isBusy.value = true
            val res = catalogRepo.checkHealthAndSyncCatalog()
            postResult(res)
            if (cleaned.isNotBlank() && res is ApiResult.Success) {
                authRepo.restoreSession()
            } else if (cleaned.isBlank()) {
                authRepo.clearLocalSession()
            }
            _isBusy.value = false
        }
    }

    fun refreshCatalog() {
        viewModelScope.launch {
            _isBusy.value = true
            postResult(catalogRepo.checkHealthAndSyncCatalog())
            _isBusy.value = false
        }
    }

    fun flushOutbox() {
        viewModelScope.launch {
            _isBusy.value = true
            postResult(catalogRepo.flushPendingOutbox())
            _isBusy.value = false
        }
    }

    fun discardOutboxItem(id: Long) {
        viewModelScope.launch {
            catalogRepo.discardOutboxItem(id)
        }
    }

    fun toggleSaveMentor(mentor: PublicMentor) {
        viewModelScope.launch {
            val isSaved = savedMentors.value.any { it.mentorId == mentor.id }
            catalogRepo.toggleSaveMentor(mentor, isSaved)
        }
    }

    // --- Enquiry, contact, safety report ---

    fun submitEnquiry(skillId: String, name: String, contact: String, format: String, location: String, message: String) {
        val nameErr = InputValidator.validateField(name, "Name", 2, 100)
        val contactErr = if (InputValidator.normalizeContactKey(contact) == null) "Enter a valid email or Indian mobile number." else null
        val err = nameErr ?: contactErr
        if (err != null) {
            _statusBanner.value = StatusMessage(err, isError = true)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            postResult(
                catalogRepo.submitEnquiryOrQueue(
                    EnquiryRequestDto(skillId, name.trim(), contact.trim(), format.lowercase(), location.trim(), message.trim())
                )
            )
            _isBusy.value = false
        }
    }

    fun lookupEnquiryStatus(reference: String, contact: String) {
        if (reference.isBlank() || InputValidator.normalizeContactKey(contact) == null) {
            _enquiryStatusResult.value = "Enter a valid reference code and the matching email or Indian mobile number."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            when (val res = catalogRepo.lookupEnquiryStatus(reference, contact)) {
                is ApiResult.Success -> _enquiryStatusResult.value = res.data
                is ApiResult.ServerRequired -> _enquiryStatusResult.value = res.reason
                is ApiResult.Error -> _enquiryStatusResult.value = res.message
                is ApiResult.QueuedOffline -> _enquiryStatusResult.value = res.summary
            }
            _isBusy.value = false
        }
    }

    fun submitContact(name: String, email: String, message: String) {
        val err = InputValidator.validateField(name, "Name", 2, 100)
            ?: (if (!InputValidator.isValidEmail(email)) "Enter a valid email address." else null)
            ?: InputValidator.validateField(message, "Message", 5, 2000)
        if (err != null) {
            _statusBanner.value = StatusMessage(err, isError = true)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            postResult(catalogRepo.submitContactOrQueue(ContactRequestDto(name.trim(), email.trim(), message.trim())))
            _isBusy.value = false
        }
    }

    fun submitSafetyReport(category: String, targetType: String, targetLabel: String, description: String) {
        val err = InputValidator.validateField(description, "Report details", 10, 2000)
        if (err != null) {
            _statusBanner.value = StatusMessage(err, isError = true)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            postResult(
                catalogRepo.submitSafetyReportOrQueue(
                    SafetyReportRequestDto(category, targetType, targetLabel.trim(), description.trim())
                )
            )
            _isBusy.value = false
        }
    }

    // --- Authentication (strictly Flask-authoritative) ---

    fun login(email: String, password: String, onSuccess: () -> Unit = {}) {
        if (!InputValidator.isValidEmail(email) || password.isBlank()) {
            _statusBanner.value = StatusMessage("Enter a valid email and password.", isError = true)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = authRepo.login(email, password)
            postResult(res)
            if (res is ApiResult.Success) {
                loadAuthenticatedData()
                onSuccess()
            }
            _isBusy.value = false
        }
    }

    fun register(
        email: String,
        password: String,
        displayName: String,
        role: UserRole,
        isMinor: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        if (role == UserRole.ADMIN) {
            _statusBanner.value = StatusMessage("Admin accounts cannot be self-registered.", isError = true)
            return
        }
        val err = InputValidator.validateField(displayName, "Full name", 2, 100, rejectMarkup = true)
            ?: (if (!InputValidator.isValidEmail(email)) "Enter a valid email address." else null)
            ?: InputValidator.validatePassword(password)
        if (err != null) {
            _statusBanner.value = StatusMessage(err, isError = true)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = authRepo.register(email, password, displayName, role, isMinor)
            postResult(res)
            if (res is ApiResult.Success) {
                loadAuthenticatedData()
                onSuccess()
            }
            _isBusy.value = false
        }
    }

    fun logout() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = authRepo.logout()
            _notifications.value = emptyList()
            _myApplications.value = emptyList()
            _myGrants.value = emptyList()
            _myAvailability.value = emptyList()
            _bookings.value = emptyList()
            _adminOverview.value = null
            _adminApplications.value = emptyList()
            _adminGrants.value = emptyList()
            _auditLogs.value = emptyList()
            _adminEnquiries.value = emptyList()
            _adminSafetyReports.value = emptyList()
            postResult(res)
            _isBusy.value = false
        }
    }

    fun requestPasswordReset(email: String) {
        if (!InputValidator.isValidEmail(email)) {
            _statusBanner.value = StatusMessage("Enter a valid email address.", isError = true)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            postResult(authRepo.requestPasswordReset(email))
            _isBusy.value = false
        }
    }

    fun requestEmailVerification() {
        val email = currentUser.value?.email ?: return
        viewModelScope.launch {
            _isBusy.value = true
            postResult(authRepo.requestEmailVerification(email))
            _isBusy.value = false
        }
    }

    fun submitGuardianConsent(guardianName: String, guardianContact: String, scope: String, confirmed: Boolean) {
        val err = InputValidator.validateField(guardianName, "Guardian name", 2, 100)
            ?: (if (InputValidator.normalizeContactKey(guardianContact) == null) "Enter a valid guardian email or Indian mobile." else null)
            ?: (if (!confirmed) "Guardian confirmation checkbox is required." else null)
        if (err != null) {
            _statusBanner.value = StatusMessage(err, isError = true)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            postResult(authRepo.submitGuardianConsent(guardianName, guardianContact, scope, confirmed))
            _isBusy.value = false
        }
    }

    // --- Mentor application & availability ---

    fun submitMentorApplication(
        name: String,
        email: String,
        phone: String,
        categoryName: String,
        skillTitle: String,
        level: String,
        experience: String,
        consent: Boolean
    ) {
        val err = InputValidator.validateField(name, "Full name", 2, 100)
            ?: (if (!InputValidator.isValidEmail(email)) "Enter a valid email address." else null)
            ?: (if (InputValidator.normalizeContactKey(phone) == null) "Enter a valid Indian mobile number." else null)
            ?: InputValidator.validateField(skillTitle, "Skill", 2, 120, rejectMarkup = true)
            ?: InputValidator.validateField(experience, "Experience", 10, 2000)
            ?: (if (!consent) "Please confirm the accuracy declaration." else null)
        if (err != null) {
            _statusBanner.value = StatusMessage(err, isError = true)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            postResult(
                catalogRepo.submitLegacyMentorApplication(
                    LegacyTrainerApplicationRequestDto(
                        name = name.trim(),
                        email = email.trim(),
                        phone = phone.trim(),
                        category = categoryName,
                        skill = skillTitle.trim(),
                        level = level,
                        experience = experience.trim(),
                        consent = consent
                    )
                )
            )
            _isBusy.value = false
        }
    }

    fun loadAuthenticatedData() {
        val user = currentUser.value ?: return
        viewModelScope.launch {
            (authRepo.fetchNotifications() as? ApiResult.Success)?.let { _notifications.value = it.data }
            (authRepo.fetchBookings() as? ApiResult.Success)?.let { _bookings.value = it.data }
            if (user.role == UserRole.MENTOR || user.role == UserRole.ADMIN) {
                (authRepo.fetchMyMentorApplications() as? ApiResult.Success)?.let { _myApplications.value = it.data }
                (authRepo.fetchMyMentorGrants() as? ApiResult.Success)?.let { _myGrants.value = it.data }
                (authRepo.fetchMyAvailability() as? ApiResult.Success)?.let { _myAvailability.value = it.data }
            }
            if (user.role == UserRole.ADMIN) {
                loadAdminData()
            }
        }
    }

    fun addAvailability(skillId: String, level: String, weekday: String, start: String, end: String, format: String) {
        val hasApprovedGrant = myGrants.value.any {
            it.skillId == skillId && it.level.equals(level, ignoreCase = true) && it.status == GrantStatus.APPROVED
        }
        if (!hasApprovedGrant) {
            _statusBanner.value = StatusMessage(
                "Blocked: You need a server-approved grant for this exact subject and level before publishing availability.",
                isError = true
            )
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = authRepo.addAvailability(
                AvailabilitySlotDto(skillId = skillId, level = level, weekdayLabel = weekday, startTime = start, endTime = end, format = format)
            )
            if (res is ApiResult.Success) {
                _myAvailability.value = _myAvailability.value + res.data
                _statusBanner.value = StatusMessage("Availability slot added on Flask.")
            } else postResult(res)
            _isBusy.value = false
        }
    }

    fun createBooking(mentorId: Int, skillId: String, level: String, format: String, slotLabel: String, note: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = authRepo.createBooking(CreateBookingRequestDto(mentorId, skillId, level, format, slotLabel, note))
            postResult(res)
            if (res is ApiResult.Success) loadAuthenticatedData()
            _isBusy.value = false
        }
    }

    fun transitionBooking(bookingId: Int, target: BookingStatus, reason: String) {
        if (reason.trim().length < 5) {
            _statusBanner.value = StatusMessage("Please enter a short reason for this status change.", isError = true)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = authRepo.transitionBooking(bookingId, target, reason)
            postResult(res)
            if (res is ApiResult.Success) loadAuthenticatedData()
            _isBusy.value = false
        }
    }

    // --- Admin ---

    fun loadAdminData() {
        viewModelScope.launch {
            (authRepo.fetchAdminOverview() as? ApiResult.Success)?.let { _adminOverview.value = it.data }
            (authRepo.fetchAdminApplications() as? ApiResult.Success)?.let { _adminApplications.value = it.data }
            (authRepo.fetchAdminGrants() as? ApiResult.Success)?.let { _adminGrants.value = it.data }
            (authRepo.fetchAuditLogs() as? ApiResult.Success)?.let { _auditLogs.value = it.data }
            (authRepo.fetchAdminEnquiries() as? ApiResult.Success)?.let { _adminEnquiries.value = it.data }
            (authRepo.fetchAdminSafetyReports() as? ApiResult.Success)?.let { _adminSafetyReports.value = it.data }
        }
    }

    fun scheduleInterview(applicationId: Int, scheduledUtc: String, note: String) {
        viewModelScope.launch {
            _isBusy.value = true
            postResult(authRepo.scheduleInterview(applicationId, scheduledUtc, note))
            loadAdminData()
            _isBusy.value = false
        }
    }

    fun evaluateInterview(interviewId: Int, rubric: InterviewRubric) {
        viewModelScope.launch {
            _isBusy.value = true
            postResult(authRepo.submitInterviewEvaluation(interviewId, rubric))
            loadAdminData()
            _isBusy.value = false
        }
    }

    fun updateGrantDecision(grantId: Int, status: GrantStatus, reason: String) {
        viewModelScope.launch {
            _isBusy.value = true
            postResult(authRepo.updateGrantDecision(grantId, status, reason))
            loadAdminData()
            _isBusy.value = false
        }
    }

    fun updateEnquiryStatus(id: Int, status: String, note: String) {
        viewModelScope.launch {
            _isBusy.value = true
            postResult(authRepo.updateAdminEnquiryStatus(id, status, note))
            loadAdminData()
            _isBusy.value = false
        }
    }

    private fun postResult(result: ApiResult<*>) {
        _statusBanner.value = when (result) {
            is ApiResult.Success -> StatusMessage(result.message ?: (result.data as? String ?: "Done."))
            is ApiResult.QueuedOffline -> StatusMessage(result.summary, isWarning = true)
            is ApiResult.ServerRequired -> StatusMessage(result.reason, isWarning = true)
            is ApiResult.Error -> StatusMessage(result.message, isError = true)
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SkillgrahViewModel(container) as T
        }
    }
}
