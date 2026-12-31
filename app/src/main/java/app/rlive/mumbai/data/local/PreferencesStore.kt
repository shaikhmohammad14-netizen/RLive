package app.rlive.mumbai.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.rlive.mumbai.BuildConfig
import app.rlive.mumbai.core.model.AppLanguage
import app.rlive.mumbai.core.model.AppTheme
import app.rlive.mumbai.core.model.DepthLevel
import app.rlive.mumbai.core.model.GradientIntensity
import app.rlive.mumbai.core.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "rlive_prefs")

class PreferencesStore(private val context: Context) {
    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val AMBIENT_GRADIENT = booleanPreferencesKey("ambient_gradient")
        val GRADIENT_INTENSITY = stringPreferencesKey("gradient_intensity")
        val BG_MOTION = booleanPreferencesKey("bg_motion")
        val DEPTH_LEVEL = stringPreferencesKey("depth_level")
        val LANGUAGE = stringPreferencesKey("language")
        val NOTIFICATIONS = booleanPreferencesKey("notifications")
        val ANON_REPORTS = booleanPreferencesKey("anon_reports")
        val GPS_SHARING_CONSENT = booleanPreferencesKey("gps_sharing_consent")
        val BACKEND_URL = stringPreferencesKey("community_backend_url")
        val LAST_SYNC_MS = longPreferencesKey("last_sync_ms")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { p ->
        val savedBackend = p[Keys.BACKEND_URL]?.trim().orEmpty()
        UserPreferences(
            theme = AppTheme.fromKey(p[Keys.THEME]),
            ambientGradientEnabled = p[Keys.AMBIENT_GRADIENT] ?: true,
            gradientIntensity = GradientIntensity.fromKey(p[Keys.GRADIENT_INTENSITY]),
            backgroundMotionEnabled = p[Keys.BG_MOTION] ?: true,
            depthLevel = DepthLevel.fromKey(p[Keys.DEPTH_LEVEL]),
            language = AppLanguage.fromCode(p[Keys.LANGUAGE]),
            notificationsEnabled = p[Keys.NOTIFICATIONS] ?: true,
            shareAnonymousCrowdReports = p[Keys.ANON_REPORTS] ?: false,
            gpsSharingConsentGranted = p[Keys.GPS_SHARING_CONSENT] ?: false,
            communityBackendUrl = savedBackend.ifEmpty { BuildConfig.RLIVE_BACKEND_URL }
        )
    }

    val lastSyncMsFlow: Flow<Long> = context.dataStore.data.map { it[Keys.LAST_SYNC_MS] ?: 0L }

    suspend fun setTheme(theme: AppTheme) {
        context.dataStore.edit { it[Keys.THEME] = theme.key }
    }

    suspend fun setAmbientGradient(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AMBIENT_GRADIENT] = enabled }
    }

    suspend fun setGradientIntensity(intensity: GradientIntensity) {
        context.dataStore.edit { it[Keys.GRADIENT_INTENSITY] = intensity.key }
    }

    suspend fun setBackgroundMotion(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BG_MOTION] = enabled }
    }

    suspend fun setDepthLevel(depth: DepthLevel) {
        context.dataStore.edit { it[Keys.DEPTH_LEVEL] = depth.key }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS] = enabled }
    }

    suspend fun setShareAnonymousReports(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ANON_REPORTS] = enabled }
    }

    suspend fun setGpsSharingConsent(granted: Boolean) {
        context.dataStore.edit { it[Keys.GPS_SHARING_CONSENT] = granted }
    }

    suspend fun setCommunityBackendUrl(url: String) {
        context.dataStore.edit { it[Keys.BACKEND_URL] = url.trim() }
    }

    suspend fun setLastSyncMs(ms: Long) {
        context.dataStore.edit { it[Keys.LAST_SYNC_MS] = ms }
    }
}
