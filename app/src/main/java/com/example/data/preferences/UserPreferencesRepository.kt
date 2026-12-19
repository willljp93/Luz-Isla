package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.engine.CalendarWeekStart
import com.example.domain.model.BottomBarBehavior
import com.example.domain.model.HomeViewMode
import com.example.domain.model.ThemeMode
import com.example.domain.model.WidgetBackdrop
import com.example.domain.model.WidgetCardStyle
import com.example.domain.model.WidgetContentOptions
import com.example.domain.model.WidgetInstanceConfig
import com.example.domain.model.WidgetTheme
import com.example.domain.version.AppVersionConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "luz_isla_prefs")

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val compactHomeCards: Boolean = false,
    val homeViewMode: HomeViewMode = HomeViewMode.WIDE,
    val useSystemTimezone: Boolean = true,
    val manualTimezoneId: String = "America/Havana",
    val use24HourFormat: Boolean = true,
    val sunriseMinutes: Int = 6 * 60 + 30,
    val sunsetMinutes: Int = 18 * 60 + 30,
    val autoSolarSyncEnabled: Boolean = true,
    val solarCachedDate: String = "",
    val solarCachedLat: String = "21.8867",
    val solarCachedLng: String = "-82.8056",
    val solarCachedZoneId: String = "",
    val solarCachedSunriseMinutes: Int = 6 * 60 + 30,
    val solarCachedSunsetMinutes: Int = 18 * 60 + 30,
    val solarCachedRawJson: String = "",
    val solarLastSyncEpochMillis: Long = 0L,
    val solarLastStatus: String = "Valores locales predeterminados (Nueva Gerona)",
    val enableElectricAnimations: Boolean = true,
    val dynamicLauncherIconEnabled: Boolean = false,
    val bottomBarBehavior: BottomBarBehavior = BottomBarBehavior.AUTO,
    val centerTimelineOnNow: Boolean = false,
    val timelineHourStepHours: Int = 4,
    val showProgrammingCategoryInfoByDefault: Boolean = false,
    val onlyCurrentProgramming: Boolean = false,
    val activeConfigVersion: Int = AppVersionConfig.APP_VERSION_CODE,
    val activeConfigVersionName: String = AppVersionConfig.APP_VERSION_NAME,
    val activeConfigTimestampMillis: Long = 0L,
    val activeConfigSource: String = "Configuración local inicial",
    val lastExportIsoDate: String = "",
    val lastExportDayBuild: Int = 0,
    val syncUrl: String = com.example.sync.HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL,
    val autoSyncEnabled: Boolean = true,
    val syncIntervalHours: Int = UserPreferencesRepository.DEFAULT_SYNC_INTERVAL_HOURS,
    val prefsMigrationVersion: Int = UserPreferencesRepository.CURRENT_PREFS_MIGRATION_VERSION,
    val lastSyncEpochMillis: Long = 0L,
    val lastForecastUpdateEpochMillis: Long = 0L,
    val lastRemoteConfigVersion: Int = 0,
    val lastRemoteConfigVersionName: String = "",
    val lastRemoteJsonHash: String = "",
    val lastSyncStatus: String = "Sincronización GitHub lista",
    val lastSyncFailureEpochMillis: Long = 0L,
    val replaceCustomNamesAndDescriptionsOnSync: Boolean = false,
    val notifyServiceStart: Boolean = true,
    val notifyServiceEnd: Boolean = true,
    val notifyNextRestore: Boolean = false,
    val notifyNewForecast: Boolean = true,
    val notifyLeadMinutes: Int = 15,
    val notifyFavoritesOnly: Boolean = true,
    val notifyAppUpdates: Boolean = true,
    val lastUpdateCheckEpochMillis: Long = 0L,
    val latestKnownTag: String = "",
    val latestKnownTitle: String = "",
    val latestKnownNotes: String = "",
    val latestKnownDownloadUrl: String = "",
    val latestKnownReleasePageUrl: String = "",
    val latestKnownApkName: String = "",
    val latestKnownVersionCode: Int = 0,
    val latestKnownPublishedAt: String = "",
    val latestKnownStatus: String = "Sin comprobar actualizaciones",
    val updateCheckIntervalHours: Int = 12,
    val directUpdateDownloadEnabled: Boolean = true,
    val lastNotifiedUpdateTag: String = "",
    val lastDismissedUpdateTag: String = "",
    val homeBannerAutoDismissSeconds: Int = UserPreferencesRepository.DEFAULT_BANNER_AUTO_DISMISS_SECONDS,
    val lastConfigChangeSummaryJson: String = "",
    val lastNotifiedForecastVersion: String = "",
    val pendingConfigChangeBannerVersion: String = "",
    val pendingSolarBannerEpochMillis: Long = 0L,
    val pendingRetrySources: Set<String> = emptySet(),
    val widgetCircuitMap: Map<Int, String> = emptyMap(),
    val widgetTheme: WidgetTheme = WidgetTheme.SYSTEM,
    val widgetBackdrop: WidgetBackdrop = WidgetBackdrop.SOLID,
    val widgetDefaultContent: WidgetContentOptions = WidgetContentOptions(),
    val widgetConfigMap: Map<Int, WidgetInstanceConfig> = emptyMap(),
    val widgetCardStyle: WidgetCardStyle = WidgetCardStyle.SYSTEM,
    val widgetStyleMap: Map<Int, WidgetCardStyle> = emptyMap(),
    val cachedLiteChangelogMarkdown: String = "",
    val lastLiteChangelogSyncEpochMillis: Long = 0L,
    val circuitSortModeKey: String = "CODE",
    val calendarWeekStart: CalendarWeekStart = CalendarWeekStart.AUTOMATIC,
    val liteMode: Boolean = false
) {
    fun effectiveWidgetConfig(appWidgetId: Int): WidgetInstanceConfig {
        widgetConfigMap[appWidgetId]?.let { return it }
        widgetStyleMap[appWidgetId]?.let { legacyStyle ->
            val (legacyTheme, legacyBackdrop) = legacyStyle.toThemeAndBackdrop()
            return WidgetInstanceConfig(
                theme = legacyTheme,
                backdrop = legacyBackdrop,
                content = widgetDefaultContent
            )
        }
        return WidgetInstanceConfig(
            theme = widgetTheme,
            backdrop = widgetBackdrop,
            content = widgetDefaultContent
        )
    }
}

class UserPreferencesRepository(private val dataStore: DataStore<Preferences>) {
    constructor(context: Context) : this(context.dataStore)

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val COMPACT_HOME_CARDS = booleanPreferencesKey("compact_home_cards")
        val HOME_VIEW_MODE = stringPreferencesKey("home_view_mode")
        val USE_SYSTEM_TIMEZONE = booleanPreferencesKey("use_system_timezone")
        val MANUAL_TIMEZONE_ID = stringPreferencesKey("manual_timezone_id")
        val USE_24_HOUR_FORMAT = booleanPreferencesKey("use_24_hour_format")
        val SUNRISE_MINUTES = intPreferencesKey("sunrise_minutes")
        val SUNSET_MINUTES = intPreferencesKey("sunset_minutes")
        val AUTO_SOLAR_SYNC_ENABLED = booleanPreferencesKey("auto_solar_sync_enabled")
        val SOLAR_CACHED_DATE = stringPreferencesKey("solar_cached_date")
        val SOLAR_CACHED_LAT = stringPreferencesKey("solar_cached_lat")
        val SOLAR_CACHED_LNG = stringPreferencesKey("solar_cached_lng")
        val SOLAR_CACHED_ZONE_ID = stringPreferencesKey("solar_cached_zone_id")
        val SOLAR_CACHED_SUNRISE_MINUTES = intPreferencesKey("solar_cached_sunrise_minutes")
        val SOLAR_CACHED_SUNSET_MINUTES = intPreferencesKey("solar_cached_sunset_minutes")
        val SOLAR_CACHED_RAW_JSON = stringPreferencesKey("solar_cached_raw_json")
        val SOLAR_LAST_SYNC_MILLIS = longPreferencesKey("solar_last_sync_millis")
        val SOLAR_LAST_STATUS = stringPreferencesKey("solar_last_status")
        val ENABLE_ELECTRIC_ANIMATIONS = booleanPreferencesKey("enable_electric_animations")
        val DYNAMIC_LAUNCHER_ICON = booleanPreferencesKey("dynamic_launcher_icon")
        val BOTTOM_BAR_BEHAVIOR = stringPreferencesKey("bottom_bar_behavior")
        val CENTER_TIMELINE_ON_NOW = booleanPreferencesKey("center_timeline_on_now")
        val TIMELINE_HOUR_STEP_HOURS = intPreferencesKey("timeline_hour_step_hours")
        val SHOW_PROGRAMMING_INFO_DEFAULT = booleanPreferencesKey("show_programming_info_default")
        val ONLY_CURRENT_PROGRAMMING = booleanPreferencesKey("only_current_programming")
        val ACTIVE_CONFIG_VERSION = intPreferencesKey("active_config_version")
        val ACTIVE_CONFIG_VERSION_NAME = stringPreferencesKey("active_config_version_name")
        val ACTIVE_CONFIG_TIMESTAMP = longPreferencesKey("active_config_timestamp")
        val ACTIVE_CONFIG_SOURCE = stringPreferencesKey("active_config_source")
        val LAST_EXPORT_ISO_DATE = stringPreferencesKey("last_export_iso_date")
        val LAST_EXPORT_DAY_BUILD = intPreferencesKey("last_export_day_build")
        val SYNC_URL = stringPreferencesKey("sync_url")
        val AUTO_SYNC_ENABLED = booleanPreferencesKey("auto_sync_enabled")
        val SYNC_INTERVAL_HOURS = intPreferencesKey("sync_interval_hours")
        val PREFS_MIGRATION_VERSION = intPreferencesKey("prefs_migration_version")
        val LAST_SYNC_MILLIS = longPreferencesKey("last_sync_millis")
        val LAST_FORECAST_UPDATE_MILLIS = longPreferencesKey("last_forecast_update_millis")
        val LAST_REMOTE_VERSION = intPreferencesKey("last_remote_version")
        val LAST_REMOTE_VERSION_NAME = stringPreferencesKey("last_remote_version_name")
        val LAST_REMOTE_JSON_HASH = stringPreferencesKey("last_remote_json_hash")
        val LAST_SYNC_STATUS = stringPreferencesKey("last_sync_status")
        val LAST_SYNC_FAILURE_MILLIS = longPreferencesKey("last_sync_failure_millis")
        val REPLACE_CUSTOM_NAMES_DESCRIPTIONS_ON_SYNC = booleanPreferencesKey("replace_custom_names_descriptions_on_sync")
        val NOTIFY_SERVICE_START = booleanPreferencesKey("notify_service_start")
        val NOTIFY_SERVICE_END = booleanPreferencesKey("notify_service_end")
        val NOTIFY_NEXT_RESTORE = booleanPreferencesKey("notify_next_restore")
        val NOTIFY_NEW_FORECAST = booleanPreferencesKey("notify_new_forecast")
        val NOTIFY_LEAD_MINUTES = intPreferencesKey("notify_lead_minutes")
        val NOTIFY_FAVORITES_ONLY = booleanPreferencesKey("notify_favorites_only")
        val NOTIFY_APP_UPDATES = booleanPreferencesKey("notify_app_updates")
        val LAST_UPDATE_CHECK_MILLIS = longPreferencesKey("last_update_check_millis")
        val LATEST_KNOWN_TAG = stringPreferencesKey("latest_known_tag")
        val LATEST_KNOWN_TITLE = stringPreferencesKey("latest_known_title")
        val LATEST_KNOWN_NOTES = stringPreferencesKey("latest_known_notes")
        val LATEST_KNOWN_DOWNLOAD_URL = stringPreferencesKey("latest_known_download_url")
        val LATEST_KNOWN_RELEASE_PAGE_URL = stringPreferencesKey("latest_known_release_page_url")
        val LATEST_KNOWN_APK_NAME = stringPreferencesKey("latest_known_apk_name")
        val LATEST_KNOWN_VERSION_CODE = intPreferencesKey("latest_known_version_code")
        val LATEST_KNOWN_PUBLISHED_AT = stringPreferencesKey("latest_known_published_at")
        val LATEST_KNOWN_STATUS = stringPreferencesKey("latest_known_status")
        val UPDATE_CHECK_INTERVAL_HOURS = intPreferencesKey("update_check_interval_hours")
        val DIRECT_UPDATE_DOWNLOAD_ENABLED = booleanPreferencesKey("direct_update_download_enabled")
        val LAST_NOTIFIED_UPDATE_TAG = stringPreferencesKey("last_notified_update_tag")
        val LAST_DISMISSED_UPDATE_TAG = stringPreferencesKey("last_dismissed_update_tag")
        val HOME_BANNER_AUTO_DISMISS_SECONDS = intPreferencesKey("home_banner_auto_dismiss_seconds")
        val LAST_CONFIG_CHANGE_SUMMARY_JSON = stringPreferencesKey("last_config_change_summary_json")
        val LAST_NOTIFIED_FORECAST_VERSION = stringPreferencesKey("last_notified_forecast_version")
        val PENDING_CONFIG_CHANGE_BANNER_VERSION = stringPreferencesKey("pending_config_change_banner_version")
        val PENDING_SOLAR_BANNER_MILLIS = longPreferencesKey("pending_solar_banner_millis")
        val PENDING_RETRY_SOURCES = stringPreferencesKey("pending_retry_sources")
        val WIDGET_CIRCUIT_MAP = stringPreferencesKey("widget_circuit_map")
        val WIDGET_CARD_STYLE = stringPreferencesKey("widget_card_style")
        val WIDGET_STYLE_MAP = stringPreferencesKey("widget_style_map")
        val WIDGET_THEME = stringPreferencesKey("widget_theme")
        val WIDGET_BACKDROP = stringPreferencesKey("widget_backdrop")
        val WIDGET_DEFAULT_CONTENT = stringPreferencesKey("widget_default_content")
        val WIDGET_CONFIG_MAP = stringPreferencesKey("widget_config_map")
        val CACHED_LITE_CHANGELOG_MARKDOWN = stringPreferencesKey("cached_lite_changelog_markdown")
        val LAST_LITE_CHANGELOG_SYNC_MILLIS = longPreferencesKey("last_lite_changelog_sync_millis")
        val CIRCUIT_SORT_MODE = stringPreferencesKey("circuit_sort_mode")
        val CALENDAR_WEEK_START = stringPreferencesKey("calendar_week_start")
        val LITE_MODE = booleanPreferencesKey("lite_mode")
    }

    private val json = Json { ignoreUnknownKeys = true }

    val preferencesFlow: Flow<UserPreferences> = dataStore.data.map { prefs ->
        val widgetMapRaw = prefs[Keys.WIDGET_CIRCUIT_MAP].orEmpty()
        val parsedWidgetMap = if (widgetMapRaw.isNotBlank()) {
            runCatching { json.decodeFromString<Map<Int, String>>(widgetMapRaw) }.getOrDefault(emptyMap())
        } else {
            emptyMap()
        }
        val widgetStyleRaw = prefs[Keys.WIDGET_STYLE_MAP].orEmpty()
        val parsedWidgetStyleMap = if (widgetStyleRaw.isNotBlank()) {
            runCatching { json.decodeFromString<Map<Int, String>>(widgetStyleRaw) }
                .getOrDefault(emptyMap())
                .mapNotNull { (id, name) ->
                    runCatching { id to WidgetCardStyle.valueOf(name) }.getOrNull()
                }
                .toMap()
        } else {
            emptyMap()
        }
        val parsedGlobalWidgetStyle = runCatching {
            WidgetCardStyle.valueOf(prefs[Keys.WIDGET_CARD_STYLE] ?: WidgetCardStyle.SYSTEM.name)
        }.getOrDefault(WidgetCardStyle.SYSTEM)
        val (legacyGlobalTheme, legacyGlobalBackdrop) = parsedGlobalWidgetStyle.toThemeAndBackdrop()
        val parsedWidgetTheme = prefs[Keys.WIDGET_THEME]?.let { raw ->
            runCatching { WidgetTheme.valueOf(raw) }.getOrNull()
        } ?: legacyGlobalTheme
        val parsedWidgetBackdrop = prefs[Keys.WIDGET_BACKDROP]?.let { raw ->
            runCatching { WidgetBackdrop.valueOf(raw) }.getOrNull()
        } ?: legacyGlobalBackdrop
        val parsedWidgetDefaultContent = prefs[Keys.WIDGET_DEFAULT_CONTENT]?.takeIf { it.isNotBlank() }?.let { raw ->
            runCatching { json.decodeFromString<WidgetContentOptions>(raw) }.getOrNull()
        } ?: WidgetContentOptions()

        val parsedWidgetConfigMap: Map<Int, WidgetInstanceConfig> = run {
            val rawConfig = prefs[Keys.WIDGET_CONFIG_MAP].orEmpty()
            val explicitConfigs = if (rawConfig.isNotBlank()) {
                runCatching { json.decodeFromString<Map<Int, WidgetInstanceConfig>>(rawConfig) }
                    .getOrDefault(emptyMap())
            } else {
                emptyMap()
            }
            if (parsedWidgetStyleMap.isEmpty()) {
                explicitConfigs
            } else {
                val merged = explicitConfigs.toMutableMap()
                parsedWidgetStyleMap.forEach { (id, legacyStyle) ->
                    if (!merged.containsKey(id)) {
                        val (t, b) = legacyStyle.toThemeAndBackdrop()
                        merged[id] = WidgetInstanceConfig(
                            theme = t,
                            backdrop = b,
                            content = parsedWidgetDefaultContent
                        )
                    }
                }
                merged
            }
        }
        val activeNum = prefs[Keys.ACTIVE_CONFIG_VERSION] ?: AppVersionConfig.APP_VERSION_CODE
        val activeTs = prefs[Keys.ACTIVE_CONFIG_TIMESTAMP] ?: 0L
        val activeName = AppVersionConfig.formatConfigVersionDisplay(
            numericVersion = activeNum,
            versionName = prefs[Keys.ACTIVE_CONFIG_VERSION_NAME].orEmpty(),
            fallbackTimestampMillis = activeTs
        )
        val parsedWeekStart = runCatching {
            CalendarWeekStart.valueOf(prefs[Keys.CALENDAR_WEEK_START] ?: CalendarWeekStart.AUTOMATIC.name)
        }.getOrDefault(CalendarWeekStart.AUTOMATIC)

        val parsedMigrationVersion = prefs[Keys.PREFS_MIGRATION_VERSION] ?: 0
        val rawSyncInterval = prefs[Keys.SYNC_INTERVAL_HOURS]
        val resolvedSyncInterval = if (parsedMigrationVersion < CURRENT_PREFS_MIGRATION_VERSION) {
            if (rawSyncInterval == null || rawSyncInterval == 0) {
                DEFAULT_SYNC_INTERVAL_HOURS
            } else {
                normalizeSyncInterval(rawSyncInterval)
            }
        } else {
            normalizeSyncInterval(rawSyncInterval ?: DEFAULT_SYNC_INTERVAL_HOURS)
        }
        val parsedPendingRetrySources = prefs[Keys.PENDING_RETRY_SOURCES]
            .orEmpty()
            .split(',')
            .map { it.trim().uppercase() }
            .filter { it.isNotEmpty() }
            .toSet()

        UserPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM),
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            compactHomeCards = prefs[Keys.COMPACT_HOME_CARDS] ?: false,
            homeViewMode = runCatching {
                HomeViewMode.valueOf(prefs[Keys.HOME_VIEW_MODE] ?: "")
            }.getOrDefault(if (prefs[Keys.COMPACT_HOME_CARDS] == true) HomeViewMode.COMPACT else HomeViewMode.WIDE),
            useSystemTimezone = prefs[Keys.USE_SYSTEM_TIMEZONE] ?: true,
            manualTimezoneId = prefs[Keys.MANUAL_TIMEZONE_ID] ?: "America/Havana",
            use24HourFormat = prefs[Keys.USE_24_HOUR_FORMAT] ?: true,
            sunriseMinutes = prefs[Keys.SUNRISE_MINUTES] ?: (6 * 60 + 30),
            sunsetMinutes = prefs[Keys.SUNSET_MINUTES] ?: (18 * 60 + 30),
            autoSolarSyncEnabled = prefs[Keys.AUTO_SOLAR_SYNC_ENABLED] ?: true,
            solarCachedDate = prefs[Keys.SOLAR_CACHED_DATE].orEmpty(),
            solarCachedLat = prefs[Keys.SOLAR_CACHED_LAT] ?: "21.8867",
            solarCachedLng = prefs[Keys.SOLAR_CACHED_LNG] ?: "-82.8056",
            solarCachedZoneId = prefs[Keys.SOLAR_CACHED_ZONE_ID].orEmpty(),
            solarCachedSunriseMinutes = prefs[Keys.SOLAR_CACHED_SUNRISE_MINUTES] ?: (6 * 60 + 30),
            solarCachedSunsetMinutes = prefs[Keys.SOLAR_CACHED_SUNSET_MINUTES] ?: (18 * 60 + 30),
            solarCachedRawJson = prefs[Keys.SOLAR_CACHED_RAW_JSON].orEmpty(),
            solarLastSyncEpochMillis = prefs[Keys.SOLAR_LAST_SYNC_MILLIS] ?: 0L,
            solarLastStatus = prefs[Keys.SOLAR_LAST_STATUS] ?: "Valores locales predeterminados (Nueva Gerona)",
            enableElectricAnimations = prefs[Keys.ENABLE_ELECTRIC_ANIMATIONS] ?: true,
            dynamicLauncherIconEnabled = prefs[Keys.DYNAMIC_LAUNCHER_ICON] ?: false,
            bottomBarBehavior = runCatching {
                BottomBarBehavior.valueOf(prefs[Keys.BOTTOM_BAR_BEHAVIOR] ?: BottomBarBehavior.AUTO.name)
            }.getOrDefault(BottomBarBehavior.AUTO),
            centerTimelineOnNow = prefs[Keys.CENTER_TIMELINE_ON_NOW] ?: false,
            timelineHourStepHours = normalizeTimelineHourStep(prefs[Keys.TIMELINE_HOUR_STEP_HOURS] ?: 4),
            showProgrammingCategoryInfoByDefault = prefs[Keys.SHOW_PROGRAMMING_INFO_DEFAULT] ?: false,
            onlyCurrentProgramming = prefs[Keys.ONLY_CURRENT_PROGRAMMING] ?: false,
            activeConfigVersion = activeNum,
            activeConfigVersionName = activeName,
            activeConfigTimestampMillis = activeTs,
            activeConfigSource = prefs[Keys.ACTIVE_CONFIG_SOURCE] ?: "Configuración local inicial",
            lastExportIsoDate = prefs[Keys.LAST_EXPORT_ISO_DATE].orEmpty(),
            lastExportDayBuild = prefs[Keys.LAST_EXPORT_DAY_BUILD] ?: 0,
            syncUrl = prefs[Keys.SYNC_URL]?.takeIf { it.isNotBlank() }
                ?.let { com.example.sync.HttpsSyncManager.normalizeSyncUrl(it) }
                ?: com.example.sync.HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL,
            autoSyncEnabled = prefs[Keys.AUTO_SYNC_ENABLED] ?: true,
            syncIntervalHours = resolvedSyncInterval,
            prefsMigrationVersion = parsedMigrationVersion,
            lastSyncEpochMillis = prefs[Keys.LAST_SYNC_MILLIS] ?: 0L,
            lastForecastUpdateEpochMillis = prefs[Keys.LAST_FORECAST_UPDATE_MILLIS] ?: 0L,
            lastRemoteConfigVersion = prefs[Keys.LAST_REMOTE_VERSION] ?: 0,
            lastRemoteConfigVersionName = prefs[Keys.LAST_REMOTE_VERSION_NAME].orEmpty(),
            lastRemoteJsonHash = prefs[Keys.LAST_REMOTE_JSON_HASH].orEmpty(),
            lastSyncStatus = prefs[Keys.LAST_SYNC_STATUS] ?: "Sincronización GitHub lista",
            lastSyncFailureEpochMillis = prefs[Keys.LAST_SYNC_FAILURE_MILLIS] ?: 0L,
            replaceCustomNamesAndDescriptionsOnSync = prefs[Keys.REPLACE_CUSTOM_NAMES_DESCRIPTIONS_ON_SYNC] ?: false,
            notifyServiceStart = prefs[Keys.NOTIFY_SERVICE_START] ?: true,
            notifyServiceEnd = prefs[Keys.NOTIFY_SERVICE_END] ?: true,
            notifyNextRestore = prefs[Keys.NOTIFY_NEXT_RESTORE] ?: false,
            notifyNewForecast = prefs[Keys.NOTIFY_NEW_FORECAST] ?: true,
            notifyLeadMinutes = prefs[Keys.NOTIFY_LEAD_MINUTES] ?: 15,
            notifyFavoritesOnly = prefs[Keys.NOTIFY_FAVORITES_ONLY] ?: true,
            notifyAppUpdates = prefs[Keys.NOTIFY_APP_UPDATES] ?: true,
            lastUpdateCheckEpochMillis = prefs[Keys.LAST_UPDATE_CHECK_MILLIS] ?: 0L,
            latestKnownTag = prefs[Keys.LATEST_KNOWN_TAG].orEmpty(),
            latestKnownTitle = prefs[Keys.LATEST_KNOWN_TITLE].orEmpty(),
            latestKnownNotes = prefs[Keys.LATEST_KNOWN_NOTES].orEmpty(),
            latestKnownDownloadUrl = prefs[Keys.LATEST_KNOWN_DOWNLOAD_URL].orEmpty(),
            latestKnownReleasePageUrl = prefs[Keys.LATEST_KNOWN_RELEASE_PAGE_URL].orEmpty(),
            latestKnownApkName = prefs[Keys.LATEST_KNOWN_APK_NAME].orEmpty(),
            latestKnownVersionCode = prefs[Keys.LATEST_KNOWN_VERSION_CODE] ?: 0,
            latestKnownPublishedAt = prefs[Keys.LATEST_KNOWN_PUBLISHED_AT].orEmpty(),
            latestKnownStatus = prefs[Keys.LATEST_KNOWN_STATUS] ?: "Sin comprobar actualizaciones",
            updateCheckIntervalHours = normalizeUpdateCheckInterval(prefs[Keys.UPDATE_CHECK_INTERVAL_HOURS] ?: 12),
            directUpdateDownloadEnabled = prefs[Keys.DIRECT_UPDATE_DOWNLOAD_ENABLED] ?: true,
            lastNotifiedUpdateTag = prefs[Keys.LAST_NOTIFIED_UPDATE_TAG].orEmpty(),
            lastDismissedUpdateTag = prefs[Keys.LAST_DISMISSED_UPDATE_TAG].orEmpty(),
            homeBannerAutoDismissSeconds = normalizeBannerAutoDismissSeconds(
                prefs[Keys.HOME_BANNER_AUTO_DISMISS_SECONDS] ?: DEFAULT_BANNER_AUTO_DISMISS_SECONDS
            ),
            lastConfigChangeSummaryJson = prefs[Keys.LAST_CONFIG_CHANGE_SUMMARY_JSON].orEmpty(),
            lastNotifiedForecastVersion = prefs[Keys.LAST_NOTIFIED_FORECAST_VERSION].orEmpty(),
            pendingConfigChangeBannerVersion = prefs[Keys.PENDING_CONFIG_CHANGE_BANNER_VERSION].orEmpty(),
            pendingSolarBannerEpochMillis = prefs[Keys.PENDING_SOLAR_BANNER_MILLIS] ?: 0L,
            pendingRetrySources = parsedPendingRetrySources,
            widgetCircuitMap = parsedWidgetMap,
            widgetTheme = parsedWidgetTheme,
            widgetBackdrop = parsedWidgetBackdrop,
            widgetDefaultContent = parsedWidgetDefaultContent,
            widgetConfigMap = parsedWidgetConfigMap,
            widgetCardStyle = WidgetCardStyle.fromThemeAndBackdrop(parsedWidgetTheme, parsedWidgetBackdrop),
            widgetStyleMap = parsedWidgetStyleMap,
            cachedLiteChangelogMarkdown = prefs[Keys.CACHED_LITE_CHANGELOG_MARKDOWN].orEmpty(),
            lastLiteChangelogSyncEpochMillis = prefs[Keys.LAST_LITE_CHANGELOG_SYNC_MILLIS] ?: 0L,
            circuitSortModeKey = normalizeCircuitSortModeKey(prefs[Keys.CIRCUIT_SORT_MODE]),
            calendarWeekStart = parsedWeekStart,
            liteMode = prefs[Keys.LITE_MODE] ?: false
        )
    }

    suspend fun saveCachedLiteChangelog(markdown: String, timestamp: Long = System.currentTimeMillis()) {
        dataStore.edit { prefs ->
            prefs[Keys.CACHED_LITE_CHANGELOG_MARKDOWN] = markdown
            prefs[Keys.LAST_LITE_CHANGELOG_SYNC_MILLIS] = timestamp
        }
    }

    suspend fun setCircuitSortMode(modeKey: String) {
        dataStore.edit { prefs ->
            prefs[Keys.CIRCUIT_SORT_MODE] = normalizeCircuitSortModeKey(modeKey)
        }
    }

    suspend fun setCalendarWeekStart(weekStart: CalendarWeekStart) {
        dataStore.edit { prefs ->
            prefs[Keys.CALENDAR_WEEK_START] = weekStart.name
        }
    }

    suspend fun setLiteMode(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.LITE_MODE] = enabled
        }
    }

    suspend fun getSnapshot(): UserPreferences = preferencesFlow.first()

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setHomeViewMode(mode: HomeViewMode) {
        dataStore.edit {
            it[Keys.HOME_VIEW_MODE] = mode.name
            it[Keys.COMPACT_HOME_CARDS] = (mode == HomeViewMode.COMPACT)
        }
    }

    suspend fun setCompactHomeCards(compact: Boolean) {
        setHomeViewMode(if (compact) HomeViewMode.COMPACT else HomeViewMode.WIDE)
    }

    suspend fun setTimezonePreference(useSystem: Boolean, manualTimezoneId: String) {
        dataStore.edit {
            it[Keys.USE_SYSTEM_TIMEZONE] = useSystem
            it[Keys.MANUAL_TIMEZONE_ID] = manualTimezoneId.trim().ifEmpty { "America/Havana" }
        }
    }

    suspend fun setUse24HourFormat(use24h: Boolean) {
        dataStore.edit { it[Keys.USE_24_HOUR_FORMAT] = use24h }
    }

    suspend fun setDayNightTimes(
        sunriseMinutes: Int,
        sunsetMinutes: Int,
        manualOverride: Boolean = true
    ) {
        dataStore.edit {
            it[Keys.SUNRISE_MINUTES] = sunriseMinutes.coerceIn(0, 1439)
            it[Keys.SUNSET_MINUTES] = sunsetMinutes.coerceIn(0, 1439)
            if (manualOverride) {
                it[Keys.AUTO_SOLAR_SYNC_ENABLED] = false
                it[Keys.SOLAR_LAST_STATUS] = "Modo manual personalizado"
            }
        }
    }

    suspend fun setAutoSolarSyncEnabled(
        enabled: Boolean,
        statusMessage: String? = null
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.AUTO_SOLAR_SYNC_ENABLED] = enabled
            if (enabled && !prefs[Keys.SOLAR_CACHED_RAW_JSON].isNullOrBlank()) {
                val cachedSr = prefs[Keys.SOLAR_CACHED_SUNRISE_MINUTES]
                val cachedSs = prefs[Keys.SOLAR_CACHED_SUNSET_MINUTES]
                if (cachedSr != null && cachedSs != null) {
                    prefs[Keys.SUNRISE_MINUTES] = cachedSr.coerceIn(0, 1439)
                    prefs[Keys.SUNSET_MINUTES] = cachedSs.coerceIn(0, 1439)
                }
            }
            if (statusMessage != null) {
                prefs[Keys.SOLAR_LAST_STATUS] = statusMessage
            } else if (!enabled) {
                prefs[Keys.SOLAR_LAST_STATUS] = "Modo manual personalizado"
            }
        }
    }

    suspend fun saveSolarSyncSuccess(
        dateStr: String,
        lat: String,
        lng: String,
        zoneId: String,
        sunriseMinutes: Int,
        sunsetMinutes: Int,
        rawJson: String,
        syncEpochMillis: Long,
        enableAutoMode: Boolean,
        statusMessage: String
    ) {
        val sr = sunriseMinutes.coerceIn(0, 1439)
        val ss = sunsetMinutes.coerceIn(0, 1439)
        dataStore.edit {
            it[Keys.SOLAR_CACHED_DATE] = dateStr
            it[Keys.SOLAR_CACHED_LAT] = lat
            it[Keys.SOLAR_CACHED_LNG] = lng
            it[Keys.SOLAR_CACHED_ZONE_ID] = zoneId
            it[Keys.SOLAR_CACHED_SUNRISE_MINUTES] = sr
            it[Keys.SOLAR_CACHED_SUNSET_MINUTES] = ss
            it[Keys.SOLAR_CACHED_RAW_JSON] = rawJson
            it[Keys.SOLAR_LAST_SYNC_MILLIS] = syncEpochMillis
            it[Keys.SOLAR_LAST_STATUS] = statusMessage
            it[Keys.AUTO_SOLAR_SYNC_ENABLED] = enableAutoMode
            it[Keys.SUNRISE_MINUTES] = sr
            it[Keys.SUNSET_MINUTES] = ss
        }
    }

    suspend fun recordSolarStatusSilently(statusMessage: String) {
        dataStore.edit {
            it[Keys.SOLAR_LAST_STATUS] = statusMessage
        }
    }

    suspend fun saveUpdateCheckSuccess(
        checkEpochMillis: Long,
        latestTag: String,
        latestTitle: String,
        latestNotes: String,
        downloadUrl: String,
        releasePageUrl: String,
        apkName: String,
        versionCode: Int,
        publishedAt: String,
        statusMessage: String
    ) {
        dataStore.edit {
            it[Keys.LAST_UPDATE_CHECK_MILLIS] = checkEpochMillis
            it[Keys.LATEST_KNOWN_TAG] = latestTag
            it[Keys.LATEST_KNOWN_TITLE] = latestTitle
            it[Keys.LATEST_KNOWN_NOTES] = latestNotes
            it[Keys.LATEST_KNOWN_DOWNLOAD_URL] = downloadUrl
            it[Keys.LATEST_KNOWN_RELEASE_PAGE_URL] = releasePageUrl
            it[Keys.LATEST_KNOWN_APK_NAME] = apkName
            it[Keys.LATEST_KNOWN_VERSION_CODE] = versionCode
            it[Keys.LATEST_KNOWN_PUBLISHED_AT] = publishedAt
            it[Keys.LATEST_KNOWN_STATUS] = statusMessage
        }
    }

    suspend fun recordUpdateCheckStatus(
        checkEpochMillis: Long,
        statusMessage: String
    ) {
        dataStore.edit {
            it[Keys.LAST_UPDATE_CHECK_MILLIS] = checkEpochMillis
            it[Keys.LATEST_KNOWN_STATUS] = statusMessage
        }
    }

    suspend fun setUpdateCheckIntervalHours(hours: Int) {
        dataStore.edit { it[Keys.UPDATE_CHECK_INTERVAL_HOURS] = normalizeUpdateCheckInterval(hours) }
    }

    suspend fun setDirectUpdateDownloadEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.DIRECT_UPDATE_DOWNLOAD_ENABLED] = enabled }
    }

    suspend fun markUpdateTagNotified(tag: String) {
        val clean = tag.trim()
        if (clean.isNotEmpty()) {
            dataStore.edit { it[Keys.LAST_NOTIFIED_UPDATE_TAG] = clean }
        }
    }

    suspend fun dismissUpdateAlertTag(tag: String) {
        val clean = tag.trim()
        if (clean.isNotEmpty()) {
            dataStore.edit { it[Keys.LAST_DISMISSED_UPDATE_TAG] = clean }
        }
    }

    suspend fun setEnableElectricAnimations(enabled: Boolean) {
        dataStore.edit { it[Keys.ENABLE_ELECTRIC_ANIMATIONS] = enabled }
    }

    suspend fun setDynamicLauncherIconEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.DYNAMIC_LAUNCHER_ICON] = enabled }
    }

    suspend fun setBottomBarBehavior(behavior: BottomBarBehavior) {
        dataStore.edit { it[Keys.BOTTOM_BAR_BEHAVIOR] = behavior.name }
    }

    suspend fun setCenterTimelineOnNow(enabled: Boolean) {
        dataStore.edit { it[Keys.CENTER_TIMELINE_ON_NOW] = enabled }
    }

    suspend fun setTimelineHourStepHours(hours: Int) {
        dataStore.edit { it[Keys.TIMELINE_HOUR_STEP_HOURS] = normalizeTimelineHourStep(hours) }
    }

    suspend fun setShowProgrammingCategoryInfoByDefault(enabled: Boolean) {
        dataStore.edit { it[Keys.SHOW_PROGRAMMING_INFO_DEFAULT] = enabled }
    }

    suspend fun recordActiveConfigMetadata(
        version: Int,
        timestampMillis: Long,
        source: String,
        versionName: String = ""
    ) {
        val resolvedName = AppVersionConfig.formatConfigVersionDisplay(
            numericVersion = version,
            versionName = versionName,
            fallbackTimestampMillis = timestampMillis
        )
        dataStore.edit {
            it[Keys.ACTIVE_CONFIG_VERSION] = version.coerceAtLeast(1)
            it[Keys.ACTIVE_CONFIG_VERSION_NAME] = resolvedName
            it[Keys.ACTIVE_CONFIG_TIMESTAMP] = timestampMillis
            it[Keys.ACTIVE_CONFIG_SOURCE] = source.trim().ifEmpty { "Configuración cargada" }
        }
    }

    /**
     * Records metadata for the bundled base configuration seeded on a fresh install.
     * Never overwrites an existing remote/active configuration and never sets change banners.
     */
    suspend fun recordBundledBaselineIfUnset(
        version: Int,
        timestampMillis: Long,
        versionName: String,
        rawSha256: String,
        source: String
    ) {
        val resolvedName = AppVersionConfig.formatConfigVersionDisplay(
            numericVersion = version,
            versionName = versionName,
            fallbackTimestampMillis = timestampMillis
        )
        dataStore.edit { prefs ->
            val hasExistingRemote = (prefs[Keys.LAST_REMOTE_VERSION] ?: 0) > 0 ||
                !prefs[Keys.LAST_REMOTE_JSON_HASH].isNullOrBlank()
            val hasExistingActive = (prefs[Keys.ACTIVE_CONFIG_VERSION] ?: 0) > 0 ||
                !prefs[Keys.ACTIVE_CONFIG_SOURCE].isNullOrBlank()
            if (hasExistingRemote || hasExistingActive) return@edit

            prefs[Keys.ACTIVE_CONFIG_VERSION] = version.coerceAtLeast(1)
            prefs[Keys.ACTIVE_CONFIG_VERSION_NAME] = resolvedName
            prefs[Keys.ACTIVE_CONFIG_TIMESTAMP] = timestampMillis
            prefs[Keys.ACTIVE_CONFIG_SOURCE] = source.trim().ifEmpty { "Configuración embebida (Luz Isla)" }
            prefs[Keys.LAST_REMOTE_VERSION] = version.coerceAtLeast(1)
            prefs[Keys.LAST_REMOTE_VERSION_NAME] = resolvedName
            if (rawSha256.isNotBlank()) {
                prefs[Keys.LAST_REMOTE_JSON_HASH] = rawSha256
            }
            // Ensure no "new changes" banner is shown for the initial bundled baseline.
            prefs[Keys.PENDING_CONFIG_CHANGE_BANNER_VERSION] = ""
        }
    }

    suspend fun recordDailyExport(
        isoDate: String,
        dayBuild: Int,
        versionCode: Int,
        versionName: String,
        timestampMillis: Long
    ) {
        dataStore.edit {
            it[Keys.LAST_EXPORT_ISO_DATE] = isoDate
            it[Keys.LAST_EXPORT_DAY_BUILD] = dayBuild.coerceAtLeast(1)
            it[Keys.ACTIVE_CONFIG_VERSION] = versionCode.coerceAtLeast(1)
            it[Keys.ACTIVE_CONFIG_VERSION_NAME] = versionName
            it[Keys.ACTIVE_CONFIG_TIMESTAMP] = timestampMillis
            it[Keys.ACTIVE_CONFIG_SOURCE] = "Exportación local"
        }
    }

    suspend fun ensureMigrated() {
        dataStore.edit { prefs ->
            val currentMigration = prefs[Keys.PREFS_MIGRATION_VERSION] ?: 0
            if (currentMigration < CURRENT_PREFS_MIGRATION_VERSION) {
                if (currentMigration < 2) {
                    val rawInterval = prefs[Keys.SYNC_INTERVAL_HOURS]
                    if (rawInterval == null || rawInterval == 0) {
                        prefs[Keys.SYNC_INTERVAL_HOURS] = DEFAULT_SYNC_INTERVAL_HOURS
                    } else {
                        prefs[Keys.SYNC_INTERVAL_HOURS] = normalizeSyncInterval(rawInterval)
                    }
                }
                if (currentMigration < 3) {
                    val legacyStyle = prefs[Keys.WIDGET_CARD_STYLE]?.let {
                        runCatching { WidgetCardStyle.valueOf(it) }.getOrNull()
                    }
                    if (legacyStyle != null) {
                        val (theme, backdrop) = legacyStyle.toThemeAndBackdrop()
                        if (prefs[Keys.WIDGET_THEME] == null) {
                            prefs[Keys.WIDGET_THEME] = theme.name
                        }
                        if (prefs[Keys.WIDGET_BACKDROP] == null) {
                            prefs[Keys.WIDGET_BACKDROP] = backdrop.name
                        }
                    }
                    val rawLegacyMap = prefs[Keys.WIDGET_STYLE_MAP].orEmpty()
                    if (rawLegacyMap.isNotBlank()) {
                        val parsedLegacyMap = runCatching {
                            json.decodeFromString<Map<Int, String>>(rawLegacyMap)
                        }.getOrDefault(emptyMap())
                        val existingConfigMap = prefs[Keys.WIDGET_CONFIG_MAP]?.takeIf { it.isNotBlank() }?.let { raw ->
                            runCatching { json.decodeFromString<Map<Int, WidgetInstanceConfig>>(raw) }
                                .getOrDefault(emptyMap())
                        }?.toMutableMap() ?: mutableMapOf()
                        var changed = false
                        parsedLegacyMap.forEach { (id, name) ->
                            if (!existingConfigMap.containsKey(id)) {
                                val style = runCatching { WidgetCardStyle.valueOf(name) }.getOrNull()
                                if (style != null) {
                                    val (t, b) = style.toThemeAndBackdrop()
                                    existingConfigMap[id] = WidgetInstanceConfig(theme = t, backdrop = b)
                                    changed = true
                                }
                            }
                        }
                        if (changed) {
                            prefs[Keys.WIDGET_CONFIG_MAP] = json.encodeToString(existingConfigMap)
                        }
                    }
                }
                if (currentMigration < 4) {
                    prefs[Keys.USE_24_HOUR_FORMAT] = true
                }
                prefs[Keys.PREFS_MIGRATION_VERSION] = CURRENT_PREFS_MIGRATION_VERSION
            }
        }
    }

    suspend fun setHomeBannerAutoDismissSeconds(seconds: Int) {
        dataStore.edit {
            it[Keys.HOME_BANNER_AUTO_DISMISS_SECONDS] = normalizeBannerAutoDismissSeconds(seconds)
        }
    }

    suspend fun saveConfigChangeSummary(summaryJson: String, bannerVersionTag: String?) {
        dataStore.edit {
            it[Keys.LAST_CONFIG_CHANGE_SUMMARY_JSON] = summaryJson
            if (!bannerVersionTag.isNullOrBlank()) {
                it[Keys.PENDING_CONFIG_CHANGE_BANNER_VERSION] = bannerVersionTag
            }
        }
    }

    suspend fun clearPendingConfigChangeBanner() {
        dataStore.edit {
            it[Keys.PENDING_CONFIG_CHANGE_BANNER_VERSION] = ""
        }
    }

    suspend fun markForecastVersionNotified(versionKey: String) {
        val clean = versionKey.trim()
        if (clean.isNotEmpty()) {
            dataStore.edit { it[Keys.LAST_NOTIFIED_FORECAST_VERSION] = clean }
        }
    }

    suspend fun triggerPendingSolarBanner(epochMillis: Long = System.currentTimeMillis()) {
        dataStore.edit { it[Keys.PENDING_SOLAR_BANNER_MILLIS] = epochMillis }
    }

    suspend fun clearPendingSolarBanner() {
        dataStore.edit { it[Keys.PENDING_SOLAR_BANNER_MILLIS] = 0L }
    }

    suspend fun markSourcePendingRetry(source: String) {
        val normalized = source.trim().uppercase()
        if (normalized.isEmpty()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_RETRY_SOURCES]
                .orEmpty()
                .split(',')
                .map { it.trim().uppercase() }
                .filter { it.isNotEmpty() }
                .toMutableSet()
            current.add(normalized)
            prefs[Keys.PENDING_RETRY_SOURCES] = current.sorted().joinToString(",")
        }
    }

    suspend fun clearSourcePendingRetry(source: String) {
        val normalized = source.trim().uppercase()
        if (normalized.isEmpty()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_RETRY_SOURCES]
                .orEmpty()
                .split(',')
                .map { it.trim().uppercase() }
                .filter { it.isNotEmpty() && it != normalized }
                .distinct()
                .sorted()
            prefs[Keys.PENDING_RETRY_SOURCES] = current.joinToString(",")
        }
    }

    suspend fun clearPendingSyncFailureBanner() {
        dataStore.edit {
            it[Keys.LAST_SYNC_FAILURE_MILLIS] = 0L
        }
    }

    suspend fun markSyncFailureNow(epochMillis: Long = System.currentTimeMillis()) {
        dataStore.edit {
            it[Keys.LAST_SYNC_FAILURE_MILLIS] = epochMillis
        }
    }

    suspend fun setSyncConfig(url: String, autoSync: Boolean, intervalHours: Int) {
        val normalized = com.example.sync.HttpsSyncManager.normalizeSyncUrl(url)
        dataStore.edit {
            it[Keys.SYNC_URL] = normalized
            it[Keys.AUTO_SYNC_ENABLED] = autoSync
            it[Keys.SYNC_INTERVAL_HOURS] = normalizeSyncInterval(intervalHours)
            it[Keys.PREFS_MIGRATION_VERSION] = CURRENT_PREFS_MIGRATION_VERSION
        }
    }

    suspend fun recordSyncSuccess(
        version: Int,
        forecastUpdateMillis: Long,
        statusMessage: String,
        versionName: String = "",
        remoteJsonHash: String = ""
    ) {
        val resolvedName = AppVersionConfig.formatConfigVersionDisplay(
            numericVersion = version,
            versionName = versionName,
            fallbackTimestampMillis = forecastUpdateMillis
        )
        dataStore.edit {
            it[Keys.LAST_SYNC_MILLIS] = System.currentTimeMillis()
            it[Keys.LAST_FORECAST_UPDATE_MILLIS] = forecastUpdateMillis
            it[Keys.LAST_REMOTE_VERSION] = version
            it[Keys.LAST_REMOTE_VERSION_NAME] = resolvedName
            if (remoteJsonHash.isNotBlank()) {
                it[Keys.LAST_REMOTE_JSON_HASH] = remoteJsonHash
            }
            it[Keys.LAST_SYNC_STATUS] = statusMessage
            it[Keys.LAST_SYNC_FAILURE_MILLIS] = 0L
        }
    }

    suspend fun recordSyncMetadataUpToDate(
        version: Int,
        versionName: String,
        remoteJsonHash: String,
        statusMessage: String
    ) {
        dataStore.edit {
            it[Keys.LAST_SYNC_MILLIS] = System.currentTimeMillis()
            if (version > 0) {
                it[Keys.LAST_REMOTE_VERSION] = version
            }
            if (versionName.isNotBlank()) {
                it[Keys.LAST_REMOTE_VERSION_NAME] = versionName
            }
            if (remoteJsonHash.isNotBlank()) {
                it[Keys.LAST_REMOTE_JSON_HASH] = remoteJsonHash
            }
            it[Keys.LAST_SYNC_STATUS] = statusMessage
            it[Keys.LAST_SYNC_FAILURE_MILLIS] = 0L
        }
    }

    suspend fun recordSyncStatus(statusMessage: String, isFailure: Boolean = looksLikeSyncFailureMessage(statusMessage)) {
        dataStore.edit {
            it[Keys.LAST_SYNC_STATUS] = statusMessage
            if (isFailure) {
                it[Keys.LAST_SYNC_FAILURE_MILLIS] = System.currentTimeMillis()
            } else {
                it[Keys.LAST_SYNC_FAILURE_MILLIS] = 0L
            }
        }
    }

    suspend fun setReplaceCustomNamesAndDescriptionsOnSync(enabled: Boolean) {
        dataStore.edit {
            it[Keys.REPLACE_CUSTOM_NAMES_DESCRIPTIONS_ON_SYNC] = enabled
        }
    }

    suspend fun markForecastUpdatedNow() {
        val now = System.currentTimeMillis()
        dataStore.edit {
            it[Keys.LAST_FORECAST_UPDATE_MILLIS] = now
            if ((it[Keys.ACTIVE_CONFIG_TIMESTAMP] ?: 0L) == 0L) {
                it[Keys.ACTIVE_CONFIG_TIMESTAMP] = now
            }
        }
    }

    suspend fun updateNotificationSettings(
        serviceStart: Boolean,
        serviceEnd: Boolean,
        nextRestore: Boolean,
        newForecast: Boolean,
        leadMinutes: Int,
        favoritesOnly: Boolean,
        appUpdates: Boolean? = null
    ) {
        dataStore.edit {
            it[Keys.NOTIFY_SERVICE_START] = serviceStart
            it[Keys.NOTIFY_SERVICE_END] = serviceEnd
            it[Keys.NOTIFY_NEXT_RESTORE] = nextRestore
            it[Keys.NOTIFY_NEW_FORECAST] = newForecast
            it[Keys.NOTIFY_LEAD_MINUTES] = leadMinutes
            it[Keys.NOTIFY_FAVORITES_ONLY] = favoritesOnly
            if (appUpdates != null) {
                it[Keys.NOTIFY_APP_UPDATES] = appUpdates
            }
        }
    }

    suspend fun setNotifyAppUpdates(enabled: Boolean) {
        dataStore.edit {
            it[Keys.NOTIFY_APP_UPDATES] = enabled
        }
    }

    suspend fun setOnlyCurrentProgramming(enabled: Boolean) {
        dataStore.edit {
            it[Keys.ONLY_CURRENT_PROGRAMMING] = enabled
        }
    }

    suspend fun setWidgetCircuit(appWidgetId: Int, circuitCode: String) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.WIDGET_CIRCUIT_MAP]?.let { raw ->
                runCatching { json.decodeFromString<Map<Int, String>>(raw) }.getOrDefault(emptyMap())
            } ?: emptyMap()
            val updated = current.toMutableMap().apply { put(appWidgetId, circuitCode.trim().uppercase()) }
            prefs[Keys.WIDGET_CIRCUIT_MAP] = json.encodeToString(updated)
        }
    }

    suspend fun setWidgetTheme(theme: WidgetTheme) {
        dataStore.edit { prefs ->
            prefs[Keys.WIDGET_THEME] = theme.name
            val backdrop = prefs[Keys.WIDGET_BACKDROP]?.let {
                runCatching { WidgetBackdrop.valueOf(it) }.getOrNull()
            } ?: WidgetBackdrop.SOLID
            prefs[Keys.WIDGET_CARD_STYLE] = WidgetCardStyle.fromThemeAndBackdrop(theme, backdrop).name
        }
    }

    suspend fun setWidgetBackdrop(backdrop: WidgetBackdrop) {
        dataStore.edit { prefs ->
            prefs[Keys.WIDGET_BACKDROP] = backdrop.name
            val theme = prefs[Keys.WIDGET_THEME]?.let {
                runCatching { WidgetTheme.valueOf(it) }.getOrNull()
            } ?: WidgetTheme.SYSTEM
            prefs[Keys.WIDGET_CARD_STYLE] = WidgetCardStyle.fromThemeAndBackdrop(theme, backdrop).name
        }
    }

    suspend fun setWidgetDefaultContent(content: WidgetContentOptions) {
        dataStore.edit { prefs ->
            prefs[Keys.WIDGET_DEFAULT_CONTENT] = json.encodeToString(content)
        }
    }

    suspend fun setWidgetInstanceConfig(appWidgetId: Int, config: WidgetInstanceConfig?) {
        dataStore.edit { prefs ->
            val currentConfigs = prefs[Keys.WIDGET_CONFIG_MAP]?.let { raw ->
                runCatching { json.decodeFromString<Map<Int, WidgetInstanceConfig>>(raw) }.getOrDefault(emptyMap())
            } ?: emptyMap()
            val updatedConfigs = currentConfigs.toMutableMap().apply {
                if (config == null) remove(appWidgetId) else put(appWidgetId, config)
            }
            prefs[Keys.WIDGET_CONFIG_MAP] = json.encodeToString(updatedConfigs)

            val currentStyles = prefs[Keys.WIDGET_STYLE_MAP]?.let { raw ->
                runCatching { json.decodeFromString<Map<Int, String>>(raw) }.getOrDefault(emptyMap())
            } ?: emptyMap()
            val updatedStyles = currentStyles.toMutableMap().apply {
                if (config == null) {
                    remove(appWidgetId)
                } else {
                    put(appWidgetId, WidgetCardStyle.fromThemeAndBackdrop(config.theme, config.backdrop).name)
                }
            }
            prefs[Keys.WIDGET_STYLE_MAP] = json.encodeToString(updatedStyles)
        }
    }

    suspend fun setWidgetCardStyle(style: WidgetCardStyle) {
        val (theme, backdrop) = style.toThemeAndBackdrop()
        dataStore.edit {
            it[Keys.WIDGET_CARD_STYLE] = style.name
            it[Keys.WIDGET_THEME] = theme.name
            it[Keys.WIDGET_BACKDROP] = backdrop.name
        }
    }

    suspend fun setWidgetInstanceStyle(appWidgetId: Int, style: WidgetCardStyle?) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.WIDGET_STYLE_MAP]?.let { raw ->
                runCatching { json.decodeFromString<Map<Int, String>>(raw) }.getOrDefault(emptyMap())
            } ?: emptyMap()
            val updated = current.toMutableMap().apply {
                if (style == null) remove(appWidgetId) else put(appWidgetId, style.name)
            }
            prefs[Keys.WIDGET_STYLE_MAP] = json.encodeToString(updated)

            val currentConfigs = prefs[Keys.WIDGET_CONFIG_MAP]?.let { raw ->
                runCatching { json.decodeFromString<Map<Int, WidgetInstanceConfig>>(raw) }.getOrDefault(emptyMap())
            } ?: emptyMap()
            val updatedConfigs = currentConfigs.toMutableMap().apply {
                if (style == null) {
                    remove(appWidgetId)
                } else {
                    val (t, b) = style.toThemeAndBackdrop()
                    val existingContent = get(appWidgetId)?.content ?: WidgetContentOptions()
                    put(appWidgetId, WidgetInstanceConfig(theme = t, backdrop = b, content = existingContent))
                }
            }
            prefs[Keys.WIDGET_CONFIG_MAP] = json.encodeToString(updatedConfigs)
        }
    }

    suspend fun removeWidgetCircuits(appWidgetIds: IntArray) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.WIDGET_CIRCUIT_MAP]?.let { raw ->
                runCatching { json.decodeFromString<Map<Int, String>>(raw) }.getOrDefault(emptyMap())
            } ?: emptyMap()
            val updated = current.toMutableMap().apply {
                appWidgetIds.forEach { remove(it) }
            }
            prefs[Keys.WIDGET_CIRCUIT_MAP] = json.encodeToString(updated)

            val currentStyles = prefs[Keys.WIDGET_STYLE_MAP]?.let { raw ->
                runCatching { json.decodeFromString<Map<Int, String>>(raw) }.getOrDefault(emptyMap())
            } ?: emptyMap()
            val updatedStyles = currentStyles.toMutableMap().apply {
                appWidgetIds.forEach { remove(it) }
            }
            prefs[Keys.WIDGET_STYLE_MAP] = json.encodeToString(updatedStyles)

            val currentConfigs = prefs[Keys.WIDGET_CONFIG_MAP]?.let { raw ->
                runCatching { json.decodeFromString<Map<Int, WidgetInstanceConfig>>(raw) }.getOrDefault(emptyMap())
            } ?: emptyMap()
            val updatedConfigs = currentConfigs.toMutableMap().apply {
                appWidgetIds.forEach { remove(it) }
            }
            prefs[Keys.WIDGET_CONFIG_MAP] = json.encodeToString(updatedConfigs)
        }
    }

    suspend fun removeWidgetsForCircuit(circuitCode: String) {
        val normalized = circuitCode.trim().uppercase()
        if (normalized.isEmpty()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.WIDGET_CIRCUIT_MAP]?.let { raw ->
                runCatching { json.decodeFromString<Map<Int, String>>(raw) }.getOrDefault(emptyMap())
            } ?: emptyMap()
            val updated = current.filterValues { !it.trim().equals(normalized, ignoreCase = true) }
            if (updated.size != current.size) {
                prefs[Keys.WIDGET_CIRCUIT_MAP] = json.encodeToString(updated)
            }
        }
    }

    companion object {
        const val CURRENT_PREFS_MIGRATION_VERSION = 4
        const val DEFAULT_SYNC_INTERVAL_HOURS = 6
        const val DEFAULT_BANNER_AUTO_DISMISS_SECONDS = 10

        const val RETRY_SOURCE_CONFIG = "CONFIG"
        const val RETRY_SOURCE_SOLAR = "SOLAR"
        const val RETRY_SOURCE_UPDATE = "UPDATE"

        fun looksLikeSyncFailureMessage(raw: String): Boolean {
            val lower = raw.trim().lowercase()
            if (lower.isEmpty()) return false
            return lower.contains("error") ||
                lower.contains("fall") ||
                lower.contains("rechaz") ||
                lower.contains("sin conexión") ||
                lower.contains("sin internet") ||
                lower.contains("no se pudo") ||
                lower.contains("inválid") ||
                lower.contains("tiempo de espera")
        }

        fun normalizeSyncInterval(hours: Int): Int = when (hours) {
            0, 1, 3, 6, 12, 24 -> hours
            else -> DEFAULT_SYNC_INTERVAL_HOURS
        }

        fun normalizeUpdateCheckInterval(hours: Int): Int = when (hours) {
            0, 6, 12, 24, 48 -> hours
            else -> 12
        }

        fun normalizeBannerAutoDismissSeconds(seconds: Int): Int = when (seconds) {
            0, 5, 10, 30, 60 -> seconds
            else -> DEFAULT_BANNER_AUTO_DISMISS_SECONDS
        }

        fun normalizeTimelineHourStep(hours: Int): Int = when (hours) {
            2 -> 2
            3 -> 3
            else -> 4
        }

        fun normalizeCircuitSortModeKey(raw: String?): String = when (raw?.trim()?.uppercase()) {
            "MANUAL", "NAME", "MODALITY", "CODE" -> raw.trim().uppercase()
            else -> "CODE"
        }
    }
}
