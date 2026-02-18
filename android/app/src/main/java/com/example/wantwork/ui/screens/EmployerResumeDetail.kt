package com.example.wantwork.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import kotlinx.coroutines.launch

@Composable
fun EmployerResumeDetailScreen(
    vm: AppViewModel,
    resumeId: String,
    onRespondGoChat: (String) -> Unit,
    snackbarHostState: androidx.compose.material3.SnackbarHostState? = null
) {
    var showVacancyPicker by remember { mutableStateOf(false) }
    var selectedResume by remember { mutableStateOf<com.example.wantwork.model.Resume?>(null) }

    val scope = rememberCoroutineScope()
    val respondResult = vm.respondToResumeResult
    val isLoading = respondResult is UiResult.Loading || vm.isLoading
    
    // Загружаем резюме при открытии экрана
    LaunchedEffect(resumeId) {
        // Сначала проверяем в списке employerResumes
        val existing = vm.employerResumes.firstOrNull { it.id == resumeId }
        if (existing != null) {
            selectedResume = existing
        } else {
            // Если нет в списке, загружаем с сервера
            vm.loadResumeForEmployer(resumeId) { resume ->
                selectedResume = resume
            }
        }
    }
    
    // Загружаем вакансии при открытии экрана
    LaunchedEffect(Unit) {
        vm.loadMyVacancies()
    }
    
    // Обработка результата отклика (сразу после действия; сброс результата — без автоперехода при повторном заходе)
    LaunchedEffect(respondResult) {
        when (respondResult) {
            is UiResult.Success -> {
                val chatId = respondResult.data
                if (chatId.isNotBlank()) {
                    snackbarHostState?.showSnackbar("Отклик отправлен")
                    vm.loadMyChats()
                    showVacancyPicker = false
                    onRespondGoChat(chatId)
                    vm.clearRespondToResumeResult()
                }
            }
            is UiResult.Error -> {
                snackbarHostState?.showSnackbar(respondResult.message)
            }
            is UiResult.Loading -> {}
            null -> {}
        }
    }
    
    val resume = selectedResume ?: vm.employerResumes.firstOrNull { it.id == resumeId }
    
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        // Верхняя строка: заголовок и кнопка «Откликнуться» сразу, как на экране вакансий
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                resume?.userName ?: "Резюме",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { showVacancyPicker = true },
                enabled = !isLoading && vm.myVacancies.isNotEmpty()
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
        if (vm.myVacancies.isEmpty()) {
            Text(
                "Сначала создайте вакансию",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        ElevatedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Позиция: ${resume?.desiredPosition ?: "Не указано"}")
                Spacer(Modifier.height(8.dp))
                if (resume?.skills?.isNotBlank() == true) {
                    Text("Навыки: ${resume.skills}")
                    Spacer(Modifier.height(8.dp))
                }
                if (resume?.experience?.isNotBlank() == true) {
                    Text("Опыт: ${resume.experience}")
                    Spacer(Modifier.height(8.dp))
                }
                if (resume?.education?.isNotBlank() == true) {
                    Text("Образование: ${resume.education}")
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
    
    // Диалог выбора вакансии
    if (showVacancyPicker) {
        var selectedVacancyId by remember { mutableStateOf<String?>(null) }
        
        AlertDialog(
            onDismissRequest = { showVacancyPicker = false },
            title = { Text(stringResource(R.string.select_vacancy_for_respond)) },
            text = {
                LazyColumn {
                    items(vm.myVacancies) { vacancy ->
                        ListItem(
                            headlineContent = { Text(vacancy.title) },
                            supportingContent = { 
                                Column {
                                    Text((vacancy.salary ?: "").trim())
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedVacancyId = vacancy.id },
                            trailingContent = {
                                RadioButton(
                                    selected = selectedVacancyId == vacancy.id,
                                    onClick = { selectedVacancyId = vacancy.id }
                                )
                            }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        selectedVacancyId?.let { vacancyId ->
                            vm.respondToResume(
                                resumeId = resumeId,
                                vacancyId = vacancyId,
                                onSuccess = { chatId ->
                                    onRespondGoChat(chatId)
                                },
                                onError = { error ->
                                    scope.launch {
                                        snackbarHostState?.showSnackbar(error)
                                    }
                                }
                            )
                        }
                    },
                    enabled = selectedVacancyId != null
                ) {
                    Text(stringResource(R.string.respond))
                }
            },
            dismissButton = {
                TextButton(onClick = { showVacancyPicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}
