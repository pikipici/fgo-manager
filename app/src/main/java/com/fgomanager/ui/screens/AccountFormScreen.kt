package com.fgomanager.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle // ✅ FIX
import com.fgomanager.MainViewModel
import com.fgomanager.data.Account

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountFormScreen(
    viewModel: MainViewModel,
    accountId: String?,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle() // ✅ FIX

    val existingAccount = remember(accountId, uiState.accounts) {
        accountId?.let { id -> uiState.accounts.find { it.id == id } }
    }

    val isEditing = existingAccount != null
    var name by remember(existingAccount) { mutableStateOf(existingAccount?.name ?: "") }
    var description by remember(existingAccount) { mutableStateOf(existingAccount?.description ?: "") }
    var nameError by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isEditing) "Edit Akun" else "Tambah Akun") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; nameError = false },
                label = { Text("Nama Akun *") },
                isError = nameError,
                supportingText = if (nameError) {
                    { Text("Nama tidak boleh kosong") }
                } else null,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Deskripsi (opsional)") },
                placeholder = { Text("Contoh: Akun utama, servant favorit...") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.weight(1f))

            Button(
                onClick = {
                    if (name.isBlank()) {
                        nameError = true
                        return@Button
                    }
                    if (isEditing) {
                        viewModel.updateAccount(existingAccount!!.copy(name = name.trim(), description = description.trim()))
                    } else {
                        viewModel.addAccount(name.trim(), description.trim())
                    }
                    onBack()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isEditing) "Simpan Perubahan" else "Tambah Akun")
            }
        }
    }
}
