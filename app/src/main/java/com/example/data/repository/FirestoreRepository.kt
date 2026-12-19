package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.firebase.FsAuditLog
import com.example.core.firebase.FsAvailabilitySlot
import com.example.core.firebase.FsBooking
import com.example.core.firebase.FsCategory
import com.example.core.firebase.FsEnquiry
import com.example.core.firebase.FsMentorApplication
import com.example.core.firebase.FsMentorGrant
import com.example.core.firebase.FsNotification
import com.example.core.firebase.FsPublicMentor
import com.example.core.firebase.FsSafetyReport
import com.example.core.firebase.FsSavedMentor
import com.example.core.firebase.FsSkill
import com.example.core.firebase.FsUserProfile
import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale
import java.util.UUID

/**
 * Cloud Firestore repository strictly bound to R.string.firestore_database_id.
 * All writes use FieldValue.serverTimestamp(), omit null optional fields,
 * and never include @DocumentId "id" keys in payloads.
 */
class FirestoreRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before accessing cloud data.")

    private fun <T> Flow<T>.guardFirestore(
        uid: String?,
        op: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && (uid == null || auth.currentUser?.uid == uid)) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    // --- Public non-PII catalogue reads ---

    fun observeCategories(): Flow<List<FsCategory>> =
        db.collection("categories")
            .snapshots()
            .map { snap -> snap.toObjects(FsCategory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .guardFirestore(null, OperationType.LIST, "categories")

    fun observeSkills(): Flow<List<FsSkill>> =
        db.collection("skills")
            .snapshots()
            .map { snap -> snap.toObjects(FsSkill::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .guardFirestore(null, OperationType.LIST, "skills")

    fun observePublicMentors(): Flow<List<FsPublicMentor>> =
        db.collection("publicMentors")
            .snapshots()
            .map { snap -> snap.toObjects(FsPublicMentor::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .guardFirestore(null, OperationType.LIST, "publicMentors")

    // --- Private user profile & subcollections ---

    suspend fun ensureUserProfile(displayName: String, email: String): Result<FsUserProfile> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(FsUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                return Result.success(existing ?: FsUserProfile(id = uid, userId = uid, displayName = displayName, email = email))
            }
            val safeName = displayName.trim().ifBlank { "SKILLGRAH Member" }.take(100).padEnd(2, '_')
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "displayName" to safeName,
                "email" to email.trim().take(160).takeIf { it.isNotBlank() },
                "role" to "learner",
                "minorFlag" to false,
                "guardianConsentVerified" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(FsUserProfile(id = uid, userId = uid, displayName = safeName, email = email, role = "learner"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeMyProfile(): Flow<FsUserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { it.toObject(FsUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(uid, OperationType.GET, path)
        )
    }

    fun observeSavedMentors(): Flow<List<FsSavedMentor>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/savedMentors"
        emitAll(
            db.collection("users").document(uid).collection("savedMentors")
                .snapshots()
                .map { snap -> snap.toObjects(FsSavedMentor::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(uid, OperationType.LIST, path)
        )
    }

    suspend fun toggleSavedMentor(mentorId: String, displayName: String, city: String, currentlySaved: Boolean): Result<Unit> {
        var docPath = "users/unauthenticated/savedMentors/$mentorId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("savedMentors").document(mentorId)
            docPath = ref.path
            if (currentlySaved) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "mentorId" to mentorId,
                        "displayName" to displayName.trim().take(100),
                        "city" to city.trim().take(100),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (currentlySaved) OperationType.DELETE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeMyNotifications(): Flow<List<FsNotification>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .snapshots()
                .map { snap -> snap.toObjects(FsNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(uid, OperationType.LIST, path)
        )
    }

    suspend fun submitGuardianConsent(
        guardianName: String,
        guardianContact: String,
        scope: String,
        confirmedFlag: Boolean
    ): Result<Unit> {
        var docPath = "users/unauthenticated/guardianConsents"
        return try {
            val uid = requireUserId()
            require(confirmedFlag) { "Guardian confirmation is required." }
            val ref = db.collection("users").document(uid).collection("guardianConsents").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "guardianName" to guardianName.trim().take(100),
                    "guardianContact" to guardianContact.trim().take(160),
                    "scope" to scope.trim().take(500),
                    "confirmedFlag" to true,
                    "status" to "submitted",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- Owner-scoped enquiries, applications, grants, availability, bookings, safety reports ---

    suspend fun submitEnquiry(
        skillId: String,
        skillTitle: String,
        learnerName: String,
        contact: String,
        format: String,
        location: String?,
        message: String?
    ): Result<String> {
        var docPath = "enquiries"
        return try {
            val uid = requireUserId()
            val refCode = "SG-${UUID.randomUUID().toString().take(8).uppercase(Locale.US)}"
            val docRef = db.collection("enquiries").document()
            docPath = docRef.path
            val normalizedFormat = if (format.equals("online", ignoreCase = true)) "online" else "home"
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "reference" to refCode,
                "skillId" to skillId.take(128),
                "skillTitle" to skillTitle.trim().take(120),
                "learnerName" to learnerName.trim().take(100),
                "contact" to contact.trim().take(160),
                "format" to normalizedFormat,
                "location" to location?.trim()?.take(160)?.takeIf { it.isNotBlank() },
                "message" to message?.trim()?.take(1500)?.takeIf { it.isNotBlank() },
                "status" to "new",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(refCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeMyEnquiries(): Flow<List<FsEnquiry>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("enquiries")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap -> snap.toObjects(FsEnquiry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(uid, OperationType.LIST, "enquiries")
        )
    }

    suspend fun submitMentorApplication(
        applicantName: String,
        skillId: String,
        skillTitle: String,
        level: String,
        categoryName: String,
        experience: String
    ): Result<Unit> {
        var docPath = "mentorApplications"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("mentorApplications").document()
            docPath = docRef.path
            val safeLevel = if (level in listOf("Beginner", "Intermediate", "Advanced")) level else "Beginner"
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "applicantName" to applicantName.trim().take(100),
                    "skillId" to skillId.take(128),
                    "skillTitle" to skillTitle.trim().take(120),
                    "level" to safeLevel,
                    "categoryName" to categoryName.trim().take(100),
                    "experience" to experience.trim().take(2000),
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeMyMentorApplications(): Flow<List<FsMentorApplication>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("mentorApplications")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap -> snap.toObjects(FsMentorApplication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(uid, OperationType.LIST, "mentorApplications")
        )
    }

    fun observeMyMentorGrants(): Flow<List<FsMentorGrant>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("mentorGrants")
                .whereEqualTo("mentorUserId", uid)
                .snapshots()
                .map { snap -> snap.toObjects(FsMentorGrant::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(uid, OperationType.LIST, "mentorGrants")
        )
    }

    fun observeMyAvailability(): Flow<List<FsAvailabilitySlot>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("availabilitySlots")
                .whereEqualTo("mentorUserId", uid)
                .snapshots()
                .map { snap -> snap.toObjects(FsAvailabilitySlot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(uid, OperationType.LIST, "availabilitySlots")
        )
    }

    suspend fun addAvailabilitySlot(
        grantId: String,
        skillId: String,
        skillTitle: String,
        level: String,
        weekdayLabel: String,
        startTime: String,
        endTime: String,
        format: String
    ): Result<Unit> {
        var docPath = "availabilitySlots"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("availabilitySlots").document()
            docPath = docRef.path
            val safeFormat = if (format.equals("Online", ignoreCase = true)) "Online" else "Home"
            docRef.set(
                mapOf(
                    "mentorUserId" to uid,
                    "grantId" to grantId,
                    "skillId" to skillId,
                    "skillTitle" to skillTitle.trim().take(120),
                    "level" to level,
                    "weekdayLabel" to weekdayLabel.trim().take(30),
                    "startTime" to startTime.trim().take(16),
                    "endTime" to endTime.trim().take(16),
                    "format" to safeFormat,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeMyBookingsAsLearner(): Flow<List<FsBooking>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("bookings")
                .whereEqualTo("learnerId", uid)
                .snapshots()
                .map { snap -> snap.toObjects(FsBooking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(uid, OperationType.LIST, "bookings")
        )
    }

    suspend fun createDemoBooking(
        mentorUserId: String,
        mentorName: String,
        skillId: String,
        skillTitle: String,
        level: String,
        format: String,
        slotLabel: String,
        note: String?
    ): Result<String> {
        var docPath = "bookings"
        return try {
            val uid = requireUserId()
            val refCode = "BK-${UUID.randomUUID().toString().take(8).uppercase(Locale.US)}"
            val docRef = db.collection("bookings").document()
            docPath = docRef.path
            val safeFormat = if (format.equals("Online", ignoreCase = true)) "Online" else "Home"
            val payload = mapOf<String, Any?>(
                "learnerId" to uid,
                "mentorUserId" to mentorUserId,
                "reference" to refCode,
                "skillId" to skillId,
                "skillTitle" to skillTitle.trim().take(120),
                "level" to level,
                "mentorName" to mentorName.trim().take(100),
                "learnerName" to (auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "Learner").take(100),
                "format" to safeFormat,
                "slotLabel" to slotLabel.trim().take(120),
                "status" to "requested",
                "paymentMode" to "demo",
                "note" to note?.trim()?.take(1000)?.takeIf { it.isNotBlank() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(refCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitSafetyReport(
        category: String,
        targetType: String,
        targetLabel: String,
        description: String
    ): Result<Unit> {
        var docPath = "safetyReports"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("safetyReports").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "category" to category.trim().take(80),
                    "targetType" to targetType.trim().take(60),
                    "targetLabel" to targetLabel.trim().take(160),
                    "description" to description.trim().take(2000),
                    "status" to "open",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitContactMessage(name: String, email: String, message: String): Result<Unit> {
        var docPath = "contactMessages"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("contactMessages").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "name" to name.trim().take(100),
                    "email" to email.trim().take(160),
                    "message" to message.trim().take(2000),
                    "status" to "new",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- Admin queries (enforced server-side by firestore.rules isAdmin()) ---

    suspend fun fetchAdminSafetyReports(): Result<List<FsSafetyReport>> = try {
        val snap = db.collection("safetyReports").get().await()
        Result.success(snap.toObjects(FsSafetyReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "safetyReports")
        Result.failure(e)
    }

    suspend fun fetchAuditLogs(): Result<List<FsAuditLog>> = try {
        val snap = db.collection("auditLogs").get().await()
        Result.success(snap.toObjects(FsAuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "auditLogs")
        Result.failure(e)
    }

    suspend fun appendAuditLog(action: String, targetLabel: String, oldState: String?, newState: String?, reason: String): Result<Unit> {
        var docPath = "auditLogs"
        return try {
            val email = auth.currentUser?.email ?: throw IllegalStateException("Verified admin email required.")
            val ref = db.collection("auditLogs").document()
            docPath = ref.path
            val payload = mapOf<String, Any?>(
                "actorEmail" to email.take(160),
                "action" to action.trim().take(100),
                "targetLabel" to targetLabel.trim().take(200),
                "oldState" to oldState?.trim()?.take(100)?.takeIf { it.isNotBlank() },
                "newState" to newState?.trim()?.take(100)?.takeIf { it.isNotBlank() },
                "reason" to reason.trim().take(1000),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}
