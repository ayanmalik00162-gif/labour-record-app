package com.madni.labourrecord.ui.screens.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.madni.labourrecord.R
import com.madni.labourrecord.data.local.SettingsEntity
import com.madni.labourrecord.domain.calculator.WageCalculator
import com.madni.labourrecord.domain.model.AppLanguage
import com.madni.labourrecord.domain.model.ThemeMode
import com.madni.labourrecord.ui.components.BrandTopAppBar
import com.madni.labourrecord.ui.components.DeveloperCreditBadge
import com.madni.labourrecord.ui.theme.*
import com.madni.labourrecord.util.Formatters

@Composable
fun SettingsScreen(
    settings: SettingsEntity,
    onBack: () -> Unit,
    onSwitchLanguage: (AppLanguage) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSaveCompany: (
        companyName: String,
        contractorName: String,
        phone: String,
        address: String,
        currencySymbol: String,
        defaultStdHoursMinutes: Long,
        defaultOtMultiplierBps: Long,
        onDone: () -> Unit
    ) -> Unit,
    onPickLogoUri: (Uri) -> Unit,
    onRemoveLogo: () -> Unit,
    onSetPin: (String, () -> Unit) -> Unit,
    onClearPin: (() -> Unit) -> Unit,
    onLoadSampleData: (() -> Unit) -> Unit,
    onOpenAbout: () -> Unit,
    onMessage: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val currentLang = AppLanguage.fromCode(settings.language)
    val currentTheme = ThemeMode.fromCode(settings.themeMode)

    var companyName by remember(settings.companyName) { mutableStateOf(settings.companyName) }
    var contractorName by remember(settings.contractorName) { mutableStateOf(settings.contractorName) }
    var phone by remember(settings.companyPhone) { mutableStateOf(settings.companyPhone) }
    var address by remember(settings.companyAddress) { mutableStateOf(settings.companyAddress) }
    var currencySymbol by remember(settings.currencySymbol) { mutableStateOf(settings.currencySymbol) }
    var stdHoursText by remember(settings.defaultStandardHoursMinutes) {
        mutableStateOf(Formatters.formatHours(settings.defaultStandardHoursMinutes))
    }
    var multText by remember(settings.defaultOvertimeMultiplierBps) {
        mutableStateOf(Formatters.decimalHoursString(settings.defaultOvertimeMultiplierBps, 100L))
    }

    var showPinDialog by remember { mutableStateOf(false) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            onPickLogoUri(uri)
            onMessage(strings.success)
        }
    }

    Scaffold(
        topBar = { BrandTopAppBar(title = strings.settingsTitle, onBack = onBack) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Language Switch Section
            SettingsCard(title = strings.languageLabel, icon = Icons.Default.Language) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = currentLang == AppLanguage.ENGLISH,
                        onClick = { onSwitchLanguage(AppLanguage.ENGLISH) },
                        label = { Text("English (LTR)") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = currentLang == AppLanguage.URDU,
                        onClick = { onSwitchLanguage(AppLanguage.URDU) },
                        label = { Text("اردو (RTL)") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Theme Mode
            SettingsCard(title = strings.themeModeLabel, icon = Icons.Default.Palette) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        ThemeMode.LIGHT to strings.lightMode,
                        ThemeMode.DARK to strings.darkMode,
                        ThemeMode.SYSTEM to strings.systemMode
                    ).forEach { (m, lbl) ->
                        FilterChip(
                            selected = currentTheme == m,
                            onClick = { onSetThemeMode(m) },
                            label = { Text(lbl) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Company & Wage Defaults
            SettingsCard(title = strings.companyProfile, icon = Icons.Default.Business) {
                OutlinedTextField(
                    value = companyName,
                    onValueChange = { companyName = it },
                    label = { Text(strings.companyName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = contractorName,
                    onValueChange = { contractorName = it },
                    label = { Text(strings.contractorName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(strings.companyPhone) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(strings.companyAddress) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { logoPicker.launch("image/*") }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.chooseLogo, style = MaterialTheme.typography.labelMedium)
                    }
                    if (!settings.companyLogoPath.isNullOrBlank()) {
                        TextButton(onClick = onRemoveLogo) { Text(strings.removeLogo) }
                    }
                }

                HorizontalDivider()

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = currencySymbol,
                        onValueChange = { currencySymbol = it },
                        label = { Text(strings.currencySymbol) },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                    OutlinedTextField(
                        value = stdHoursText,
                        onValueChange = { stdHoursText = it },
                        label = { Text(strings.defaultStandardHours) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1.1f)
                    )
                }

                OutlinedTextField(
                    value = multText,
                    onValueChange = { multText = it },
                    label = { Text("${strings.defaultOvertimeMultiplier} (x)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("1" to "1x", "1.5" to "1.5x", "2" to "2x").forEach { (v, lbl) ->
                        AssistChip(onClick = { multText = v }, label = { Text(lbl) })
                    }
                }

                Button(
                    onClick = {
                        val stdMin = WageCalculator.parseHoursToMinutes(stdHoursText) ?: 480L
                        val multBps = WageCalculator.parseMultiplierToBps(multText) ?: 100L
                        onSaveCompany(companyName, contractorName, phone, address, currencySymbol, stdMin, multBps) {
                            onMessage(strings.success)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandDarkGreen, contentColor = Color.White)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(strings.save)
                }
            }

            // App PIN Lock
            SettingsCard(title = strings.appPinLock, icon = Icons.Default.Lock) {
                val hasPin = !settings.appPinHash.isNullOrEmpty()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showPinDialog = true },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandForestGreen)
                    ) {
                        Text(if (hasPin) strings.changePin else strings.enablePin)
                    }
                    if (hasPin) {
                        OutlinedButton(
                            onClick = { onClearPin { onMessage(strings.pinDisabledMsg) } },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(strings.disablePin)
                        }
                    }
                }
            }

            // Optional Sample Data Loader
            SettingsCard(title = strings.loadSampleData, icon = Icons.Default.Dataset) {
                Text(
                    text = strings.sampleDataDesc,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = { onLoadSampleData { onMessage(strings.success) } },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(strings.loadSampleData)
                }
            }

            // About App Section (with exact developer credit!)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenAbout() },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.app_logo),
                        contentDescription = strings.appName,
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))
                    )
                    Column(Modifier.weight(1f)) {
                        Text(strings.aboutApp, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${strings.appName} • v1.0.0",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Developed by Madni  •  03465440313",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = BrandDarkGreen
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null)
                }
            }

            Spacer(Modifier.height(6.dp))
            DeveloperCreditBadge(modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(14.dp))
        }
    }

    if (showPinDialog) {
        var pin1 by remember { mutableStateOf("") }
        var pin2 by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(strings.appPinLock) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pin1,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin1 = it; err = null },
                        label = { Text(strings.enterPin) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = pin2,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin2 = it; err = null },
                        label = { Text(strings.confirmPin) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true
                    )
                    err?.let { Text(it, color = BrandRed, style = MaterialTheme.typography.labelSmall) }
                }
            },
            confirmButton = {
                Button(onClick = {
                    when {
                        pin1.length != 4 -> err = strings.enterPin
                        pin1 != pin2 -> err = strings.pinMismatch
                        else -> {
                            onSetPin(pin1) {
                                showPinDialog = false
                                onMessage(strings.pinEnabledMsg)
                            }
                        }
                    }
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = BrandDarkGreen, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}
