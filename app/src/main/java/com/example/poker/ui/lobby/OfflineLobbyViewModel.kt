package com.example.poker.ui.lobby

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.poker.data.remote.dto.DiscoveredGame
import com.example.poker.data.storage.AppSettings
import com.example.poker.domain.model.OfflineHostManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

@HiltViewModel
class OfflineLobbyViewModel @Inject constructor(
    private val offlineHostManager: OfflineHostManager,
    private val appSettings: AppSettings
) : ViewModel() {

    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    val discoveredGames = offlineHostManager.discoveredGames

    fun startDiscovery() {
        offlineHostManager.discoverGames()
    }

    fun stopDiscovery() {
        offlineHostManager.stopDiscovery()
    }

    fun joinGame(game: DiscoveredGame, navigate: (String) -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val baseUrl = "ws://${game.hostAddress}:${game.port}/play"
                navigate(encodeUrlWithCredentials(baseUrl))
            } finally {
                delay(3000L.milliseconds)
                _isLoading.value = false
            }
        }
    }

    private fun encodeUrlWithCredentials(baseUrl: String): String {
        val userId = appSettings.getUserId()
        val username = Uri.encode(appSettings.getUsername())
        val fullUrl = "$baseUrl?userId=$userId&username=$username"
        return Uri.encode(fullUrl) // Кодируем весь URL для навигации
    }

    override fun onCleared() {
        offlineHostManager.stopDiscovery()
    }
}
