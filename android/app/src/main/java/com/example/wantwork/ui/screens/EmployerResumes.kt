@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.wantwork.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.wantwork.storage.ResumeSearchHistoryStore
import com.example.wantwork.vm.AppViewModel
import com.example.wantwork.R
import com.example.wantwork.network.UiResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun EmployerResumesScreen(
    vm: AppViewModel,
    onOpenResume: (String) -> Unit,
    onNavigateToChat: (String) -> Unit = {},
    snackbarHostState: SnackbarHostState? = null
) {
    var showVacancyPickerForResume by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val respondResult = vm.respondToResumeResult

    // Логика поиска 1 в 1 как у вакансий: история, debounce, пустой запрос
    fun normalizeQuery(q: String): String {
        return q.trim().replace(Regex("\\s+"), " ")
    }

    var localQuery by rememberSaveable { mutableStateOf(vm.employerResumeSearchQuery) }
    var isSearchFocused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val history by ResumeSearchHistoryStore.history.collectAsState(initial = emptyList())
    val showHistory = isSearchFocused && localQuery.isBlank() && history.isNotEmpty()

    fun applyFilterText(q: String) {
        localQuery = q
    }

    LaunchedEffect(Unit) {
        vm.loadMyVacancies()
    }

    LaunchedEffect(localQuery) {
        val normalized = normalizeQuery(localQuery)
        if (normalized.isNotBlank()) {
            delay(400)
            if (normalizeQuery(localQuery) == normalized) {
                val last = ResumeSearchHistoryStore.lastOrNull()
                if (last != normalized) {
                    ResumeSearchHistoryStore.add(normalized)
                }
                vm.searchResumesForEmployer(normalized)
            }
        } else {
            vm.loadAllResumesForEmployer()
        }
    }

    // При заходе на экран списка — сбрасываем остаток результата отклика, чтобы не было автоперехода в чат
    LaunchedEffect(Unit) {
        vm.clearRespondToResumeResult()
    }

    // Обработка результата отклика: успех → snackbar, чаты, переход в чат (после перехода результат сбрасывается)
    LaunchedEffect(respondResult) {
        when (respondResult) {
            is UiResult.Success -> {
                val chatId = respondResult.data
                showVacancyPickerForResume = null
                if (chatId.isNotBlank()) {
                    snackbarHostState?.let { scope.launch { it.showSnackbar("Отклик отправлен") } }
                    vm.loadMyChats()
                    onNavigateToChat(chatId)
                    vm.clearRespondToResumeResult()
                }
            }
            is UiResult.Error -> {
                snackbarHostState?.let { scope.launch { it.showSnackbar(respondResult.message) } }
            }
            is UiResult.Loading -> {}
            null -> {}
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        // --- Поле поиска (как на экране вакансий)
        OutlinedTextField(
            value = localQuery,
            onValueChange = { applyFilterText(it) },
            label = { Text(stringResource(R.string.search_placeholder)) },
            trailingIcon = {
                if (localQuery.isNotBlank()) {
                    IconButton(onClick = {
                        applyFilterText("")
                        vm.clearResumeSearch()
                        keyboardController?.hide()
                        focusManager.clearFocus()
                    }) {
                        Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.content_description_clear))
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    val normalized = normalizeQuery(localQuery)
                    if (normalized.isNotBlank()) {
                        val last = ResumeSearchHistoryStore.lastOrNull()
                        if (last != normalized) {
                            ResumeSearchHistoryStore.add(normalized)
                        }
                        vm.searchResumesForEmployer(normalized)
                    } else {
                        vm.loadAllResumesForEmployer()
                    }
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { isSearchFocused = it.isFocused }
        )

        // --- История поиска (только при фокусе и пустой строке)
        if (showHistory) {
            ElevatedCard(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
            ) {
                Column(Modifier.padding(8.dp)) {
                    Text(stringResource(R.string.search_history), style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    history.forEach { item ->
                        Text(
                            text = item,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val normalized = normalizeQuery(item)
                                    applyFilterText(normalized)
                                    vm.searchResumesForEmployer(normalized)
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        OutlinedButton(onClick = { ResumeSearchHistoryStore.clear() }) {
                            Text(stringResource(R.string.clear_history))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // --- Кнопки Сброс / Найти (без фильтров)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = {
                applyFilterText("")
                vm.clearResumeSearch()
                vm.loadAllResumesForEmployer()
            }) {
                Text(stringResource(R.string.reset))
            }
            Button(
                onClick = {
                    if (localQuery.isNotBlank()) {
                        vm.searchResumesForEmployer(localQuery)
                    } else {
                        vm.loadAllResumesForEmployer()
                    }
                },
                enabled = !vm.employerResumesLoading
            ) {
                Text(stringResource(R.string.find))
            }
        }

        Spacer(Modifier.height(10.dp))

        // --- Состояния: загрузка, ошибка, пусто, список (как у вакансий)
        when {
            vm.employerResumesLoading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            vm.employerResumesError != null -> {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        stringResource(R.string.error_prefix, vm.employerResumesError ?: stringResource(R.string.error_unknown)),
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (localQuery.isNotBlank()) {
                                vm.searchResumesForEmployer(localQuery)
                            } else {
                                vm.loadAllResumesForEmployer()
                            }
                        }
                    ) {
                        Text(stringResource(R.string.retry))
                    }
                }
            }
            vm.employerResumes.isEmpty() -> {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(stringResource(R.string.nothing_found))
                    if (vm.employerResumeSearchQuery.isBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(stringResource(R.string.search_hint))
                    }
                }
            }
            else -> {
                LazyColumn {
                    items(vm.employerResumes, key = { it.id }) { resume ->
                        ElevatedCard(
                            Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenResume(resume.id) }
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(resume.userName, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            resume.desiredPosition ?: "",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        if (resume.skills?.isNotBlank() == true) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                "Навыки: ${resume.skills}",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    Button(
                                        onClick = { showVacancyPickerForResume = resume.id },
                                        enabled = vm.myVacancies.isNotEmpty() && (vm.respondToResumeResult !is UiResult.Loading)
                                    ) {
                                        if (vm.respondToResumeResult is UiResult.Loading) {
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
                    }
                }
            }
        }
    }

    // Подсказка: чтобы откликнуться, нужна хотя бы одна вакансия
    if (vm.myVacancies.isEmpty() && vm.employerResumes.isNotEmpty()) {
        Text(
            stringResource(R.string.create_vacancy_first),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }

    // Диалог выбора вакансии для отклика (как на EmployerResumeDetailScreen)
    showVacancyPickerForResume?.let { resumeId ->
        var selectedVacancyId by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showVacancyPickerForResume = null },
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
                                onSuccess = { chatId -> onNavigateToChat(chatId) },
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
                TextButton(onClick = { showVacancyPickerForResume = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}
