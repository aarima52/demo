package com.example.luxuryhotelmanager.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.example.luxuryhotelmanager.theme.*
import com.example.luxuryhotelmanager.ui.components.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangePasswordScreen(
    authViewModel: AuthViewModel,
    onBack: () -> Unit
) {
    var oldPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    val state by authViewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    // Clear state when entering screen
    LaunchedEffect(Unit) {
        authViewModel.clearChangePasswordState()
    }

    // Show snackbar on success or error
    LaunchedEffect(state.changePasswordSuccess, state.changePasswordError) {
        if (state.changePasswordSuccess) {
            snackbarHostState.showSnackbar("Password changed successfully!")
            authViewModel.clearChangePasswordState()
            oldPassword = ""; newPassword = ""; confirmPassword = ""
        }
        state.changePasswordError?.let { err ->
            snackbarHostState.showSnackbar(err)
            authViewModel.clearChangePasswordState()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Change Password", color = OffWhite) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = LuxuryGold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = RichBlack)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = RichBlack
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Brush.verticalGradient(listOf(RichBlack, DarkCharcoal)))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(Modifier.height(16.dp))
            LuxuryCard {
                Text(
                    "Change Password",
                    style = MaterialTheme.typography.titleLarge,
                    color = LuxuryGold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Enter your current password and choose a new one.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CoolGray
                )
                Spacer(Modifier.height(24.dp))

                LuxuryTextField(
                    value = oldPassword,
                    onValueChange = { oldPassword = it },
                    label = "Current Password",
                    leadingIcon = Icons.Default.Lock,
                    isPassword = true
                )
                Spacer(Modifier.height(12.dp))

                LuxuryTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = "New Password (min 6 chars)",
                    leadingIcon = Icons.Default.Lock,
                    isPassword = true
                )
                Spacer(Modifier.height(12.dp))

                LuxuryTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = "Confirm New Password",
                    leadingIcon = Icons.Default.Lock,
                    isPassword = true
                )

                if (newPassword.isNotBlank() && confirmPassword.isNotBlank() && newPassword != confirmPassword) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Passwords do not match",
                        color = LuxuryRed,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Spacer(Modifier.height(24.dp))

                GoldGradientButton(
                    text = "Update Password",
                    onClick = {
                        if (newPassword == confirmPassword) {
                            authViewModel.changePassword(oldPassword, newPassword)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = oldPassword.isNotBlank() && newPassword.isNotBlank()
                            && confirmPassword.isNotBlank() && newPassword == confirmPassword
                )
            }
        }
    }
}
