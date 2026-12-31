package app.rlive.mumbai.ui.screens.settings

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.rlive.mumbai.BuildConfig
import app.rlive.mumbai.R
import app.rlive.mumbai.core.model.AppLanguage
import app.rlive.mumbai.core.model.AppTheme
import app.rlive.mumbai.core.model.DepthLevel
import app.rlive.mumbai.core.model.GradientIntensity
import app.rlive.mumbai.core.util.GeoUtils
import app.rlive.mumbai.ui.RLiveViewModel
import app.rlive.mumbai.ui.theme.FilterPillChip
import app.rlive.mumbai.ui.theme.GlassActionButton
import app.rlive.mumbai.ui.theme.GlassCard
import app.rlive.mumbai.ui.theme.GlassIconButton
import app.rlive.mumbai.ui.theme.RLiveTheme
import app.rlive.mumbai.ui.theme.SectionHeader
import app.rlive.mumbai.ui.theme.ThinGlassDivider

@Composable
fun SettingsScreen(
    viewModel: RLiveViewModel,
    onBack: () -> Unit
) {
    val c = RLiveTheme.colors
    val prefs by viewModel.preferences.collectAsState()
    val freshness by viewModel.freshness.collectAsState()
    val deviceLoc by viewModel.deviceLocation.collectAsState()

    var showAbout by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showBackendDialog by remember { mutableStateOf(false) }

    val locLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.onLocationPermissionChanged()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    onClick = onBack
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.settings),
                    style = MaterialTheme.typography.headlineSmall,
                    color = c.textPrimary
                )
            }
        }

        // APPEARANCE
        item {
            SectionHeader(title = stringResource(R.string.settings_appearance))
            Spacer(Modifier.height(8.dp))
            GlassCard(elevated = true) {
                Text(
                    text = stringResource(R.string.settings_theme),
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textPrimary
                )
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeOptionRow(
                        label = "System Default",
                        subtitle = "Follows Android Dark/Light mode (Discord themes)",
                        swatch = Color(0xFF4752C4),
                        selected = prefs.theme == AppTheme.SYSTEM_DEFAULT,
                        onClick = { viewModel.setTheme(AppTheme.SYSTEM_DEFAULT) }
                    )
                    ThemeOptionRow(
                        label = "Discord Dark",
                        subtitle = "Charcoal glass with #5865F2 blurple accent",
                        swatch = Color(0xFF1E1F22),
                        selected = prefs.theme == AppTheme.DISCORD_DARK,
                        onClick = { viewModel.setTheme(AppTheme.DISCORD_DARK) }
                    )
                    ThemeOptionRow(
                        label = "Discord Light",
                        subtitle = "Crisp #F2F3F5 surface, #FFFFFF cards, #5865F2 primary",
                        swatch = Color(0xFFF2F3F5),
                        selected = prefs.theme == AppTheme.DISCORD_LIGHT,
                        onClick = { viewModel.setTheme(AppTheme.DISCORD_LIGHT) }
                    )
                    ThemeOptionRow(
                        label = stringResource(R.string.theme_light_glass),
                        subtitle = "Pearl white & silver frosted glass",
                        swatch = Color(0xFFE3E8F0),
                        selected = prefs.theme == AppTheme.LIGHT_GLASS,
                        onClick = { viewModel.setTheme(AppTheme.LIGHT_GLASS) }
                    )
                    ThemeOptionRow(
                        label = stringResource(R.string.theme_dark_glass),
                        subtitle = "Graphite obsidian & silver highlights",
                        swatch = Color(0xFF20252D),
                        selected = prefs.theme == AppTheme.DARK_GLASS,
                        onClick = { viewModel.setTheme(AppTheme.DARK_GLASS) }
                    )
                }

                Spacer(Modifier.height(14.dp))
                ThinGlassDivider()
                Spacer(Modifier.height(10.dp))

                SettingToggleRow(
                    title = stringResource(R.string.ambient_gradient),
                    subtitle = "Optional theme-adaptive glow layer",
                    checked = prefs.ambientGradientEnabled,
                    onCheckedChange = { viewModel.setAmbientGradient(it) }
                )

                if (prefs.ambientGradientEnabled) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.gradient_intensity),
                        style = MaterialTheme.typography.labelMedium,
                        color = c.textSecondary
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterPillChip(
                            label = stringResource(R.string.intensity_soft),
                            selected = prefs.gradientIntensity == GradientIntensity.SOFT
                        ) { viewModel.setGradientIntensity(GradientIntensity.SOFT) }
                        FilterPillChip(
                            label = stringResource(R.string.intensity_balanced),
                            selected = prefs.gradientIntensity == GradientIntensity.BALANCED
                        ) { viewModel.setGradientIntensity(GradientIntensity.BALANCED) }
                        FilterPillChip(
                            label = stringResource(R.string.intensity_rich),
                            selected = prefs.gradientIntensity == GradientIntensity.RICH
                        ) { viewModel.setGradientIntensity(GradientIntensity.RICH) }
                    }
                }

                Spacer(Modifier.height(12.dp))
                ThinGlassDivider()
                Spacer(Modifier.height(10.dp))

                SettingToggleRow(
                    title = stringResource(R.string.background_motion),
                    subtitle = "Restrained ambient parallax & rail shimmer",
                    checked = prefs.backgroundMotionEnabled,
                    onCheckedChange = { viewModel.setBackgroundMotion(it) }
                )

                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.depth_3d),
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textSecondary
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterPillChip(
                        label = stringResource(R.string.depth_subtle),
                        selected = prefs.depthLevel == DepthLevel.SUBTLE
                    ) { viewModel.setDepthLevel(DepthLevel.SUBTLE) }
                    FilterPillChip(
                        label = stringResource(R.string.depth_balanced),
                        selected = prefs.depthLevel == DepthLevel.BALANCED
                    ) { viewModel.setDepthLevel(DepthLevel.BALANCED) }
                    FilterPillChip(
                        label = stringResource(R.string.depth_cinematic),
                        selected = prefs.depthLevel == DepthLevel.CINEMATIC
                    ) { viewModel.setDepthLevel(DepthLevel.CINEMATIC) }
                }
            }
        }

        // APPLICATION & PRIVACY
        item {
            SectionHeader(title = stringResource(R.string.settings_application))
            Spacer(Modifier.height(8.dp))
            GlassCard {
                Text(
                    text = stringResource(R.string.language),
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textPrimary
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        FilterPillChip(
                            label = lang.displayName,
                            selected = prefs.language == lang
                        ) { viewModel.setLanguage(lang) }
                    }
                }

                Spacer(Modifier.height(14.dp))
                ThinGlassDivider()
                Spacer(Modifier.height(10.dp))

                SettingToggleRow(
                    title = "Voluntary GPS Sharing Consent",
                    subtitle = "Opt-in anonymized session pings on Live tab (≤150m)",
                    checked = prefs.gpsSharingConsentGranted,
                    onCheckedChange = { viewModel.setGpsSharingConsent(it) }
                )

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.inputFill)
                        .clickable { showBackendDialog = true }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cross-Device GPS Backend",
                            style = MaterialTheme.typography.labelLarge,
                            color = c.textPrimary
                        )
                        Text(
                            text = prefs.communityBackendUrl.ifBlank { "Not configured (local-only mode)" },
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textSecondary
                        )
                    }
                    Text(
                        text = if (prefs.communityBackendUrl.isBlank()) "Configure" else "Edit",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.accentText
                    )
                }

                Spacer(Modifier.height(12.dp))
                ThinGlassDivider()
                Spacer(Modifier.height(10.dp))

                SettingToggleRow(
                    title = stringResource(R.string.notifications),
                    subtitle = "Timetable freshness & service alerts",
                    checked = prefs.notificationsEnabled,
                    onCheckedChange = { viewModel.setNotificationsEnabled(it) }
                )

                Spacer(Modifier.height(12.dp))
                ThinGlassDivider()
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.location_permission),
                            style = MaterialTheme.typography.titleSmall,
                            color = c.textPrimary
                        )
                        Text(
                            text = if (deviceLoc.hasPermission) "Granted (nearby stations, map & voluntary GPS)" else "Not granted",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary
                        )
                    }
                    if (!deviceLoc.hasPermission) {
                        GlassActionButton(
                            text = "Allow",
                            icon = Icons.Rounded.LocationOn,
                            onClick = {
                                locLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                ThinGlassDivider()
                Spacer(Modifier.height(10.dp))

                Text(
                    text = stringResource(R.string.offline_data),
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textPrimary
                )
                Text(
                    text = "${freshness.stationsLoaded} stations · ${freshness.tripsLoaded} trips · GTFS ${freshness.gtfsVersion}\nLast checked: ${GeoUtils.formatTimestamp(freshness.lastLocalSyncMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassActionButton(
                        text = stringResource(R.string.refresh),
                        icon = Icons.Rounded.Refresh,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.refreshFeedStatus() }
                    )
                    GlassActionButton(
                        text = stringResource(R.string.clear_recent),
                        icon = Icons.Rounded.DeleteOutline,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.clearRecentSearches() }
                    )
                }

                Spacer(Modifier.height(12.dp))
                ThinGlassDivider()
                Spacer(Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassActionButton(
                        text = stringResource(R.string.about_rlive),
                        icon = Icons.Rounded.Info,
                        modifier = Modifier.weight(1f),
                        onClick = { showAbout = true }
                    )
                    GlassActionButton(
                        text = stringResource(R.string.privacy_info),
                        icon = Icons.Rounded.Lock,
                        modifier = Modifier.weight(1f),
                        onClick = { showPrivacy = true }
                    )
                }
            }
        }
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            containerColor = c.glassSurfaceElevated,
            titleContentColor = c.textPrimary,
            textContentColor = c.textSecondary,
            title = { Text("About RLive v${BuildConfig.VERSION_NAME}") },
            text = {
                Text(
                    text = "RLive v${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE}) is a free, ad-free Mumbai rail and metro app.\n\n" +
                        "Hybrid Tracking Architecture:\n" +
                        "• Verified GPS: Only shown if an official open railway API supplies live coordinates.\n" +
                        "• Community GPS: Voluntary, anonymized passenger GPS observations (≤150m accuracy, 15 min expiry).\n" +
                        "• Estimated Location: Real GTFS timetable interpolation between consecutive OSM stations.\n" +
                        "• Tracking Unavailable: Honestly shown when no live or timetable data exists.\n\n" +
                        "Sources:\n" +
                        "• TracksideTransport Mumbai-Suburban-Rail-GTFS (msr-20261128.6).\n" +
                        "• © OpenStreetMap contributors (ODbL 1.0), MapLibre GL, OpenFreeMap.\n" +
                        "• Railway Board CC 24/2025, CC 77/2012, CC 11/2022.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = { showAbout = false }) { Text("OK", color = c.accentText) }
            }
        )
    }

    if (showBackendDialog) {
        var urlDraft by remember(prefs.communityBackendUrl) { mutableStateOf(prefs.communityBackendUrl) }
        AlertDialog(
            onDismissRequest = { showBackendDialog = false },
            containerColor = c.glassSurfaceElevated,
            titleContentColor = c.textPrimary,
            textContentColor = c.textSecondary,
            title = { Text("Cross-Device GPS Backend URL") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter your deployed RLive HTTPS backend URL (e.g., Cloudflare Worker from backend/worker.js). Leave blank for honest local-only mode.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    androidx.compose.material3.OutlinedTextField(
                        value = urlDraft,
                        onValueChange = { urlDraft = it },
                        placeholder = { Text("https://rlive-sync.<your-domain>.workers.dev") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setCommunityBackendUrl(urlDraft)
                    showBackendDialog = false
                }) { Text("Save", color = c.accentText) }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.setCommunityBackendUrl("")
                    showBackendDialog = false
                }) { Text("Local Only", color = c.textSecondary) }
            }
        )
    }

    if (showPrivacy) {
        AlertDialog(
            onDismissRequest = { showPrivacy = false },
            containerColor = c.glassSurfaceElevated,
            titleContentColor = c.textPrimary,
            textContentColor = c.textSecondary,
            title = { Text("Privacy Information") },
            text = {
                Text(
                    text = "• Completely free with zero ads, zero ad SDKs, and zero unauthorized tracking.\n" +
                        "• Voluntary GPS sharing is strictly opt-in, stops when you tap Stop or leave the app, uses a random session hash (no PII/IMEI), and rejects fixes worse than ±150m.\n" +
                        "• Community GPS pings expire after 15 minutes and stay local on your device until an authorized backend is configured.\n" +
                        "• Favourites, saved journeys, searches, and crowd reports stay locally in Room storage.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacy = false }) { Text("OK", color = c.accentText) }
            }
        )
    }
}

@Composable
private fun ThemeOptionRow(
    label: String,
    subtitle: String,
    swatch: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val c = RLiveTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) c.accent.copy(alpha = 0.14f) else c.inputFill)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) c.accent else c.glassBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(swatch)
                .border(1.dp, c.glassBorder, CircleShape)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
        if (selected) {
            Icon(
                Icons.Rounded.CheckCircle,
                contentDescription = "Selected",
                tint = c.accent,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val c = RLiveTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = c.onAccent,
                checkedTrackColor = c.accent
            )
        )
    }
}
