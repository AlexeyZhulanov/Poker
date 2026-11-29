package com.example.poker.ui.lobby

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.poker.ui.game.ReconnectingText
import com.example.poker.util.ROOM_ID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LobbyScreen(
    onlineViewModel: LobbyViewModel,
    offlineViewModel: OfflineLobbyViewModel,
    onNavigateToSettings: () -> Unit,
    onNavigateToCreateRoom: (isOffline: Boolean) -> Unit,
    onNavigateToOnlineGame: (roomId: String) -> Unit,
    onNavigateToOfflineGame: (gameUrl: String) -> Unit
) {
    val isReconnecting by onlineViewModel.isReconnecting.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Online", "Offline")

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if(selectedTab == 0) {
                        if(isReconnecting) ReconnectingText() else Text("Poker Rooms")
                    } else Text("Poker Rooms")
                        },
                actions = {
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(imageVector = Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { onNavigateToCreateRoom(selectedTab == 1) }) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Create Room")
            }
        }
    ) { paddingValues ->
        Column(modifier = Modifier.padding(paddingValues).fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(text = title, fontSize = 18.sp) }
                    )
                }
            }
            when (selectedTab) {
                0 -> OnlineLobbyContent(
                    viewModel = onlineViewModel,
                    onNavigateToGame = { roomId ->
                        onNavigateToOnlineGame(roomId)
                    }
                )
                1 -> OfflineLobbyContent(
                    viewModel = offlineViewModel,
                    onJoinGame = { url -> onNavigateToOfflineGame(url) }
                )
            }
        }
    }
}

@Composable
fun OnlineLobbyContent(
    viewModel: LobbyViewModel,
    onNavigateToGame: (roomId: String) -> Unit
) {
    val rooms by viewModel.rooms.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(Unit) {
        viewModel.navigateToGameEvent.collect { roomId ->
            onNavigateToGame(roomId)
        }
    }

    // Этот эффект следит за жизненным циклом
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                viewModel.connect()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        // Эта часть вызовется, когда экран будет уничтожен
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.disconnect()
        }
    }
    LazyColumn(modifier = Modifier.padding(16.dp)) {
        items(rooms) { room ->
            RoomItem(roomId = room.roomId, roomName = room.name, roomSize = room.players.size,
                onJoinClick = { viewModel.onJoinClick(room.roomId) }, isEnabled = !isLoading)
            HorizontalDivider(Modifier, DividerDefaults.Thickness, DividerDefaults.color)
        }
    }
}

@Composable
fun OfflineLobbyContent(
    viewModel: OfflineLobbyViewModel,
    onJoinGame: (url: String) -> Unit
) {
    val discoveredGames by viewModel.discoveredGames.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var permissionDenied by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        permissionDenied = !isGranted
        if (isGranted) {
            viewModel.startDiscovery()
        }
    }

    // Запрашиваем разрешение ровно один раз при входе на вкладку
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 37) {
            val isGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_LOCAL_NETWORK
            ) == PackageManager.PERMISSION_GRANTED

            if (!isGranted) {
                permissionLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
            }
        }
    }

    // Управляем поиском в зависимости от жизненного цикла
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (Build.VERSION.SDK_INT >= 37) {
            val isGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_LOCAL_NETWORK
            ) == PackageManager.PERMISSION_GRANTED

            if (isGranted) {
                permissionDenied = false
                viewModel.startDiscovery()
            }
        } else {
            viewModel.startDiscovery()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        viewModel.stopDiscovery()
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Для игры с друзьями, один должен создать точку доступа Wi-Fi (Hotspot), а остальные - подключиться к ней.", textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Button(onClick = { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }) {
            Text("Открыть настройки Wi-Fi")
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

        if (permissionDenied) {
            Text(
                text = "Необходимо разрешение на поиск устройств в локальной сети",
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 16.dp)
            )
            Button(onClick = {
                if (Build.VERSION.SDK_INT >= 37) {
                    permissionLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
                }
            }) {
                Text("Дать разрешение")
            }
        } else {
            Text("Найденные игры:", style = MaterialTheme.typography.titleMedium)
            LazyColumn {
                items(discoveredGames) { game ->
                    RoomItem(ROOM_ID, game.serviceName, 1,
                        { viewModel.joinGame(game, onJoinGame) }, !isLoading)
                }
            }
        }
    }
}
