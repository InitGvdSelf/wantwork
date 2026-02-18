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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.wantwork.storage.SearchHistoryStore
import com.example.wantwork.vm.AppViewModel
import com.example.wantwork.R
import com.example.wantwork.network.UiResult
import kotlinx.coroutines.delay

@Composable
fun VacanciesScreen(
    vm: AppViewModel,
    onOpenVacancy: (String) -> Unit,
    onRespond: (vacancyId: String) -> Unit,
    onCreateResume: () -> Unit = {},
    onNavigateToChat: (String) -> Unit = {}
) {
    var showResumePickerForVacancy by remember { mutableStateOf<String?>(null) }
    var showNoResumeDialog by remember { mutableStateOf(false) }
    
    val createResult = vm.createApplicationResult

    // При заходе на экран списка — сбрасываем остаток результата отклика, чтобы не было автоперехода в чат
    LaunchedEffect(Unit) {
        vm.clearCreateApplicationResult()
    }

    // Загружаем резюме при открытии экрана
    LaunchedEffect(Unit) {
        if (vm.currentUser?.role == "candidate") {
            vm.loadAllResumes()
        }
    }

    // Обработка результата создания отклика (только что выполненное действие; после навигации результат сбрасывается)
    LaunchedEffect(createResult) {
        when (createResult) {
            is UiResult.Success -> {
                val chatId = createResult.data
                if (chatId.isNotBlank()) {
                    showResumePickerForVacancy = null
                    vm.loadMyChats()
                    onNavigateToChat(chatId)
                    vm.clearCreateApplicationResult()
                }
            }
            is UiResult.Error -> {
                // Ошибка будет показана через snackbar в MainActivity
            }
            is UiResult.Loading -> {}
            null -> {}
        }
    }
    // Нормализация запроса: trim + схлопывание пробелов
    fun normalizeQuery(q: String): String {
        return q.trim().replace(Regex("\\s+"), " ")
    }
    
    // локальный текст поля; локальная фильтрация по мере ввода
    var localQuery by rememberSaveable { mutableStateOf(vm.lastQuery.ifBlank { vm.vacancyFilter.query }) }
    var minSalaryText by remember { mutableStateOf(vm.vacancyFilter.minSalary?.toString() ?: "") }
    var isSearchFocused by remember { mutableStateOf(false) }
    
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val history by SearchHistoryStore.history.collectAsState(initial = emptyList())
    val allSchedules = listOf(
        stringResource(R.string.schedule_5_2),
        stringResource(R.string.schedule_shift),
        stringResource(R.string.schedule_flexible)
    )
    
    val showHistory = isSearchFocused && localQuery.isBlank() && history.isNotEmpty()

    fun applyFilterText(q: String) {
        localQuery = q
        vm.updateVacancyFilter(query = q) // локальная фильтрация (без сети)
    }
    
    // Debounce для пассивного поиска и добавления в историю
    LaunchedEffect(localQuery) {
        val normalized = normalizeQuery(localQuery)
        if (normalized.isNotBlank()) {
            delay(400) // debounce 400ms
            // Проверяем что query не изменился за время debounce
            if (normalizeQuery(localQuery) == normalized) {
                val last = SearchHistoryStore.lastOrNull()
                if (last != normalized) {
                    SearchHistoryStore.add(normalized)
                }
                vm.searchVacancies(normalized)
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {

        // --- Поисковая строка (очистка, поиск по Enter)
        OutlinedTextField(
            value = localQuery,
            onValueChange = { applyFilterText(it) },
            label = { Text(stringResource(R.string.search_placeholder)) },
            trailingIcon = {
                if (localQuery.isNotBlank()) {
                    IconButton(onClick = {
                        applyFilterText("")
                        vm.clearSearch() // очистим возможные прошлые сетевые результаты
                        keyboardController?.hide() // скрываем клавиатуру
                        focusManager.clearFocus() // снимаем фокус (история не появится автоматически)
                    }) { Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.content_description_clear)) }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = { 
                    val normalized = normalizeQuery(localQuery)
                    if (normalized.isNotBlank()) {
                        val last = SearchHistoryStore.lastOrNull()
                        if (last != normalized) {
                            SearchHistoryStore.add(normalized)
                        }
                        vm.searchVacancies(normalized)
                    }
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { isSearchFocused = it.isFocused }
        )

        // --- История (только при фокусе и пустой строке)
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
                                    applyFilterText(normalized)      // подставим нормализованный текст в поле
                                    vm.searchVacancies(normalized)   // и запустим сетевой поиск
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        OutlinedButton(onClick = { SearchHistoryStore.clear() }) {
                            Text(stringResource(R.string.clear_history))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // --- График (мультивыбор чипами, влияет на локальную фильтрацию)
        Text(stringResource(R.string.schedule_title), style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(4.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            allSchedules.forEach { s ->
                val selected = vm.selectedSchedules.contains(s)
                FilterChip(
                    selected = selected,
                    onClick = { vm.toggleScheduleFilter(s) },
                    label = { Text(s) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // --- Мин. зарплата (локальный фильтр)
        OutlinedTextField(
            value = minSalaryText,
            onValueChange = { raw ->
                val digits = raw.filter { it.isDigit() }
                minSalaryText = digits
                vm.updateVacancyFilter(minSalary = digits.toIntOrNull())
            },
            label = { Text(stringResource(R.string.min_salary)) },
            supportingText = { Text(stringResource(R.string.min_salary_hint)) },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(10.dp))

        // --- Кнопки: Сброс (только локальные фильтры) / Найти (в сеть)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = {
                applyFilterText("")
                minSalaryText = ""
                vm.resetVacancyFilter()
                vm.clearScheduleFilter()
                vm.clearSearch()
            }) { Text(stringResource(R.string.reset)) }

            Button(
                onClick = { 
                    if (localQuery.isNotBlank()) {
                        vm.searchVacancies(localQuery)
                    } else {
                        vm.loadAllVacancies()
                    }
                },
                enabled = !vm.isLoading
            ) { Text(stringResource(R.string.find)) }
        }

        Spacer(Modifier.height(10.dp))

        // --- Состояния: сетевой поиск (если он запущен) или локальная выдача
        when {
            vm.isLoading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            vm.errorMsg != null -> {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(stringResource(R.string.error_prefix, vm.errorMsg ?: stringResource(R.string.error_unknown)), color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { 
                            if (localQuery.isNotBlank()) {
                                vm.searchVacancies(localQuery)
                            } else {
                                vm.loadAllVacancies()
                            }
                        }
                    ) { Text(stringResource(R.string.retry)) }
                }
            }
            vm.filteredVacancies().isEmpty() -> {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(stringResource(R.string.nothing_found))
                    if (vm.lastQuery.isBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(stringResource(R.string.search_hint))
                    }
                }
            }
            else -> {
                LazyColumn {
                    items(vm.filteredVacancies(), key = { it.id }) { v ->
                        ElevatedCard(
                            Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                                .clickable { onOpenVacancy(v.id) }
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Text(v.title, style = MaterialTheme.typography.titleMedium)
                                Text(v.company, style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(6.dp))
                                Text(stringResource(R.string.salary_label, v.salary ?: stringResource(R.string.dash)))
                                Text(stringResource(R.string.schedule_label, v.schedule ?: stringResource(R.string.dash)))
                                if (!v.description.isNullOrBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(v.description!!)
                                }
                                if (vm.currentUser?.role == "candidate") {
                                    Spacer(Modifier.height(8.dp))
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        Button(onClick = { 
                                            if (vm.resumes.isEmpty()) {
                                                showNoResumeDialog = true
                                            } else {
                                                showResumePickerForVacancy = v.id
                                            }
                                        }) {
                                            Text(stringResource(R.string.respond_button))
                                        }
                                    }
                                }
                            }
                        }
                    }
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
    showResumePickerForVacancy?.let { vacancyId ->
        ResumePickerDialog(
            resumes = vm.resumes,
            onResumeSelected = { resume ->
                showResumePickerForVacancy = null
                vm.createApplication(
                    vacancyId = vacancyId,
                    resumeId = resume.id
                )
            },
            onDismiss = { showResumePickerForVacancy = null },
            onCreateResume = {
                showResumePickerForVacancy = null
                onCreateResume()
            }
        )
    }
}