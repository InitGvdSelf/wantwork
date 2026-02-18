package com.example.wantwork.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.example.wantwork.R
import com.example.wantwork.vm.AppViewModel
import androidx.compose.ui.Alignment

@Composable
fun VacancyCreateScreen(
    vm: AppViewModel,
    vacancyId: String? = null,
    onCreated: (String)->Unit,
    snackbarHostState: androidx.compose.material3.SnackbarHostState? = null
) {
    var title by remember { mutableStateOf("") }
    var salary by remember { mutableStateOf("") }
    var schedule by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var isEditMode = vacancyId != null
    
    val createResult = vm.createVacancyResult
    val updateResult = vm.updateVacancyResult
    val isLoading = (createResult is com.example.wantwork.network.UiResult.Loading || 
                     updateResult is com.example.wantwork.network.UiResult.Loading || 
                     vm.isLoading)
    
    // Обработка результата создания
    LaunchedEffect(createResult) {
        when (createResult) {
            is com.example.wantwork.network.UiResult.Success -> {
                snackbarHostState?.showSnackbar("Вакансия создана успешно")
                onCreated(createResult.data)
            }
            is com.example.wantwork.network.UiResult.Error -> {
                snackbarHostState?.showSnackbar(createResult.message)
            }
            is com.example.wantwork.network.UiResult.Loading -> {}
            null -> {}
        }
    }
    
    // Обработка результата обновления
    LaunchedEffect(updateResult) {
        when (updateResult) {
            is com.example.wantwork.network.UiResult.Success -> {
                snackbarHostState?.showSnackbar("Вакансия обновлена успешно")
                if (vacancyId != null) {
                    onCreated(vacancyId)
                }
            }
            is com.example.wantwork.network.UiResult.Error -> {
                snackbarHostState?.showSnackbar(updateResult.message)
            }
            is com.example.wantwork.network.UiResult.Loading -> {}
            null -> {}
        }
    }
    
    // Загружаем данные вакансии для редактирования
    LaunchedEffect(vacancyId) {
        if (vacancyId != null) {
            vm.loadVacancy(
                vacancyId,
                onSuccess = {
                    val vacancy = vm.selectedVacancy
                    if (vacancy != null) {
                        title = vacancy.title
                        description = vacancy.description ?: ""
                        salary = vacancy.salary ?: ""
                        schedule = vacancy.schedule ?: ""
                    }
                },
                onError = {}
            )
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(
            if (isEditMode) stringResource(R.string.edit_vacancy) else stringResource(R.string.new_vacancy),
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(title, { title = it }, label = { Text(stringResource(R.string.position)) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(salary, { salary = it.filter { ch -> ch.isDigit() || ch == '-' } }, label = { Text(stringResource(R.string.salary_field)) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(schedule, { schedule = it }, label = { Text(stringResource(R.string.schedule_field)) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            value = description, onValueChange = { description = it },
            label = { Text(stringResource(R.string.vacancy_description)) }, modifier = Modifier.fillMaxWidth(),
            maxLines = 6
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                val salaryFrom = salary.split("-").firstOrNull()?.filter { it.isDigit() }?.toIntOrNull()
                val salaryTo = salary.split("-").getOrNull(1)?.filter { it.isDigit() }?.toIntOrNull()
                if (isEditMode && vacancyId != null) {
                    vm.updateVacancy(
                        id = vacancyId,
                        title = title,
                        description = description,
                        location = null,
                        salaryFrom = salaryFrom,
                        salaryTo = salaryTo
                    )
                } else {
                    vm.createVacancy(
                        title = title,
                        description = description,
                        location = null,
                        salaryFrom = salaryFrom,
                        salaryTo = salaryTo
                    )
                }
            },
            enabled = title.isNotBlank() && !isLoading,
            modifier = Modifier.align(Alignment.End)
        ) { 
            if (isLoading) {
                androidx.compose.material3.CircularProgressIndicator(
                    modifier = Modifier.padding(end = 8.dp),
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onPrimary
                )
            }
            Text(if (isEditMode) stringResource(R.string.save) else stringResource(R.string.create)) 
        }
    }
}