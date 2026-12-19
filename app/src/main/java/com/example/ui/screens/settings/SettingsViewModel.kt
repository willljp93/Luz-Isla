package com.example.ui.screens.settings

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import com.example.BuildConfig
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.ImportMergeMode
import com.example.data.repository.LuzIslaRepository
import com.example.domain.engine.ScheduleEngine
import com.example.domain.model.BottomBarBehavior
import com.example.domain.model.ScheduleSnapshot
import com.example.domain.model.ScheduledState
import com.example.domain.model.ThemeMode
import com.example.domain.model.WidgetBackdrop
import com.example.domain.model.WidgetCardStyle
import com.example.domain.model.WidgetContentOptions
import com.example.domain.model.WidgetTheme
import com.example.domain.version.AppChangelogCatalog
import com.example.domain.version.AppReleaseLiteSummary
import com.example.domain.version.AppVersionConfig
import com.example.notifications.NotificationMonitoringSummary
import com.example.notifications.ScheduleNotificationManager
import com.example.sync.AppUpdateService
import com.example.sync.AppUpdateWorker
import com.example.sync.ChangelogHistorySource
import com.example.sync.ChangelogLiteResult
import com.example.sync.ChangelogSyncService
import com.example.sync.ConfigChangeSummary
import com.example.sync.DistributionChannel
import com.example.sync.ForecastSyncWorker
import com.example.sync.HttpsSyncManager
import com.example.sync.OkHttpReleaseFetcher
import com.example.sync.ReleaseHttpFetcher
import com.example.sync.ShareHelper
import com.example.sync.SolarSyncOutcome
import com.example.sync.SolarSyncWorker
import com.example.sync.SunriseSunsetService
import com.example.sync.SyncFetchResult
import com.example.sync.UpdateCheckResult
import okhttp3.OkHttpClient
import com.example.transfer.ConfigCodec
import com.example.transfer.ConfigCodecException
import com.example.transfer.DecodedConfigResult
import com.example.transfer.ImportSummary
import com.example.transfer.Sha256Status
import com.example.widget.LauncherIconManager
import com.example.widget.WidgetUpdateHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant

data class ExportBundle(
    val alphanumericCode: String,
    val jsonText: String,
    val generatedAtMillis: Long,
    val configVersion: Int,
    val configVersionName: String
)

enum class ImportOrigin {
    FILE_OR_CODE,
    URL_SYNC
}

data class PendingImportReview(
    val decoded: DecodedConfigResult,
    val summary: ImportSummary,
    val origin: ImportOrigin = ImportOrigin.FILE_OR_CODE,
    val remoteJsonHash: String = "",
    val initialReplaceNamesAndDescriptions: Boolean = false,
    val isSameAsRemote: Boolean = false
)

data class PendingModifiedImportWarning(
    val rawJson: String,
    val errorMessage: String
)

data class SettingsUiState(
    val prefs: UserPreferences = UserPreferences(),
    val isSyncing: Boolean = false,
    val isSolarSyncing: Boolean = false,
    val isCheckingUpdates: Boolean = false,
    val updateAvailable: Boolean = false,
    val distributionChannels: List<DistributionChannel> = AppUpdateService.defaultDistributionChannels(),
    val hasBackup: Boolean = false,
    val hasPrimaryHome: Boolean = false,
    val primaryHomeState: ScheduledState? = null,
    val primaryHomeLabel: String = "",
    val notificationSummary: NotificationMonitoringSummary = NotificationMonitoringSummary(),
    val exportBundle: ExportBundle? = null,
    val pendingImport: PendingImportReview? = null,
    val pendingModifiedImportWarning: PendingModifiedImportWarning? = null,
    val pendingUpdateAvailable: UpdateCheckResult.UpdateAvailable? = null,
    val feedbackMessage: String? = null,
    val changelogHistory: List<AppReleaseLiteSummary> = AppChangelogCatalog.liteHistory(),
    val changelogSource: ChangelogHistorySource = ChangelogHistorySource.BUNDLED,
    val changelogSyncEpochMillis: Long = 0L,
    val isChangelogRefreshing: Boolean = false,
    val latestConfigChangeSummary: ConfigChangeSummary? = null,
    val isConfigChangeSummaryOpen: Boolean = false
)

private data class ExtraSettingsState(
    val exportBundle: ExportBundle?,
    val feedbackMessage: String?,
    val changelogResult: ChangelogLiteResult?,
    val isChangelogRefreshing: Boolean
)

private data class SettingsSyncFlags(
    val urlSync: Boolean,
    val solarSync: Boolean,
    val updateCheck: Boolean
)

class SettingsViewModel(
    private val appContext: Context,
    private val repository: LuzIslaRepository,
    private val prefsRepo: UserPreferencesRepository,
    changelogFetcher: ReleaseHttpFetcher = OkHttpReleaseFetcher(),
    syncClient: OkHttpClient = HttpsSyncManager.defaultClient()
) : ViewModel() {

    private val isSyncing = MutableStateFlow(false)
    private val isSolarSyncing = MutableStateFlow(false)
    private val isCheckingUpdates = MutableStateFlow(false)
    private val exportBundle = MutableStateFlow<ExportBundle?>(null)
    private val pendingImport = MutableStateFlow<PendingImportReview?>(null)
    private val pendingModifiedImportWarning = MutableStateFlow<PendingModifiedImportWarning?>(null)
    private val pendingUpdateAvailable = MutableStateFlow<UpdateCheckResult.UpdateAvailable?>(null)
    private val feedbackMessage = MutableStateFlow<String?>(null)
    private val isConfigChangeSummaryOpen = MutableStateFlow(false)

    private val syncManager = HttpsSyncManager(repository, prefsRepo, client = syncClient, appContext = appContext)
    private val solarSyncService = SunriseSunsetService(prefsRepo)
    private val appUpdateService = AppUpdateService(prefsRepo)

    private val prefsAndBackupsFlow = combine(
        prefsRepo.preferencesFlow,
        repository.backupsFlow,
        repository.snapshotFlow
    ) { prefs, backups, snapshot ->
        Triple(prefs, backups.isNotEmpty(), snapshot)
    }

    private val syncingStateFlow = combine(
        isSyncing,
        isSolarSyncing,
        isCheckingUpdates
    ) { urlSync, solarSync, updateCheck ->
        SettingsSyncFlags(urlSync, solarSync, updateCheck)
    }

    private val changelogResult = MutableStateFlow<ChangelogLiteResult?>(null)
    private val isChangelogRefreshing = MutableStateFlow(false)
    private val changelogSyncService = ChangelogSyncService(prefsRepo, changelogFetcher)

    private val importFlow = combine(
        pendingImport,
        pendingModifiedImportWarning,
        pendingUpdateAvailable
    ) { review, modifiedWarning, updateDialog ->
        Triple(review, modifiedWarning, updateDialog)
    }

    private val extraUiFlow = combine(
        exportBundle,
        feedbackMessage,
        changelogResult,
        isChangelogRefreshing
    ) { export, msg, result, refreshing ->
        ExtraSettingsState(export, msg, result, refreshing)
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        prefsAndBackupsFlow,
        syncingStateFlow,
        importFlow,
        extraUiFlow,
        isConfigChangeSummaryOpen
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val base = values[0] as Triple<UserPreferences, Boolean, ScheduleSnapshot>
        val syncFlags = values[1] as SettingsSyncFlags
        @Suppress("UNCHECKED_CAST")
        val importState = values[2] as Triple<PendingImportReview?, PendingModifiedImportWarning?, UpdateCheckResult.UpdateAvailable?>
        val extra = values[3] as ExtraSettingsState
        val changeSummaryOpen = values[4] as Boolean
        val prefs = base.first
        val hasBackup = base.second
        val snapshot: ScheduleSnapshot = base.third
        val zoneId = ScheduleEngine.effectiveZone(prefs.useSystemTimezone, prefs.manualTimezoneId)
        val primaryCircuit = snapshot.circuits.firstOrNull { it.isActive && it.isPrimaryHome }
        val primaryEval = primaryCircuit?.let {
            ScheduleEngine.evaluateCircuit(it, snapshot, Instant.now(), zoneId)
        }
        val updateAvailable = AppUpdateService.isRemoteVersionNewer(
            remoteTag = prefs.latestKnownTag,
            releaseTitle = prefs.latestKnownTitle,
            releaseBody = prefs.latestKnownNotes,
            currentVersionName = BuildConfig.VERSION_NAME,
            currentVersionCode = BuildConfig.VERSION_CODE,
            remoteVersionCodeOverride = prefs.latestKnownVersionCode.takeIf { it > 0 }
        )

        val resolvedChangelog = extra.changelogResult ?: run {
            if (prefs.cachedLiteChangelogMarkdown.isNotBlank()) {
                val cachedParsed = AppChangelogCatalog.parseChangelogLiteMarkdown(prefs.cachedLiteChangelogMarkdown)
                if (cachedParsed.isNotEmpty()) {
                    ChangelogLiteResult(
                        releases = cachedParsed,
                        source = ChangelogHistorySource.LOCAL_CACHE,
                        lastSyncEpochMillis = prefs.lastLiteChangelogSyncEpochMillis
                    )
                } else {
                    ChangelogLiteResult(
                        releases = AppChangelogCatalog.liteHistory(),
                        source = ChangelogHistorySource.BUNDLED,
                        lastSyncEpochMillis = 0L
                    )
                }
            } else {
                ChangelogLiteResult(
                    releases = AppChangelogCatalog.liteHistory(),
                    source = ChangelogHistorySource.BUNDLED,
                    lastSyncEpochMillis = 0L
                )
            }
        }

        SettingsUiState(
            prefs = prefs,
            isSyncing = syncFlags.urlSync,
            isSolarSyncing = syncFlags.solarSync,
            isCheckingUpdates = syncFlags.updateCheck,
            updateAvailable = updateAvailable,
            distributionChannels = AppUpdateService.defaultDistributionChannels(),
            hasBackup = hasBackup,
            hasPrimaryHome = primaryCircuit != null,
            primaryHomeState = primaryEval?.state,
            primaryHomeLabel = primaryCircuit?.displayTitle().orEmpty(),
            notificationSummary = ScheduleNotificationManager.summarizeMonitoringScope(snapshot, prefs),
            exportBundle = extra.exportBundle,
            pendingImport = importState.first,
            pendingModifiedImportWarning = importState.second,
            pendingUpdateAvailable = importState.third,
            feedbackMessage = extra.feedbackMessage,
            changelogHistory = resolvedChangelog.releases,
            changelogSource = resolvedChangelog.source,
            changelogSyncEpochMillis = resolvedChangelog.lastSyncEpochMillis,
            isChangelogRefreshing = extra.isChangelogRefreshing,
            latestConfigChangeSummary = ConfigChangeSummary.fromJson(prefs.lastConfigChangeSummaryJson)
                ?.takeIf { it.hasMaterialChanges },
            isConfigChangeSummaryOpen = changeSummaryOpen
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsUiState()
    )

    init {
        viewModelScope.launch {
            loadChangelog(forceRefresh = false)
        }
    }

    fun refreshChangelog() {
        viewModelScope.launch {
            loadChangelog(forceRefresh = true)
        }
    }

    private suspend fun loadChangelog(forceRefresh: Boolean) {
        isChangelogRefreshing.value = true
        try {
            val result = changelogSyncService.getOrFetchLiteChangelog(forceRefresh)
            changelogResult.value = result
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
        } finally {
            isChangelogRefreshing.value = false
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            prefsRepo.setThemeMode(mode)
            WidgetUpdateHelper.refreshAllWidgets(appContext)
        }
    }

    fun setWidgetTheme(theme: WidgetTheme) {
        viewModelScope.launch {
            prefsRepo.setWidgetTheme(theme)
            WidgetUpdateHelper.refreshAllWidgets(appContext)
        }
    }

    fun setWidgetBackdrop(backdrop: WidgetBackdrop) {
        viewModelScope.launch {
            prefsRepo.setWidgetBackdrop(backdrop)
            WidgetUpdateHelper.refreshAllWidgets(appContext)
        }
    }

    fun setWidgetDefaultContent(content: WidgetContentOptions) {
        viewModelScope.launch {
            prefsRepo.setWidgetDefaultContent(content)
            WidgetUpdateHelper.refreshAllWidgets(appContext)
        }
    }

    fun setWidgetCardStyle(style: WidgetCardStyle) {
        viewModelScope.launch {
            prefsRepo.setWidgetCardStyle(style)
            WidgetUpdateHelper.refreshAllWidgets(appContext)
        }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setDynamicColor(enabled) }
    }

    fun setTimezonePreference(useSystem: Boolean, manualTimezoneId: String) {
        viewModelScope.launch {
            prefsRepo.setTimezonePreference(useSystem, manualTimezoneId)
            ScheduleNotificationManager.rescheduleUpcomingNotifications(appContext)
            WidgetUpdateHelper.refreshAllWidgets(appContext)
            val updated = prefsRepo.getSnapshot()
            if (updated.autoSolarSyncEnabled) {
                val zone = ScheduleEngine.effectiveZone(updated.useSystemTimezone, updated.manualTimezoneId)
                isSolarSyncing.value = true
                try {
                    solarSyncService.syncIfNeeded(zoneId = zone, force = false)
                } finally {
                    isSolarSyncing.value = false
                }
            }
        }
    }

    fun setUse24HourFormat(use24h: Boolean) {
        viewModelScope.launch {
            prefsRepo.setUse24HourFormat(use24h)
            ScheduleNotificationManager.rescheduleUpcomingNotifications(appContext)
            WidgetUpdateHelper.refreshAllWidgets(appContext)
        }
    }

    fun setDayNightTimes(sunriseMinutes: Int, sunsetMinutes: Int) {
        viewModelScope.launch {
            prefsRepo.setDayNightTimes(sunriseMinutes, sunsetMinutes, manualOverride = true)
            feedbackMessage.value = "Horario Día/Noche guardado en modo manual."
        }
    }

    fun setDayNightAutoMode(enabled: Boolean) {
        viewModelScope.launch {
            SolarSyncWorker.schedule(appContext, enabled)
            if (!enabled) {
                prefsRepo.setAutoSolarSyncEnabled(false, statusMessage = "Modo manual personalizado")
                prefsRepo.clearSourcePendingRetry(UserPreferencesRepository.RETRY_SOURCE_SOLAR)
                return@launch
            }
            prefsRepo.setAutoSolarSyncEnabled(true)
            syncSolarInternal(force = false, showFeedback = true)
        }
    }

    fun syncSolarTimesNow() {
        viewModelScope.launch {
            syncSolarInternal(force = true, showFeedback = true)
        }
    }

    private suspend fun syncSolarInternal(force: Boolean, showFeedback: Boolean) {
        val prefs = prefsRepo.getSnapshot()
        val zone = ScheduleEngine.effectiveZone(prefs.useSystemTimezone, prefs.manualTimezoneId)
        isSolarSyncing.value = true
        val outcome = try {
            solarSyncService.syncIfNeeded(zoneId = zone, force = force)
        } finally {
            isSolarSyncing.value = false
        }
        if (showFeedback) {
            val use24 = prefs.use24HourFormat
            feedbackMessage.value = when (outcome) {
                is SolarSyncOutcome.SyncedFromNetwork ->
                    "Sol sincronizado (Nueva Gerona): alba ${ScheduleEngine.formatMinuteOfDay(outcome.sunriseMinutes, use24)} · ocaso ${ScheduleEngine.formatMinuteOfDay(outcome.sunsetMinutes, use24)}."
                is SolarSyncOutcome.UsedTodayCache ->
                    "Horarios solares de hoy ya actualizados en caché local."
                is SolarSyncOutcome.OfflineFallback ->
                    if (outcome.usedStaleCache) {
                        "Sin conexión: usando caché solar local."
                    } else {
                        "Sin conexión: usando valores locales configurados."
                    }
                is SolarSyncOutcome.SkippedManualMode -> null
            }
        }
    }

    fun setEnableElectricAnimations(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setEnableElectricAnimations(enabled)
        }
    }

    fun setLiteMode(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setLiteMode(enabled)
        }
    }

    fun setBottomBarBehavior(behavior: BottomBarBehavior) {
        viewModelScope.launch {
            prefsRepo.setBottomBarBehavior(behavior)
        }
    }

    fun setCenterTimelineOnNow(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setCenterTimelineOnNow(enabled)
        }
    }

    fun setTimelineHourStepHours(hours: Int) {
        val normalized = UserPreferencesRepository.normalizeTimelineHourStep(hours)
        viewModelScope.launch {
            prefsRepo.setTimelineHourStepHours(normalized)
        }
    }

    fun setShowProgrammingCategoryInfoByDefault(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setShowProgrammingCategoryInfoByDefault(enabled)
        }
    }

    fun setCalendarWeekStart(weekStart: com.example.domain.engine.CalendarWeekStart) {
        viewModelScope.launch {
            prefsRepo.setCalendarWeekStart(weekStart)
        }
    }

    fun setUpdateCheckIntervalHours(hours: Int) {
        val normalized = UserPreferencesRepository.normalizeUpdateCheckInterval(hours)
        viewModelScope.launch {
            prefsRepo.setUpdateCheckIntervalHours(normalized)
            val notifyEnabled = prefsRepo.getSnapshot().notifyAppUpdates
            AppUpdateWorker.schedule(appContext, notifyEnabled, normalized)
        }
    }

    fun setHomeBannerAutoDismissSeconds(seconds: Int) {
        viewModelScope.launch {
            prefsRepo.setHomeBannerAutoDismissSeconds(seconds)
        }
    }

    fun openConfigChangeSummary() {
        isConfigChangeSummaryOpen.value = true
        viewModelScope.launch {
            prefsRepo.clearPendingConfigChangeBanner()
        }
    }

    fun closeConfigChangeSummary() {
        isConfigChangeSummaryOpen.value = false
    }

    fun setDynamicLauncherIconEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setDynamicLauncherIconEnabled(enabled)
            LauncherIconManager.syncLauncherIcon(
                context = appContext,
                dynamicEnabled = enabled,
                primaryHomeState = uiState.value.primaryHomeState
            )
            feedbackMessage.value = if (enabled) {
                "Ícono dinámico activado. Se actualizará al salir de la app para evitar cierres."
            } else {
                "Ícono predeterminado restaurado. Se actualizará al salir de la app."
            }
        }
    }

    fun setDirectUpdateDownloadEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setDirectUpdateDownloadEnabled(enabled)
        }
    }

    fun dismissPendingUpdateDialog() {
        pendingUpdateAvailable.value = null
    }

    fun checkAppUpdatesNow() {
        viewModelScope.launch {
            isCheckingUpdates.value = true
            val result = try {
                appUpdateService.checkForUpdates(force = true)
            } finally {
                isCheckingUpdates.value = false
            }
            if (result is UpdateCheckResult.UpdateAvailable) {
                AppUpdateService.notifyIfNewVersionFound(appContext, prefsRepo, result)
                pendingUpdateAvailable.value = result
            }
            feedbackMessage.value = when (result) {
                is UpdateCheckResult.UpdateAvailable ->
                    "Nueva versión disponible: ${result.latestTag}."
                is UpdateCheckResult.UpToDate ->
                    "Ya tienes la última versión publicada."
                is UpdateCheckResult.NoReleasesYet ->
                    "Aún no hay lanzamientos publicados en GitHub Releases."
                is UpdateCheckResult.CheckFailed ->
                    result.reason
                is UpdateCheckResult.SkippedManualOnly ->
                    null
            }
        }
    }

    fun downloadUpdateApkDirect(url: String, apkName: String) {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("https://", ignoreCase = true)) {
            feedbackMessage.value = "El enlace de descarga no es válido."
            return
        }
        val looksLikeApk = apkName.endsWith(".apk", ignoreCase = true) ||
            cleanUrl.contains(".apk", ignoreCase = true)
        if (!looksLikeApk) {
            openExternalUrl(cleanUrl)
            return
        }

        val safeFileName = apkName.trim()
            .ifBlank { cleanUrl.substringAfterLast('/').substringBefore('?').ifBlank { "LuzIsla-update.apk" } }
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .let { if (it.endsWith(".apk", ignoreCase = true)) it else "$it.apk" }

        val started = runCatching {
            val dm = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                ?: return@runCatching false
            val request = DownloadManager.Request(Uri.parse(cleanUrl)).apply {
                setTitle("Luz Isla • $safeFileName")
                setDescription("Descargando actualización desde GitHub")
                setMimeType("application/vnd.android.package-archive")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setAllowedOverMetered(true)
                setAllowedOverRoaming(true)
                try {
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeFileName)
                } catch (_: Throwable) {
                    setDestinationInExternalFilesDir(appContext, Environment.DIRECTORY_DOWNLOADS, safeFileName)
                }
            }
            dm.enqueue(request)
            true
        }.getOrDefault(false)

        feedbackMessage.value = if (started) {
            "Descarga directa iniciada en Descargas: $safeFileName"
        } else {
            "No se pudo iniciar la descarga directa en este dispositivo."
        }
    }

    fun openExternalUrl(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching {
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)
        if (!opened) {
            feedbackMessage.value = "No se encontró un navegador para abrir el enlace."
        }
    }

    fun replayOnboarding() {
        viewModelScope.launch {
            prefsRepo.setOnboardingCompleted(false)
        }
    }

    fun saveSyncSettings(url: String, autoSync: Boolean, intervalHours: Int) {
        val normalized = HttpsSyncManager.normalizeSyncUrl(url)
        if (normalized.isNotEmpty() && !normalized.startsWith("https://", ignoreCase = true)) {
            feedbackMessage.value = "La dirección de sincronización debe usar HTTPS."
            return
        }
        val effectiveUrl = normalized.ifBlank { HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL }
        val normalizedHours = UserPreferencesRepository.normalizeSyncInterval(intervalHours)
        viewModelScope.launch {
            prefsRepo.setSyncConfig(effectiveUrl, autoSync, normalizedHours)
            if (!autoSync) {
                prefsRepo.clearSourcePendingRetry(UserPreferencesRepository.RETRY_SOURCE_CONFIG)
            }
            ForecastSyncWorker.schedule(appContext, autoSync && effectiveUrl.isNotEmpty(), normalizedHours)
            feedbackMessage.value = if (autoSync && normalizedHours == 0) {
                "Configuración guardada: sincronización automática al abrir la app."
            } else {
                "Configuración de sincronización guardada."
            }
        }
    }

    fun resetSyncUrlToDefault(autoSync: Boolean, intervalHours: Int) {
        val defaultUrl = HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL
        val normalizedHours = UserPreferencesRepository.normalizeSyncInterval(intervalHours)
        viewModelScope.launch {
            val current = HttpsSyncManager.normalizeSyncUrl(prefsRepo.getSnapshot().syncUrl)
                .ifBlank { defaultUrl }
            if (current != defaultUrl) {
                prefsRepo.setSyncConfig(defaultUrl, autoSync, normalizedHours)
                ForecastSyncWorker.schedule(appContext, autoSync, normalizedHours)
                feedbackMessage.value = "Se restableció la dirección predeterminada."
            }
        }
    }

    fun setReplaceCustomNamesAndDescriptionsOnSync(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setReplaceCustomNamesAndDescriptionsOnSync(enabled)
        }
    }

    fun triggerManualSync(url: String) {
        val effectiveUrl = HttpsSyncManager.normalizeSyncUrl(url)
            .ifBlank { HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL }
        viewModelScope.launch {
            isSyncing.value = true
            val currentPrefs = prefsRepo.getSnapshot()
            prefsRepo.setSyncConfig(effectiveUrl, currentPrefs.autoSyncEnabled, currentPrefs.syncIntervalHours)
            val fetchResult = syncManager.fetchForReview(effectiveUrl)
            isSyncing.value = false
            when (fetchResult) {
                is SyncFetchResult.Ready -> {
                    pendingImport.value = PendingImportReview(
                        decoded = fetchResult.decoded,
                        summary = ConfigCodec.buildSummary(fetchResult.decoded),
                        origin = ImportOrigin.URL_SYNC,
                        remoteJsonHash = fetchResult.bodyHash,
                        initialReplaceNamesAndDescriptions = currentPrefs.replaceCustomNamesAndDescriptionsOnSync,
                        isSameAsRemote = fetchResult.isAlreadyUpToDate
                    )
                }
                is SyncFetchResult.Failure -> {
                    feedbackMessage.value = fetchResult.reason
                }
            }
        }
    }

    fun generateExport(includePersonalData: Boolean) {
        viewModelScope.launch {
            val prefs = prefsRepo.getSnapshot()
            val zoneId = ScheduleEngine.effectiveZone(prefs.useSystemTimezone, prefs.manualTimezoneId)
            val nowMillis = System.currentTimeMillis()
            val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
            val (exportVersionName, nextDayBuild) = AppVersionConfig.nextDailyExportVersion(
                today = today,
                lastExportIsoDate = prefs.lastExportIsoDate,
                lastExportDayBuild = prefs.lastExportDayBuild
            )
            val compactCode = AppVersionConfig.encodeCompactVersionCode(today, nextDayBuild)

            val bundle = withContext(Dispatchers.Default) {
                val snapshot = repository.getCurrentSnapshot()
                val payload = ConfigCodec.snapshotToPayload(
                    snapshot = snapshot,
                    configVersion = compactCode,
                    configVersionName = exportVersionName,
                    includePersonalData = includePersonalData,
                    nowIso = Instant.ofEpochMilli(nowMillis).toString()
                )
                val jsonText = ConfigCodec.encodeToJson(payload, pretty = true)
                val code = ConfigCodec.encodeToAlphanumericCode(payload)
                ExportBundle(
                    alphanumericCode = code,
                    jsonText = jsonText,
                    generatedAtMillis = nowMillis,
                    configVersion = compactCode,
                    configVersionName = exportVersionName
                )
            }
            prefsRepo.recordDailyExport(
                isoDate = today.toString(),
                dayBuild = nextDayBuild,
                versionCode = compactCode,
                versionName = exportVersionName,
                timestampMillis = nowMillis
            )
            exportBundle.value = bundle
        }
    }

    fun dismissExportBundle() {
        exportBundle.value = null
    }

    fun inspectAlphanumericCode(rawCode: String) {
        viewModelScope.launch {
            try {
                val decoded = withContext(Dispatchers.Default) {
                    ConfigCodec.decodeFromAlphanumericCode(rawCode)
                }
                pendingImport.value = PendingImportReview(
                    decoded = decoded,
                    summary = ConfigCodec.buildSummary(decoded)
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                feedbackMessage.value = e.message ?: "El código ingresado no es válido."
            }
        }
    }

    fun inspectJsonUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val rawJson = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.use { stream ->
                        val bytes = ConfigCodec.readBytesWithLimit(stream, ConfigCodec.MAX_CONFIG_BYTES)
                        String(bytes, Charsets.UTF_8)
                    } ?: throw IllegalArgumentException("No se pudo abrir el archivo seleccionado.")
                }
                inspectManualJsonText(rawJson)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                feedbackMessage.value = e.message ?: "No se pudo leer el archivo JSON seleccionado."
            }
        }
    }

    suspend fun inspectManualJsonText(rawJson: String) {
        try {
            val decoded = withContext(Dispatchers.Default) {
                ConfigCodec.decodeFromJson(rawJson, verifySha256 = true)
            }
            pendingModifiedImportWarning.value = null
            pendingImport.value = PendingImportReview(
                decoded = decoded,
                summary = ConfigCodec.buildSummary(decoded)
            )
        } catch (mismatch: ConfigCodecException.HashMismatchException) {
            pendingImport.value = null
            pendingModifiedImportWarning.value = PendingModifiedImportWarning(
                rawJson = rawJson,
                errorMessage = mismatch.message
                    ?: "El hash SHA-256 no coincide con el contenido del archivo."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            feedbackMessage.value = e.message ?: "Archivo JSON inválido."
        }
    }

    fun confirmInspectModifiedJson() {
        viewModelScope.launch {
            confirmInspectModifiedJsonNow()
        }
    }

    suspend fun confirmInspectModifiedJsonNow() {
        val warning = pendingModifiedImportWarning.value ?: return
        pendingModifiedImportWarning.value = null
        try {
            val decoded = withContext(Dispatchers.Default) {
                ConfigCodec.decodeFromJson(warning.rawJson, verifySha256 = false)
            }
            pendingImport.value = PendingImportReview(
                decoded = decoded,
                summary = ConfigCodec.buildSummary(decoded)
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            feedbackMessage.value = e.message ?: "No se pudo abrir el archivo modificado."
        }
    }

    fun dismissModifiedJsonWarning() {
        pendingModifiedImportWarning.value = null
    }

    fun writeExportJsonToUri(uri: Uri) {
        val jsonText = exportBundle.value?.jsonText ?: return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                        it.write(jsonText)
                    } ?: throw IllegalStateException("No se pudo escribir en el archivo.")
                }
                feedbackMessage.value = "Archivo JSON exportado correctamente."
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                feedbackMessage.value = "Error al guardar JSON: ${e.message}"
            }
        }
    }

    fun confirmPendingImport(
        mode: ImportMergeMode,
        includePersonalFromIncoming: Boolean,
        replaceNamesAndDescriptions: Boolean = false
    ) {
        val review = pendingImport.value ?: return
        viewModelScope.launch {
            val prefs = prefsRepo.getSnapshot()
            if (review.origin == ImportOrigin.URL_SYNC) {
                val outcome = syncManager.applySyncedConfig(
                    decoded = review.decoded,
                    bodyHash = review.remoteJsonHash,
                    mode = mode,
                    includePersonalFromIncoming = includePersonalFromIncoming,
                    replaceNamesAndDescriptions = replaceNamesAndDescriptions,
                    prefsSnapshot = prefs
                )
                pendingImport.value = null
                val verLabel = outcome.versionName.ifBlank { outcome.version.toString() }
                feedbackMessage.value = "Configuración v$verLabel sincronizada (${outcome.circuitCount} circuitos)."
                return@launch
            }

            val currentSnapshot = repository.getCurrentSnapshot()
            val backupPayload = ConfigCodec.snapshotToPayload(
                snapshot = currentSnapshot,
                configVersion = prefs.activeConfigVersion.coerceAtLeast(1),
                configVersionName = prefs.activeConfigVersionName,
                includePersonalData = true,
                sourceName = "Respaldo previo a importación"
            )
            repository.saveBackup(
                reason = "Antes de importación (${review.summary.sourceName})",
                payloadJson = ConfigCodec.encodeToJson(backupPayload, pretty = false)
            )

            repository.applyImportedSnapshot(
                incoming = review.decoded.snapshot,
                mode = mode,
                includePersonalFromIncoming = includePersonalFromIncoming,
                replaceNamesAndDescriptions = replaceNamesAndDescriptions
            )
            val importedTs = ConfigCodec.parseGeneratedAtMillis(review.summary.generatedAtIso)
                ?: System.currentTimeMillis()
            val importedVersionLabel = review.summary.displayVersion
            val importSourceLabel = when (review.summary.sha256Status) {
                Sha256Status.VERIFIED -> "Importado (${review.summary.sourceName})"
                Sha256Status.MISSING -> "Importado sin SHA-256 (${review.summary.sourceName})"
                Sha256Status.MISMATCH_IGNORED -> "Importado con hash omitido (${review.summary.sourceName})"
            }
            prefsRepo.recordActiveConfigMetadata(
                version = review.summary.configVersion,
                timestampMillis = importedTs,
                source = importSourceLabel,
                versionName = importedVersionLabel
            )

            ScheduleNotificationManager.rescheduleUpcomingNotifications(appContext)
            WidgetUpdateHelper.refreshAllWidgets(appContext)
            pendingImport.value = null
            feedbackMessage.value = "Configuración v$importedVersionLabel importada (${review.summary.circuitCount} circuitos)."
        }
    }

    fun dismissPendingImport() {
        pendingImport.value = null
    }

    fun restoreLatestBackup() {
        viewModelScope.launch {
            val backup = repository.getLatestBackup()
            if (backup == null) {
                feedbackMessage.value = "No hay copias de seguridad guardadas."
                return@launch
            }
            try {
                val decoded = ConfigCodec.decodeFromJson(backup.payloadJson)
                repository.applyImportedSnapshot(
                    incoming = decoded.snapshot,
                    mode = ImportMergeMode.REPLACE_ALL_INCLUDING_PERSONAL,
                    includePersonalFromIncoming = true
                )
                val restoredTs = ConfigCodec.parseGeneratedAtMillis(decoded.payload.generatedAtIso)
                    ?: backup.createdAtMillis
                val restoredLabel = decoded.payload.displayVersion(restoredTs)
                prefsRepo.recordActiveConfigMetadata(
                    version = decoded.payload.configVersion,
                    timestampMillis = restoredTs,
                    source = "Respaldo restaurado",
                    versionName = restoredLabel
                )
                ScheduleNotificationManager.rescheduleUpcomingNotifications(appContext)
                WidgetUpdateHelper.refreshAllWidgets(appContext)
                feedbackMessage.value = "Respaldo v$restoredLabel restaurado (${backup.reason})."
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                feedbackMessage.value = "No se pudo restaurar el respaldo: ${e.message}"
            }
        }
    }

    fun updateNotificationPrefs(
        serviceStart: Boolean,
        serviceEnd: Boolean,
        nextRestore: Boolean,
        newForecast: Boolean,
        leadMinutes: Int,
        favoritesOnly: Boolean
    ) {
        viewModelScope.launch {
            prefsRepo.updateNotificationSettings(
                serviceStart = serviceStart,
                serviceEnd = serviceEnd,
                nextRestore = nextRestore,
                newForecast = newForecast,
                leadMinutes = leadMinutes,
                favoritesOnly = favoritesOnly
            )
            ScheduleNotificationManager.rescheduleUpcomingNotifications(appContext)
        }
    }

    fun setNotifyAppUpdates(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setNotifyAppUpdates(enabled)
            val interval = prefsRepo.getSnapshot().updateCheckIntervalHours
            AppUpdateWorker.schedule(appContext, enabled, interval)
            if (!enabled) {
                prefsRepo.clearSourcePendingRetry(UserPreferencesRepository.RETRY_SOURCE_UPDATE)
                ScheduleNotificationManager.cancelAppUpdateNotification(appContext)
            }
        }
    }

    fun shareTextCode(code: String) {
        ShareHelper.shareText(
            context = appContext,
            title = "Configuración Luz Isla",
            text = "Configuración Luz Isla (copia y pega todo el código en Ajustes -> Importar):\n\n$code"
        )
    }

    fun clearFeedback() {
        feedbackMessage.value = null
    }

    class Factory(
        private val context: Context,
        private val repository: LuzIslaRepository,
        private val prefsRepo: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(context.applicationContext, repository, prefsRepo) as T
        }
    }
}
