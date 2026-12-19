package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.firebase.FsEnquiry
import com.example.core.firebase.FsMentorGrant
import com.example.core.firebase.FsNotification
import com.example.core.firebase.FsSavedMentor
import com.example.core.firebase.FsUserProfile
import com.example.data.repository.FirestoreRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

/**
 * UID-scoped ViewModel instantiated strictly inside key(uid) after Google Sign-In.
 * Ensures all Firestore listeners dispose cleanly on account switch or sign-out.
 */
class CloudSessionViewModel(
    private val userId: String,
    private val displayName: String,
    private val email: String,
    private val firestoreRepo: FirestoreRepository
) : ViewModel() {

    private fun <T> Flow<T>.toCloudState(fallbackMessage: String): StateFlow<CloudUiState<T>> =
        map<T, CloudUiState<T>> { CloudUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(CloudUiState.Error(root.message ?: fallbackMessage))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = CloudUiState.Loading
            )

    val profileState: StateFlow<CloudUiState<FsUserProfile?>> =
        firestoreRepo.observeMyProfile().toCloudState("Unable to load cloud profile.")

    val savedMentorsState: StateFlow<CloudUiState<List<FsSavedMentor>>> =
        firestoreRepo.observeSavedMentors().toCloudState("Unable to load saved mentors.")

    val notificationsState: StateFlow<CloudUiState<List<FsNotification>>> =
        firestoreRepo.observeMyNotifications().toCloudState("Unable to load notifications.")

    val enquiriesState: StateFlow<CloudUiState<List<FsEnquiry>>> =
        firestoreRepo.observeMyEnquiries().toCloudState("Unable to load enquiries.")

    val grantsState: StateFlow<CloudUiState<List<FsMentorGrant>>> =
        firestoreRepo.observeMyMentorGrants().toCloudState("Unable to load mentor grants.")

    init {
        if (userId.isNotBlank()) {
            viewModelScope.launch {
                firestoreRepo.ensureUserProfile(displayName, email)
            }
        }
    }

    class Factory(
        private val userId: String,
        private val displayName: String,
        private val email: String,
        private val firestoreRepo: FirestoreRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            CloudSessionViewModel(userId, displayName, email, firestoreRepo) as T
    }
}
