package com.example.ui.setup

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PiAccentBlue
import com.example.ui.theme.PiAmber
import com.example.ui.theme.PiBackground
import com.example.ui.theme.PiBorderStrong
import com.example.ui.theme.PiBorderSubtle
import com.example.ui.theme.PiCardSurface
import com.example.ui.theme.PiEmerald
import com.example.ui.theme.PiPrimaryBlue
import com.example.ui.theme.PiRed
import com.example.ui.theme.PiTextMuted
import com.example.ui.theme.PiTextPrimary
import com.example.ui.theme.PiTextPureWhite
import com.example.ui.theme.PiTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GatewaySetupScreen(
    canNavigateBack: Boolean,
    onNavigateBack: () -> Unit,
    onGatewaySaved: () -> Unit,
    viewModel: SetupViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    if (canNavigateBack) {
        BackHandler(enabled = !uiState.isTesting) { onNavigateBack() }
    }

    Scaffold(
        containerColor = PiBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            if (canNavigateBack) {
                TopAppBar(
                    title = { Text("Gateway Setup", color = PiTextPureWhite) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = PiBackground),
                    navigationIcon = {
                        IconButton(
                            onClick = onNavigateBack,
                            enabled = !uiState.isTesting,
                            modifier = Modifier.testTag("setup_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = PiTextPrimary,
                            )
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PiCardSurface,
                    border = BorderStroke(1.dp, PiBorderSubtle),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        PiPrimaryBlue.copy(alpha = 0.14f),
                                        PiCardSurface,
                                    ),
                                ),
                            )
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(PiPrimaryBlue.copy(alpha = 0.18f), RoundedCornerShape(12.dp))
                                    .border(1.dp, PiAccentBlue.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Router,
                                    contentDescription = null,
                                    tint = PiAccentBlue,
                                )
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.setup_title),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = PiTextPureWhite,
                                    modifier = Modifier.semantics { heading() },
                                )
                                Text(
                                    text = "Read-only LAN AirGradient ONE companion",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PiAccentBlue,
                                )
                            }
                        }

                        Text(
                            text = stringResource(R.string.setup_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = PiTextSecondary,
                        )
                    }
                }

                if (!uiState.isOnLan) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = PiAmber.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, PiAmber.copy(alpha = 0.4f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.WifiOff,
                                contentDescription = null,
                                tint = PiAmber,
                            )
                            Text(
                                text = "Currently off LAN (no Wi-Fi/VPN detected). Connect to your home Wi-Fi or Tailscale to pair.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PiTextPrimary,
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PiCardSurface,
                    border = BorderStroke(1.dp, PiBorderSubtle),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        OutlinedTextField(
                            value = uiState.urlInput,
                            onValueChange = viewModel::onUrlChange,
                            enabled = !uiState.isTesting,
                            label = { Text(stringResource(R.string.setup_url_label)) },
                            placeholder = { Text(stringResource(R.string.setup_url_hint)) },
                            isError = uiState.errorMessage != null,
                            singleLine = true,
                            trailingIcon = {
                                if (uiState.urlInput.isNotEmpty() && !uiState.isTesting) {
                                    IconButton(
                                        onClick = { viewModel.onUrlChange("") },
                                        modifier = Modifier.testTag("clear_gateway_url"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Clear,
                                            contentDescription = "Clear gateway URL",
                                            tint = PiTextSecondary,
                                        )
                                    }
                                }
                            },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                color = PiTextPureWhite,
                            ),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { viewModel.testAndSave(onGatewaySaved) },
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PiAccentBlue,
                                unfocusedBorderColor = PiBorderStrong,
                                focusedLabelColor = PiAccentBlue,
                                unfocusedLabelColor = PiTextSecondary,
                                cursorColor = PiAccentBlue,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gateway_url_input"),
                        )

                        if (uiState.errorMessage != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PiRed.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, PiRed.copy(alpha = 0.4f)),
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = PiRed,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = uiState.errorMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = PiTextPrimary,
                                    )
                                }
                            }
                        }

                        if (uiState.verifiedSystem != null) {
                            val sys = uiState.verifiedSystem
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PiEmerald.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, PiEmerald.copy(alpha = 0.4f)),
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = PiEmerald,
                                    )
                                    Column {
                                        Text(
                                            text = "Connected · ${sys?.device?.model?.ifBlank { "AirGradient ONE" }}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = PiEmerald,
                                        )
                                        Text(
                                            text = "FW ${sys?.device?.firmware ?: "--"} · ${sys?.latencyMs ?: 0}ms",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PiTextSecondary,
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = { viewModel.testAndSave(onGatewaySaved) },
                            enabled = !uiState.isTesting,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PiPrimaryBlue,
                                contentColor = PiTextPureWhite,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("test_save_gateway_button"),
                        ) {
                            if (uiState.isTesting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = PiTextPureWhite,
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Testing /api/v1/system…")
                            } else {
                                Text(
                                    text = stringResource(R.string.setup_test_save),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = PiTextMuted,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.setup_security_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = PiTextMuted,
                    )
                }
            }
        }
    }
}
