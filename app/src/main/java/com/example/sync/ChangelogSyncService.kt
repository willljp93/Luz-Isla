package com.example.sync

import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.version.AppChangelogCatalog
import com.example.domain.version.AppReleaseLiteSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class ChangelogHistorySource {
    REMOTE_LIVE,
    LOCAL_CACHE,
    BUNDLED
}

data class ChangelogLiteResult(
    val releases: List<AppReleaseLiteSummary>,
    val source: ChangelogHistorySource,
    val lastSyncEpochMillis: Long
)

class ChangelogSyncService(
    private val prefsRepo: UserPreferencesRepository,
    private val fetcher: ReleaseHttpFetcher = OkHttpReleaseFetcher()
) {
    suspend fun getOrFetchLiteChangelog(forceRefresh: Boolean = false): ChangelogLiteResult =
        withContext(Dispatchers.IO) {
            val prefs = prefsRepo.getSnapshot()
            val now = System.currentTimeMillis()
            val recentlyFetched = (now - prefs.lastLiteChangelogSyncEpochMillis) in 0 until CACHE_VALIDITY_MS

            if (!forceRefresh && recentlyFetched && prefs.cachedLiteChangelogMarkdown.isNotBlank()) {
                val parsed = AppChangelogCatalog.parseChangelogLiteMarkdown(prefs.cachedLiteChangelogMarkdown)
                if (parsed.isNotEmpty()) {
                    return@withContext ChangelogLiteResult(
                        releases = parsed,
                        source = ChangelogHistorySource.LOCAL_CACHE,
                        lastSyncEpochMillis = prefs.lastLiteChangelogSyncEpochMillis
                    )
                }
            }

            try {
                val resp = fetcher.get(AppChangelogCatalog.GITHUB_CHANGELOG_LITE_URL)
                if (resp.code in 200..299 && resp.body.isNotBlank()) {
                    val parsed = AppChangelogCatalog.parseChangelogLiteMarkdown(resp.body)
                    if (parsed.isNotEmpty()) {
                        prefsRepo.saveCachedLiteChangelog(resp.body, now)
                        return@withContext ChangelogLiteResult(
                            releases = parsed,
                            source = ChangelogHistorySource.REMOTE_LIVE,
                            lastSyncEpochMillis = now
                        )
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                // Network fallback below
            }

            if (prefs.cachedLiteChangelogMarkdown.isNotBlank()) {
                val cached = AppChangelogCatalog.parseChangelogLiteMarkdown(prefs.cachedLiteChangelogMarkdown)
                if (cached.isNotEmpty()) {
                    return@withContext ChangelogLiteResult(
                        releases = cached,
                        source = ChangelogHistorySource.LOCAL_CACHE,
                        lastSyncEpochMillis = prefs.lastLiteChangelogSyncEpochMillis
                    )
                }
            }

            ChangelogLiteResult(
                releases = AppChangelogCatalog.bundledLiteHistory(),
                source = ChangelogHistorySource.BUNDLED,
                lastSyncEpochMillis = 0L
            )
    }

    companion object {
        private const val CACHE_VALIDITY_MS = 6L * 60L * 60L * 1000L // 6 hours
    }
}
