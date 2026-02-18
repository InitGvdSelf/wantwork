package com.example.wantwork

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.wantwork.R
import com.example.wantwork.ui.screens.*
import com.example.wantwork.ui.shell.ShellWithDrawer
import com.example.wantwork.ui.shell.ShellWithTopBar
import com.example.wantwork.ui.theme.WWTheme
import com.example.wantwork.vm.AppViewModel
import com.example.wantwork.storage.SearchHistoryStore
import com.example.wantwork.storage.ResumeSearchHistoryStore
import com.example.wantwork.network.TokenStorage

/** Маршрут экрана входа. Используется для единообразного перехода после logout и «страховки» по auth. */
private const val LOGIN_ROUTE = "auth/login"

/** Переход на экран входа с полным сбросом back stack (Back не возвращает в приватные экраны). */
private fun NavHostController.navigateToLoginClearStack() {
    navigate(LOGIN_ROUTE) {
        popUpTo(0) { inclusive = true }
        launchSingleTop = true
        restoreState = false
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // инициализируем prefs-хранилище истории
        SearchHistoryStore.init(applicationContext)
        ResumeSearchHistoryStore.init(applicationContext)

        setContent {
            val vm: AppViewModel = viewModel(
                factory = object : ViewModelProvider.Factory {
                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                        @Suppress("UNCHECKED_CAST")
                        return AppViewModel(applicationContext) as T
                    }
                }
            )
            WWTheme(darkTheme = vm.darkTheme) {
                val nav = rememberNavController()
                val context = LocalContext.current
                val snackbarHostState = remember { SnackbarHostState() }

                  val startDestination = if (vm.currentUser != null) {
                      if (vm.currentUser?.role == "employer") "postings" else "vacancies"
                  } else {
                      LOGIN_ROUTE
                  }

                Scaffold(
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
                ) { padding ->
                    // Страховка: при unauthenticated всегда уводим на login (в т.ч. если токен протух или logout не из UI)
                    LaunchedEffect(vm.currentUser) {
                        if (vm.currentUser == null) {
                            val route = nav.currentBackStackEntry?.destination?.route
                            if (route != "auth/login" && route != "auth/register") {
                                nav.navigateToLoginClearStack()
                            }
                        }
                    }
                    NavHost(
                        navController = nav,
                        startDestination = startDestination,
                        modifier = Modifier.padding(padding)
                    ) {

                        composable(LOGIN_ROUTE) {
                            var showLogoutMessage by remember { mutableStateOf(false) }
                            val logoutMessage = stringResource(R.string.logout_success)
                            val localContext = LocalContext.current

                            // Показываем сообщение о выходе при первом появлении экрана после logout
                            LaunchedEffect(Unit) {
                                if (vm.currentUser == null && !TokenStorage.isLoggedIn(localContext)) {
                                    showLogoutMessage = true
                                }
                            }

                            // Обработка успешного логина
                            LaunchedEffect(vm.loginResult) {
                                if (vm.loginResult is com.example.wantwork.network.UiResult.Success) {
                                    val role = vm.currentUser?.role
                                    nav.navigate(if (role == "employer") "postings" else "vacancies") {
                                        popUpTo(0) { inclusive = true }
                                    }
                                }
                            }

                            LoginScreen(
                                vm = vm,
                                onLoginSuccess = {
                                    val role = vm.currentUser?.role
                                    nav.navigate(if (role == "employer") "postings" else "vacancies") {
                                        popUpTo(0) { inclusive = true }
                                    }
                                },
                                onGoRegister = { nav.navigate("auth/register") },
                                snackbarHostState = snackbarHostState
                            )

                            if (showLogoutMessage) {
                                LaunchedEffect(Unit) {
                                    snackbarHostState.showSnackbar(logoutMessage)
                                    showLogoutMessage = false
                                }
                            }
                        }
                        composable("auth/register") {
                            // Обработка успешной регистрации
                            LaunchedEffect(vm.registerResult) {
                                if (vm.registerResult is com.example.wantwork.network.UiResult.Success) {
                                    val role = vm.currentUser?.role
                                    nav.navigate(if (role == "employer") "postings" else "vacancies") {
                                        popUpTo(0) { inclusive = true }
                                    }
                                }
                            }

                            RegisterScreen(
                                vm = vm,
                                onRegisteredSuccess = {
                                    val role = vm.currentUser?.role
                                    nav.navigate(if (role == "employer") "postings" else "vacancies") {
                                        popUpTo(0) { inclusive = true }
                                    }
                                },
                                snackbarHostState = snackbarHostState
                            )
                        }

                        // Профиль (передаём навигацию к резюме)
                        composable("profile") {
                            ShellWithDrawer(nav, vm, onLogout = { nav.navigateToLoginClearStack() }) {
                                ProfileScreen(
                                    vm,
                                    onAddResume = { nav.navigate("resume/edit") },
                                    onOpenResume = { id -> nav.navigate("resume/view/$id") },
                                    onEditResume = { id -> nav.navigate("resume/edit/$id") }
                                )
                            }
                        }

                        composable("resumes") {
                            ShellWithTopBar(
                                title = stringResource(R.string.my_resumes_title_bar),
                                onBack = { nav.popBackStack() }) {
                                ResumeListScreen(
                                    vm,
                                    onAdd = { nav.navigate("resume/edit") },
                                    onOpen = { id -> nav.navigate("resume/view/$id") },
                                    onEdit = { id -> nav.navigate("resume/edit/$id") }
                                )
                            }
                        }

                        composable("resume/view/{id}") { back ->
                            val id = back.arguments?.getString("id")!!
                            ShellWithTopBar(
                                title = stringResource(R.string.resume_title_bar),
                                onBack = { nav.popBackStack() }) {
                                ResumeViewScreen(
                                    vm = vm,
                                    resumeId = id,
                                    onEdit = { editId -> nav.navigate("resume/edit/$editId") },
                                    onDeleted = {
                                        nav.navigate("profile") {
                                            popUpTo("profile") { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }
                        }

// создание нового
                        composable("resume/edit") {
                            ShellWithTopBar(
                                title = stringResource(R.string.new_resume_title),
                                onBack = { nav.popBackStack() }) {
                                ResumeEditScreen(
                                    vm = vm, 
                                    resumeId = null,
                                    onSaved = { savedId ->
                                        android.util.Log.d("MainActivity", "ResumeEdit onSaved called, savedId=$savedId")
                                        // Навигация в профиль - максимально надежная
                                        val popped = nav.popBackStack("profile", inclusive = false)
                                        android.util.Log.d("MainActivity", "popBackStack('profile') returned: $popped")
                                        if (!popped) {
                                            nav.navigate("profile") {
                                                popUpTo(0) { inclusive = false }
                                                launchSingleTop = true
                                            }
                                        } else {
                                            nav.navigate("profile") {
                                                popUpTo("profile") { inclusive = true }
                                                launchSingleTop = true
                                            }
                                        }
                                    },
                                    snackbarHostState = snackbarHostState
                                )
                            }
                        }

// редактирование существующего
                        composable("resume/edit/{id}") { back ->
                            val id = back.arguments?.getString("id")
                            ShellWithTopBar(
                                title = stringResource(R.string.edit_resume_title),
                                onBack = { nav.popBackStack() }) {
                                ResumeEditScreen(
                                    vm = vm, 
                                    resumeId = id,
                                    onSaved = { savedId ->
                                        android.util.Log.d("MainActivity", "ResumeEdit onSaved called (update), savedId=$savedId")
                                        // Навигация в профиль - максимально надежная
                                        val popped = nav.popBackStack("profile", inclusive = false)
                                        android.util.Log.d("MainActivity", "popBackStack('profile') returned: $popped")
                                        if (!popped) {
                                            nav.navigate("profile") {
                                                popUpTo(0) { inclusive = false }
                                                launchSingleTop = true
                                            }
                                        } else {
                                            nav.navigate("profile") {
                                                popUpTo("profile") { inclusive = true }
                                                launchSingleTop = true
                                            }
                                        }
                                    },
                                    snackbarHostState = snackbarHostState
                                )
                            }
                        }

                        // Вакансии (общий список)
                        composable("vacancies") {
                            ShellWithDrawer(nav, vm, onLogout = { nav.navigateToLoginClearStack() }) {
                                VacanciesScreen(
                                    vm = vm,
                                    onOpenVacancy = { id -> nav.navigate("vacancy/$id") },
                                    onRespond = { id -> 
                                        // Обработка происходит внутри VacanciesScreen через диалог
                                    },
                                    onCreateResume = { nav.navigate("resume/edit") },
                                    onNavigateToChat = { chatId -> 
                                        // Сначала переходим в chats (если его нет), затем в чат
                                        if (!nav.popBackStack("chats", inclusive = false)) {
                                            nav.navigate("chats") {
                                                popUpTo(0) { inclusive = false }
                                                launchSingleTop = true
                                            }
                                        }
                                        nav.navigate("chat/$chatId") {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }
                        }

                        // Деталь вакансии
                        composable("vacancy/{id}") { back ->
                            val id = back.arguments?.getString("id")!!
                            ShellWithTopBar(
                                title = stringResource(R.string.vacancy_title),
                                onBack = { nav.popBackStack() }) {
                                VacancyDetailScreen(
                                    vm = vm,
                                    vacancyId = id,
                                    onRespondGoChat = { chatId -> 
                                        // Сначала переходим в chats (если его нет), затем в чат
                                        if (!nav.popBackStack("chats", inclusive = false)) {
                                            nav.navigate("chats") {
                                                popUpTo(0) { inclusive = false }
                                                launchSingleTop = true
                                            }
                                        }
                                        nav.navigate("chat/$chatId") {
                                            launchSingleTop = true
                                        }
                                    },
                                    onCreateResume = { nav.navigate("resume/edit") },
                                    snackbarHostState = snackbarHostState,
                                    onDeleted = {
                                        nav.navigate("postings") {
                                            popUpTo("postings") { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }
                        }

                        // Мои вакансии работодателя
                        composable("postings") {
                            ShellWithDrawer(nav, vm, onLogout = { nav.navigateToLoginClearStack() }) {
                                PostingsScreen(
                                    vm,
                                    onCreateVacancy = { nav.navigate("vacancy/new") },
                                    onOpenVacancy = { id -> nav.navigate("vacancy/$id") },
                                    onEditVacancy = { id -> nav.navigate("vacancy/edit/$id") },
                                    onGoToChats = { nav.navigate("chats") }
                                )
                            }
                        }

                        // Резюме для работодателя (просмотр и поиск)
                        composable("resumes/browse") {
                            ShellWithDrawer(nav, vm, onLogout = { nav.navigateToLoginClearStack() }) {
                                EmployerResumesScreen(
                                    vm = vm,
                                    onOpenResume = { id -> nav.navigate("resume/browse/$id") },
                                    onNavigateToChat = { chatId ->
                                        if (!nav.popBackStack("chats", inclusive = false)) {
                                            nav.navigate("chats") {
                                                popUpTo(0) { inclusive = false }
                                                launchSingleTop = true
                                            }
                                        }
                                        nav.navigate("chat/$chatId") { launchSingleTop = true }
                                    },
                                    snackbarHostState = snackbarHostState
                                )
                            }
                        }

                        // Деталь резюме для работодателя
                        composable("resume/browse/{id}") { back ->
                            val id = back.arguments?.getString("id")!!
                            ShellWithTopBar(
                                title = "Резюме",
                                onBack = { nav.popBackStack() }) {
                                EmployerResumeDetailScreen(
                                    vm = vm,
                                    resumeId = id,
                                    onRespondGoChat = { chatId ->
                                        // Сначала переходим в chats (если его нет), затем в чат
                                        if (!nav.popBackStack("chats", inclusive = false)) {
                                            nav.navigate("chats") {
                                                popUpTo(0) { inclusive = false }
                                                launchSingleTop = true
                                            }
                                        }
                                        nav.navigate("chat/$chatId") {
                                            launchSingleTop = true
                                        }
                                    },
                                    snackbarHostState = snackbarHostState
                                )
                            }
                        }

                        // Создание вакансии
                        composable("vacancy/new") {
                            ShellWithTopBar(
                                title = stringResource(R.string.new_vacancy_title),
                                onBack = { nav.popBackStack() }) {
                                VacancyCreateScreen(
                                    vm = vm,
                                    onCreated = { id -> 
                                        nav.navigate("postings") {
                                            popUpTo("postings") { inclusive = true }
                                        }
                                    },
                                    snackbarHostState = snackbarHostState
                                )
                            }
                        }

                        // Редактирование вакансии
                        composable("vacancy/edit/{id}") { back ->
                            val id = back.arguments?.getString("id")!!
                            ShellWithTopBar(
                                title = stringResource(R.string.edit_vacancy_title),
                                onBack = { nav.popBackStack() }) {
                                VacancyCreateScreen(
                                    vm = vm, 
                                    vacancyId = id,
                                    onCreated = { savedId ->
                                        nav.navigate("postings") {
                                            popUpTo("postings") { inclusive = true }
                                        }
                                    },
                                    snackbarHostState = snackbarHostState
                                )
                            }
                        }

                        // Чаты
                        composable("chats") {
                            ShellWithDrawer(nav, vm, onLogout = { nav.navigateToLoginClearStack() }) {
                                ChatsScreen(vm) { id -> 
                                    nav.navigate("chat/$id") {
                                        launchSingleTop = true
                                    }
                                }
                            }
                        }

                        // Чат
                        composable("chat/{chatId}") { back ->
                            val id = back.arguments?.getString("chatId")!!
                            ShellWithTopBar(
                                title = stringResource(R.string.chat),
                                onBack = { 
                                    // Пытаемся вернуться к "chats", если его нет - создаем новый
                                    if (!nav.popBackStack("chats", inclusive = false)) {
                                        nav.navigate("chats") {
                                            popUpTo(0) { inclusive = false }
                                            launchSingleTop = true
                                        }
                                    }
                                }) {
                                ChatScreen(vm, id)
                            }
                        }
                    }
                }
            }
        }
    }
}