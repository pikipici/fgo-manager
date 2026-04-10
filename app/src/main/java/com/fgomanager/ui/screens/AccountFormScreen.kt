package com.fgomanager.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fgomanager.data.Account
import com.fgomanager.ui.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountFormScreen(
    accountId: String?,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val existingAccount = accountId?.let { id -> state.accounts.find { it.id == id } }

    var name by remember { mutableStateOf(existingAccount?.name ?: "") }
    var transferCode by remember { mutableStateOf(existingAccount?.transferCode ?: "") }
    var password by remember { mutableStateOf(existingAccount?.password ?: "") }
    var notes by remember { mutableStateOf(existingAccount?.notes ?: "") }
    var showPassword by remember { mutableStateOf(false) }
    var nameError by remember { mutableStateOf(false) }

    val isEdit = existingAccount != null
    val title = if (isEdit) "Edit Akun" else "Tambah Akun Baru"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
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
            // Nama Akun
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; nameError = false },
                label = { Text("Nama Akun *") },
                placeholder = { Text("Contoh: Main Acc, Reroll 1, Shana Alt") },
                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                isError = nameError,
                supportingText = { if (nameError) Text("Nama akun wajib diisi") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            // Section Bind/Transfer
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Data Transfer (Opsional)", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Simpan kode transfer dari menu My Room → Issue Transfer Number untuk recovery manual.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(0.6f)
                    )
                    // Transfer Code
                    OutlinedTextField(
                        value = transferCode,
                        onValueChange = { transferCode = it },
                        label = { Text("Transfer Code") },
                        placeholder = { Text("Paste kode dari game") },
                        leadingIcon = { Icon(Icons.Filled.VpnKey, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    // Password
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        placeholder = { Text("Min. 4 karakter") },
                        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = null
                                )
                            }
                        },
                        visualTransformation = if (showPassword) VisualTransformation.None
                        else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            }

            // Catatan
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Catatan") },
                placeholder = { Text("Servant terbaik, progress, dll.") },
                leadingIcon = { Icon(Icons.Filled.Notes, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 4
            )

            Spacer(Modifier.height(8.dp))

            // Tombol Simpan
            Button(
                onClick = {
                    if (name.isBlank()) { nameError = true; return@Button }
                    val account = if (isEdit) {
                        existingAccount!!.copy(
                            name = name.trim(),
                            transferCode = transferCode.trim(),
                            password = password,
                            notes = notes.trim()
                        )
                    } else {
                        Account(
                            name = name.trim(),
                            transferCode = transferCode.trim(),
                            password = password,
                            notes = notes.trim()
                        )
                    }
                    if (isEdit) viewModel.updateAccount(account) else viewModel.addAccount(account)
                    onBack()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Save, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Simpan Akun")
            }

            if (isEdit) {
                OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Batal") }
            }
        }
    }
}
