package com.example.ui.screens.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LuzIslaRepository
import com.example.domain.engine.ScheduleEngine
import com.example.domain.model.CircuitStatusEvaluation
import com.example.domain.model.ScheduleSnapshot
import com.example.domain.model.ScheduledState
import com.example.domain.model.ThemeMode
import com.example.BuildConfig
import com.example.notifications.ScheduleNotificationManager
import com.example.sync.AppUpdateService
import com.example.sync.ShareHelper
import com.example.sync.SunriseSunsetService
import com.example.sync.UnifiedSyncCoordinator
import com.example.sync.UpdateCheckResult
import com.example.widget.LauncherIconManager
import com.example.widget.WidgetUpdateHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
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

data class HomeUiState(
    val isLoading: Boolean = true,
    val nowMillis: Long = System.currentTimeMillis(),
    val lastUpdateMillis: Long = 0L,
    val searchQuery: String = "",
    val selectedFilter: HomeFilter = HomeFilter.ALL,
    val compactMode: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val use24h: Boolean = false,
    val zoneId: ZoneId = ScheduleEngine.HAVANA_ZONE,
    val sunriseMinutes: Int = 6 * 60 + 30,
    val sunsetMinutes: Int = 18 * 60 + 30,
    val isDaytime: Boolean = true,
    val enableElectricAnimations: Boolean = true,
    val dynamicLauncherIconEnabled: Boolean = false,
    val centerTimelineOnNow: Boolean = false,
    val primaryHomeState: ScheduledState? = null,
    val primaryHomeEvaluation: CircuitStatusEvaluation? = null,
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
    val selectedDetailCode: String? = null
) {
    val selectedEvaluation: CircuitStatusEvaluation?
        get() = selectedDetailCode?.let { code ->
            evaluations.firstOrNull { it.circuit.code.equals(code, ignoreCase = true) }
                ?: primaryHomeEvaluation?.takeIf { it.circuit.code.equals(code, ignoreCase = true) }
        }
}

class HomeViewModel(
    private val appContext: Context,
    private val repository: LuzIslaRepository,
    private val prefsRepo: UserPreferencesRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(HomeFilter.ALL)
    private val selectedDetailCode = MutableStateFlow<String?>(null)
    private var lastSyncedIconState: Pair<Boolean, ScheduledState?>? = null

    private val tickerFlow = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1000L)
        }
    }

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            ScheduleNotificationManager.rescheduleUpcomingNotifications(appContext)
            WidgetUpdateHelper.refreshAllWidgets(appContext)
            val prefs = prefsRepo.getSnapshot()
            val zoneId = ScheduleEngine.effectiveZone(prefs.useSystemTimezone, prefs.manualTimezoneId)
            if (prefs.checkAllOnAppOpen) {
                UnifiedSyncCoordinator(appContext, repository, prefsRepo)
                    .runChecks(zoneId = zoneId, isManualTrigger = false)
            } else {
                SunriseSunsetService(prefsRepo).syncIfNeeded(zoneId)
                val update = AppUpdateService(prefsRepo).checkForUpdates(force = false)
                AppUpdateService.notifyIfNewVersionFound(appContext, prefsRepo, update)
            }
        }
    }

    val uiState: StateFlow<HomeUiState> = combine(
        tickerFlow,
        repository.snapshotFlow,
        prefsRepo.preferencesFlow,
        searchQuery,
        selectedFilter,
        selectedDetailCode
    ) { values ->
        val nowMillis = values[0] as Long
        val snapshot = values[1] as ScheduleSnapshot
        val prefs = values[2] as UserPreferences
        val query = values[3] as String
        val filter = values[4] as HomeFilter
        val detailCode = values[5] as String?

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
        val lowerSync = rawSyncMsg.lowercase()
        val isSyncProblem = lowerSync.contains("error") ||
            lowerSync.contains("fall") ||
            lowerSync.contains("rechaz") ||
            lowerSync.contains("sin conexión") ||
            lowerSync.contains("sin internet") ||
            lowerSync.contains("no se pudo") ||
            lowerSync.contains("inválid") ||
            lowerSync.contains("tiempo de espera")

        val hasNewAppVersion = AppUpdateService.isRemoteVersionNewer(
            remoteTag = prefs.latestKnownTag,
            releaseTitle = prefs.latestKnownTitle,
            releaseBody = prefs.latestKnownNotes,
            currentVersionName = BuildConfig.VERSION_NAME,
            currentVersionCode = BuildConfig.VERSION_CODE,
            remoteVersionCodeOverride = prefs.latestKnownVersionCode.takeIf { it > 0 }
        )
        val pendingUpdateAlert = if (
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

        HomeUiState(
            isLoading = false,
            nowMillis = nowMillis,
            lastUpdateMillis = prefs.lastForecastUpdateEpochMillis,
            searchQuery = query,
            selectedFilter = effectiveFilter,
            compactMode = prefs.compactHomeCards,
            themeMode = prefs.themeMode,
            use24h = prefs.use24HourFormat,
            zoneId = zoneId,
            sunriseMinutes = prefs.sunriseMinutes,
            sunsetMinutes = prefs.sunsetMinutes,
            isDaytime = isDay,
            enableElectricAnimations = prefs.enableElectricAnimations,
            dynamicLauncherIconEnabled = prefs.dynamicLauncherIconEnabled,
            centerTimelineOnNow = prefs.centerTimelineOnNow,
            primaryHomeState = primaryState,
            primaryHomeEvaluation = primaryHomeEval,
            snapshot = snapshot,
            evaluations = filtered,
            totalActiveCount = activeEvaluations.size,
            totalFavoritesCount = favoritesCount,
            totalServiceCount = serviceCount,
            totalOutageCount = outageCount,
            totalUnknownCount = unknownCount,
            syncStatusMessage = rawSyncMsg,
            hasSyncError = isSyncProblem,
            availableAppUpdate = pendingUpdateAlert,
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

    fun toggleCompactMode() {
        viewModelScope.launch {
            prefsRepo.setCompactHomeCards(!uiState.value.compactMode)
        }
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
            prefsRepo.dismissUpdateAlertTag(tag)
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
