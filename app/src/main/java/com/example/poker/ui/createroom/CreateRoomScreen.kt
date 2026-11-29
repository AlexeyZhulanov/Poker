package com.example.poker.ui.createroom

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.poker.shared.dto.BlindStructureType
import com.example.poker.shared.dto.GameMode

@Composable
fun CreateRoomScreen(
    viewModel: CreateRoomViewModel,
    onRoomCreated: (url: String, isOffline: Boolean) -> Unit,
    onNavigateBack: () -> Unit
) {
    // Состояния для полей формы
    val roomName by viewModel.roomName.collectAsStateWithLifecycle()
    val gameMode by viewModel.gameMode.collectAsStateWithLifecycle()
    val selectedStructure by viewModel.blindStructureType.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val isOfflineMode by viewModel.isOfflineMode.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            // Если юзер дал разрешение в диалоге, продолжаем создание лобби
            viewModel.onCreateClick()
        }
    }

    // Слушаем событие навигации
    LaunchedEffect(Unit) {
        viewModel.navigationEvent.collect { (url, isOffline) ->
            if (url != null) {
                onRoomCreated(url, isOffline)
            } else {
                onNavigateBack()
            }
        }
    }

    Scaffold { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues).padding(16.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.align(Alignment.TopCenter)) {
                Text(
                    text = if (isOfflineMode) "Create Offline Room" else "Create Online Room",
                    style = MaterialTheme.typography.headlineLarge
                )
                Spacer(modifier = Modifier.height(24.dp))

                OutlinedTextField(value = roomName, onValueChange = viewModel::onRoomNameChange, label = { Text("Room Name") })

                // Переключатель режима игры
                Row(Modifier.padding(vertical = 16.dp)) {
                    Text("Cash")
                    Switch(checked = gameMode == GameMode.TOURNAMENT, onCheckedChange = { isTournament ->
                        viewModel.onGameModeChange(if (isTournament) GameMode.TOURNAMENT else GameMode.CASH)
                    })
                    Text("Tournament")
                }

                if (gameMode == GameMode.CASH) {
                    // TODO: Поля для кэш-игры (блайнды, стек)
                    OutlinedTextField(value = "", onValueChange = {}, label = { Text("Small Blind") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                } else {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Tournament Speed:", style = MaterialTheme.typography.titleMedium)

                    // Группа RadioButton для выбора
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        BlindStructureType.entries.forEach { type ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = (type == selectedStructure),
                                    onClick = { viewModel.onBlindStructureChange(type) }
                                )
                                Text(text = type.name)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                Button(
                    enabled = !isLoading,
                    onClick = {
                        if (isOfflineMode && Build.VERSION.SDK_INT >= 37) {
                            val isGranted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_LOCAL_NETWORK
                            ) == PackageManager.PERMISSION_GRANTED

                            if (isGranted) {
                                viewModel.onCreateClick()
                            } else {
                                permissionLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
                            }
                        } else {
                            viewModel.onCreateClick()
                        }
                    }
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    } else {
                        Text("Create")
                    }
                }
            }
        }
    }
}