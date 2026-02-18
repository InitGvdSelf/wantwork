package com.example.wantwork.ui.screens

import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.example.wantwork.R
import com.example.wantwork.model.Resume
import com.example.wantwork.vm.AppViewModel
import androidx.compose.ui.Alignment
import java.util.UUID

@Composable
fun ResumeEditScreen(
    vm: AppViewModel, 
    resumeId: String?, 
    onSaved: (String)->Unit,
    snackbarHostState: androidx.compose.material3.SnackbarHostState? = null
) {
    val userName = vm.currentUser?.name ?: "User"
    val existing = resumeId?.let { vm.getResume(it) }

    var desiredPosition by remember { mutableStateOf(existing?.desiredPosition ?: "") }
    var salary by remember { mutableStateOf(existing?.desiredSalary ?: "") }
    var about by remember { mutableStateOf(existing?.about ?: "") }
    var skills by remember { mutableStateOf(existing?.skills ?: "") }
    var experience by remember { mutableStateOf(existing?.experience ?: "") }
    var education by remember { mutableStateOf(existing?.education ?: "") }
    
    var createResult by remember { mutableStateOf<com.example.wantwork.network.UiResult<String>?>(null) }
    var updateResult by remember { mutableStateOf<com.example.wantwork.network.UiResult<Unit>?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var successHandled by remember { mutableStateOf(false) }
    
    val isLoading = (createResult is com.example.wantwork.network.UiResult.Loading || 
                     updateResult is com.example.wantwork.network.UiResult.Loading) || vm.isLoading
    
    // Обработка результата создания
    LaunchedEffect(createResult) {
        val result = createResult
        when (result) {
            is com.example.wantwork.network.UiResult.Success -> {
                if (!successHandled) {
                    Log.d("ResumeEdit", "Save success (create) -> navigating to profile, resumeId=${result.data}")
                    successHandled = true
                    snackbarHostState?.showSnackbar("Резюме создано успешно")
                    vm.loadAllResumes() // Обновляем список резюме
                    onSaved(result.data) // Вызываем навигацию
                    createResult = null // Сбрасываем состояние
                }
            }
            is com.example.wantwork.network.UiResult.Error -> {
                errorText = result.message
                snackbarHostState?.showSnackbar(result.message)
                Log.e("ResumeEdit", "Save error (create): ${result.message}")
            }
            is com.example.wantwork.network.UiResult.Loading -> {}
            null -> {}
        }
    }
    
    // Обработка результата обновления
    LaunchedEffect(updateResult) {
        val result = updateResult
        when (result) {
            is com.example.wantwork.network.UiResult.Success -> {
                if (!successHandled) {
                    Log.d("ResumeEdit", "Save success (update) -> navigating to profile, resumeId=$resumeId")
                    successHandled = true
                    snackbarHostState?.showSnackbar("Резюме обновлено успешно")
                    vm.loadAllResumes() // Обновляем список резюме
                    resumeId?.let { onSaved(it) } // Вызываем навигацию
                    updateResult = null // Сбрасываем состояние
                }
            }
            is com.example.wantwork.network.UiResult.Error -> {
                errorText = result.message
                snackbarHostState?.showSnackbar(result.message)
                Log.e("ResumeEdit", "Save error (update): ${result.message}")
            }
            is com.example.wantwork.network.UiResult.Loading -> {}
            null -> {}
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(if (existing == null) stringResource(R.string.new_resume) else stringResource(R.string.edit_resume_title),
            style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(desiredPosition, { desiredPosition = it }, label = { Text(stringResource(R.string.desired_position)) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(salary, { salary = it.filter { c -> c.isDigit() } }, label = { Text(stringResource(R.string.desired_salary)) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(about, { about = it }, label = { Text(stringResource(R.string.about_me)) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(skills, { skills = it }, label = { Text(stringResource(R.string.skills)) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(experience, { experience = it }, label = { Text(stringResource(R.string.experience)) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(education, { education = it }, label = { Text(stringResource(R.string.education)) }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        // Показ ошибки
        if (errorText != null) {
            Text(
                text = errorText!!,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        
        Button(
            onClick = {
                errorText = null
                successHandled = false
                Log.d("ResumeEdit", "Save click, resumeId=$resumeId")
                if (resumeId == null) {
                    // CREATE: не передаем id
                    vm.createResume(
                        fullName = userName,
                        position = desiredPosition,
                        skills = skills,
                        experience = experience,
                        education = education,
                        contacts = "" // TODO: Add contacts field
                    ) { result ->
                        createResult = result
                    }
                } else {
                    // UPDATE: передаем id из route
                    vm.updateResume(
                        id = resumeId,
                        fullName = userName,
                        position = desiredPosition,
                        skills = skills,
                        experience = experience,
                        education = education,
                        contacts = null
                    ) { result ->
                        updateResult = result
                    }
                }
            },
            enabled = desiredPosition.isNotBlank() && !isLoading,
            modifier = Modifier.align(Alignment.End)
        ) {
            if (isLoading) {
                androidx.compose.material3.CircularProgressIndicator(
                    modifier = Modifier.padding(end = 8.dp),
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onPrimary
                )
            }
            Text(stringResource(R.string.save))
        }
    }
}