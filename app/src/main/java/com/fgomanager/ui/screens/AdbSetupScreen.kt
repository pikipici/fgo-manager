package com.fgomanager.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fgomanager.ui.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdbSetupScreen(viewModel: MainViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Form fields
    var pairingHost by remember { mutableStateOf("localhost") }
    var pairingPort by remember { mutableStateOf("") }
    var pairingCode by remember { mutableStateOf("") }
    var connectPort by remember { mutableStateOf(state.savedAdbPort.let { if (it > 0) it.toString() else "" }) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let { snackbarHostState.showSnackbar(it, duration = SnackbarDuration.Long) }
        viewModel.clearError()
    }
    LaunchedEffect(state.successMessage) {
        state.successMessage?.let { snackbarHostState.showSnackbar(it) }
        viewModel.clearSuccess()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Setup ADB Wireless") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Status ADB
            AdbStatusCard(isConnected = state.isAdbConnected, isPaired = state.isAdbPaired)

            // Step-by-step guide
            StepCard(
                step = "1",
                title = "Aktifkan Developer Options",
                description = "Buka Settings → About phone → tap Build number 7x hingga muncul pesan \"You are now a developer!\""
            )
            StepCard(
                step = "2",
                title = "Aktifkan Wireless Debugging",
                description = "Settings → Developer options → Wireless debugging → ON.\n\nCatat Port yang tertera di bawah judul (contoh: 12345)."
            )

            // Pairing section (hanya jika belum paired)
            if (!state.isAdbPaired) {
                StepCard(
                    step = "3",
                    title = "Pair dengan Kode",
                    description = "Tap \"Pair device with pairing code\" dan masukkan IP/port serta kode 6-digit di bawah ini."
                )
                PairingForm(
                    host = pairingHost,
                    port = pairingPort,
                    code = pairingCode,
                    isLoading = state.isLoading,
                    onHostChange = { pairingHost = it },
                    onPortChange = { pairingPort = it },
                    onCodeChange = { pairingCode = it },
                    onPair = {
                        val port = pairingPort.toIntOrNull() ?: return@PairingForm
                        viewModel.pairAdb(pairingHost, port, pairingCode.trim())
                    }
                )
            } else {
                // Sudah paired
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1B5E20).copy(0.2f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color(0xFF4CAF50))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Device sudah di-pair ✓", fontWeight = FontWeight.Bold, color = Color(0xFF4CAF50))
                            Text("Kamu hanya perlu koneksi ulang saat restart Wireless Debugging", fontSize = 12.sp)
                        }
                    }
                }
            }

            // Connect section
            StepCard(
                step = if (state.isAdbPaired) "3" else "4",
                title = "Koneksi ke ADB",
                description = "Masukkan port yang muncul di halaman Wireless Debugging (bukan port pairing).\nPort ini berubah setiap kali Wireless Debugging di-restart."
            )

            ConnectForm(
                port = connectPort,
                isLoading = state.isLoading,
                isConnected = state.isAdbConnected,
                onPortChange = { connectPort = it },
                onConnect = {
                    val port = connectPort.toIntOrNull() ?: return@ConnectForm
                    viewModel.connectAdb(port)
                },
                onDisconnect = { viewModel.disconnectAdb() }
            )

            // Info tambahan
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("ℹ️ Penting", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    listOf(
                        "Wireless Debugging harus AKTIF saat menggunakan aplikasi ini",
                        "Port berubah setiap restart HP atau restart Wireless Debugging",
                        "Gunakan mode split-screen: app ini + Settings agar mudah menyalin port",
                        "Data D731 tersimpan di /sdcard/FGOAccountManager/accounts/"
                    ).forEach {
                        Text("• $it", fontSize = 12.sp, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }
            }

            // Reset button
            if (state.isAdbPaired) {
                OutlinedButton(
                    onClick = {
                        viewModel.disconnectAdb()
                        // Reset paired state
                        // (In real app would call repo.resetAdb() via VM method)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Reset Pairing (Pair Ulang)")
                }
            }
        }
    }
}

@Composable
fun AdbStatusCard(isConnected: Boolean, isPaired: Boolean) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isConnected) Color(0xFF1B5E20).copy(0.2f) else Color(0xFF8B1A1A).copy(0.2f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (isConnected) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                contentDescription = null,
                tint = if (isConnected) Color(0xFF4CAF50) else Color(0xFFEF5350),
                modifier = Modifier.size(32.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    if (isConnected) "ADB Terkoneksi" else "ADB Tidak Aktif",
                    fontWeight = FontWeight.Bold,
                    color = if (isConnected) Color(0xFF4CAF50) else Color(0xFFEF5350)
                )
                Text(
                    when {
                        isConnected -> "Fitur backup & switch siap digunakan"
                        isPaired -> "Sudah di-pair, perlu koneksi ulang"
                        else -> "Belum di-pair dan belum terkoneksi"
                    },
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun StepCard(step: String, title: String, description: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp)) {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = androidx.compose.foundation.shape.CircleShape,
                modifier = Modifier.size(28.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(step, color = MaterialTheme.colorScheme.onPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(4.dp))
                Text(description, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.75f))
            }
        }
    }
}

@Composable
fun PairingForm(
    host: String, port: String, code: String,
    isLoading: Boolean,
    onHostChange: (String) -> Unit,
    onPortChange: (String) -> Unit,
    onCodeChange: (String) -> Unit,
    onPair: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Form Pairing", style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(
                value = host,
                onValueChange = onHostChange,
                label = { Text("Host") },
                placeholder = { Text("localhost") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = port,
                onValueChange = onPortChange,
                label = { Text("Pairing Port") },
                placeholder = { Text("Contoh: 37000") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = code,
                onValueChange = onCodeChange,
                label = { Text("Pairing Code") },
                placeholder = { Text("6 digit, contoh: 123456") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Button(
                onClick = onPair,
                enabled = port.isNotBlank() && code.isNotBlank() && !isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isLoading) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                else Icon(Icons.Filled.Link, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Pair Sekarang")
            }
        }
    }
}

@Composable
fun ConnectForm(
    port: String,
    isLoading: Boolean,
    isConnected: Boolean,
    onPortChange: (String) -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Koneksi ADB", style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(
                value = port,
                onValueChange = onPortChange,
                label = { Text("ADB Port (dari halaman Wireless Debugging)") },
                placeholder = { Text("Contoh: 38247") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !isConnected
            )
            if (isConnected) {
                Button(
                    onClick = onDisconnect,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.LinkOff, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Disconnect ADB")
                }
            } else {
                Button(
                    onClick = onConnect,
                    enabled = port.isNotBlank() && !isLoading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isLoading) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Filled.Wifi, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Connect ADB")
                }
            }
        }
    }
}
