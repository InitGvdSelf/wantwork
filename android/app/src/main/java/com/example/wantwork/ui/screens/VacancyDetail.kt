package com.example.wantwork.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.wantwork.R
import com.example.wantwork.vm.AppViewModel
import com.example.wantwork.network.UiResult

@Composable
fun VacancyDetailScreen(
    vm: AppViewModel,
    vacancyId: String,
    onRespondGoChat: (String)->Unit,
    onCreateResume: () -> Unit,
    snackbarHostState: androidx.compose.material3.SnackbarHostState? = null,
    onDeleted: () -> Unit = {}
) {
    var showResumePicker by remember { mutableStateOf(false) }
    var showNoResumeDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    
    val createResult = vm.createApplicationResult
    val isLoading = createResult is UiResult.Loading || vm.isLoading
    
    // Показываем ошибку удаления через snackbar
    LaunchedEffect(deleteError) {
        deleteError?.let { error ->
            snackbarHostState?.showSnackbar(error)
            deleteError = null
        }
    }
    
    // Загружаем резюме при открытии экрана
    LaunchedEffect(Unit) {
        vm.loadAllResumes()
    }
    
    // Обработка результата создания отклика (сразу после действия; сброс результата — без автоперехода при повторном заходе)
    LaunchedEffect(createResult) {
        when (createResult) {
            is UiResult.Success -> {
                val chatId = createResult.data
                if (chatId.isNotBlank()) {
                    snackbarHostState?.showSnackbar("Отклик отправлен")
                    vm.loadMyChats()
                    onRespondGoChat(chatId)
                    vm.clearCreateApplicationResult()
                } else {
                    snackbarHostState?.showSnackbar("Отклик отправлен, но чат не найден")
                    vm.clearCreateApplicationResult()
                }
            }
            is UiResult.Error -> {
                snackbarHostState?.showSnackbar(createResult.message)
            }
            is UiResult.Loading -> {}
            null -> {}
        }
    }
    
    LaunchedEffect(vacancyId) {
        vm.loadVacancy(vacancyId,
            onSuccess = {},
            onError = {}
        )
    }
    
    val v = vm.selectedVacancy ?: vm.allVacancies.firstOrNull { it.id == vacancyId }
    
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(v?.title ?: stringResource(R.string.vacancy), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        ElevatedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(stringResource(R.string.company_label, v?.company ?: stringResource(R.string.dash)))
                Text(stringResource(R.string.salary_label, v?.salary ?: stringResource(R.string.dash)))
                Text(stringResource(R.string.schedule_label, v?.schedule ?: stringResource(R.string.dash)))
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.description_title), style = MaterialTheme.typography.titleSmall)
                Text(v?.description ?: stringResource(R.string.dash))
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            if (vm.currentUser?.role == "employer") {
                // Кнопка удаления для работодателя
                IconButton(
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier.padding(end = 8.dp)
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "Удалить",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            } else if (vm.currentUser?.role == "candidate") {
                // Кнопка отклика для соискателя
                Button(
                    onClick = {
                        if (vm.resumes.isEmpty()) {
                            showNoResumeDialog = true
                        } else {
                            showResumePicker = true
                        }
                    },
                    enabled = !isLoading
                ) { 
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(end = 8.dp),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    Text(stringResource(R.string.respond)) 
                }
            }
        }
    }
    
    // Диалог "Нет резюме"
    if (showNoResumeDialog) {
        AlertDialog(
            onDismissRequest = { showNoResumeDialog = false },
            title = { Text(stringResource(R.string.no_resume_dialog_title)) },
            text = { Text(stringResource(R.string.no_resume_dialog_message)) },
            confirmButton = {
                Button(onClick = {
                    showNoResumeDialog = false
                    onCreateResume()
                }) {
                    Text("Создать резюме")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNoResumeDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
    
    // Диалог выбора резюме
    if (showResumePicker) {
        ResumePickerDialog(
            resumes = vm.resumes,
            onResumeSelected = { resume ->
                showResumePicker = false
                vm.createApplication(
                    vacancyId = vacancyId,
                    resumeId = resume.id
                )
            },
            onDismiss = { showResumePicker = false },
            onCreateResume = {
                showResumePicker = false
                onCreateResume()
            }
        )
    }
    
    // Диалог подтверждения удаления вакансии
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Удалить вакансию?") },
            text = { Text("Это действие нельзя отменить. Вакансия и все связанные отклики будут удалены.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        vm.deleteVacancy(
                            id = vacancyId,
                            onSuccess = {
                                onDeleted()
                            },
                            onError = { error ->
                                deleteError = error
                            }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Удалить")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}