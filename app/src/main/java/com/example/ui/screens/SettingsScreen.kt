package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AdminEntity
import com.example.data.local.AppSettingsEntity
import com.example.data.local.AuditLogEntity
import com.example.ui.components.AuditHistoryBottomSheet
import com.example.util.LocalAppStrings
import com.example.util.MoneyUtils

@Composable
fun SettingsScreen(
    admin: AdminEntity,
    settings: AppSettingsEntity,
    auditLogs: List<AuditLogEntity>,
    isBusy: Boolean,
    onOpenReports: () -> Unit,
    onChangePassword: (current: String, newPass: String, confirm: String, onDone: (Boolean, String) -> Unit) -> Unit,
    onUpdatePin: (newPin: String?, enabled: Boolean, onDone: (Boolean, String) -> Unit) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onLockApp: () -> Unit,
    onSetLanguage: (String) -> Unit,
    onSetThemeMode: (String) -> Unit,
    onExportBackup: (android.net.Uri) -> Unit,
    onRestoreBackup: (android.net.Uri) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showAuditSheet by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<android.net.Uri?>(null) }

    val biometricAvailable = remember(context) {
        val bm = BiometricManager.from(context)
        bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    val backupCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) onExportBackup(uri)
    }

    val restoreOpenLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) pendingRestoreUri = uri
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = strings.settingsTitle,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            if (isBusy) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }

        // Reports Center Entry
        item {
            SettingsCard(title = strings.reportsSection) {
                SettingsRow(
                    icon = Icons.Default.Assessment,
                    title = strings.reportsTitle,
                    subtitle = strings.openReportsCenter,
                    onClick = onOpenReports,
                    modifier = Modifier.testTag("settings_open_reports")
                )
            }
        }

        // Security Section (Single Admin)
        item {
            SettingsCard(title = strings.securitySection) {
                SettingsRow(
                    icon = Icons.Default.AdminPanelSettings,
                    title = "${strings.username}: ${admin.username}",
                    subtitle = "Single local administrator account",
                    onClick = null
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp))
                SettingsRow(
                    icon = Icons.Default.Key,
                    title = strings.changePassword,
                    subtitle = "Update local admin password",
                    onClick = { showChangePasswordDialog = true },
                    modifier = Modifier.testTag("settings_change_password")
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showPinDialog = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Pin, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.appPinLock, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (admin.isPinEnabled) "PIN enabled • Tap to change" else strings.setOrChangePin,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = admin.isPinEnabled,
                        onCheckedChange = { checked ->
                            if (checked && admin.pinHash.isNullOrEmpty()) {
                                showPinDialog = true
                            } else {
                                onUpdatePin(null, checked) { _, _ -> }
                            }
                        }
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.biometricLock, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (biometricAvailable) "Use fingerprint / face unlock" else "Biometrics not enrolled on this device",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = admin.isBiometricEnabled,
                        enabled = biometricAvailable,
                        onCheckedChange = onToggleBiometric
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp))
                SettingsRow(
                    icon = Icons.Default.History,
                    title = strings.auditLogTitle,
                    subtitle = "${auditLogs.size} recorded entries",
                    onClick = { showAuditSheet = true },
                    modifier = Modifier.testTag("settings_audit_log")
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp))
                SettingsRow(
                    icon = Icons.Default.Lock,
                    title = strings.lockNow,
                    subtitle = "Return immediately to Admin Sign In",
                    onClick = onLockApp,
                    modifier = Modifier.testTag("settings_lock_now")
                )
            }
        }

        // Language & Theme
        item {
            SettingsCard(title = strings.appearanceLanguageSection) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(strings.languageLabel, style = MaterialTheme.typography.titleSmall)
                    }
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = settings.languageCode == "en",
                            onClick = { onSetLanguage("en") },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            modifier = Modifier.testTag("lang_en_button")
                        ) { Text(strings.english) }
                        SegmentedButton(
                            selected = settings.languageCode == "gu",
                            onClick = { onSetLanguage("gu") },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            modifier = Modifier.testTag("lang_gu_button")
                        ) { Text(strings.gujarati, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }

                    HorizontalDivider()

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(strings.themeLabel, style = MaterialTheme.typography.titleSmall)
                    }
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = settings.themeMode == "SYSTEM",
                            onClick = { onSetThemeMode("SYSTEM") },
                            shape = SegmentedButtonDefaults.itemShape(0, 3)
                        ) { Text(strings.themeSystem) }
                        SegmentedButton(
                            selected = settings.themeMode == "LIGHT",
                            onClick = { onSetThemeMode("LIGHT") },
                            shape = SegmentedButtonDefaults.itemShape(1, 3)
                        ) { Text(strings.themeLight) }
                        SegmentedButton(
                            selected = settings.themeMode == "DARK",
                            onClick = { onSetThemeMode("DARK") },
                            shape = SegmentedButtonDefaults.itemShape(2, 3)
                        ) { Text(strings.themeDark) }
                    }
                }
            }
        }

        // Offline Backup & Restore
        item {
            SettingsCard(title = strings.backupRestoreSection) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "${strings.lastBackupLabel}: " + if (settings.lastBackupTimestamp > 0L) {
                            MoneyUtils.formatDateTime(settings.lastBackupTimestamp)
                        } else strings.neverBackedUp,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            backupCreateLauncher.launch("MyAccountingBook_Backup_${System.currentTimeMillis()}.zip")
                        },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().testTag("backup_database_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.backupDatabase)
                    }
                    Text(
                        text = strings.backupSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            restoreOpenLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                        },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().testTag("restore_database_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.restoreDatabase)
                    }
                    Text(
                        text = strings.restoreSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showChangePasswordDialog) {
        var currentPass by remember { mutableStateOf("") }
        var newPass by remember { mutableStateOf("") }
        var confirmPass by remember { mutableStateOf("") }
        var dialogError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showChangePasswordDialog = false },
            title = { Text(strings.changePassword) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = currentPass,
                        onValueChange = { currentPass = it; dialogError = null },
                        label = { Text(strings.currentPassword) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPass,
                        onValueChange = { newPass = it; dialogError = null },
                        label = { Text(strings.newPassword) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPass,
                        onValueChange = { confirmPass = it; dialogError = null },
                        label = { Text(strings.confirmPassword) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!dialogError.isNullOrBlank()) {
                        Text(dialogError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onChangePassword(currentPass, newPass, confirmPass) { ok, msg ->
                        if (ok) showChangePasswordDialog = false else dialogError = msg
                    }
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showChangePasswordDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showPinDialog) {
        var pin by remember { mutableStateOf("") }
        var dialogError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(strings.setOrChangePin) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { value ->
                            if (value.length <= 4 && value.all { it.isDigit() }) {
                                pin = value
                                dialogError = null
                            }
                        },
                        label = { Text(strings.enterPin) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!dialogError.isNullOrBlank()) {
                        Text(dialogError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdatePin(pin, true) { ok, msg ->
                        if (ok) showPinDialog = false else dialogError = msg
                    }
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (pendingRestoreUri != null) {
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            title = { Text(strings.restoreDatabase) },
            text = { Text("Restoring this backup will replace your current local database and attach all images from the ZIP file. Continue?") },
            confirmButton = {
                Button(onClick = {
                    val uri = pendingRestoreUri!!
                    pendingRestoreUri = null
                    onRestoreBackup(uri)
                }) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreUri = null }) { Text(strings.cancel) }
            }
        )
    }

    if (showAuditSheet) {
        AuditHistoryBottomSheet(
            title = strings.auditLogTitle,
            logs = auditLogs,
            onDismiss = { showAuditSheet = false }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 6.dp, start = 4.dp)
        )
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (onClick != null) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
