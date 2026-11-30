package com.example.sync

import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.version.AppChangelogCatalog
import com.example.domain.version.AppReleaseSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ChangelogSyncService(
    private val prefsRepo: UserPreferencesRepository,
    private val fetcher: ReleaseHttpFetcher = OkHttpReleaseFetcher()
) {
    suspend fun getOrFetchChangelog(forceRefresh: Boolean = false): List<AppReleaseSummary> = withContext(Dispatchers.IO) {
        val prefs = prefsRepo.getSnapshot()
        val now = System.currentTimeMillis()
        val recentlyFetched = (now - prefs.lastChangelogSyncEpochMillis) in 0 until CACHE_VALIDITY_MS

        if (!forceRefresh && recentlyFetched && prefs.cachedChangelogMarkdown.isNotBlank()) {
            val parsed = AppChangelogCatalog.parseChangelogMarkdown(prefs.cachedChangelogMarkdown)
            if (parsed.isNotEmpty()) return@withContext parsed
        }

        try {
            val resp = fetcher.get(AppChangelogCatalog.GITHUB_CHANGELOG_URL)
            if (resp.code in 200..299 && resp.body.isNotBlank()) {
                val parsed = AppChangelogCatalog.parseChangelogMarkdown(resp.body)
                if (parsed.isNotEmpty()) {
                    prefsRepo.saveCachedChangelog(resp.body, now)
                    return@withContext parsed
                }
            }
        } catch (_: Exception) {
            // Network fallback below
        }

        if (prefs.cachedChangelogMarkdown.isNotBlank()) {
            val cached = AppChangelogCatalog.parseChangelogMarkdown(prefs.cachedChangelogMarkdown)
            if (cached.isNotEmpty()) return@withContext cached
        }

        AppChangelogCatalog.bundledReleaseHistory()
    }

    companion object {
        private const val CACHE_VALIDITY_MS = 6L * 60L * 60L * 1000L // 6 hours
    }
}
