package com.log.chromecctshare

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val DefaultLightColors = lightColorScheme(
    primary = Color(0xFF0B57D0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD3E3FD),
    onPrimaryContainer = Color(0xFF041E49),
    secondary = Color(0xFF00639B),
    secondaryContainer = Color(0xFFC2E7FF),
    onSecondaryContainer = Color(0xFF001D35),
    background = Color(0xFFF8FAFD),
    onBackground = Color(0xFF1A1C1E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1C1E),
    surfaceVariant = Color(0xFFF0F4F9),
    onSurfaceVariant = Color(0xFF444746),
    outline = Color(0xFFC4C7C5),
    outlineVariant = Color(0xFFE1E6EE)
)

private val DefaultDarkColors = darkColorScheme(
    primary = Color(0xFFA8C7FA),
    onPrimary = Color(0xFF062E6F),
    primaryContainer = Color(0xFF0842A0),
    onPrimaryContainer = Color(0xFFD3E3FD),
    secondary = Color(0xFF7FCFFF),
    secondaryContainer = Color(0xFF004A77),
    onSecondaryContainer = Color(0xFFC2E7FF),
    background = Color(0xFF111318),
    onBackground = Color(0xFFE2E2E9),
    surface = Color(0xFF1B1D24),
    onSurface = Color(0xFFE2E2E9),
    surfaceVariant = Color(0xFF252831),
    onSurfaceVariant = Color(0xFFC4C6D0),
    outline = Color(0xFF44474F),
    outlineVariant = Color(0xFF2E313B)
)

private data class BrowserChannelInfo(
    val label: String,
    val packageName: String,
    val versionName: String?
)

class SettingsActivity : ComponentActivity() {

    private var prefs: SharedPreferences? = null
    private var moduleActive by mutableStateOf(false)
    private var enableNativeShare by mutableStateOf(true)
    private var interceptCustomButtons by mutableStateOf(true)
    private var hijackAllButtons by mutableStateOf(false)
    private var extraKeywords by mutableStateOf("")
    private var browsers by mutableStateOf<List<BrowserChannelInfo>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        refreshState()

        setContent {
            val darkTheme = isSystemInDarkTheme()
            val context = LocalContext.current
            val colorScheme = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                    if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                }
                darkTheme -> DefaultDarkColors
                else -> DefaultLightColors
            }

            MaterialTheme(colorScheme = colorScheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    SettingsScreen(
                        moduleActive = moduleActive,
                        enableNativeShare = enableNativeShare,
                        interceptCustomButtons = interceptCustomButtons,
                        hijackAllButtons = hijackAllButtons,
                        extraKeywords = extraKeywords,
                        browsers = browsers,
                        onNativeShareChange = { checked ->
                            enableNativeShare = checked
                            prefs?.edit()?.putBoolean(MainHook.KEY_ENABLE_NATIVE_CCT_SHARE, checked)?.apply()
                        },
                        onInterceptChange = { checked ->
                            interceptCustomButtons = checked
                            prefs?.edit()?.putBoolean(MainHook.KEY_INTERCEPT_CUSTOM_SHARE_BUTTONS, checked)?.apply()
                        },
                        onHijackAllChange = { checked ->
                            hijackAllButtons = checked
                            prefs?.edit()?.putBoolean(MainHook.KEY_HIJACK_ALL_TOOLBAR_BUTTONS, checked)?.apply()
                        },
                        onExtraKeywordsChange = { text ->
                            extraKeywords = text
                            prefs?.edit()?.putString(MainHook.KEY_EXTRA_SHARE_KEYWORDS, text)?.apply()
                        },
                        onOpenAppInfo = { pkg -> openAppDetails(this, pkg) }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshState()
    }

    @Suppress("DEPRECATION")
    private fun refreshState() {
        moduleActive = try {
            prefs = getSharedPreferences(MainHook.PREFS_NAME, MODE_WORLD_READABLE)
            true
        } catch (_: SecurityException) {
            prefs = getSharedPreferences(MainHook.PREFS_NAME, MODE_PRIVATE)
            false
        }

        enableNativeShare = prefs?.getBoolean(MainHook.KEY_ENABLE_NATIVE_CCT_SHARE, true) ?: true
        interceptCustomButtons = prefs?.getBoolean(MainHook.KEY_INTERCEPT_CUSTOM_SHARE_BUTTONS, true) ?: true
        hijackAllButtons = prefs?.getBoolean(MainHook.KEY_HIJACK_ALL_TOOLBAR_BUTTONS, false) ?: false
        extraKeywords = prefs?.getString(MainHook.KEY_EXTRA_SHARE_KEYWORDS, "").orEmpty()

        val channels = listOf(
            "Chrome" to "com.android.chrome",
            "Chrome Beta" to "com.chrome.beta",
            "Chrome Dev" to "com.chrome.dev",
            "Chrome Canary" to "com.chrome.canary"
        )
        browsers = channels.map { (label, pkg) ->
            val ver = runCatching { packageManager.getPackageInfo(pkg, 0).versionName }.getOrNull()
            BrowserChannelInfo(label = label, packageName = pkg, versionName = ver)
        }
    }

    private fun openAppDetails(context: Context, packageName: String) {
        runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
            }
            context.startActivity(intent)
        }
    }
}

@Composable
private fun SettingsScreen(
    moduleActive: Boolean,
    enableNativeShare: Boolean,
    interceptCustomButtons: Boolean,
    hijackAllButtons: Boolean,
    extraKeywords: String,
    browsers: List<BrowserChannelInfo>,
    onNativeShareChange: (Boolean) -> Unit,
    onInterceptChange: (Boolean) -> Unit,
    onHijackAllChange: (Boolean) -> Unit,
    onExtraKeywordsChange: (String) -> Unit,
    onOpenAppInfo: (String) -> Unit
) {
    val primaryInstalledPkg = browsers.firstOrNull { it.versionName != null }?.packageName

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Brand Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BrandIconBadge(modifier = Modifier.size(54.dp))
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.3).sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = stringResource(R.string.header_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // LSPosed Status Banner Card
        StatusCard(
            active = moduleActive,
            primaryInstalledChromePkg = primaryInstalledPkg,
            onOpenAppInfo = onOpenAppInfo
        )

        // Section: Share Behavior
        SectionTitle(text = stringResource(R.string.section_behavior))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column {
                SwitchPreferenceRow(
                    title = stringResource(R.string.pref_native_title),
                    subtitle = stringResource(R.string.pref_native_desc),
                    checked = enableNativeShare,
                    enabled = true,
                    onCheckedChange = onNativeShareChange
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                SwitchPreferenceRow(
                    title = stringResource(R.string.pref_intercept_title),
                    subtitle = stringResource(R.string.pref_intercept_desc),
                    checked = interceptCustomButtons,
                    enabled = enableNativeShare,
                    onCheckedChange = onInterceptChange
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                SwitchPreferenceRow(
                    title = stringResource(R.string.pref_hijack_all_title),
                    subtitle = stringResource(R.string.pref_hijack_all_desc),
                    checked = hijackAllButtons,
                    enabled = enableNativeShare && interceptCustomButtons,
                    onCheckedChange = onHijackAllChange
                )
            }
        }

        // Section: Custom Match Rules
        SectionTitle(text = stringResource(R.string.section_keywords))
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (enableNativeShare && interceptCustomButtons && !hijackAllButtons) 1f else 0.55f),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                OutlinedTextField(
                    value = extraKeywords,
                    onValueChange = onExtraKeywordsChange,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = enableNativeShare && interceptCustomButtons && !hijackAllButtons,
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    label = { Text(stringResource(R.string.keywords_label)) },
                    placeholder = { Text(stringResource(R.string.keywords_placeholder)) }
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.keywords_helper),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Section: Supported Browsers
        SectionTitle(text = stringResource(R.string.section_scope))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column {
                browsers.forEachIndexed { index, info ->
                    val installed = info.versionName != null
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .let { mod ->
                                if (installed) mod.clickable { onOpenAppInfo(info.packageName) } else mod
                            }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = info.label,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = info.packageName,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (installed) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ) {
                            Text(
                                text = info.versionName ?: stringResource(R.string.browser_not_installed),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = if (installed) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                    if (index < browsers.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun StatusCard(
    active: Boolean,
    primaryInstalledChromePkg: String?,
    onOpenAppInfo: (String) -> Unit
) {
    val containerColor = if (active) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f)
    }
    val contentColor = if (active) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onErrorContainer
    }
    val dotColor = if (active) Color(0xFF1E8E3E) else MaterialTheme.colorScheme.error

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = containerColor
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(
                        if (active) R.string.status_active_title else R.string.status_inactive_title
                    ),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = contentColor
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(
                    if (active) R.string.status_active_desc else R.string.status_inactive_desc
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor.copy(alpha = 0.88f)
            )
            if (primaryInstalledChromePkg != null) {
                Spacer(modifier = Modifier.height(14.dp))
                FilledTonalButton(
                    onClick = { onOpenAppInfo(primaryInstalledChromePkg) },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = stringResource(R.string.action_chrome_app_info),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(start = 6.dp, top = 4.dp),
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun SwitchPreferenceRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { mod -> if (enabled) mod.clickable { onCheckedChange(!checked) } else mod }
            .alpha(if (enabled) 1f else 0.48f)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = if (enabled) onCheckedChange else null,
            enabled = enabled
        )
    }
}

@Composable
private fun BrandIconBadge(modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF2575FC), Color(0xFF0B57D0), Color(0xFF062E6F))
                )
            )
    ) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.055f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Browser card outline
        drawRoundRect(
            color = Color.White.copy(alpha = 0.92f),
            topLeft = Offset(w * 0.17f, h * 0.22f),
            size = Size(w * 0.52f, h * 0.46f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
            style = stroke
        )
        // Top tab bar indicator
        drawLine(
            color = Color(0xFFA8C7FA),
            start = Offset(w * 0.26f, h * 0.31f),
            end = Offset(w * 0.44f, h * 0.31f),
            strokeWidth = w * 0.048f,
            cap = StrokeCap.Round
        )

        // Target phone silhouette
        drawRoundRect(
            color = Color(0xFF0842A0),
            topLeft = Offset(w * 0.56f, h * 0.38f),
            size = Size(w * 0.27f, h * 0.42f),
            cornerRadius = CornerRadius(w * 0.07f, w * 0.07f)
        )
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.56f, h * 0.38f),
            size = Size(w * 0.27f, h * 0.42f),
            cornerRadius = CornerRadius(w * 0.07f, w * 0.07f),
            style = stroke
        )

        // Arrow into phone
        val arrowPath = Path().apply {
            moveTo(w * 0.31f, h * 0.52f)
            lineTo(w * 0.49f, h * 0.52f)
            moveTo(w * 0.43f, h * 0.45f)
            lineTo(w * 0.50f, h * 0.52f)
            lineTo(w * 0.43f, h * 0.59f)
        }
        drawPath(
            path = arrowPath,
            color = Color(0xFF7FCFFF),
            style = Stroke(width = w * 0.058f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
