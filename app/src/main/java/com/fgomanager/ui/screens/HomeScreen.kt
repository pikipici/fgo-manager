package com.fgomanager.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fgomanager.data.Account
import com.fgomanager.ui.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onNavigateToAdbSetup: () -> Unit,
    onAddAccount: () -> Unit,
    onEditAccount: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showDeleteDialog by remember { mutableStateOf<Account?>(null) }
    var showSwitchDialog by remember { mutableStateOf<Account?>(null) }
    var showProgressSheet by remember { mutableStateOf(false) }

    // Otomatis buka progress sheet saat loading switch
    LaunchedEffect(state.isLoading, state.switchProgressLog) {
        if (state.switchProgressLog.isNotEmpty()) showProgressSheet = true
    }

    // Snackbar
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
                title = {
                    Column {
                        Text("FGO Account Manager", fontWeight = FontWeight.Bold)
                        Text(
                            text = if (state.isAdbConnected) "● ADB Terkoneksi" else "○ ADB Tidak Aktif",
                            fontSize = 12.sp,
                            color = if (state.isAdbConnected) Color(0xFF4CAF50) else Color(0xFFFF7043)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onNavigateToAdbSetup) {
                        Icon(
                            imageVector = if (state.isAdbConnected) Icons.Filled.Wifi else Icons.Outlined.WifiOff,
                            contentDescription = "ADB Setup",
                            tint = if (state.isAdbConnected) Color(0xFF4CAF50) else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddAccount) {
                Icon(Icons.Filled.Add, contentDescription = "Tambah Akun")
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (state.accounts.isEmpty()) {
                EmptyAccountsPlaceholder(onAddAccount)
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Info bar jika ADB belum terkoneksi
                    if (!state.isAdbConnected) {
                        item {
                            AdbWarningBanner(onNavigateToAdbSetup)
                        }
                    }
                    items(state.accounts, key = { it.id }) { account ->
                        AccountCard(
                            account = account,
                            isAdbConnected = state.isAdbConnected,
                            onEdit = { onEditAccount(account.id) },
                            onBackup = { viewModel.backupAccount(account) },
                            onSwitch = { showSwitchDialog = account },
                            onDelete = { showDeleteDialog = account }
                        )
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }

            // Loading overlay
            if (state.isLoading) {
                LoadingOverlay(state.loadingMessage)
            }
        }
    }

    // Confirm switch dialog
    showSwitchDialog?.let { account ->
        AlertDialog(
            onDismissRequest = { showSwitchDialog = null },
            icon = { Icon(Icons.Filled.SwapHoriz, contentDescription = null) },
            title = { Text("Switch ke ${account.name}?") },
            text = {
                Column {
                    Text("Proses ini akan:")
                    Spacer(Modifier.height(8.dp))
                    listOf(
                        "💾 Backup akun aktif saat ini",
                        "🗑️ Clear data FGO",
                        "📥 Restore data ${account.name}",
                        "🚀 Launch FGO"
                    ).forEach {
                        Text("  $it", fontSize = 13.sp)
                    }
                    if (!account.hasBackup) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "⚠️ Akun ini belum punya backup! Backup dulu sebelum switch.",
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 13.sp
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSwitchDialog = null
                        showProgressSheet = true
                        viewModel.switchToAccount(account)
                    },
                    enabled = account.hasBackup
                ) { Text("Switch") }
            },
            dismissButton = {
                TextButton(onClick = { showSwitchDialog = null }) { Text("Batal") }
            }
        )
    }

    // Confirm delete dialog
    showDeleteDialog?.let { account ->
        AlertDialog(
            onDismissRequest = { showDeleteDialog = null },
            icon = { Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Hapus ${account.name}?") },
            text = { Text("Data akun dan backup di storage akan dihapus permanen.") },
            confirmButton = {
                Button(
                    onClick = { viewModel.deleteAccount(account.id); showDeleteDialog = null },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = null }) { Text("Batal") }
            }
        )
    }

    // Progress bottom sheet
    if (showProgressSheet) {
        ModalBottomSheet(
            onDismissRequest = {
                if (!state.isLoading) {
                    showProgressSheet = false
                    viewModel.clearSwitchLog()
                }
            }
        ) {
            SwitchProgressContent(
                logs = state.switchProgressLog,
                isLoading = state.isLoading,
                onClose = {
                    showProgressSheet = false
                    viewModel.clearSwitchLog()
                }
            )
        }
    }
}

@Composable
fun AccountCard(
    account: Account,
    isAdbConnected: Boolean,
    onEdit: () -> Unit,
    onBackup: () -> Unit,
    onSwitch: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val borderColor = if (account.isActive) MaterialTheme.colorScheme.primary else Color.Transparent

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(2.dp, borderColor, RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            // Header row
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Avatar
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = account.name.take(1).uppercase(),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(account.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        if (account.isActive) {
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    "AKTIF",
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                    Text(
                        text = if (account.hasBackup) {
                            val sdf = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault())
                            "💾 Backup: ${sdf.format(Date(account.lastBackup))}"
                        } else "⚠️ Belum di-backup",
                        fontSize = 12.sp,
                        color = if (account.hasBackup) Color(0xFF4CAF50) else Color(0xFFFF9800),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = "Expand"
                    )
                }
            }

            // Transfer code (jika ada)
            if (account.transferCode.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Divider()
                Spacer(Modifier.height(8.dp))
                Text("Transfer Code", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.6f))
                Text(account.transferCode, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 14.sp)
            }

            // Expanded: notes + action buttons
            AnimatedVisibility(visible = expanded) {
                Column {
                    Spacer(Modifier.height(8.dp))
                    if (account.notes.isNotBlank()) {
                        Divider()
                        Spacer(Modifier.height(8.dp))
                        Text("Catatan", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.6f))
                        Text(account.notes, fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Edit
                        OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit")
                        }
                        // Backup
                        OutlinedButton(
                            onClick = onBackup,
                            enabled = isAdbConnected,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Backup")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Switch
                        Button(
                            onClick = onSwitch,
                            enabled = isAdbConnected && !account.isActive,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Switch ke Akun ini")
                        }
                        // Delete
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Filled.Delete, contentDescription = "Hapus", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdbWarningBanner(onNavigateToAdbSetup: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("ADB belum terkoneksi", fontWeight = FontWeight.Bold, fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onErrorContainer)
                Text("Hubungkan ADB untuk backup dan switch akun",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onErrorContainer)
            }
            TextButton(onClick = onNavigateToAdbSetup) {
                Text("Setup", color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
    }
}

@Composable
fun EmptyAccountsPlaceholder(onAddAccount: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("⚔️", fontSize = 64.sp)
        Spacer(Modifier.height(16.dp))
        Text("Belum Ada Akun", fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Spacer(Modifier.height(8.dp))
        Text(
            "Tambahkan akun FGO kamu dan backup data D731-nya untuk bisa switch kapan saja.",
            color = MaterialTheme.colorScheme.onSurface.copy(0.6f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onAddAccount) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Tambah Akun")
        }
    }
}

@Composable
fun SwitchProgressContent(logs: List<String>, isLoading: Boolean, onClose: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp)
            .navigationBarsPadding()
    ) {
        Text("Progress Switch Akun", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Spacer(Modifier.height(16.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
                .padding(12.dp)
                .heightIn(min = 100.dp, max = 300.dp)
                .verticalScroll(rememberScrollState())
        ) {
            logs.forEach { log ->
                Text(log, fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp))
            }
            if (isLoading) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onClose,
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Tutup") }
    }
}

@Composable
fun LoadingOverlay(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f)),
        contentAlignment = Alignment.Center
    ) {
        Card(modifier = Modifier.padding(32.dp)) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator()
                if (message.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(message, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
    }
}
