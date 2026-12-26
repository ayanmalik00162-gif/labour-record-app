package com.madni.labourrecord.ui.screens.backup

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.madni.labourrecord.data.local.BackupHistoryEntity
import com.madni.labourrecord.ui.components.BrandTopAppBar
import com.madni.labourrecord.ui.components.EmptyStateView
import com.madni.labourrecord.ui.theme.*
import com.madni.labourrecord.util.Formatters

@Composable
fun BackupRestoreScreen(
    history: List<BackupHistoryEntity>,
    autoBackupEnabled: Boolean,
    isBusy: Boolean,
    onBack: () -> Unit,
    onToggleAutoBackup: (Boolean) -> Unit,
    onCreateLocalBackup: ((Result<BackupHistoryEntity>) -> Unit) -> Unit,
    onExportToUri: (Uri, (Result<BackupHistoryEntity>) -> Unit) -> Unit,
    onRestoreLocal: (String, (Result<Int>) -> Unit) -> Unit,
    onRestoreUri: (Uri, (Result<Int>) -> Unit) -> Unit,
    onMessage: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var pendingRestoreLocal by remember { mutableStateOf<BackupHistoryEntity?>(null) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            onExportToUri(uri) { res ->
                res.onSuccess { onMessage("${strings.backupCreated}: ${it.recordCount} ${strings.recordsLabel}") }
                    .onFailure { onMessage(it.message ?: strings.error) }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
        }
    }

    Scaffold(
        topBar = { BrandTopAppBar(title = strings.backupTitle, onBack = onBack) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                onCreateLocalBackup { res ->
                                    res.onSuccess { onMessage("${strings.backupCreated}: ${it.fileName}") }
                                        .onFailure { onMessage(it.message ?: strings.error) }
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandDarkGreen, contentColor = Color.White)
                        ) {
                            Icon(Icons.Default.Backup, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.createBackup)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    exportLauncher.launch("LabourRecord_Backup_${Formatters.todayIso()}.lrbak")
                                },
                                enabled = !isBusy,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.exportToStorage, style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { importLauncher.launch(arrayOf("*/*")) },
                                enabled = !isBusy,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.DownloadForOffline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.importFromStorage, style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(strings.autoLocalBackup, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                Text(
                                    "Safe checksum-verified .lrbak format",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = autoBackupEnabled, onCheckedChange = onToggleAutoBackup)
                        }
                    }
                }
            }

            if (isBusy) {
                item {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            item {
                Text(strings.backupHistory, style = MaterialTheme.typography.titleMedium)
            }

            if (history.isEmpty()) {
                item { EmptyStateView(strings.noData, Icons.Default.History) }
            } else {
                items(history, key = { it.id }) { item ->
                    val canRestoreLocal = item.filePath.startsWith("/") && item.status == "SUCCESS"
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(item.fileName, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                Text(
                                    "${Formatters.formatTimestamp(item.createdAt)} • ${item.backupType}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "${item.recordCount} ${strings.recordsLabel} • ${Formatters.formatFileSize(item.fileSizeBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BrandForestGreen
                                )
                            }
                            if (canRestoreLocal) {
                                TextButton(onClick = { pendingRestoreLocal = item }) {
                                    Text(strings.restoreBackup)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingRestoreLocal?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingRestoreLocal = null },
            icon = { Icon(Icons.Default.Restore, contentDescription = null, tint = BrandDarkGreen) },
            title = { Text(strings.restoreConfirmTitle) },
            text = { Text("${target.fileName}\n\n${strings.restoreConfirmMsg}") },
            confirmButton = {
                Button(onClick = {
                    val path = target.filePath
                    pendingRestoreLocal = null
                    onRestoreLocal(path) { res ->
                        res.onSuccess { count -> onMessage("${strings.restoreCompleted} ($count ${strings.recordsLabel})") }
                            .onFailure { onMessage(it.message ?: strings.error) }
                    }
                }) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreLocal = null }) { Text(strings.cancel) }
            }
        )
    }

    pendingRestoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            icon = { Icon(Icons.Default.Restore, contentDescription = null, tint = BrandDarkGreen) },
            title = { Text(strings.restoreConfirmTitle) },
            text = { Text(strings.restoreConfirmMsg) },
            confirmButton = {
                Button(onClick = {
                    pendingRestoreUri = null
                    onRestoreUri(uri) { res ->
                        res.onSuccess { count -> onMessage("${strings.restoreCompleted} ($count ${strings.recordsLabel})") }
                            .onFailure { onMessage(it.message ?: strings.error) }
                    }
                }) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreUri = null }) { Text(strings.cancel) }
            }
        )
    }
}
