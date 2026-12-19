package com.example.data.repository

import com.example.core.database.CachedCategoryEntity
import com.example.core.database.CachedPublicMentorEntity
import com.example.core.database.CachedSkillEntity
import com.example.core.database.CatalogCacheDao
import com.example.core.database.PendingOutboxDao
import com.example.core.database.PendingOutboxEntity
import com.example.core.database.SavedMentorRefEntity
import com.example.core.network.ApiClientFactory
import com.example.core.network.ContactRequestDto
import com.example.core.network.EnquiryRequestDto
import com.example.core.network.EnquiryStatusRequestDto
import com.example.core.network.LegacyTrainerApplicationRequestDto
import com.example.core.network.LegacyTrainerSkillDto
import com.example.core.network.SafetyReportRequestDto
import com.example.core.security.SecureTokenStore
import com.example.domain.model.Category
import com.example.domain.model.ConnectionMode
import com.example.domain.model.GrantStatus
import com.example.domain.model.OfficialCatalogSeed
import com.example.domain.model.PendingOutboxItem
import com.example.domain.model.PublicMentor
import com.example.domain.model.PublicMentorSkillGrant
import com.example.domain.model.Skill
import com.example.domain.model.SyncState
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Coordinates the authoritative Flask REST API with the read-through Room cache and pending outbox.
 * Never fabricates verified mentor approvals, enquiry references, or booking records locally.
 */
class CatalogRepository(
    private val apiFactory: ApiClientFactory,
    private val cacheDao: CatalogCacheDao,
    private val outboxDao: PendingOutboxDao,
    private val tokenStore: SecureTokenStore
) {
    private val moshi = apiFactory.moshi()
    private val stringListAdapter = moshi.adapter<List<String>>(
        Types.newParameterizedType(List::class.java, String::class.java)
    )
    private val mentorSkillsAdapter = moshi.adapter<List<LegacyTrainerSkillDto>>(
        Types.newParameterizedType(List::class.java, LegacyTrainerSkillDto::class.java)
    )
    private val enquiryAdapter = moshi.adapter(EnquiryRequestDto::class.java)
    private val contactAdapter = moshi.adapter(ContactRequestDto::class.java)
    private val safetyAdapter = moshi.adapter(SafetyReportRequestDto::class.java)

    private val _connectionMode = MutableStateFlow(
        if (tokenStore.getServerBaseUrl().isBlank()) ConnectionMode.DEMO_PREVIEW else ConnectionMode.OFFLINE_CACHED
    )
    val connectionMode: StateFlow<ConnectionMode> = _connectionMode.asStateFlow()

    private val _lastSyncMs = MutableStateFlow(tokenStore.getLastCatalogSyncMs())
    val lastSyncMs: StateFlow<Long> = _lastSyncMs.asStateFlow()

    fun observeCategories(): Flow<List<Category>> = cacheDao.observeCategories().map { rows ->
        if (rows.isEmpty() && _connectionMode.value == ConnectionMode.DEMO_PREVIEW) {
            OfficialCatalogSeed.categories
        } else {
            val state = if (_connectionMode.value == ConnectionMode.CONNECTED_LIVE) SyncState.SYNCED else SyncState.CACHED
            rows.map { Category(it.slug, it.name, it.blurb, state) }
        }
    }

    fun observeSkills(): Flow<List<Skill>> = cacheDao.observeSkills().map { rows ->
        if (rows.isEmpty() && _connectionMode.value == ConnectionMode.DEMO_PREVIEW) {
            OfficialCatalogSeed.skills
        } else {
            val state = if (_connectionMode.value == ConnectionMode.CONNECTED_LIVE) SyncState.SYNCED else SyncState.CACHED
            rows.map { row ->
                Skill(
                    id = row.id,
                    categorySlug = row.categorySlug,
                    title = row.title,
                    level = row.level,
                    formats = row.formatsPipe.split("|").filter { it.isNotBlank() },
                    summary = row.summary,
                    outcomes = runCatching { stringListAdapter.fromJson(row.outcomesJson) }.getOrNull().orEmpty(),
                    prerequisites = row.prerequisites,
                    durationHoursMin = row.durationHoursMin,
                    durationHoursMax = row.durationHoursMax,
                    syncState = state
                )
            }
        }
    }

    /**
     * Public mentors strictly reflect allowlisted Flask /api/trainers responses.
     * In Demo Preview mode, returns an empty list rather than inventing unverified mentors.
     */
    fun observePublicMentors(): Flow<List<PublicMentor>> = cacheDao.observePublicMentors().map { rows ->
        val state = if (_connectionMode.value == ConnectionMode.CONNECTED_LIVE) SyncState.SYNCED else SyncState.CACHED
        rows.map { row ->
            val rawSkills = runCatching { mentorSkillsAdapter.fromJson(row.grantsJson) }.getOrNull().orEmpty()
            val approvedGrants = rawSkills
                .filter { it.status == null || it.status.equals("approved", ignoreCase = true) }
                .map {
                    PublicMentorSkillGrant(
                        skillId = it.id,
                        skillTitle = it.title,
                        level = it.level ?: "Unspecified",
                        formats = it.formats,
                        status = GrantStatus.APPROVED
                    )
                }
            PublicMentor(row.id, row.displayName, row.bio, row.city, approvedGrants, state)
        }
    }

    fun observeSavedMentorRefs(): Flow<List<SavedMentorRefEntity>> = cacheDao.observeSavedMentors()

    fun observeOutbox(): Flow<List<PendingOutboxItem>> = outboxDao.observeOutbox().map { rows ->
        rows.map { PendingOutboxItem(it.id, it.type, it.summary, it.payloadJson, it.createdAtMs, it.lastError) }
    }

    suspend fun toggleSaveMentor(mentor: PublicMentor, isCurrentlySaved: Boolean) {
        if (isCurrentlySaved) {
            cacheDao.removeSavedMentorRef(mentor.id)
        } else {
            cacheDao.saveMentorRef(
                SavedMentorRefEntity(mentor.id, mentor.displayName, mentor.city, System.currentTimeMillis())
            )
        }
    }

    suspend fun checkHealthAndSyncCatalog(): ApiResult<String> = withContext(Dispatchers.IO) {
        val baseUrl = tokenStore.getServerBaseUrl()
        if (baseUrl.isBlank()) {
            _connectionMode.value = ConnectionMode.DEMO_PREVIEW
            return@withContext ApiResult.ServerRequired(
                "No Flask server URL configured. Showing read-only Demo Preview catalogue."
            )
        }
        val api = apiFactory.createOrNull()
            ?: return@withContext ApiResult.Error("Configured Flask server URL is invalid. Use HTTPS or localhost.")
        return@withContext try {
            val health = api.healthz()
            if (!health.isSuccessful || health.body()?.status != "ok") {
                _connectionMode.value = ConnectionMode.OFFLINE_CACHED
                return@withContext ApiResult.Error(
                    "Flask health check failed (HTTP ${health.code()}).",
                    health.code()
                )
            }
            val catsResp = api.getCategories()
            val skillsResp = api.getSkills()
            val trainersResp = api.getPublicTrainers()
            if (!catsResp.isSuccessful || !skillsResp.isSuccessful || !trainersResp.isSuccessful) {
                _connectionMode.value = ConnectionMode.OFFLINE_CACHED
                return@withContext ApiResult.Error("Could not refresh all catalogue endpoints from Flask.")
            }
            val now = System.currentTimeMillis()
            val cats = catsResp.body().orEmpty().mapIndexed { idx, c ->
                CachedCategoryEntity(c.slug, c.name, c.blurb, idx, now)
            }
            val skills = skillsResp.body().orEmpty().map { s ->
                CachedSkillEntity(
                    id = s.id,
                    categorySlug = s.cat,
                    title = s.title,
                    level = s.level,
                    formatsPipe = s.format.joinToString("|"),
                    summary = s.summary,
                    outcomesJson = stringListAdapter.toJson(s.outcomes),
                    prerequisites = s.prereq,
                    durationHoursMin = s.durationHoursMin,
                    durationHoursMax = s.durationHoursMax,
                    syncedAtMs = now
                )
            }
            val mentors = trainersResp.body().orEmpty().map { t ->
                CachedPublicMentorEntity(
                    id = t.id,
                    displayName = t.displayName,
                    bio = t.bio,
                    city = t.city,
                    grantsJson = mentorSkillsAdapter.toJson(t.skills),
                    syncedAtMs = now
                )
            }
            cacheDao.clearCategories()
            cacheDao.replaceCategories(cats)
            cacheDao.clearSkills()
            cacheDao.replaceSkills(skills)
            cacheDao.clearPublicMentors()
            cacheDao.replacePublicMentors(mentors)
            tokenStore.saveLastCatalogSyncMs(now)
            _lastSyncMs.value = now
            _connectionMode.value = ConnectionMode.CONNECTED_LIVE
            ApiResult.Success("Synced ${cats.size} categories, ${skills.size} skills, and ${mentors.size} approved mentors from Flask.")
        } catch (e: IOException) {
            _connectionMode.value = ConnectionMode.OFFLINE_CACHED
            ApiResult.Error("Unable to reach Flask server. Showing cached data.")
        } catch (e: Exception) {
            _connectionMode.value = ConnectionMode.OFFLINE_CACHED
            ApiResult.Error("Sync error: ${e.message ?: "unexpected failure"}")
        }
    }

    suspend fun submitEnquiryOrQueue(request: EnquiryRequestDto): ApiResult<String> = withContext(Dispatchers.IO) {
        val api = apiFactory.createOrNull()
        if (api == null) {
            val id = outboxDao.enqueue(
                PendingOutboxEntity(
                    type = "enquiry",
                    summary = "Enquiry draft: ${request.skillId} (${request.format})",
                    payloadJson = enquiryAdapter.toJson(request),
                    createdAtMs = System.currentTimeMillis()
                )
            )
            return@withContext ApiResult.QueuedOffline(
                "Saved to Pending Outbox (not yet submitted to Flask; no reference issued).",
                id
            )
        }
        return@withContext try {
            val resp = api.submitEnquiry(request)
            if (resp.isSuccessful) {
                val ref = resp.body()?.reference
                val msg = resp.body()?.message ?: "Enquiry submitted. Reference: ${ref ?: "issued"}."
                ApiResult.Success(msg, msg)
            } else {
                ApiResult.Error(resp.body()?.error ?: "Server rejected enquiry (HTTP ${resp.code()}).", resp.code())
            }
        } catch (e: IOException) {
            val id = outboxDao.enqueue(
                PendingOutboxEntity(
                    type = "enquiry",
                    summary = "Enquiry draft: ${request.skillId} (${request.format})",
                    payloadJson = enquiryAdapter.toJson(request),
                    createdAtMs = System.currentTimeMillis()
                )
            )
            ApiResult.QueuedOffline("Offline: enquiry queued for retry when Flask is reachable.", id)
        }
    }

    suspend fun lookupEnquiryStatus(reference: String, contact: String): ApiResult<String> = withContext(Dispatchers.IO) {
        val api = apiFactory.createOrNull()
            ?: return@withContext ApiResult.ServerRequired("Connect to the SKILLGRAH Flask server to check an enquiry status.")
        return@withContext try {
            val resp = api.lookupEnquiryStatus(reference.trim().uppercase(), EnquiryStatusRequestDto(contact.trim()))
            if (resp.isSuccessful) {
                val body = resp.body()
                ApiResult.Success("Status: ${body?.status ?: "unknown"} (updated ${body?.updatedAt ?: "n/a"})")
            } else {
                ApiResult.Error("No enquiry found for that reference and contact (HTTP ${resp.code()}).", resp.code())
            }
        } catch (e: IOException) {
            ApiResult.Error("Could not reach Flask server to verify enquiry status.")
        }
    }

    suspend fun submitContactOrQueue(request: ContactRequestDto): ApiResult<String> = withContext(Dispatchers.IO) {
        val api = apiFactory.createOrNull()
        if (api == null) {
            val id = outboxDao.enqueue(
                PendingOutboxEntity(
                    type = "contact",
                    summary = "Contact message draft from ${request.name}",
                    payloadJson = contactAdapter.toJson(request),
                    createdAtMs = System.currentTimeMillis()
                )
            )
            return@withContext ApiResult.QueuedOffline("Saved to Pending Outbox (not yet sent to Flask).", id)
        }
        return@withContext try {
            val resp = api.submitContact(request)
            if (resp.isSuccessful) {
                ApiResult.Success(resp.body()?.message ?: "Message stored by Flask backend.")
            } else {
                ApiResult.Error("Could not send contact message (HTTP ${resp.code()}).", resp.code())
            }
        } catch (e: IOException) {
            val id = outboxDao.enqueue(
                PendingOutboxEntity(
                    type = "contact",
                    summary = "Contact message draft from ${request.name}",
                    payloadJson = contactAdapter.toJson(request),
                    createdAtMs = System.currentTimeMillis()
                )
            )
            ApiResult.QueuedOffline("Offline: message queued for retry when Flask is reachable.", id)
        }
    }

    suspend fun submitSafetyReportOrQueue(request: SafetyReportRequestDto): ApiResult<String> = withContext(Dispatchers.IO) {
        val api = apiFactory.createOrNull()
        if (api == null) {
            val id = outboxDao.enqueue(
                PendingOutboxEntity(
                    type = "safety_report",
                    summary = "Safety report draft: ${request.category}",
                    payloadJson = safetyAdapter.toJson(request),
                    createdAtMs = System.currentTimeMillis()
                )
            )
            return@withContext ApiResult.QueuedOffline(
                "Saved locally in Pending Outbox. Connect to Flask so the team actually receives it.",
                id
            )
        }
        return@withContext try {
            val resp = api.submitSafetyReport(request)
            if (resp.isSuccessful) {
                ApiResult.Success(resp.body()?.message ?: "Safety report received by Flask backend.")
            } else {
                ApiResult.Error("Server rejected report (HTTP ${resp.code()}).", resp.code())
            }
        } catch (e: IOException) {
            val id = outboxDao.enqueue(
                PendingOutboxEntity(
                    type = "safety_report",
                    summary = "Safety report draft: ${request.category}",
                    payloadJson = safetyAdapter.toJson(request),
                    createdAtMs = System.currentTimeMillis()
                )
            )
            ApiResult.QueuedOffline("Offline: safety report queued for retry.", id)
        }
    }

    suspend fun submitLegacyMentorApplication(request: LegacyTrainerApplicationRequestDto): ApiResult<String> =
        withContext(Dispatchers.IO) {
            val api = apiFactory.createOrNull()
                ?: return@withContext ApiResult.ServerRequired(
                    "Mentor applications require a live SKILLGRAH Flask server so human reviewers can verify them."
                )
            return@withContext try {
                val resp = api.submitLegacyTrainerApplication(request)
                if (resp.isSuccessful) {
                    ApiResult.Success(resp.body()?.message ?: "Application received for manual human review.")
                } else {
                    ApiResult.Error("Application rejected (HTTP ${resp.code()}).", resp.code())
                }
            } catch (e: IOException) {
                ApiResult.Error("Offline: could not submit application to Flask.")
            }
        }

    suspend fun flushPendingOutbox(): ApiResult<String> = withContext(Dispatchers.IO) {
        val api = apiFactory.createOrNull()
            ?: return@withContext ApiResult.ServerRequired("Configure a reachable Flask server URL before syncing queued items.")
        val items = outboxDao.getAllPending()
        if (items.isEmpty()) return@withContext ApiResult.Success("No pending items to sync.")
        var synced = 0
        var failed = 0
        for (item in items) {
            try {
                val ok = when (item.type) {
                    "enquiry" -> {
                        val dto = enquiryAdapter.fromJson(item.payloadJson)
                        dto != null && api.submitEnquiry(dto).isSuccessful
                    }
                    "contact" -> {
                        val dto = contactAdapter.fromJson(item.payloadJson)
                        dto != null && api.submitContact(dto).isSuccessful
                    }
                    "safety_report" -> {
                        val dto = safetyAdapter.fromJson(item.payloadJson)
                        dto != null && api.submitSafetyReport(dto).isSuccessful
                    }
                    else -> false
                }
                if (ok) {
                    outboxDao.remove(item.id)
                    synced++
                } else {
                    outboxDao.markError(item.id, "Server rejected item during sync.")
                    failed++
                }
            } catch (e: IOException) {
                outboxDao.markError(item.id, "Network unreachable.")
                failed++
            }
        }
        if (failed == 0) ApiResult.Success("Synced $synced queued item(s) to Flask.")
        else ApiResult.Error("Synced $synced item(s); $failed remained queued.")
    }

    suspend fun discardOutboxItem(id: Long) = withContext(Dispatchers.IO) {
        outboxDao.remove(id)
    }
}
