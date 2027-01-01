package com.creamini.app

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.creamini.core.data.reminder.ReminderScheduler
import com.creamini.core.designsystem.i18n.resolveIsEnglish
import com.creamini.core.designsystem.theme.ResolvedTheme
import com.creamini.core.designsystem.theme.resolveHighlightPalette
import com.creamini.core.designsystem.theme.resolveTheme
import com.creamini.core.model.LaunchTab
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private val mainViewModel: MainViewModel by viewModels()

    private var isPrivateScreen by mutableStateOf(false)
    private var hasWindowFocus by mutableStateOf(true)
    private var inMultiWindowMode by mutableStateOf(false)

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        syncWindowFlags()

        setContent {
            val prefs by mainViewModel.preferences.collectAsState()
            val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
            val resolved = resolveTheme(prefs.themeMode, prefs.dayThemePreference, systemDark)
            val isDarkTheme = resolved == ResolvedTheme.DARK
            val view = LocalView.current

            SideEffect {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDarkTheme
                controller.isAppearanceLightNavigationBars = !isDarkTheme
                @Suppress("DEPRECATION")
                run {
                    window.statusBarColor = AndroidColor.TRANSPARENT
                    window.navigationBarColor = AndroidColor.TRANSPARENT
                }
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                }
            }

            // Bound directly to persisted DataStore preference (no split SharedPreferences state)
            val blurEnabled = prefs.blurInRecents

            LaunchedEffect(blurEnabled, isPrivateScreen) {
                syncWindowFlags()
            }

            val isEnglish = resolveIsEnglish(prefs.language, Locale.getDefault().language)

            Box(modifier = Modifier.fillMaxSize()) {
                CreaminiAppShell(
                    mainViewModel = mainViewModel,
                    windowSizeClass = calculateWindowSizeClass(this@MainActivity),
                    onPrivateScreenVisibilityChanged = { visible ->
                        isPrivateScreen = visible
                        syncWindowFlags()
                    }
                )

                val showShield = blurEnabled && !hasWindowFocus && !inMultiWindowMode
                if (showShield) {
                    PrivacyShieldOverlay(
                        bgColor = when (resolved) {
                            ResolvedTheme.CREAM -> Color(0xFFFAF6F0)
                            ResolvedTheme.LIGHT -> Color(0xFFF7F8FA)
                            ResolvedTheme.DARK -> Color(0xFF131316)
                        },
                        textColor = when (resolved) {
                            ResolvedTheme.CREAM -> Color(0xFF2E2620)
                            ResolvedTheme.LIGHT -> Color(0xFF181C24)
                            ResolvedTheme.DARK -> Color(0xFFECEEF2)
                        },
                        accentColor = if (prefs.applyHighlightAsAppAccent) {
                            resolveHighlightPalette(prefs.highlightColorKey, resolved).accentPrimary
                        } else {
                            when (resolved) {
                                ResolvedTheme.CREAM -> Color(0xFFBF7E45)
                                ResolvedTheme.LIGHT -> Color(0xFF4A6FA5)
                                ResolvedTheme.DARK -> Color(0xFFDFB16B)
                            }
                        },
                        subtitle = if (isEnglish) "Privacy protection is active" else "已开启后台隐私保护"
                    )
                }
            }
        }

        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        inMultiWindowMode = isInMultiWindowMode
        mainViewModel.onForegrounded()
        syncWindowFlags()
    }

    override fun onStop() {
        mainViewModel.onBackgrounded()
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        hasWindowFocus = hasFocus
        syncWindowFlags()
    }

    override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig)
        inMultiWindowMode = isInMultiWindowMode
    }

    private fun syncWindowFlags() {
        val blur = mainViewModel.preferences.value.blurInRecents
        val shouldSecure = isPrivateScreen || blur
        window.decorView.post {
            if (shouldSecure) {
                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(EXTRA_INTENT_HANDLED, false)) return

        var handled = false
        when (intent.action) {
            ACTION_NEW_MEMO -> {
                mainViewModel.emitNavCommand(AppNavCommand.CreateNewMemo)
                handled = true
            }

            ACTION_NEW_TODO -> {
                mainViewModel.emitNavCommand(AppNavCommand.CreateNewTodo)
                handled = true
            }

            ACTION_NEW_EVENT -> {
                mainViewModel.emitNavCommand(AppNavCommand.CreateNewEvent)
                handled = true
            }

            ACTION_IMPORT_MD -> {
                mainViewModel.emitNavCommand(AppNavCommand.OpenImportMd)
                handled = true
            }

            ACTION_OPEN_CALENDAR -> {
                mainViewModel.emitNavCommand(AppNavCommand.SwitchTab(LaunchTab.CALENDAR))
                handled = true
            }

            Intent.ACTION_SEND -> {
                val streamUri = getParcelableExtraCompat(intent, Intent.EXTRA_STREAM, Uri::class.java)
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (streamUri != null) {
                    mainViewModel.handleIncomingUri(streamUri, intent.type)
                    handled = true
                } else if (!sharedText.isNullOrBlank()) {
                    mainViewModel.handleIncomingSharedText(intent.getStringExtra(Intent.EXTRA_SUBJECT), sharedText)
                    handled = true
                }
            }

            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = getParcelableArrayListExtraCompat(intent, Intent.EXTRA_STREAM)
                if (!uris.isNullOrEmpty()) {
                    uris.forEach { uri -> mainViewModel.handleIncomingUri(uri, intent.type) }
                    handled = true
                }
            }

            Intent.ACTION_VIEW -> {
                val uri = intent.data
                if (uri != null) {
                    mainViewModel.handleIncomingUri(uri, intent.type ?: "text/markdown")
                    handled = true
                }
            }
        }

        val openNoteId = intent.getStringExtra(EXTRA_OPEN_NOTE_ID)
        if (!openNoteId.isNullOrBlank()) {
            mainViewModel.emitNavCommand(
                AppNavCommand.OpenNote(noteId = openNoteId, isAiChat = intent.getBooleanExtra("open_is_ai_chat", false))
            )
            handled = true
        }

        val reminderTargetType = intent.getStringExtra(ReminderScheduler.EXTRA_TARGET_TYPE)
        val reminderTargetId = intent.getStringExtra(ReminderScheduler.EXTRA_TARGET_ID)
        if (!reminderTargetType.isNullOrBlank() && !reminderTargetId.isNullOrBlank()) {
            when (reminderTargetType) {
                "MEMO" -> mainViewModel.emitNavCommand(AppNavCommand.OpenNote(reminderTargetId, isAiChat = false))
                "AI_CHAT" -> mainViewModel.emitNavCommand(AppNavCommand.OpenNote(reminderTargetId, isAiChat = true))
                "TODO" -> mainViewModel.emitNavCommand(AppNavCommand.SwitchTab(LaunchTab.TODO))
                "EVENT" -> mainViewModel.emitNavCommand(AppNavCommand.SwitchTab(LaunchTab.CALENDAR))
            }
            handled = true
        }

        if (handled) {
            intent.putExtra(EXTRA_INTENT_HANDLED, true)
        }
    }

    private fun <T> getParcelableExtraCompat(intent: Intent, name: String, clazz: Class<T>): T? {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(name, clazz)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(name)
        }
    }

    private fun getParcelableArrayListExtraCompat(intent: Intent, name: String): ArrayList<Uri>? {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(name, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayListExtra(name)
        }
    }

    companion object {
        const val ACTION_NEW_MEMO = "com.creamini.action.NEW_MEMO"
        const val ACTION_NEW_TODO = "com.creamini.action.NEW_TODO"
        const val ACTION_NEW_EVENT = "com.creamini.action.NEW_EVENT"
        const val ACTION_IMPORT_MD = "com.creamini.action.IMPORT_MD"
        const val ACTION_OPEN_CALENDAR = "com.creamini.action.OPEN_CALENDAR"
        private const val EXTRA_OPEN_NOTE_ID = "open_note_id"
        private const val EXTRA_INTENT_HANDLED = "com.creamini.app.internal.INTENT_HANDLED"
    }
}

@Composable
private fun PrivacyShieldOverlay(
    bgColor: Color,
    textColor: Color,
    accentColor: Color,
    subtitle: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { /* Swallow touches while shielded */ },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Creamini",
                color = textColor,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                color = textColor.copy(alpha = 0.6f),
                fontSize = 12.sp
            )
        }
    }
}
