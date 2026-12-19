package com.example.sync

import android.os.Build
import com.example.BuildConfig
import com.example.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.TimeUnit

@Serializable
data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String? = null,
    val body: String? = null,
    val prerelease: Boolean = false,
    val draft: Boolean = false,
    @SerialName("published_at") val publishedAt: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    val assets: List<GitHubAssetDto> = emptyList()
)

@Serializable
data class GitHubAssetDto(
    val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    val size: Long = 0L,
    @SerialName("content_type") val contentType: String? = null
)

data class ParsedAppVersion(
    val parts: List<Int>,
    val buildCode: Int?
)

enum class UpdateChannelStatus {
    ACTIVE,
    COMING_SOON
}

data class DistributionChannel(
    val id: String,
    val name: String,
    val subtitle: String,
    val url: String?,
    val status: UpdateChannelStatus
)

data class ReleaseHttpResponse(
    val code: Int,
    val body: String
)

interface ReleaseHttpFetcher {
    fun get(url: String): ReleaseHttpResponse
}

class OkHttpReleaseFetcher(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) : ReleaseHttpFetcher {
    override fun get(url: String): ReleaseHttpResponse {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "Luz-Isla-Android/${BuildConfig.VERSION_NAME}")
            .build()
        client.newCall(request).execute().use { resp ->
            return ReleaseHttpResponse(
                code = resp.code,
                body = resp.body?.string().orEmpty()
            )
        }
    }
}

sealed interface UpdateCheckResult {
    data class UpdateAvailable(
        val latestTag: String,
        val versionLabel: String,
        val remoteVersionCode: Int,
        val releaseTitle: String,
        val releaseNotes: String,
        val publishedAt: String,
        val releasePageUrl: String,
        val preferredApkUrl: String,
        val preferredApkName: String,
        val apkSizeBytes: Long
    ) : UpdateCheckResult

    data class UpToDate(
        val latestTag: String,
        val versionLabel: String,
        val releasePageUrl: String
    ) : UpdateCheckResult

    data class NoReleasesYet(
        val releasesPageUrl: String
    ) : UpdateCheckResult

    data class CheckFailed(
        val reason: String,
        val cachedLatestTag: String,
        val cachedReleaseUrl: String
    ) : UpdateCheckResult

    data class SkippedManualOnly(
        val cachedLatestTag: String = ""
    ) : UpdateCheckResult
}

class AppUpdateService(
    private val prefsRepo: UserPreferencesRepository,
    private val fetcher: ReleaseHttpFetcher = OkHttpReleaseFetcher()
) {
    suspend fun checkForUpdates(
        currentVersionName: String = BuildConfig.VERSION_NAME,
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
        supportedAbis: List<String> = Build.SUPPORTED_ABIS?.toList().orEmpty(),
        force: Boolean = false,
        nowMillis: Long = System.currentTimeMillis(),
        ignoreIntervalGate: Boolean = false
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val prefs = prefsRepo.getSnapshot()
        val now = nowMillis
        val intervalHours = UserPreferencesRepository.normalizeUpdateCheckInterval(prefs.updateCheckIntervalHours)

        fun buildCachedOutcomeOrNull(): UpdateCheckResult? {
            if (prefs.latestKnownTag.isNotBlank()) {
                val cachedNewer = isRemoteVersionNewer(
                    remoteTag = prefs.latestKnownTag,
                    releaseTitle = prefs.latestKnownTitle,
                    releaseBody = prefs.latestKnownNotes,
                    currentVersionName = currentVersionName,
                    currentVersionCode = currentVersionCode,
                    remoteVersionCodeOverride = prefs.latestKnownVersionCode.takeIf { it > 0 }
                )
                return if (cachedNewer) {
                    UpdateCheckResult.UpdateAvailable(
                        latestTag = prefs.latestKnownTag,
                        versionLabel = normalizeVersionLabel(prefs.latestKnownTag),
                        remoteVersionCode = prefs.latestKnownVersionCode,
                        releaseTitle = formatReleaseNotesForDisplay(prefs.latestKnownTitle).ifBlank { prefs.latestKnownTag },
                        releaseNotes = formatReleaseNotesForDisplay(prefs.latestKnownNotes),
                        publishedAt = prefs.latestKnownPublishedAt,
                        releasePageUrl = prefs.latestKnownReleasePageUrl.ifBlank { GITHUB_RELEASES_URL },
                        preferredApkUrl = prefs.latestKnownDownloadUrl.ifBlank {
                            prefs.latestKnownReleasePageUrl.ifBlank { GITHUB_RELEASES_URL }
                        },
                        preferredApkName = prefs.latestKnownApkName,
                        apkSizeBytes = 0L
                    )
                } else {
                    UpdateCheckResult.UpToDate(
                        latestTag = prefs.latestKnownTag,
                        versionLabel = normalizeVersionLabel(prefs.latestKnownTag),
                        releasePageUrl = prefs.latestKnownReleasePageUrl.ifBlank { GITHUB_RELEASES_URL }
                    )
                }
            }
            return null
        }

        if (!force && !prefs.notifyAppUpdates && ignoreIntervalGate) {
            return@withContext UpdateCheckResult.SkippedManualOnly(prefs.latestKnownTag)
        }

        if (!force && !ignoreIntervalGate && intervalHours == 0) {
            return@withContext buildCachedOutcomeOrNull()
                ?: UpdateCheckResult.SkippedManualOnly(prefs.latestKnownTag)
        }

        val cooldownMs = intervalHours.toLong() * 60L * 60L * 1000L
        val recentlyChecked = prefs.lastUpdateCheckEpochMillis > 0L &&
            (now - prefs.lastUpdateCheckEpochMillis) in 0 until cooldownMs

        if (!force && !ignoreIntervalGate && recentlyChecked) {
            buildCachedOutcomeOrNull()?.let { return@withContext it }
            if (prefs.latestKnownStatus.contains("Aún no hay versiones", ignoreCase = true)) {
                return@withContext UpdateCheckResult.NoReleasesYet(GITHUB_RELEASES_URL)
            }
        }

        try {
            val release = fetchLatestPublishedRelease()
            if (release == null) {
                prefsRepo.recordUpdateCheckStatus(
                    checkEpochMillis = now,
                    statusMessage = "Aún no hay versiones publicadas en GitHub Releases"
                )
                prefsRepo.clearSourcePendingRetry(UserPreferencesRepository.RETRY_SOURCE_UPDATE)
                return@withContext UpdateCheckResult.NoReleasesYet(GITHUB_RELEASES_URL)
            }

            val parsed = parseVersion(
                tagOrName = release.tagName,
                releaseTitle = release.name,
                releaseBody = release.body
            )
            val remoteCode = parsed.buildCode ?: 0
            val preferredApk = pickPreferredApkAsset(release.assets, supportedAbis)
            val releasePage = release.htmlUrl.ifBlank { GITHUB_RELEASES_URL }
            val downloadUrl = preferredApk?.browserDownloadUrl?.ifBlank { releasePage } ?: releasePage
            val title = formatReleaseNotesForDisplay(release.name.orEmpty()).ifBlank { release.tagName }
            val notes = formatReleaseNotesForDisplay(release.body.orEmpty())
            val published = release.publishedAt?.trim().orEmpty()
            val isNewer = isRemoteVersionNewer(
                remoteTag = release.tagName,
                releaseTitle = title,
                releaseBody = notes,
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode,
                remoteVersionCodeOverride = remoteCode.takeIf { it > 0 }
            )

            val status = if (isNewer) {
                "Nueva versión disponible en GitHub"
            } else {
                "Estás usando la última versión"
            }

            prefsRepo.saveUpdateCheckSuccess(
                checkEpochMillis = now,
                latestTag = release.tagName,
                latestTitle = title,
                latestNotes = notes,
                downloadUrl = downloadUrl,
                releasePageUrl = releasePage,
                apkName = preferredApk?.name.orEmpty(),
                versionCode = remoteCode,
                publishedAt = published,
                statusMessage = status
            )
            prefsRepo.clearSourcePendingRetry(UserPreferencesRepository.RETRY_SOURCE_UPDATE)

            if (isNewer) {
                UpdateCheckResult.UpdateAvailable(
                    latestTag = release.tagName,
                    versionLabel = normalizeVersionLabel(release.tagName),
                    remoteVersionCode = remoteCode,
                    releaseTitle = title,
                    releaseNotes = notes,
                    publishedAt = published,
                    releasePageUrl = releasePage,
                    preferredApkUrl = downloadUrl,
                    preferredApkName = preferredApk?.name.orEmpty(),
                    apkSizeBytes = preferredApk?.size ?: 0L
                )
            } else {
                UpdateCheckResult.UpToDate(
                    latestTag = release.tagName,
                    versionLabel = normalizeVersionLabel(release.tagName),
                    releasePageUrl = releasePage
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val status = if (prefs.latestKnownTag.isNotBlank()) {
                "Sin conexión; última versión conocida: ${prefs.latestKnownTag}"
            } else {
                "No se pudo comprobar actualizaciones (sin conexión)"
            }
            prefsRepo.recordUpdateCheckStatus(
                checkEpochMillis = prefs.lastUpdateCheckEpochMillis,
                statusMessage = status
            )
            if (prefs.notifyAppUpdates) {
                prefsRepo.markSourcePendingRetry(UserPreferencesRepository.RETRY_SOURCE_UPDATE)
            }
            UpdateCheckResult.CheckFailed(
                reason = status,
                cachedLatestTag = prefs.latestKnownTag,
                cachedReleaseUrl = prefs.latestKnownReleasePageUrl.ifBlank { GITHUB_RELEASES_URL }
            )
        }
    }

    private fun fetchLatestPublishedRelease(): GitHubReleaseDto? {
        val latestResp = fetcher.get(GITHUB_LATEST_API_URL)
        if (latestResp.code in 200..299 && latestResp.body.isNotBlank()) {
            val dto = runCatching { json.decodeFromString<GitHubReleaseDto>(latestResp.body) }.getOrNull()
            if (dto != null && dto.tagName.isNotBlank() && !dto.draft) {
                return dto
            }
        }
        if (latestResp.code != 404 && latestResp.code !in 200..299) {
            throw IllegalStateException("GitHub HTTP ${latestResp.code}")
        }

        val listResp = fetcher.get(GITHUB_RELEASES_API_URL)
        if (listResp.code !in 200..299) {
            throw IllegalStateException("GitHub HTTP ${listResp.code}")
        }
        val releases = runCatching { json.decodeFromString<List<GitHubReleaseDto>>(listResp.body) }
            .getOrDefault(emptyList())
            .filter { !it.draft && it.tagName.isNotBlank() }

        return releases.firstOrNull { !it.prerelease } ?: releases.firstOrNull()
    }

    companion object {
        const val GITHUB_REPO_URL = "https://github.com/willljp93/Luz-Isla"
        const val GITHUB_RELEASES_URL = "https://github.com/willljp93/Luz-Isla/releases"
        const val GITHUB_LATEST_API_URL = "https://api.github.com/repos/willljp93/Luz-Isla/releases/latest"
        const val GITHUB_RELEASES_API_URL = "https://api.github.com/repos/willljp93/Luz-Isla/releases?per_page=10"
        const val TELEGRAM_CHANNEL_URL = "https://t.me/Luz_Isla"
        const val WHATSAPP_CHANNEL_URL = "https://whatsapp.com/channel/0029VbDi6cMIyPtYsb8FeR3a"
        const val APKLIS_CHANNEL_URL = "https://www.apklis.cu/application/com.threeare.luzisla"

        private val json = Json { ignoreUnknownKeys = true }
        private val BUILD_REGEX = Regex("""(?:[-+]b|build[\s#:_-]*|versionCode[:\s=]+)([0-9]+)""", RegexOption.IGNORE_CASE)
        private val SEMVER_PREFIX_REGEX = Regex("""^[vV]?\s*([0-9]+(?:\.[0-9]+)*)""")

        fun defaultDistributionChannels(): List<DistributionChannel> = listOf(
            DistributionChannel(
                id = "github",
                name = "GitHub Releases",
                subtitle = "willljp93/Luz-Isla • Canal principal activo",
                url = GITHUB_RELEASES_URL,
                status = UpdateChannelStatus.ACTIVE
            ),
            DistributionChannel(
                id = "telegram",
                name = "Canal de Telegram",
                subtitle = "t.me/Luz_Isla • Descarga directa de APK y avisos",
                url = TELEGRAM_CHANNEL_URL,
                status = UpdateChannelStatus.ACTIVE
            ),
            DistributionChannel(
                id = "whatsapp",
                name = "Canal de WhatsApp",
                subtitle = "Novedades y enlaces directos de actualización",
                url = WHATSAPP_CHANNEL_URL,
                status = UpdateChannelStatus.ACTIVE
            ),
            DistributionChannel(
                id = "apklis",
                name = "Apklis",
                subtitle = "apklis.cu • Tienda oficial de aplicaciones en Cuba",
                url = APKLIS_CHANNEL_URL,
                status = UpdateChannelStatus.ACTIVE
            )
        )

        fun normalizeVersionLabel(tagOrVersion: String): String {
            val trimmed = tagOrVersion.trim()
            if (trimmed.isEmpty()) return ""
            return if (trimmed.startsWith("v", ignoreCase = true)) trimmed else "v$trimmed"
        }

        fun formatReleaseNotesForDisplay(raw: String): String {
            if (raw.isBlank()) return ""
            var text = raw.replace("\r\n", "\n").replace('\r', '\n')
            text = text.replace(Regex("""```[a-zA-Z0-9_-]*"""), "")
            text = text.replace(Regex("""!\[([^\]\n]*)\]\(([^)\n]+)\)"""), "$1")
            text = text.replace(Regex("""\[([^\]\n]+)\]\(([^)\n]+)\)"""), "$1")
            text = text.replace("`", "")
            text = text.replace("**", "")
            text = text.replace("__", "")
            text = text.replace("~~", "")

            val cleanedLines = text.lines().mapNotNull { line ->
                val trimmed = line.trim()
                if (trimmed.matches(Regex("""^[-*_]{3,}$"""))) {
                    null
                } else {
                    var out = trimmed
                        .replace(Regex("""^#{1,6}\s+"""), "")
                        .replace(Regex("""^>\s?"""), "")
                        .replace(Regex("""^[-*+]\s+"""), "• ")
                    out = out.replace(Regex("""\*([^*\n]+)\*"""), "$1")
                    out.trimEnd()
                }
            }
            return cleanedLines.joinToString("\n")
                .replace(Regex("""\n{3,}"""), "\n\n")
                .trim()
        }

        fun parseVersion(
            tagOrName: String,
            releaseTitle: String? = null,
            releaseBody: String? = null
        ): ParsedAppVersion {
            val cleanedTag = tagOrName.trim()
            val semverMatch = SEMVER_PREFIX_REGEX.find(cleanedTag)
            val parts = semverMatch?.groupValues?.getOrNull(1)
                ?.split('.')
                ?.mapNotNull { it.toIntOrNull() }
                ?.takeIf { it.isNotEmpty() }
                ?: listOf(0)

            val buildCode = BUILD_REGEX.find(cleanedTag)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: releaseTitle?.let { BUILD_REGEX.find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }
                ?: releaseBody?.let { BUILD_REGEX.find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }

            return ParsedAppVersion(parts = parts, buildCode = buildCode)
        }

        fun isRemoteVersionNewer(
            remoteTag: String,
            releaseTitle: String? = null,
            releaseBody: String? = null,
            currentVersionName: String,
            currentVersionCode: Int,
            remoteVersionCodeOverride: Int? = null
        ): Boolean {
            if (remoteTag.isBlank()) return false
            val remote = parseVersion(remoteTag, releaseTitle, releaseBody)
            val remoteCode = remoteVersionCodeOverride ?: remote.buildCode ?: 0

            if (remoteCode > 0 && currentVersionCode > 0) {
                return remoteCode > currentVersionCode
            }

            val local = parseVersion(currentVersionName)
            val maxLen = maxOf(remote.parts.size, local.parts.size)
            for (i in 0 until maxLen) {
                val r = remote.parts.getOrElse(i) { 0 }
                val l = local.parts.getOrElse(i) { 0 }
                if (r > l) return true
                if (r < l) return false
            }

            return remoteCode > currentVersionCode
        }

        fun pickPreferredApkAsset(
            assets: List<GitHubAssetDto>,
            supportedAbis: List<String>
        ): GitHubAssetDto? {
            val apkAssets = assets.filter {
                it.name.endsWith(".apk", ignoreCase = true) && it.browserDownloadUrl.isNotBlank()
            }
            if (apkAssets.isEmpty()) return null

            for (abi in supportedAbis) {
                val normalizedAbi = abi.lowercase(Locale.US)
                val match = apkAssets.firstOrNull {
                    it.name.lowercase(Locale.US).contains(normalizedAbi)
                }
                if (match != null) return match
            }

            return apkAssets.firstOrNull {
                it.name.lowercase(Locale.US).contains("universal")
            } ?: apkAssets.first()
        }

        fun detectDeviceAbiTag(
            supportedAbis: List<String> = Build.SUPPORTED_ABIS?.toList().orEmpty()
        ): String {
            val knownAbis = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
            for (abi in supportedAbis) {
                val lower = abi.trim().lowercase(Locale.US)
                val matched = knownAbis.firstOrNull { lower == it }
                if (matched != null) return matched
            }
            return supportedAbis.firstOrNull { it.isNotBlank() }?.trim() ?: "universal"
        }

        fun compatibleAbiTagsForDevice(
            supportedAbis: List<String> = Build.SUPPORTED_ABIS?.toList().orEmpty()
        ): List<String> {
            val primary = detectDeviceAbiTag(supportedAbis)
            val normalizedSupported = supportedAbis.mapNotNull { abi ->
                abi.trim().lowercase(Locale.US).takeIf { it.isNotBlank() }
            }
            val result = linkedSetOf(primary)
            if (primary == "arm64-v8a" && "armeabi-v7a" in normalizedSupported) {
                result.add("armeabi-v7a")
            } else if (primary == "x86_64" && "x86" in normalizedSupported) {
                result.add("x86")
            }
            result.add("universal")
            return result.toList()
        }

        fun extractApkVariantTag(apkName: String, fallbackAbiTag: String): String {
            val lower = apkName.lowercase(Locale.US)
            return when {
                "arm64-v8a" in lower -> "arm64-v8a"
                "armeabi-v7a" in lower -> "armeabi-v7a"
                "x86_64" in lower -> "x86_64"
                Regex("""(^|[-_.])x86([-_.]|$)""").containsMatchIn(lower) -> "x86"
                "universal" in lower -> "universal"
                else -> fallbackAbiTag
            }
        }

        fun formatUpdateStatusForDisplay(rawStatus: String): String {
            val trimmed = rawStatus.trim()
            if (trimmed.isBlank()) return ""
            return when {
                trimmed.startsWith("Estás usando la última versión", ignoreCase = true) ->
                    "Estás usando la última versión"
                trimmed.startsWith("Nueva versión disponible", ignoreCase = true) ->
                    "Nueva versión disponible en GitHub"
                else -> trimmed
            }
        }

        suspend fun notifyIfNewVersionFound(
            context: android.content.Context,
            prefsRepo: UserPreferencesRepository,
            result: UpdateCheckResult
        ) {
            if (result !is UpdateCheckResult.UpdateAvailable) return
            val prefs = prefsRepo.getSnapshot()
            if (!prefs.notifyAppUpdates) return
            if (prefs.lastNotifiedUpdateTag == result.latestTag) return
            com.example.notifications.ScheduleNotificationManager.showAppUpdateNotification(
                context = context,
                versionLabel = result.versionLabel.ifBlank { normalizeVersionLabel(result.latestTag) },
                releaseTitle = result.releaseTitle
            )
            prefsRepo.markUpdateTagNotified(result.latestTag)
        }
    }
}
