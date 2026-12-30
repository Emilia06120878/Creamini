package com.creamini.app.feature.vault

import androidx.biometric.BiometricPrompt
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.creamini.core.data.repo.NoteRepository
import com.creamini.core.data.security.SecurityManager
import com.creamini.core.designsystem.components.HighlightedTextBadge
import com.creamini.core.designsystem.theme.CreaminiThemeTokens
import com.creamini.core.model.Note
import com.creamini.core.model.NoteType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class VaultViewModel @Inject constructor(
    private val noteRepo: NoteRepository,
    val securityManager: SecurityManager
) : ViewModel() {
    val privateNotes: StateFlow<List<Note>> = noteRepo.observePrivateNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isVaultUnlocked: StateFlow<Boolean> = securityManager.isVaultUnlocked

    fun removeFromPrivate(noteId: String) {
        viewModelScope.launch { noteRepo.setPrivate(listOf(noteId), false) }
    }

    fun lockVault() = securityManager.lockVault()

    fun wipeAndResetVault() {
        viewModelScope.launch {
            noteRepo.wipeAllPrivateNotes()
            securityManager.clearPin()
        }
    }
}

@Composable
fun PinBiometricGateScreen(
    title: String,
    subtitle: String,
    securityManager: SecurityManager,
    biometricAllowed: Boolean,
    allowResetOnForgot: Boolean = false,
    onUnlocked: () -> Unit,
    onResetVault: (() -> Unit)? = null,
    onCancel: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val s = CreaminiThemeTokens.strings
    val hasPin = remember { securityManager.hasPinConfigured() }
    var isSettingPin by remember { mutableStateOf(!hasPin) }
    var firstSetupPin by remember { mutableStateOf<String?>(null) }
    var entered by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var lockoutSec by remember { mutableStateOf(securityManager.remainingLockoutSeconds()) }
    var showForgotDialog by remember { mutableStateOf(false) }

    LaunchedEffect(lockoutSec) {
        while (lockoutSec > 0) {
            delay(1000)
            lockoutSec = securityManager.remainingLockoutSeconds()
        }
    }

    fun triggerBiometric() {
        val activity = context as? FragmentActivity ?: return
        if (!biometricAllowed || !securityManager.canUseBiometrics()) return
        val executor = ContextCompat.getMainExecutor(context)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onUnlocked()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(s.tr("使用指纹或人脸快速解锁 Creamini", "Use fingerprint or face to unlock Creamini"))
            .setNegativeButtonText(s.tr("使用 PIN 码", "Use PIN"))
            .build()
        prompt.authenticate(info)
    }

    LaunchedEffect(Unit) {
        if (!isSettingPin && biometricAllowed && securityManager.canUseBiometrics()) {
            triggerBiometric()
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                if (onCancel != null) {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back)
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = when {
                        isSettingPin && firstSetupPin == null -> s.tr("设置 6 位数字 PIN 码", "Set a 6-digit PIN")
                        isSettingPin -> s.tr("请再次输入确认 PIN 码", "Re-enter PIN to confirm")
                        else -> title
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = when {
                        lockoutSec > 0 -> s.tr("多次输错，请 ${lockoutSec} 秒后再试", "Too many attempts. Try again in ${lockoutSec}s")
                        errorMsg != null -> errorMsg!!
                        else -> subtitle
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (errorMsg != null || lockoutSec > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(28.dp))

                // 6-dot PIN indicator
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    repeat(6) { idx ->
                        val filled = idx < entered.length
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filled) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        )
                    }
                }
            }

            // Keypad
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("BIO", "0", "DEL")
                )
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        row.forEach { key ->
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (key == "BIO" || key == "DEL") MaterialTheme.colorScheme.background
                                        else MaterialTheme.colorScheme.surface
                                    )
                                    .border(
                                        width = if (key == "BIO" || key == "DEL") 0.dp else 1.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                        shape = CircleShape
                                    )
                                    .clickable(enabled = lockoutSec == 0) {
                                        errorMsg = null
                                        when (key) {
                                            "BIO" -> if (!isSettingPin) triggerBiometric()
                                            "DEL" -> if (entered.isNotEmpty()) entered = entered.dropLast(1)
                                            else -> {
                                                if (entered.length < 6) {
                                                    entered += key
                                                    if (entered.length == 6) {
                                                        if (isSettingPin) {
                                                            if (firstSetupPin == null) {
                                                                firstSetupPin = entered
                                                                entered = ""
                                                            } else if (firstSetupPin == entered) {
                                                                securityManager.setPin(entered)
                                                                onUnlocked()
                                                            } else {
                                                                errorMsg = s.tr(
                                                                    "两次输入的 PIN 码不一致，请重试",
                                                                    "PINs do not match. Please try again"
                                                                )
                                                                firstSetupPin = null
                                                                entered = ""
                                                            }
                                                        } else {
                                                            when (val res = securityManager.verifyPin(entered)) {
                                                                SecurityManager.PinVerifyResult.Success -> onUnlocked()
                                                                is SecurityManager.PinVerifyResult.WrongPin -> {
                                                                    errorMsg = s.tr(
                                                                        "PIN 码错误，还可尝试 ${res.remainingAttempts} 次",
                                                                        "Incorrect PIN. ${res.remainingAttempts} attempts left"
                                                                    )
                                                                    entered = ""
                                                                }
                                                                is SecurityManager.PinVerifyResult.LockedOut -> {
                                                                    lockoutSec = res.secondsRemaining
                                                                    entered = ""
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                when (key) {
                                    "BIO" -> if (!isSettingPin && biometricAllowed && securityManager.canUseBiometrics()) {
                                        Icon(
                                            Icons.Default.Fingerprint,
                                            contentDescription = s.tr("生物识别解锁", "Biometric unlock"),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    "DEL" -> Icon(
                                        Icons.AutoMirrored.Filled.Backspace,
                                        contentDescription = s.delete
                                    )
                                    else -> Text(key, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                }

                if (!isSettingPin && allowResetOnForgot && onResetVault != null) {
                    TextButton(onClick = { showForgotDialog = true }) {
                        Text(
                            s.tr("忘记 PIN 码？", "Forgot PIN?"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showForgotDialog) {
        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            title = { Text(s.tr("重置私密空间？", "Reset Private Vault?")) },
            text = {
                Text(
                    s.tr(
                        "为确保绝对隐私，无法绕过 PIN 找回已加锁内容。如果确认忘记 PIN 码，重置将清空私密空间内的全部笔记并清除 PIN 密码（普通笔记不受影响）。",
                        "For strict privacy, locked content cannot be recovered without the PIN. Resetting will permanently erase all notes inside the Private Vault and clear the PIN (regular notes are unaffected)."
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showForgotDialog = false
                    onResetVault?.invoke()
                }) {
                    Text(s.tr("确认清空并重置", "Erase & Reset"), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showForgotDialog = false }) { Text(s.cancel) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateVaultScreen(
    biometricAllowed: Boolean,
    onBack: () -> Unit,
    onOpenNote: (String, Boolean) -> Unit,
    viewModel: VaultViewModel = hiltViewModel()
) {
    val s = CreaminiThemeTokens.strings
    val unlocked by viewModel.isVaultUnlocked.collectAsState()
    val notes by viewModel.privateNotes.collectAsState()

    if (!unlocked) {
        PinBiometricGateScreen(
            title = s.tr("私密空间", "Private Vault"),
            subtitle = s.tr(
                "已开启防截屏保护，内容不会出现在搜索和小组件中",
                "Screenshot protection enabled. Hidden from search and widgets."
            ),
            securityManager = viewModel.securityManager,
            biometricAllowed = biometricAllowed,
            allowResetOnForgot = true,
            onUnlocked = { viewModel.securityManager.unlockVault() },
            onResetVault = { viewModel.wipeAndResetVault() },
            onCancel = onBack
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(s.tr("私密空间", "Private Vault"))
                        HighlightedTextBadge(text = "${notes.size}")
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.lockVault()
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back)
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.lockVault() }) {
                        Icon(Icons.Default.Lock, contentDescription = s.tr("立即锁定", "Lock now"))
                    }
                }
            )
        }
    ) { padding ->
        if (notes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = s.tr(
                        "暂无私密内容，可在备忘录或 AI 记录菜单中选择「移入私密空间」",
                        "No private items yet. Choose \"Move to Private Vault\" from any memo or AI chat menu."
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(notes, key = { it.id }) { note ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenNote(note.id, note.type == NoteType.AI_CHAT) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = note.title.ifBlank { s.untitled },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = note.plainText.take(90),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                            IconButton(onClick = { viewModel.removeFromPrivate(note.id) }) {
                                Icon(
                                    Icons.Default.LockOpen,
                                    contentDescription = s.tr("移出私密空间", "Move out of vault")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
