package com.example.ui.screens.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LuzIslaRepository
import com.example.domain.engine.ScheduleEngine
import com.example.domain.model.CircuitStatusEvaluation
import com.example.domain.model.HomeViewMode
import com.example.domain.model.RotationCycle
import com.example.domain.model.ScheduleSnapshot
import com.example.domain.model.ScheduledState
import com.example.domain.model.ThemeMode
import com.example.notifications.ScheduleNotificationManager
import com.example.sync.AppUpdateService
import com.example.sync.ConfigChangeSummary
import com.example.sync.ShareHelper
import com.example.sync.StartupRefreshCoordinator
import com.example.sync.UpdateCheckResult
import com.example.widget.LauncherIconManager
import com.example.widget.WidgetUpdateHelper
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

enum class HomeFilter(val label: String) {
    ALL("Todos"),
    FAVORITES("Mis favoritos"),
    WITH_SERVICE("Con servicio"),
    OUTAGE("Sin servicio"),
    UNKNOWN("Sin info")
}

enum class HomeBannerType(val priority: Int) {
    ERROR(3),
    SUCCESS(2),
    INFO(1)
}

sealed interface HomeStatusBanner {
    val id: String
    val type: HomeBannerType
    val message: String

    data class Offline(override val id: String) : HomeStatusBanner {
        override val type: HomeBannerType = HomeBannerType.ERROR
        override val message: String = "Sin conexión · datos locales"
    }

    data class ConfigUpdated(
        override val id: String,
        val versionLabel: String
    ) : HomeStatusBanner {
        override val type: HomeBannerType = HomeBannerType.SUCCESS
        override val message: String = if (versionLabel.isNotBlank()) {
            val formatted = if (versionLabel.startsWith("v", ignoreCase = true)) {
                versionLabel
            } else {
                "v$versionLabel"
            }
            "Circuitos actualizados · $formatted"
        } else {
            "Circuitos actualizados"
        }
    }

    data class SolarUpdated(override val id: String) : HomeStatusBanner {
        override val type: HomeBannerType = HomeBannerType.SUCCESS
        override val message: String = "Horarios solares actualizados"
    }

    data class AppUpdateAvailable(
        override val id: String,
        val versionTag: String,
        val versionLabel: String
    ) : HomeStatusBanner {
        override val type: HomeBannerType = HomeBannerType.INFO
        override val message: String = "Nueva versión disponible: $versionLabel"
    }
}

data class HomeUiState(
    val isLoading: Boolean = true,
    val nowMillis: Long = System.currentTimeMillis(),
    val lastUpdateMillis: Long = 0L,
    val searchQuery: String = "",
    val selectedFilter: HomeFilter = HomeFilter.ALL,
    val viewMode: HomeViewMode = HomeViewMode.WIDE,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val use24h: Boolean = false,
    val zoneId: ZoneId = ScheduleEngine.HAVANA_ZONE,
    val sunriseMinutes: Int = 6 * 60 + 30,
    val sunsetMinutes: Int = 18 * 60 + 30,
    val isDaytime: Boolean = true,
    val enableElectricAnimations: Boolean = true,
    val dynamicLauncherIconEnabled: Boolean = false,
    val centerTimelineOnNow: Boolean = false,
    val timelineHourStepHours: Int = 4,
    val primaryHomeState: ScheduledState? = null,
    val primaryHomeEvaluation: CircuitStatusEvaluation? = null,
    val governingCycleLabel: String? = null,
    val governingCycleSvcDuration: String? = null,
    val governingCycleOutageDuration: String? = null,
    val snapshot: ScheduleSnapshot = ScheduleSnapshot(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList()),
    val evaluations: List<CircuitStatusEvaluation> = emptyList(),
    val totalActiveCount: Int = 0,
    val totalFavoritesCount: Int = 0,
    val totalServiceCount: Int = 0,
    val totalOutageCount: Int = 0,
    val totalUnknownCount: Int = 0,
    val syncStatusMessage: String = "",
    val hasSyncError: Boolean = false,
    val availableAppUpdate: UpdateCheckResult.UpdateAvailable? = null,
    val activeBanner: HomeStatusBanner? = null,
    val bannerAutoDismissSeconds: Int = UserPreferencesRepository.DEFAULT_BANNER_AUTO_DISMISS_SECONDS,
    val latestConfigChangeSummary: ConfigChangeSummary? = null,
    val isConfigChangeSummaryOpen: Boolean = false,
    val selectedDetailCode: String? = null
) {
    val compactMode: Boolean
        get() = viewMode == HomeViewMode.COMPACT

    val selectedEvaluation: CircuitStatusEvaluation?
        get() = selectedDetailCode?.let { code ->
            evaluations.firstOrNull { it.circuit.code.equals(code, ignoreCase = true) }
                ?: primaryHomeEvaluation?.takeIf { it.circuit.code.equals(code, ignoreCase = true) }
        }
}

class HomeViewModel(
    private val appContext: Context,
    private val repository: LuzIslaRepository,
    private val prefsRepo: UserPreferencesRepository,
    private val runStartupRefresh: Boolean = true
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(HomeFilter.ALL)
    private val selectedDetailCode = MutableStateFlow<String?>(null)
    private val autoHiddenBannerIds = MutableStateFlow<Set<String>>(emptySet())
    private val isConfigChangeSummaryOpen = MutableStateFlow(false)
    private val seedCompleted = MutableStateFlow(false)
    private var lastSyncedIconState: Pair<Boolean, ScheduledState?>? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    private val tickerFlow = prefsRepo.preferencesFlow
        .map { it.liteMode }
        .distinctUntilChanged()
        .flatMapLatest { isLite ->
            flow {
                while (true) {
                    val now = System.currentTimeMillis()
                    emit(now)
                    if (isLite) {
                        val msUntilNextMinute = (60_000L - (now % 60_000L)).coerceIn(1_000L, 60_000L)
                        delay(msUntilNextMinute)
                    } else {
                        delay(1_000L)
                    }
                }
            }
        }

    private val bannerStateFlow = combine(
        prefsRepo.preferencesFlow,
        autoHiddenBannerIds
    ) { prefs, hiddenIds ->
        val pendingUpdate = buildPendingAppUpdate(prefs)
        val banner = resolveHighestPriorityBanner(
            prefs = prefs,
            pendingUpdate = pendingUpdate,
            hiddenBannerIds = hiddenIds
        )
        Triple(banner, prefs.homeBannerAutoDismissSeconds, pendingUpdate)
    }

    init {
        viewModelScope.launch {
            prefsRepo.ensureMigrated()
            repository.ensureSeeded()
            seedCompleted.value = true
            ScheduleNotificationManager.rescheduleUpcomingNotifications(appContext)
            WidgetUpdateHelper.refreshAllWidgets(appContext)
            if (runStartupRefresh) {
                val prefs = prefsRepo.getSnapshot()
                val zoneId = ScheduleEngine.effectiveZone(prefs.useSystemTimezone, prefs.manualTimezoneId)
                StartupRefreshCoordinator(appContext, repository, prefsRepo)
                    .refreshOnStartup(zoneId = zoneId)
            }
        }
        viewModelScope.launch {
            bannerStateFlow
                .distinctUntilChanged { a, b -> a.first?.id == b.first?.id && a.second == b.second }
                .collectLatest { (banner, timeoutSeconds, _) ->
                    if (banner != null && timeoutSeconds > 0) {
                        delay(timeoutSeconds * 1000L)
                        dismissBannerInternal(banner, isAutoDismiss = true)
                    }
                }
        }
    }

    val uiState: StateFlow<HomeUiState> = combine(
        tickerFlow,
        repository.snapshotFlow,
        prefsRepo.preferencesFlow,
        searchQuery,
        selectedFilter,
        selectedDetailCode,
        bannerStateFlow,
        isConfigChangeSummaryOpen,
        seedCompleted
    ) { values ->
        val nowMillis = values[0] as Long
        val snapshot = values[1] as ScheduleSnapshot
        val prefs = values[2] as UserPreferences
        val query = values[3] as String
        val filter = values[4] as HomeFilter
        val detailCode = values[5] as String?
        @Suppress("UNCHECKED_CAST")
        val bannerTriple = values[6] as Triple<HomeStatusBanner?, Int, UpdateCheckResult.UpdateAvailable?>
        val summarySheetOpen = values[7] as Boolean
        val isSeeded = values[8] as Boolean

        val zoneId = ScheduleEngine.effectiveZone(prefs.useSystemTimezone, prefs.manualTimezoneId)
        val nowInstant = Instant.ofEpochMilli(nowMillis)
        val activeEvaluations = snapshot.circuits
            .filter { it.isActive }
            .map { circuit -> ScheduleEngine.evaluateCircuit(circuit, snapshot, nowInstant, zoneId) }

        val favoritesCount = activeEvaluations.count { it.circuit.isFavorite || it.circuit.isPrimaryHome }
        val serviceCount = activeEvaluations.count { it.state == ScheduledState.SERVICE_SCHEDULED }
        val outageCount = activeEvaluations.count { it.state == ScheduledState.OUTAGE_SCHEDULED }
        val unknownCount = activeEvaluations.count { it.state == ScheduledState.UNKNOWN }

        val effectiveFilter = if (filter == HomeFilter.UNKNOWN && unknownCount == 0) {
            selectedFilter.value = HomeFilter.ALL
            HomeFilter.ALL
        } else {
            filter
        }

        val primaryHomeEval = activeEvaluations.firstOrNull { it.circuit.isPrimaryHome }
        val primaryState = primaryHomeEval?.state

        val iconKey = prefs.dynamicLauncherIconEnabled to primaryState
        if (lastSyncedIconState != iconKey) {
            lastSyncedIconState = iconKey
            LauncherIconManager.syncLauncherIcon(
                context = appContext,
                dynamicEnabled = prefs.dynamicLauncherIconEnabled,
                primaryHomeState = primaryState
            )
        }

        val filtered = activeEvaluations
            .filter { eval ->
                val matchesQuery = query.isBlank() ||
                    eval.circuit.code.contains(query, ignoreCase = true) ||
                    eval.circuit.customName.contains(query, ignoreCase = true) ||
                    eval.circuit.comment.contains(query, ignoreCase = true)

                val matchesFilter = when (effectiveFilter) {
                    HomeFilter.ALL -> true
                    HomeFilter.FAVORITES -> eval.circuit.isFavorite || eval.circuit.isPrimaryHome
                    HomeFilter.WITH_SERVICE -> eval.state == ScheduledState.SERVICE_SCHEDULED
                    HomeFilter.OUTAGE -> eval.state == ScheduledState.OUTAGE_SCHEDULED
                    HomeFilter.UNKNOWN -> eval.state == ScheduledState.UNKNOWN
                }
                matchesQuery && matchesFilter
            }
            .sortedWith(
                compareByDescending<CircuitStatusEvaluation> { it.circuit.isPrimaryHome }
                    .thenByDescending { it.circuit.isFavorite }
                    .thenBy { it.circuit.displayOrder }
                    .thenBy { it.circuit.code }
            )

        val isDay = ScheduleEngine.isDaytime(
            nowMillis = nowMillis,
            sunriseMinutes = prefs.sunriseMinutes,
            sunsetMinutes = prefs.sunsetMinutes,
            zoneId = zoneId
        )

        val rawSyncMsg = prefs.lastSyncStatus.trim()
        val isSyncProblem = UserPreferencesRepository.looksLikeSyncFailureMessage(rawSyncMsg) ||
            prefs.lastSyncFailureEpochMillis > 0L

        val governingCycle = snapshot.cycles
            .asSequence()
            .filter { it.isActive && it.referenceEpochMillis <= nowMillis }
            .maxWithOrNull(compareBy<RotationCycle> { it.referenceEpochMillis }.thenBy { it.id })
        val governingCycleSvc = governingCycle?.let { formatCycleDurationBrief(it.serviceDurationMinutes) }
        val governingCycleOut = governingCycle?.let { formatCycleDurationBrief(it.effectiveOutageMinutes) }
        val governingCycleLabel = if (governingCycleSvc != null && governingCycleOut != null) {
            "↻ $governingCycleSvc ● / $governingCycleOut ●"
        } else null

        HomeUiState(
            isLoading = !isSeeded && snapshot.circuits.isEmpty(),
            nowMillis = nowMillis,
            lastUpdateMillis = prefs.lastForecastUpdateEpochMillis,
            searchQuery = query,
            selectedFilter = effectiveFilter,
            viewMode = prefs.homeViewMode,
            themeMode = prefs.themeMode,
            use24h = prefs.use24HourFormat,
            zoneId = zoneId,
            sunriseMinutes = prefs.sunriseMinutes,
            sunsetMinutes = prefs.sunsetMinutes,
            isDaytime = isDay,
            enableElectricAnimations = prefs.enableElectricAnimations && !prefs.liteMode,
            dynamicLauncherIconEnabled = prefs.dynamicLauncherIconEnabled,
            centerTimelineOnNow = prefs.centerTimelineOnNow,
            timelineHourStepHours = prefs.timelineHourStepHours,
            primaryHomeState = primaryState,
            primaryHomeEvaluation = primaryHomeEval,
            governingCycleLabel = governingCycleLabel,
            governingCycleSvcDuration = governingCycleSvc,
            governingCycleOutageDuration = governingCycleOut,
            snapshot = snapshot,
            evaluations = filtered,
            totalActiveCount = activeEvaluations.size,
            totalFavoritesCount = favoritesCount,
            totalServiceCount = serviceCount,
            totalOutageCount = outageCount,
            totalUnknownCount = unknownCount,
            syncStatusMessage = rawSyncMsg,
            hasSyncError = isSyncProblem,
            availableAppUpdate = bannerTriple.third,
            activeBanner = bannerTriple.first,
            bannerAutoDismissSeconds = bannerTriple.second,
            latestConfigChangeSummary = ConfigChangeSummary.fromJson(prefs.lastConfigChangeSummaryJson),
            isConfigChangeSummaryOpen = summarySheetOpen,
            selectedDetailCode = detailCode
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState()
    )

    fun updateSearch(query: String) {
        searchQuery.value = query
    }

    fun selectFilter(filter: HomeFilter) {
        selectedFilter.value = filter
    }

    fun cycleViewMode() {
        val nextMode = when (uiState.value.viewMode) {
            HomeViewMode.WIDE -> HomeViewMode.COMPACT
            HomeViewMode.COMPACT -> HomeViewMode.GRID_SQUARE
            HomeViewMode.GRID_SQUARE -> HomeViewMode.WIDE
        }
        viewModelScope.launch {
            prefsRepo.setHomeViewMode(nextMode)
        }
    }

    fun toggleCompactMode() {
        cycleViewMode()
    }

    fun openCircuitDetail(code: String) {
        selectedDetailCode.value = code.trim().uppercase()
    }

    fun closeCircuitDetail() {
        selectedDetailCode.value = null
    }

    fun dismissAvailableAppUpdate() {
        val tag = uiState.value.availableAppUpdate?.latestTag ?: return
        viewModelScope.launch {
            autoHiddenBannerIds.value = autoHiddenBannerIds.value + "update:$tag"
            prefsRepo.dismissUpdateAlertTag(tag)
        }
    }

    fun dismissActiveBannerManual() {
        val banner = uiState.value.activeBanner ?: return
        viewModelScope.launch {
            dismissBannerInternal(banner, isAutoDismiss = false)
        }
    }

    fun openConfigChangeSummary() {
        isConfigChangeSummaryOpen.value = true
        val active = uiState.value.activeBanner
        if (active is HomeStatusBanner.ConfigUpdated) {
            autoHiddenBannerIds.value = autoHiddenBannerIds.value + active.id
        }
        viewModelScope.launch {
            prefsRepo.clearPendingConfigChangeBanner()
        }
    }

    fun closeConfigChangeSummary() {
        isConfigChangeSummaryOpen.value = false
    }

    private suspend fun dismissBannerInternal(banner: HomeStatusBanner, isAutoDismiss: Boolean) {
        autoHiddenBannerIds.value = autoHiddenBannerIds.value + banner.id
        when (banner) {
            is HomeStatusBanner.Offline -> prefsRepo.clearPendingSyncFailureBanner()
            is HomeStatusBanner.ConfigUpdated -> prefsRepo.clearPendingConfigChangeBanner()
            is HomeStatusBanner.SolarUpdated -> prefsRepo.clearPendingSolarBanner()
            is HomeStatusBanner.AppUpdateAvailable -> {
                if (!isAutoDismiss) {
                    prefsRepo.dismissUpdateAlertTag(banner.versionTag)
                }
            }
        }
    }

    fun toggleFavorite(code: String) {
        viewModelScope.launch {
            repository.toggleFavorite(code)
            ScheduleNotificationManager.rescheduleUpcomingNotifications(appContext)
            WidgetUpdateHelper.refreshAllWidgets(appContext)
        }
    }

    fun setPrimaryHome(code: String) {
        viewModelScope.launch {
            repository.setPrimaryHome(code)
            ScheduleNotificationManager.rescheduleUpcomingNotifications(appContext)
            WidgetUpdateHelper.refreshAllWidgets(appContext)
        }
    }

    fun shareSingleCircuit(eval: CircuitStatusEvaluation) {
        val st = uiState.value
        val msg = ShareHelper.buildSingleCircuitMessage(eval, st.use24h, st.zoneId)
        ShareHelper.shareText(appContext, "Compartir ${eval.circuit.displayTitle()}", msg)
    }

    fun shareSummaryText(mode: String) {
        val st = uiState.value
        val all = st.evaluations
        val (title, text) = when (mode) {
            "FAVORITES" -> {
                val favs = all.filter { it.circuit.isFavorite || it.circuit.isPrimaryHome }
                "Favoritos" to ShareHelper.buildListMessage("Mis circuitos favoritos", favs, st.use24h, st.zoneId)
            }
            "WITH_SERVICE" -> {
                val on = all.filter { it.state == ScheduledState.SERVICE_SCHEDULED }
                "Con servicio" to ShareHelper.buildListMessage("Circuitos con servicio programado", on, st.use24h, st.zoneId)
            }
            "UPCOMING" -> "Próximos horarios" to ShareHelper.buildUpcomingMessage(all, st.use24h, st.zoneId)
            else -> "Horarios de hoy" to ShareHelper.buildListMessage("Todos los circuitos de hoy", all, st.use24h, st.zoneId)
        }
        ShareHelper.shareText(appContext, "Compartir $title", text)
    }

    fun shareSummaryImage() {
        val st = uiState.value
        ShareHelper.shareSummaryImage(appContext, "Resumen de circuitos", st.evaluations, st.use24h, st.zoneId)
    }

    companion object {
        internal fun buildPendingAppUpdate(prefs: UserPreferences): UpdateCheckResult.UpdateAvailable? {
            val hasNewAppVersion = AppUpdateService.isRemoteVersionNewer(
                remoteTag = prefs.latestKnownTag,
                releaseTitle = prefs.latestKnownTitle,
                releaseBody = prefs.latestKnownNotes,
                currentVersionName = BuildConfig.VERSION_NAME,
                currentVersionCode = BuildConfig.VERSION_CODE,
                remoteVersionCodeOverride = prefs.latestKnownVersionCode.takeIf { it > 0 }
            )
            return if (
                prefs.notifyAppUpdates &&
                hasNewAppVersion &&
                prefs.latestKnownTag.isNotBlank() &&
                prefs.lastDismissedUpdateTag != prefs.latestKnownTag
            ) {
                UpdateCheckResult.UpdateAvailable(
                    latestTag = prefs.latestKnownTag,
                    versionLabel = AppUpdateService.normalizeVersionLabel(prefs.latestKnownTag),
                    remoteVersionCode = prefs.latestKnownVersionCode,
                    releaseTitle = AppUpdateService.formatReleaseNotesForDisplay(prefs.latestKnownTitle)
                        .ifBlank { prefs.latestKnownTag },
                    releaseNotes = AppUpdateService.formatReleaseNotesForDisplay(prefs.latestKnownNotes),
                    publishedAt = prefs.latestKnownPublishedAt,
                    releasePageUrl = prefs.latestKnownReleasePageUrl.ifBlank { AppUpdateService.GITHUB_RELEASES_URL },
                    preferredApkUrl = prefs.latestKnownDownloadUrl.ifBlank {
                        prefs.latestKnownReleasePageUrl.ifBlank { AppUpdateService.GITHUB_RELEASES_URL }
                    },
                    preferredApkName = prefs.latestKnownApkName,
                    apkSizeBytes = 0L
                )
            } else {
                null
            }
        }

        internal fun resolveHighestPriorityBanner(
            prefs: UserPreferences,
            pendingUpdate: UpdateCheckResult.UpdateAvailable?,
            hiddenBannerIds: Set<String>
        ): HomeStatusBanner? {
            val candidates = mutableListOf<HomeStatusBanner>()
            if (prefs.lastSyncFailureEpochMillis > 0L) {
                candidates += HomeStatusBanner.Offline(id = "offline:${prefs.lastSyncFailureEpochMillis}")
            }
            if (prefs.pendingConfigChangeBannerVersion.isNotBlank()) {
                candidates += HomeStatusBanner.ConfigUpdated(
                    id = "config:${prefs.pendingConfigChangeBannerVersion}",
                    versionLabel = prefs.pendingConfigChangeBannerVersion
                )
            }
            if (prefs.pendingSolarBannerEpochMillis > 0L) {
                candidates += HomeStatusBanner.SolarUpdated(
                    id = "solar:${prefs.pendingSolarBannerEpochMillis}"
                )
            }
            if (pendingUpdate != null) {
                candidates += HomeStatusBanner.AppUpdateAvailable(
                    id = "update:${pendingUpdate.latestTag}",
                    versionTag = pendingUpdate.latestTag,
                    versionLabel = pendingUpdate.versionLabel
                )
            }

            return candidates
                .filterNot { it.id in hiddenBannerIds }
                .sortedWith(
                    compareByDescending<HomeStatusBanner> { it.type.priority }
                        .thenBy {
                            when (it) {
                                is HomeStatusBanner.Offline -> 0
                                is HomeStatusBanner.ConfigUpdated -> 1
                                is HomeStatusBanner.SolarUpdated -> 2
                                is HomeStatusBanner.AppUpdateAvailable -> 3
                            }
                        }
                )
                .firstOrNull()
        }

        internal fun formatCycleDurationBrief(minutes: Int): String {
            val safe = minutes.coerceAtLeast(1)
            val h = safe / 60
            val m = safe % 60
            return when {
                h > 0 && m > 0 -> "${h}h ${m}m"
                h > 0 -> "${h}h"
                else -> "${m}m"
            }
        }
    }

    class Factory(
        private val context: Context,
        private val repository: LuzIslaRepository,
        private val prefsRepo: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(context.applicationContext, repository, prefsRepo) as T
        }
    }
}
