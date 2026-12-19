package com.example.core

import android.content.Context
import com.example.core.database.SkillgrahCacheDatabase
import com.example.core.network.ApiClientFactory
import com.example.core.security.SecureTokenStore
import com.example.data.repository.AuthAndWorkflowRepository
import com.example.data.repository.CatalogRepository

/**
 * Lightweight constructor-injection container for app-scoped singletons.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val tokenStore: SecureTokenStore = SecureTokenStore(appContext)
    val database: SkillgrahCacheDatabase = SkillgrahCacheDatabase.getInstance(appContext)

    lateinit var authRepo: AuthAndWorkflowRepository
        private set

    val apiFactory: ApiClientFactory = ApiClientFactory(
        tokenStore = tokenStore,
        onUnauthorized = {
            if (::authRepo.isInitialized) {
                authRepo.clearLocalSession()
            }
        }
    )

    val catalogRepo: CatalogRepository = CatalogRepository(
        apiFactory = apiFactory,
        cacheDao = database.catalogCacheDao(),
        outboxDao = database.pendingOutboxDao(),
        tokenStore = tokenStore
    )

    init {
        authRepo = AuthAndWorkflowRepository(
            apiFactory = apiFactory,
            tokenStore = tokenStore
        )
    }
}
