package app.rlive.mumbai.core.model

enum class AppTheme(val key: String, val label: String) {
    SYSTEM_DEFAULT("system_default", "System Default"),
    DISCORD_DARK("discord_dark", "Discord Dark"),
    DISCORD_LIGHT("discord_light", "Discord Light"),
    LIGHT_GLASS("light_glass", "Liquid Glass Light"),
    DARK_GLASS("dark_glass", "Liquid Glass Dark");

    fun resolveEffective(isSystemDark: Boolean): AppTheme = when (this) {
        SYSTEM_DEFAULT -> if (isSystemDark) DISCORD_DARK else DISCORD_LIGHT
        else -> this
    }

    companion object {
        fun fromKey(key: String?): AppTheme =
            entries.firstOrNull { it.key == key } ?: DARK_GLASS
    }
}

enum class GradientIntensity(val key: String, val alphaScale: Float) {
    SOFT("soft", 0.45f),
    BALANCED("balanced", 0.78f),
    RICH("rich", 1.0f);

    companion object {
        fun fromKey(key: String?): GradientIntensity =
            entries.firstOrNull { it.key == key } ?: BALANCED
    }
}

enum class DepthLevel(val key: String, val parallaxPx: Float, val scaleRange: Float) {
    SUBTLE("subtle", 10f, 1.02f),
    BALANCED("balanced", 24f, 1.05f),
    CINEMATIC("cinematic", 42f, 1.08f);

    companion object {
        fun fromKey(key: String?): DepthLevel =
            entries.firstOrNull { it.key == key } ?: BALANCED
    }
}

enum class AppLanguage(val code: String, val displayName: String) {
    ENGLISH("en", "English"),
    HINDI("hi", "हिन्दी"),
    MARATHI("mr", "मराठी");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

data class UserPreferences(
    val theme: AppTheme = AppTheme.DARK_GLASS,
    val ambientGradientEnabled: Boolean = true,
    val gradientIntensity: GradientIntensity = GradientIntensity.BALANCED,
    val backgroundMotionEnabled: Boolean = true,
    val depthLevel: DepthLevel = DepthLevel.BALANCED,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val notificationsEnabled: Boolean = true,
    val shareAnonymousCrowdReports: Boolean = false,
    val gpsSharingConsentGranted: Boolean = false,
    val communityBackendUrl: String = ""
)
