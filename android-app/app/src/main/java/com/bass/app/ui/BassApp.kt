package com.bass.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bass.app.AppViewModel
import com.bass.app.AuthScreen
import com.bass.app.BassState
import com.bass.app.CaptureFlow
import com.bass.app.ConnectionPhase
import com.bass.app.R
import com.bass.app.Tab
import com.bass.app.ui.components.BassGlyph
import com.bass.app.ui.components.BassIcon
import com.bass.app.ui.components.BassLogoInline
import com.bass.app.ui.components.GlassIconButton
import com.bass.app.ui.components.GlowBackground
import com.bass.app.ui.screens.AlreadyPairedScreen
import com.bass.app.ui.screens.ConsoleScreen
import com.bass.app.ui.screens.CommissioningScreen
import com.bass.app.ui.screens.LoginScreen
import com.bass.app.ui.screens.LogsScreen
import com.bass.app.ui.screens.PairingScreen
import com.bass.app.ui.screens.PairingCredentialsScreen
import com.bass.app.ui.screens.PinScreen
import com.bass.app.ui.screens.SettingsScreen
import com.bass.app.ui.screens.StartScreen
import com.bass.app.ui.screens.UsersScreen
import com.bass.app.ui.theme.BassColors
import com.bass.app.ui.theme.BassTheme

@Composable
fun BassApp(viewModel: AppViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val exportMaterial = state.exportMaterial
    var showExport by remember(exportMaterial?.content) { mutableStateOf(exportMaterial != null) }
    val exportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
            uri ->
            if (uri != null && exportMaterial != null) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use {
                        writer -> writer.write(exportMaterial.content)
                    } ?: error("Could not open selected document")
                }.onSuccess {
                    viewModel.exportMaterialSaved()
                    showExport = false
                }.onFailure { viewModel.materialExportFailed() }
            }
        }

    BassTheme {
        GlowBackground {
            val pinPrompt = state.pinPrompt
            when {
                pinPrompt != null ->
                    PinScreen(
                        prompt = pinPrompt,
                        onSubmit = viewModel::submitPin,
                        onCancel = viewModel::cancelPin,
                    )
                state.commissioningPrompt != null ->
                    CommissioningScreen(state = state, viewModel = viewModel)
                state.pairingCredentialsRequired ->
                    PairingCredentialsScreen(state = state, viewModel = viewModel)
                state.phase == ConnectionPhase.CONNECTED -> {
                    ConnectedApp(state = state, viewModel = viewModel)
                }
                state.authScreen == AuthScreen.LOGIN ->
                    LoginScreen(state = state, viewModel = viewModel)
                state.authScreen == AuthScreen.PAIR -> {
                    val pairedUserName = state.pairedUserName
                    if (pairedUserName != null && state.captureFlow != CaptureFlow.QR) {
                        AlreadyPairedScreen(pairedUserName = pairedUserName, viewModel = viewModel)
                    } else {
                        PairingScreen(state = state, viewModel = viewModel)
                    }
                }
                else -> StartScreen(viewModel = viewModel)
            }
        }

        state.error?.let { error ->
            AlertDialog(
                onDismissRequest = viewModel::clearError,
                title = { Text(stringResource(R.string.error_title)) },
                text = { Text(error) },
                confirmButton = {
                    TextButton(onClick = viewModel::clearError) {
                        Text(stringResource(R.string.action_close))
                    }
                },
            )
        }

        if (state.showForgetDeviceDialog) {
            ForgetDeviceDialog(
                busy = state.busy,
                error = state.forgetDeviceError,
                onConfirm = viewModel::forgetDevice,
                onDismiss = viewModel::cancelForgetDevice,
            )
        }

        if (
            state.phase == ConnectionPhase.CONNECTED &&
                state.pinPrompt == null &&
                showExport &&
                exportMaterial != null
        ) {
            AlertDialog(
                onDismissRequest = { showExport = false },
                title = { Text(stringResource(R.string.export_material_title)) },
                text = { Text(stringResource(R.string.export_material_description)) },
                confirmButton = {
                    TextButton(onClick = { exportLauncher.launch(exportMaterial.fileName) }) {
                        Text(stringResource(R.string.export_material_action))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showExport = false }) {
                        Text(stringResource(R.string.export_material_later))
                    }
                },
            )
        }
    }
}

@Composable
private fun ForgetDeviceDialog(
    busy: Boolean,
    error: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.forget_device_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.forget_device_description))
                error?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = onConfirm,
            ) {
                Text(
                    stringResource(
                        if (error == null) R.string.action_forget_device else R.string.action_retry
                    )
                )
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun ConnectedApp(
    state: BassState,
    viewModel: AppViewModel,
) {
    Scaffold(
        modifier = Modifier.imePadding(),
        containerColor = Color.Transparent,
        topBar = {
            AppHeader(
                state = state,
                onRefresh = viewModel::refresh,
                onLogout = viewModel::logout,
            )
        },
        bottomBar = {
            AppNavigation(
                selectedTab = state.selectedTab,
                isAdmin = state.identity?.user?.isAdmin == true,
                onSelect = viewModel::selectTab,
            )
        },
    ) { innerPadding ->
        val contentModifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)
        when (state.selectedTab) {
            Tab.CONSOLE ->
                ConsoleScreen(
                    state = state,
                    viewModel = viewModel,
                    modifier = contentModifier,
                )
            Tab.USERS ->
                UsersScreen(
                    state = state,
                    viewModel = viewModel,
                    modifier = contentModifier,
                )
            Tab.LOGS ->
                LogsScreen(
                    logs = state.logs,
                    modifier = contentModifier,
                )
            Tab.SETTINGS ->
                SettingsScreen(
                    state = state,
                    viewModel = viewModel,
                    modifier = contentModifier,
                )
        }
    }
}

@Composable
private fun AppHeader(
    state: BassState,
    onRefresh: () -> Unit,
    onLogout: () -> Unit,
) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                    ),
                )
                .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BassLogoInline()
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassIconButton(
                    glyph = BassGlyph.REFRESH,
                    contentDescription =
                        stringResource(
                            if (state.refreshing) R.string.action_refreshing
                            else R.string.action_refresh,
                        ),
                    enabled = !state.busy && !state.refreshing,
                    onClick = onRefresh,
                )
                GlassIconButton(
                    glyph = BassGlyph.LOGOUT,
                    contentDescription = stringResource(R.string.action_log_out),
                    enabled = !state.busy,
                    onClick = onLogout,
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = state.identity?.user?.name ?: stringResource(R.string.console_unknown),
                color = MaterialTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = state.device?.name ?: stringResource(R.string.console_unknown),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (state.refreshing) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = BassColors.Lime,
                trackColor = Color.Transparent,
            )
        }
    }
}

private data class NavigationDestination(
    val tab: Tab,
    val label: Int,
    val glyph: BassGlyph,
)

@Composable
private fun AppNavigation(
    selectedTab: Tab,
    isAdmin: Boolean,
    onSelect: (Tab) -> Unit,
) {
    val destinations =
        buildList {
            add(NavigationDestination(Tab.CONSOLE, R.string.nav_console, BassGlyph.HOME))
            add(NavigationDestination(Tab.USERS, R.string.nav_users, BassGlyph.PEOPLE))
            add(NavigationDestination(Tab.LOGS, R.string.nav_logs, BassGlyph.ACTIVITY))
            if (isAdmin) add(NavigationDestination(Tab.SETTINGS, R.string.nav_settings, BassGlyph.SETTINGS))
        }
    val pillShape = RoundedCornerShape(26.dp)

    Box(
        modifier =
            Modifier.fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
                    ),
                )
                .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .shadow(18.dp, pillShape)
                    .clip(pillShape)
                    .background(Color(0xF00E1B14))
                    .border(1.dp, BassColors.Line, pillShape)
                    .selectableGroup()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            destinations.forEach { destination ->
                val selected = selectedTab == destination.tab
                Column(
                    modifier =
                        Modifier.weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .selectable(
                                selected = selected,
                                role = Role.Tab,
                                onClick = { onSelect(destination.tab) },
                            )
                            .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val dotShape = RoundedCornerShape(14.dp)
                    Box(
                        modifier =
                            Modifier.size(width = 48.dp, height = 32.dp)
                                .then(
                                    if (selected) {
                                        Modifier.shadow(
                                            14.dp,
                                            dotShape,
                                            ambientColor = BassColors.Lime,
                                            spotColor = BassColors.Lime,
                                        )
                                            .clip(dotShape)
                                            .background(BassColors.Lime)
                                    } else {
                                        Modifier
                                    },
                                ),
                        contentAlignment = Alignment.Center,
                    ) {
                        BassIcon(
                            glyph = destination.glyph,
                            tint = if (selected) BassColors.OnLime else BassColors.Dim,
                            size = 20.dp,
                        )
                    }
                    Text(
                        text = stringResource(destination.label),
                        color = if (selected) BassColors.Lime else BassColors.Dim,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}
