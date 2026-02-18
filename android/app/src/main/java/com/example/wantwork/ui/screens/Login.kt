package com.example.wantwork.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.wantwork.R
import com.example.wantwork.network.UiResult

@Composable
fun LoginScreen(
    vm: com.example.wantwork.vm.AppViewModel,
    onLoginSuccess: () -> Unit,
    onGoRegister: () -> Unit,
    snackbarHostState: androidx.compose.material3.SnackbarHostState? = null
) {
    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    val loginResult = vm.loginResult
    val isLoading = loginResult is UiResult.Loading || vm.isLoading

    // Обработка результата логина
    LaunchedEffect(loginResult) {
        when (loginResult) {
            is UiResult.Success -> {
                snackbarHostState?.showSnackbar("Вход выполнен успешно")
                onLoginSuccess()
            }
            is UiResult.Error -> {
                snackbarHostState?.showSnackbar(loginResult.message)
            }
            is UiResult.Loading -> {}
            null -> {}
        }
    }

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(stringResource(R.string.app_title))
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text(stringResource(R.string.email)) },
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLoading
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = pass,
            onValueChange = { pass = it },
            label = { Text(stringResource(R.string.password)) },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLoading
        )
        
        // Отображение ошибки
        if (loginResult is UiResult.Error) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = loginResult.message,
                color = Color.Red,
                modifier = Modifier.fillMaxWidth()
            )
        }
        
        // Индикатор загрузки
        if (isLoading) {
            Spacer(Modifier.height(8.dp))
            CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
        }
        
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = {
                if (email.isNotBlank() && pass.isNotBlank()) {
                    vm.login(email, pass)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLoading && email.isNotBlank() && pass.isNotBlank()
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.padding(end = 8.dp),
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onPrimary
                )
            }
            Text(stringResource(R.string.log_in))
        }
        Spacer(Modifier.height(8.dp))
        TextButton(
            onClick = onGoRegister,
            enabled = !isLoading
        ) { 
            Text(stringResource(R.string.register)) 
        }
    }
}