package com.example.ui.setup

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.SystemStatus
import com.example.data.model.WidgetPayload
import com.example.data.network.NetworkMonitor
import com.example.data.network.PiGradientApi
import com.example.data.prefs.SettingsRepository
import com.example.widget.WidgetSyncManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SetupUiState(
    val urlInput: String = "",
    val isTesting: Boolean = false,
    val errorMessage: String? = null,
    val verifiedSystem: SystemStatus? = null,
    val verifiedWidget: WidgetPayload? = null,
    val isOnLan: Boolean = true,
)

class SetupViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = SettingsRepository.getInstance(application)
    private val api = PiGradientApi()
    private val networkMonitor = NetworkMonitor(application)

    private val _uiState = MutableStateFlow(SetupUiState())
    val uiState: StateFlow<SetupUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val saved = repo.getSettings().gatewayBaseUrl
            _uiState.update {
                it.copy(
                    urlInput = saved,
                    isOnLan = networkMonitor.isLanOrVpnConnected(),
                )
            }
        }
    }

    fun onUrlChange(newUrl: String) {
        _uiState.update {
            it.copy(
                urlInput = newUrl,
                errorMessage = null,
                verifiedSystem = null,
                verifiedWidget = null,
            )
        }
    }

    fun testAndSave(onSuccess: () -> Unit) {
        val rawUrl = _uiState.value.urlInput
        val normalized = PiGradientApi.normalizeGatewayUrl(rawUrl)
        if (normalized == null) {
            _uiState.update {
                it.copy(errorMessage = "Enter a valid http:// or https:// gateway URL (e.g. http://raspberrypi.local:8080).")
            }
            return
        }

        val onLan = networkMonitor.isLanOrVpnConnected()
        _uiState.update { it.copy(isTesting = true, errorMessage = null, isOnLan = onLan) }

        viewModelScope.launch {
            val sysResult = api.fetchSystemStatus(normalized)
            val widgetResult = api.fetchWidget(normalized)

            if (sysResult.isSuccess && widgetResult.isSuccess) {
                val sys = sysResult.getOrNull()
                val wid = widgetResult.getOrNull()
                repo.setGatewayBaseUrl(normalized)
                WidgetSyncManager.enqueuePeriodicSync(getApplication())
                WidgetSyncManager.syncNow(getApplication())
                _uiState.update {
                    it.copy(
                        urlInput = normalized,
                        isTesting = false,
                        verifiedSystem = sys,
                        verifiedWidget = wid,
                        errorMessage = null,
                    )
                }
                onSuccess()
            } else {
                val err = sysResult.exceptionOrNull() ?: widgetResult.exceptionOrNull()
                val msg = when {
                    !onLan -> "Off LAN: Connect to your home Wi-Fi or VPN before testing a local gateway."
                    err?.message?.contains("timeout", ignoreCase = true) == true ->
                        "Timed out reaching $normalized (2.5s). Check the host, port, and Wi-Fi."
                    else -> err?.localizedMessage ?: "Could not verify PiGradient endpoints on $normalized."
                }
                _uiState.update {
                    it.copy(
                        isTesting = false,
                        errorMessage = msg,
                        verifiedSystem = null,
                        verifiedWidget = null,
                    )
                }
            }
        }
    }
}
