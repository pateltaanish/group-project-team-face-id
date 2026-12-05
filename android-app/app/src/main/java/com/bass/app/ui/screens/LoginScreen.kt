package com.bass.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bass.app.AppViewModel
import com.bass.app.BassState
import com.bass.app.ConnectionPhase
import com.bass.app.R
import com.bass.app.ui.components.BassCard

private const val PIN_LENGTH = 6

/** Shared page frame for the signed-out screens: BASS title above one card. */
@Composable
private fun AuthPage(content: @Composable () -> Unit) {
    Column(
        modifier =
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(WindowInsets.safeDrawing.asPaddingValues())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "BASS",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Black,
            )
            Spacer(Modifier.height(28.dp))
            content()
        }
    }
}

/** First page when signed out: log in with an existing account, or pair this phone. */
@Composable
fun StartScreen(viewModel: AppViewModel) {
    AuthPage {
        BassCard {
            Text(
                text = stringResource(R.string.start_title),
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.start_description),
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            Button(
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                onClick = viewModel::showLogin,
            ) {
                Text(stringResource(R.string.start_login))
            }
            OutlinedButton(
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                onClick = viewModel::showPairing,
            ) {
                Text(stringResource(R.string.start_pair))
            }
        }
    }
}

/** Username + PIN form for the account this phone is paired to. */
@Composable
fun LoginScreen(
    state: BassState,
    viewModel: AppViewModel,
) {
    var username by rememberSaveable { mutableStateOf("") }
    // The PIN is never saved across recreation, and is cleared after each attempt.
    var pin by remember { mutableStateOf("") }
    val connecting =
        state.busy ||
            state.phase == ConnectionPhase.DISCOVERING ||
            state.phase == ConnectionPhase.CONNECTING
    val canSubmit = !connecting && username.isNotBlank() && pin.length == PIN_LENGTH

    fun submit() {
        if (!canSubmit) return
        val typed = pin.toCharArray()
        pin = ""
        viewModel.login(username, typed)
    }

    BackHandler(onBack = viewModel::backToStart)

    AuthPage {
        BassCard {
            Text(
                text = stringResource(R.string.login_title),
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            OutlinedTextField(
                value = username,
                onValueChange = { username = it.take(64) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !connecting,
                singleLine = true,
                label = { Text(stringResource(R.string.login_username)) },
                keyboardOptions =
                    KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
            )
            OutlinedTextField(
                value = pin,
                onValueChange = { raw -> pin = raw.filter(Char::isDigit).take(PIN_LENGTH) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !connecting,
                singleLine = true,
                label = { Text(stringResource(R.string.login_pin)) },
                supportingText = { Text(stringResource(R.string.login_pin_hint)) },
                keyboardOptions =
                    KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Done,
                    ),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                visualTransformation = PasswordVisualTransformation(),
            )
            state.loginError?.let { error ->
                Text(
                    text = error,
                    modifier =
                        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }
            if (connecting) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(30.dp))
                    Text(
                        text = stringResource(R.string.login_connecting),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Button(
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                enabled = canSubmit,
                onClick = ::submit,
            ) {
                Text(stringResource(R.string.login_action))
            }
            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = viewModel::backToStart,
            ) {
                Text(stringResource(R.string.action_back))
            }
            if (state.pairedUserName != null && !connecting) {
                TextButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = viewModel::requestForgetDevice,
                ) {
                    Text(stringResource(R.string.action_forget_device))
                }
            }
        }
    }
}

/** Shown for "Pair as new device" when this phone already has a pairing. */
@Composable
fun AlreadyPairedScreen(
    pairedUserName: String,
    viewModel: AppViewModel,
) {
    BackHandler(onBack = viewModel::backToStart)
    AuthPage {
        BassCard {
            Text(
                text = stringResource(R.string.pair_already_title),
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.pair_already_description, pairedUserName),
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = viewModel::requestForgetDevice,
            ) {
                Text(stringResource(R.string.action_forget_device))
            }
            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = viewModel::backToStart,
            ) {
                Text(stringResource(R.string.action_back))
            }
        }
    }
}
