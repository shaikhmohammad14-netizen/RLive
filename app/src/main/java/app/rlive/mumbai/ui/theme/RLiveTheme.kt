package app.rlive.mumbai.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import app.rlive.mumbai.core.model.AppTheme
import app.rlive.mumbai.core.model.UserPreferences

@Immutable
data class RLiveColors(
    val theme: AppTheme,
    val isLight: Boolean,
    val isDiscordLight: Boolean,
    val backgroundBase: Color,
    val scrimTop: Color,
    val scrimMid: Color,
    val scrimBottom: Color,
    val glassSurface: Color,
    val glassSurfaceElevated: Color,
    val glassBorder: Color,
    val glassHighlight: Color,
    val pillNavSurface: Color,
    val pillNavBorder: Color,
    val pillNavActiveIndicator: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val accentText: Color,
    val ambientPrimary: Color,
    val ambientSecondary: Color,
    val statusLive: Color,
    val statusCommunity: Color,
    val statusEstimated: Color,
    val statusTimetable: Color,
    val statusUnavailable: Color,
    val statusError: Color,
    val divider: Color,
    val inputFill: Color,
    val shadowColor: Color
)

private val LightGlassColors = RLiveColors(
    theme = AppTheme.LIGHT_GLASS,
    isLight = true,
    isDiscordLight = false,
    backgroundBase = Color(0xFFECEFF4),
    scrimTop = Color(0xB8F6F8FB),
    scrimMid = Color(0x52F0F3F8),
    scrimBottom = Color(0xCCF2F5F9),
    glassSurface = Color(0xDCF7F9FC),
    glassSurfaceElevated = Color(0xECFFFFFF),
    glassBorder = Color(0x99FFFFFF),
    glassHighlight = Color(0xE6FFFFFF),
    pillNavSurface = Color(0xEBFFFFFF),
    pillNavBorder = Color(0x33141B26),
    pillNavActiveIndicator = Color(0x1F1A2230),
    textPrimary = Color(0xFF111722),
    textSecondary = Color(0xFF394456),
    textMuted = Color(0xFF536073),
    accent = Color(0xFF28354A),
    onAccent = Color(0xFFFFFFFF),
    accentText = Color(0xFF28354A),
    ambientPrimary = Color(0x55DCE5F2),
    ambientSecondary = Color(0x40C8D4E6),
    statusLive = Color(0xFF0E7A45),
    statusCommunity = Color(0xFF4752C4),
    statusEstimated = Color(0xFF9A5B00),
    statusTimetable = Color(0xFF1D4ED8),
    statusUnavailable = Color(0xFF475569),
    statusError = Color(0xFFC62828),
    divider = Color(0x1F111722),
    inputFill = Color(0xCCEEF2F7),
    shadowColor = Color(0x220F172A)
)

private val DarkGlassColors = RLiveColors(
    theme = AppTheme.DARK_GLASS,
    isLight = false,
    isDiscordLight = false,
    backgroundBase = Color(0xFF0D1015),
    scrimTop = Color(0xC20D1015),
    scrimMid = Color(0x660E1218),
    scrimBottom = Color(0xD80A0D12),
    glassSurface = Color(0xD420252D),
    glassSurfaceElevated = Color(0xE6282E38),
    glassBorder = Color(0x38DCE4F0),
    glassHighlight = Color(0x33FFFFFF),
    pillNavSurface = Color(0xE81C2129),
    pillNavBorder = Color(0x3DFFFFFF),
    pillNavActiveIndicator = Color(0x2EFFFFFF),
    textPrimary = Color(0xFFF5F6F8),
    textSecondary = Color(0xFFC4C9D2),
    textMuted = Color(0xFFA8B0BC),
    accent = Color(0xFFE8ECF2),
    onAccent = Color(0xFF11151C),
    accentText = Color(0xFFE8ECF2),
    ambientPrimary = Color(0x448894A6),
    ambientSecondary = Color(0x33475263),
    statusLive = Color(0xFF4ADE80),
    statusCommunity = Color(0xFFA5B4FC),
    statusEstimated = Color(0xFFFBBF24),
    statusTimetable = Color(0xFF93C5FD),
    statusUnavailable = Color(0xFFCBD5E1),
    statusError = Color(0xFFF87171),
    divider = Color(0x26FFFFFF),
    inputFill = Color(0xCC171B22),
    shadowColor = Color(0x66000000)
)

private val DiscordDarkColors = RLiveColors(
    theme = AppTheme.DISCORD_DARK,
    isLight = false,
    isDiscordLight = false,
    backgroundBase = Color(0xFF121318),
    scrimTop = Color(0xC413151C),
    scrimMid = Color(0x6A161820),
    scrimBottom = Color(0xDC111218),
    glassSurface = Color(0xDA23262E),
    glassSurfaceElevated = Color(0xEB2B2E38),
    glassBorder = Color(0x425865F2),
    glassHighlight = Color(0x338EA1FF),
    pillNavSurface = Color(0xEB1E1F26),
    pillNavBorder = Color(0x525865F2),
    pillNavActiveIndicator = Color(0xFF5865F2),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFC7CDD6),
    textMuted = Color(0xFFAFB6C2),
    accent = Color(0xFF5865F2),
    onAccent = Color(0xFFFFFFFF),
    accentText = Color(0xFF9EA8FF),
    ambientPrimary = Color(0x585865F2),
    ambientSecondary = Color(0x3D4752C4),
    statusLive = Color(0xFF57F287),
    statusCommunity = Color(0xFFA5B4FC),
    statusEstimated = Color(0xFFFEE75C),
    statusTimetable = Color(0xFFA5B4FC),
    statusUnavailable = Color(0xFFD1D5DB),
    statusError = Color(0xFFED4245),
    divider = Color(0x29FFFFFF),
    inputFill = Color(0xD91A1C22),
    shadowColor = Color(0x70090A0F)
)

/**
 * Exact Discord Light Theme (DISCORD_LIGHT) palette:
 * Primary: #5865F2 | Background: #F2F3F5 | Cards: #FFFFFF
 * Primary Text: #232428 | Secondary Text: #4E5058 | Borders: #E3E5E8
 * Success: #23A559 | Warning: #F0B232 | Error: #DA373C
 */
private val DiscordLightColors = RLiveColors(
    theme = AppTheme.DISCORD_LIGHT,
    isLight = true,
    isDiscordLight = true,
    backgroundBase = Color(0xFFF2F3F5),
    scrimTop = Color(0xE8F2F3F5),
    scrimMid = Color(0xD4F2F3F5),
    scrimBottom = Color(0xF0F2F3F5),
    glassSurface = Color(0xFFFFFFFF),
    glassSurfaceElevated = Color(0xFFFFFFFF),
    glassBorder = Color(0xFFE3E5E8),
    glassHighlight = Color(0x00FFFFFF),
    pillNavSurface = Color(0xFAFFFFFF),
    pillNavBorder = Color(0xFFE3E5E8),
    pillNavActiveIndicator = Color(0xFF5865F2),
    textPrimary = Color(0xFF232428),
    textSecondary = Color(0xFF4E5058),
    textMuted = Color(0xFF5C5F69),
    accent = Color(0xFF5865F2),
    onAccent = Color(0xFFFFFFFF),
    accentText = Color(0xFF4752C4),
    ambientPrimary = Color(0x1F5865F2),
    ambientSecondary = Color(0x144752C4),
    statusLive = Color(0xFF23A559),
    statusCommunity = Color(0xFF5865F2),
    statusEstimated = Color(0xFFF0B232),
    statusTimetable = Color(0xFF5865F2),
    statusUnavailable = Color(0xFF4E5058),
    statusError = Color(0xFFDA373C),
    divider = Color(0xFFE3E5E8),
    inputFill = Color(0xFFEBEDEF),
    shadowColor = Color(0x1A232428)
)

val LocalRLiveColors = staticCompositionLocalOf { DarkGlassColors }
val LocalUserPreferences = staticCompositionLocalOf { UserPreferences() }

object RLiveTheme {
    val colors: RLiveColors
        @Composable get() = LocalRLiveColors.current

    val preferences: UserPreferences
        @Composable get() = LocalUserPreferences.current
}

@Composable
fun RLiveTheme(
    preferences: UserPreferences,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val effectiveTheme = preferences.theme.resolveEffective(systemDark)
    val colors = when (effectiveTheme) {
        AppTheme.LIGHT_GLASS -> LightGlassColors
        AppTheme.DARK_GLASS -> DarkGlassColors
        AppTheme.DISCORD_DARK -> DiscordDarkColors
        AppTheme.DISCORD_LIGHT -> DiscordLightColors
        AppTheme.SYSTEM_DEFAULT -> if (systemDark) DiscordDarkColors else DiscordLightColors
    }

    val m3Scheme = if (colors.isLight) {
        lightColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            background = colors.backgroundBase,
            onBackground = colors.textPrimary,
            surface = colors.glassSurfaceElevated,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.inputFill,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.divider,
            error = colors.statusError
        )
    } else {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            background = colors.backgroundBase,
            onBackground = colors.textPrimary,
            surface = colors.glassSurfaceElevated,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.inputFill,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.divider,
            error = colors.statusError
        )
    }

    CompositionLocalProvider(
        LocalRLiveColors provides colors,
        LocalUserPreferences provides preferences
    ) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = RLiveTypography,
            content = content
        )
    }
}
