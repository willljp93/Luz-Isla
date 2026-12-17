package com.example.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.engine.ScheduleEngine
import com.example.sync.HttpsSyncManager
import com.example.sync.SunriseSunsetService
import com.example.ui.components.AdaptiveScreenHeader
import com.example.ui.components.ConfigChangeSummarySheet
import com.example.ui.components.ExpressiveSnackbarHost
import com.example.ui.components.TimezonePickerDialog
import com.example.ui.theme.LocalBottomOverlayPadding
import com.example.ui.theme.LocalExpressiveMotionEnabled
import com.example.ui.theme.LuzIslaMotion
import kotlinx.coroutines.delay

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    initialDestination: SettingsDestination? = null,
    onConsumeInitialDestination: () -> Unit = {},
    onOpenConfigChangeSummary: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val snackbarHostState = remember { SnackbarHostState() }

    val p = state.prefs
    val activeZone = remember(p.useSystemTimezone, p.manualTimezoneId) {
        ScheduleEngine.effectiveZone(p.useSystemTimezone, p.manualTimezoneId)
    }
    var currentNowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(activeZone, p.use24HourFormat) {
        currentNowMillis = System.currentTimeMillis()
        while (true) {
            delay(5_000L)
            currentNowMillis = System.currentTimeMillis()
        }
    }

    // Hoisted form/dialog state so Hub <-> Detail navigation never loses typed input or scroll
    var syncUrlInput by remember(p.syncUrl) { mutableStateOf(p.syncUrl) }
    var isEditingCustomSyncUrl by remember(p.syncUrl) {
        val normalized = HttpsSyncManager.normalizeSyncUrl(p.syncUrl)
            .ifBlank { HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL }
        mutableStateOf(normalized != HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL)
    }
    var autoSyncEnabled by remember(p.autoSyncEnabled) { mutableStateOf(p.autoSyncEnabled) }
    var syncIntervalHours by remember(p.syncIntervalHours) { mutableIntStateOf(p.syncIntervalHours) }
    var includePersonalInExport by rememberSaveable { mutableStateOf(false) }
    var pasteCodeInput by rememberSaveable { mutableStateOf("") }
    var showTimezoneDialog by remember { mutableStateOf(false) }
    var showDayNightDialog by remember { mutableStateOf(false) }
    var selectedDestination by rememberSaveable { mutableStateOf<SettingsDestination?>(null) }

    LaunchedEffect(initialDestination) {
        if (initialDestination != null) {
            selectedDestination = initialDestination
            onConsumeInitialDestination()
        }
    }

    BackHandler(enabled = selectedDestination != null) {
        selectedDestination = null
    }

    val bottomOverlayPadding = LocalBottomOverlayPadding.current
    val hubScrollState = rememberLazyListState()
    val detailScrollStates = SettingsDestination.entries.associateWith { rememberLazyListState() }

    val openJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.inspectJsonUri(uri)
    }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.writeExportJsonToUri(uri)
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            ExpressiveSnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = bottomOverlayPadding)
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val motionEnabled = LocalExpressiveMotionEnabled.current
            AnimatedContent(
                targetState = selectedDestination,
                transitionSpec = {
                    val forward = targetState != null && initialState == null
                    if (forward) {
                        (slideInHorizontally(
                            LuzIslaMotion.spatialSpring(motionEnabled, visibilityThreshold = IntOffset.VisibilityThreshold)
                        ) { it / 6 } + fadeIn(LuzIslaMotion.effectTween(motionEnabled, 200)))
                            .togetherWith(
                                slideOutHorizontally(
                                    LuzIslaMotion.snappySpring(motionEnabled, visibilityThreshold = IntOffset.VisibilityThreshold)
                                ) { -it / 8 } + fadeOut(LuzIslaMotion.effectTween(motionEnabled, 150))
                            )
                    } else if (targetState == null && initialState != null) {
                        (slideInHorizontally(
                            LuzIslaMotion.spatialSpring(motionEnabled, visibilityThreshold = IntOffset.VisibilityThreshold)
                        ) { -it / 6 } + fadeIn(LuzIslaMotion.effectTween(motionEnabled, 200)))
                            .togetherWith(
                                slideOutHorizontally(
                                    LuzIslaMotion.snappySpring(motionEnabled, visibilityThreshold = IntOffset.VisibilityThreshold)
                                ) { it / 8 } + fadeOut(LuzIslaMotion.effectTween(motionEnabled, 150))
                            )
                    } else {
                        fadeIn(LuzIslaMotion.effectTween(motionEnabled, 180)) togetherWith
                            fadeOut(LuzIslaMotion.effectTween(motionEnabled, 150))
                    }
                },
                label = "settings_hub_detail_transition",
                modifier = Modifier.fillMaxSize()
            ) { activeDest ->
                if (activeDest == null) {
                    SettingsHubContent(
                        state = state,
                        activeZone = activeZone,
                        currentNowMillis = currentNowMillis,
                        listState = hubScrollState,
                        bottomOverlayPadding = bottomOverlayPadding,
                        onNavigate = { selectedDestination = it }
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            state = detailScrollStates.getValue(activeDest),
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 760.dp)
                                .testTag("settings_detail_list"),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                top = 12.dp,
                                end = 16.dp,
                                bottom = 24.dp + bottomOverlayPadding
                            ),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            item(key = "detail_header_${activeDest.name}") {
                                AdaptiveScreenHeader(
                                    title = activeDest.title,
                                    subtitle = activeDest.subtitle,
                                    onNavigateBack = { selectedDestination = null }
                                )
                            }

                            when (activeDest) {
                                SettingsDestination.APPEARANCE -> {
                                    appearanceDetailItems(
                                        state = state,
                                        onSetThemeMode = viewModel::setThemeMode,
                                        onSetDynamicColor = viewModel::setDynamicColor,
                                        onSetLiteMode = viewModel::setLiteMode,
                                        onSetEnableElectricAnimations = viewModel::setEnableElectricAnimations,
                                        onSetBottomBarBehavior = viewModel::setBottomBarBehavior,
                                        onSetCenterTimelineOnNow = viewModel::setCenterTimelineOnNow,
                                        onSetTimelineHourStepHours = viewModel::setTimelineHourStepHours,
                                        onSetShowProgrammingInfoDefault = viewModel::setShowProgrammingCategoryInfoByDefault,
                                        onSetWidgetCardStyle = viewModel::setWidgetCardStyle,
                                        onSetDynamicLauncherIcon = viewModel::setDynamicLauncherIconEnabled,
                                        onReplayOnboarding = viewModel::replayOnboarding
                                    )
                                }

                                SettingsDestination.TIMEZONE_FORMAT -> {
                                    timezoneAndFormatDetailItems(
                                        prefs = p,
                                        activeZone = activeZone,
                                        currentNowMillis = currentNowMillis,
                                        onSetTimezonePreference = viewModel::setTimezonePreference,
                                        onOpenTimezoneDialog = { showTimezoneDialog = true },
                                        onSetUse24HourFormat = viewModel::setUse24HourFormat,
                                        onSetCalendarWeekStart = viewModel::setCalendarWeekStart
                                    )
                                }

                                SettingsDestination.DATA_SYNC -> {
                                    dataSyncDetailItems(
                                        state = state,
                                        activeZone = activeZone,
                                        syncUrlInput = syncUrlInput,
                                        isEditingCustomUrl = isEditingCustomSyncUrl,
                                        onSyncUrlChange = { syncUrlInput = it },
                                        onOpenCustomUrlEditor = {
                                            val normalizedDraft = HttpsSyncManager.normalizeSyncUrl(syncUrlInput)
                                                .ifBlank { HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL }
                                            if (normalizedDraft == HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL) {
                                                syncUrlInput = ""
                                            }
                                            isEditingCustomSyncUrl = true
                                        },
                                        onResetDefaultSyncUrl = {
                                            syncUrlInput = HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL
                                            isEditingCustomSyncUrl = false
                                            viewModel.resetSyncUrlToDefault(autoSyncEnabled, syncIntervalHours)
                                        },
                                        autoSyncEnabled = autoSyncEnabled,
                                        onAutoSyncChange = {
                                            autoSyncEnabled = it
                                            val effectiveDraft = if (isEditingCustomSyncUrl) {
                                                syncUrlInput
                                            } else {
                                                HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL
                                            }
                                            viewModel.saveSyncSettings(effectiveDraft, it, syncIntervalHours)
                                        },
                                        syncIntervalHours = syncIntervalHours,
                                        onSyncIntervalChange = { hrs ->
                                            syncIntervalHours = hrs
                                            val effectiveDraft = if (isEditingCustomSyncUrl) {
                                                syncUrlInput
                                            } else {
                                                HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL
                                            }
                                            viewModel.saveSyncSettings(effectiveDraft, autoSyncEnabled, hrs)
                                        },
                                        onReplaceNamesAndDescriptionsChange = viewModel::setReplaceCustomNamesAndDescriptionsOnSync,
                                        onSaveSyncSettings = {
                                            val normalizedDraft = HttpsSyncManager.normalizeSyncUrl(syncUrlInput)
                                                .ifBlank { HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL }
                                            if (normalizedDraft == HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL) {
                                                syncUrlInput = HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL
                                                isEditingCustomSyncUrl = false
                                            }
                                            viewModel.saveSyncSettings(syncUrlInput, autoSyncEnabled, syncIntervalHours)
                                        },
                                        onTriggerManualSync = {
                                            val effectiveDraft = if (isEditingCustomSyncUrl) {
                                                syncUrlInput
                                            } else {
                                                HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL
                                            }
                                            val normalizedDraft = HttpsSyncManager.normalizeSyncUrl(effectiveDraft)
                                                .ifBlank { HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL }
                                            if (normalizedDraft == HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL) {
                                                syncUrlInput = HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL
                                                isEditingCustomSyncUrl = false
                                            }
                                            viewModel.triggerManualSync(effectiveDraft)
                                        },
                                        onSetAutoSolarSync = viewModel::setDayNightAutoMode,
                                        onOpenDayNightDialog = { showDayNightDialog = true },
                                        onSyncSolarNow = viewModel::syncSolarTimesNow,
                                        onOpenSolarAttribution = {
                                            runCatching { uriHandler.openUri(SunriseSunsetService.ATTRIBUTION_URL) }
                                        },
                                        onOpenLastConfigChanges = {
                                            if (onOpenConfigChangeSummary != null) {
                                                onOpenConfigChangeSummary()
                                            } else {
                                                viewModel.openConfigChangeSummary()
                                            }
                                        }
                                    )
                                }

                                SettingsDestination.IMPORT_EXPORT -> {
                                    importExportDetailItems(
                                        state = state,
                                        includePersonalInExport = includePersonalInExport,
                                        onIncludePersonalChange = { includePersonalInExport = it },
                                        pasteCodeInput = pasteCodeInput,
                                        onPasteCodeChange = { pasteCodeInput = it },
                                        onGenerateExport = { viewModel.generateExport(includePersonalInExport) },
                                        onInspectCode = { viewModel.inspectAlphanumericCode(pasteCodeInput) },
                                        onOpenJsonImport = {
                                            openJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                        },
                                        onRestoreBackup = viewModel::restoreLatestBackup
                                    )
                                }

                                SettingsDestination.NOTIFICATIONS -> {
                                    notificationsDetailItems(
                                        state = state,
                                        context = context,
                                        notifPermLauncher = notifPermLauncher,
                                        onUpdateNotificationPrefs = viewModel::updateNotificationPrefs,
                                        onSetNotifyAppUpdates = viewModel::setNotifyAppUpdates,
                                        onSetBannerAutoDismissSeconds = viewModel::setHomeBannerAutoDismissSeconds
                                    )
                                }

                                SettingsDestination.UPDATES -> {
                                    updatesDetailItems(
                                        state = state,
                                        activeZone = activeZone,
                                        onSetUpdateCheckInterval = viewModel::setUpdateCheckIntervalHours,
                                        onCheckUpdatesNow = viewModel::checkAppUpdatesNow,
                                        onSetDirectUpdateDownload = viewModel::setDirectUpdateDownloadEnabled,
                                        onDownloadApkDirect = viewModel::downloadUpdateApkDirect,
                                        onOpenExternalUrl = viewModel::openExternalUrl
                                    )
                                }

                                SettingsDestination.ABOUT -> {
                                    aboutDetailItems(
                                        state = state,
                                        activeZone = activeZone,
                                        onRefreshChangelog = viewModel::refreshChangelog,
                                        onOpenExternalUrl = viewModel::openExternalUrl
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    state.exportBundle?.let { bundle ->
        ExportConfigDialog(
            bundle = bundle,
            use24h = p.use24HourFormat,
            zoneId = activeZone,
            onCopyCode = { clipboard.setText(AnnotatedString(it)) },
            onShareCode = viewModel::shareTextCode,
            onSaveJson = { suggestedName -> saveJsonLauncher.launch(suggestedName) },
            onDismiss = viewModel::dismissExportBundle
        )
    }

    state.pendingModifiedImportWarning?.let { warning ->
        ModifiedJsonWarningDialog(
            warning = warning,
            onContinueAnyway = viewModel::confirmInspectModifiedJson,
            onCancel = viewModel::dismissModifiedJsonWarning
        )
    }

    state.pendingImport?.let { review ->
        ImportReviewDialog(
            review = review,
            use24h = p.use24HourFormat,
            zoneId = activeZone,
            onConfirm = { mode, includePersonal, replaceNames ->
                viewModel.confirmPendingImport(mode, includePersonal, replaceNames)
                pasteCodeInput = ""
            },
            onDismiss = viewModel::dismissPendingImport
        )
    }

    if (showTimezoneDialog) {
        TimezonePickerDialog(
            currentZoneId = p.manualTimezoneId,
            use24h = p.use24HourFormat,
            isUsingSystemTimezone = p.useSystemTimezone,
            onUseSystemTimezone = {
                viewModel.setTimezonePreference(useSystem = true, manualTimezoneId = p.manualTimezoneId)
                showTimezoneDialog = false
            },
            onSelect = { zoneIdStr ->
                viewModel.setTimezonePreference(useSystem = false, manualTimezoneId = zoneIdStr)
                showTimezoneDialog = false
            },
            onDismiss = { showTimezoneDialog = false }
        )
    }

    if (showDayNightDialog) {
        DayNightTimeDialog(
            isAutoMode = p.autoSolarSyncEnabled,
            isSyncing = state.isSolarSyncing,
            statusMessage = p.solarLastStatus,
            cachedDate = p.solarCachedDate,
            initialSunriseMinutes = p.sunriseMinutes,
            initialSunsetMinutes = p.sunsetMinutes,
            use24h = p.use24HourFormat,
            onSyncNow = viewModel::syncSolarTimesNow,
            onSelectAuto = {
                viewModel.setDayNightAutoMode(true)
                showDayNightDialog = false
            },
            onSaveManual = { sunrise, sunset ->
                viewModel.setDayNightTimes(sunrise, sunset)
                showDayNightDialog = false
            },
            onDismiss = { showDayNightDialog = false }
        )
    }

    state.pendingUpdateAvailable?.let { updateResult ->
        UpdateFoundDialog(
            update = updateResult,
            directDownloadEnabled = p.directUpdateDownloadEnabled,
            onToggleDirectDownload = viewModel::setDirectUpdateDownloadEnabled,
            onDownloadDirect = viewModel::downloadUpdateApkDirect,
            onOpenWeb = viewModel::openExternalUrl,
            onDismiss = viewModel::dismissPendingUpdateDialog
        )
    }

    if (onOpenConfigChangeSummary == null && state.isConfigChangeSummaryOpen) {
        state.latestConfigChangeSummary?.let { summary ->
            ConfigChangeSummarySheet(
                summary = summary,
                use24h = p.use24HourFormat,
                zoneId = activeZone,
                onDismiss = viewModel::closeConfigChangeSummary
            )
        }
    }
}
