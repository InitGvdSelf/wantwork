package com.example.wantwork.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.wantwork.R
import com.example.wantwork.network.UiResult

@Composable
fun RegisterScreen(
    vm: com.example.wantwork.vm.AppViewModel,
    onRegisteredSuccess: () -> Unit,
    snackbarHostState: androidx.compose.material3.SnackbarHostState? = null
) {
    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }

    var role by remember { mutableStateOf("Candidate") } // Candidate | Employer
    var company by remember { mutableStateOf("") }
    var companyError by remember { mutableStateOf<String?>(null) }
    
    val registerResult = vm.registerResult
    val isLoading = registerResult is UiResult.Loading || vm.isLoading
    
    val errorInvalidEmail = stringResource(R.string.error_invalid_email)
    val errorPasswordMin = stringResource(R.string.error_password_min_length)
    val errorPasswordsNotMatch = stringResource(R.string.error_passwords_not_match)
    val errorCompanyRequired = stringResource(R.string.error_company_required)
    
    // Обработка результата регистрации
    LaunchedEffect(registerResult) {
        when (registerResult) {
            is UiResult.Success -> {
                snackbarHostState?.showSnackbar("Регистрация выполнена успешно")
                onRegisteredSuccess()
            }
            is UiResult.Error -> {
                snackbarHostState?.showSnackbar(registerResult.message)
            }
            is UiResult.Loading -> {}
            null -> {}
        }
    }

    fun isValid(): Boolean {
        companyError = null
        
        if (!email.contains("@")) { 
            return false 
        }
        if (pass.length < 4) { 
            return false 
        }
        if (pass != confirm) { 
            return false 
        }
        if (role == "Employer" && company.isBlank()) { 
            companyError = errorCompanyRequired
            return false 
        }
        return true
    }

    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Text(stringResource(R.string.app_title), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = email, 
            onValueChange = { email = it }, 
            label = { Text(stringResource(R.string.email)) }, 
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLoading
        )
        OutlinedTextField(
            value = pass, 
            onValueChange = { pass = it }, 
            label = { Text(stringResource(R.string.password)) }, 
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLoading
        )
        OutlinedTextField(
            value = confirm, 
            onValueChange = { confirm = it }, 
            label = { Text(stringResource(R.string.confirm_password)) }, 
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLoading
        )

        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.role_selection))
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            RadioButton(selected = role == "Candidate", onClick = { role = "Candidate" })
            Text(stringResource(R.string.candidate), modifier = Modifier.padding(end = 16.dp))
            RadioButton(selected = role == "Employer", onClick = { role = "Employer" })
            Text(stringResource(R.string.employer))
        }

        if (role == "Employer") {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = company, 
                onValueChange = { 
                    company = it
                    companyError = null // Очищаем ошибку при вводе
                },
                label = { Text(stringResource(R.string.company)) }, 
                modifier = Modifier.fillMaxWidth(),
                isError = companyError != null,
                supportingText = if (companyError != null) { { Text(companyError!!, color = androidx.compose.ui.graphics.Color.Red) } } else null
            )
        }

        // Отображение ошибки регистрации
        if (registerResult is UiResult.Error) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = registerResult.message,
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
                if (isValid()) {
                    vm.register(email, pass, role, if (role == "Employer") company else null)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLoading && (role != "Employer" || company.isNotBlank()) && email.isNotBlank() && pass.isNotBlank() && confirm.isNotBlank()
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.padding(end = 8.dp),
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onPrimary
                )
            }
            Text(stringResource(R.string.register_button))
        }
    }
}