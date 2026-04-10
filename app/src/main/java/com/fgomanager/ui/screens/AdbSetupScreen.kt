package com.fgomanager.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle // ✅ FIX
import com.fgomanager.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdbSetupScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle() // ✅ FIX

    var host by remember { mutableStateOf("localhost") }
    var pairingPort by remember { mutableStateOf("") }
    var pairingCode by remember { mutableStateOf("") }
    var connectPort by remember { mutableStateOf("") }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { snackbarHostState.showSnackbar(it); viewModel.clearMessages() }
    }
    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let { snackbarHostState.showSnackbar(it); viewModel.clearMessages() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pengaturan ADB") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Status card
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (uiState.isAdbConnected)
                        MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (uiState.isAdbConnected) Icons.Default.Wifi else Icons.Default.WifiOff,
                        contentDescription = null
                    )
                    Text(
                        text = if (uiState.isAdbConnected) "ADB Terhubung ✓" else "ADB Tidak Terhubung",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }

            HorizontalDivider()

            // Step 1 — Pairing
            Text("Langkah 1: Pairing", style = MaterialTheme.typography.titleMedium)
            Text(
                "Aktifkan Wireless Debugging → Pair device with code, lalu isi form ini.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = host,
                onValueChange = { host = it },
                label = { Text("Host") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = pairingPort,
                onValueChange = { pairingPort = it },
                label = { Text("Port Pairing") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = pairingCode,
                onValueChange = { pairingCode = it },
                label = { Text("Kode Pairing") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    viewModel.pairAdb(host, pairingPort.toIntOrNull() ?: 0, pairingCode)
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = pairingPort.isNotEmpty() && pairingCode.isNotEmpty() && !uiState.isLoading
            ) {
                if (uiState.isLoading) CircularProgressIndicator(Modifier.size(18.dp))
                else Text("Pair Sekarang")
            }

            HorizontalDivider()

            // Step 2 — Connect
            Text("Langkah 2: Koneksi", style = MaterialTheme.typography.titleMedium)
            Text(
                "Setelah pairing berhasil, masukkan port koneksi (terlihat di halaman Wireless Debugging).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = connectPort,
                onValueChange = { connectPort = it },
                label = { Text("Port Koneksi") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    viewModel.connectAdb(host, connectPort.toIntOrNull() ?: 0)
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = connectPort.isNotEmpty() && !uiState.isLoading
            ) {
                if (uiState.isLoading) CircularProgressIndicator(Modifier.size(18.dp))
                else Text("Hubungkan")
            }

            if (uiState.isAdbConnected) {
                OutlinedButton(
                    onClick = { viewModel.disconnectAdb() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Putuskan Koneksi")
                }
            }
        }
    }
}
