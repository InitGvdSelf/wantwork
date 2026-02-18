package com.example.wantwork.vm

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.example.wantwork.model.*
import com.example.wantwork.network.*
import com.example.wantwork.network.dto.*
import com.example.wantwork.network.UiResult
import com.example.wantwork.network.ErrorParser
import com.example.wantwork.storage.SearchHistoryStore
import com.example.wantwork.R
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModel
import retrofit2.HttpException
import java.io.IOException

data class VacancyFilter(
    val query: String = "",
    val schedule: String? = null,
    val minSalary: Int? = null
)

class AppViewModel(private val context: Context) : ViewModel() {
    private val api = ApiClient.create(context)

    var darkTheme by mutableStateOf(false); private set
    fun toggleTheme() { darkTheme = !darkTheme }

    var isLoading by mutableStateOf(false); private set
    var errorMsg by mutableStateOf<String?>(null); private set
    var lastQuery by mutableStateOf(""); private set
    val remoteVacancies = mutableStateListOf<Vacancy>()
    val allVacancies = mutableStateListOf<Vacancy>() // для /vacancies/all

    var uiDebug by mutableStateOf(false); private set
    fun toggleUiDebug() { uiDebug = !uiDebug }

    var currentUser by mutableStateOf<User?>(null); private set
    var profile by mutableStateOf<ProfileDto?>(null); private set

    // Resumes (for candidates - my resumes)
    val resumes = mutableStateListOf<Resume>()
    var currentResume by mutableStateOf<Resume?>(null); private set
    
    // Resumes for employers (browse/search)
    val employerResumes = mutableStateListOf<Resume>()
    var employerResumesLoading by mutableStateOf(false); private set
    var employerResumesError by mutableStateOf<String?>(null); private set
    var employerResumeSearchQuery by mutableStateOf(""); private set
    
    fun loadAllResumes() {
        viewModelScope.launch {
            try {
                val response = api.getMyResume()
                if (response.isSuccessful && response.body() != null) {
                    val resumesList = response.body()!!
                    resumes.clear()
                    resumes.addAll(resumesList.map { it.toResume() })
                    // Устанавливаем первое резюме как текущее (для обратной совместимости)
                    currentResume = resumes.firstOrNull()
                } else if (response.code() == 404) {
                    currentResume = null
                    resumes.clear()
                }
            } catch (e: Exception) {
                Log.e("AppViewModel", "Failed to load resumes: ${e.message}", e)
            }
        }
    }

    // Vacancies (my postings for employer)
    val myVacancies = mutableStateListOf<Vacancy>()

    // Applications
    val myApplications = mutableStateListOf<com.example.wantwork.model.Application>()
    val vacancyApplications = mutableStateListOf<com.example.wantwork.model.Application>()

    // Chats
    val chats = mutableStateListOf<Chat>()
    private val _messagesByChat = mutableStateMapOf<String, MutableList<Message>>()
    
    fun messages(chatId: String): List<Message> = _messagesByChat[chatId] ?: emptyList()
    
    private fun ensureMessagesList(chatId: String): MutableList<Message> {
        return _messagesByChat.getOrPut(chatId) { mutableStateListOf() }
    }
    
    // Для обратной совместимости
    val chatMessages: Map<String, List<Message>>
        get() = _messagesByChat.mapValues { it.value.toList() }

    // Selected vacancy for detail view
    var selectedVacancy by mutableStateOf<Vacancy?>(null); private set

    init {
        // Load user from storage if exists
        val token = TokenStorage.getToken(context)
        val userId = TokenStorage.getUserId(context)
        val email = TokenStorage.getUserEmail(context)
        val role = TokenStorage.getUserRole(context)
        if (token != null && userId != null && email != null && role != null) {
                    currentUser = User(
                        id = userId,
                        name = email.split("@").first(),
                        role = role, // Keep server format: "employer" or "candidate"
                        email = email
                    )
            loadInitialData()
        }
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            try {
                loadProfile()
                when (currentUser?.role) {
                    "employer" -> {
                        loadMyVacancies()
                        loadMyChats()
                    }
                    "candidate" -> {
                        loadAllVacancies()
                        loadAllResumes() // Загружаем все резюме
                        loadMyApplications()
                        loadMyChats()
                    }
                }
            } catch (e: Exception) {
                // Silent fail on init
            }
        }
    }

    // Auth
    var loginResult by mutableStateOf<UiResult<Unit>?>(null); private set
    
    fun login(email: String, password: String) {
        viewModelScope.launch {
            loginResult = UiResult.Loading
            isLoading = true
            errorMsg = null
            try {
                val response = api.login(LoginRequest(email, password))
                val result = ErrorParser.handleResponse(response)
                when (result) {
                    is UiResult.Success -> {
                        val authResponse = result.data
                        TokenStorage.saveToken(
                            context,
                            authResponse.token,
                            authResponse.user.id,
                            authResponse.user.email,
                            authResponse.user.role
                        )
                        currentUser = User(
                            id = authResponse.user.id,
                            name = authResponse.user.email.split("@").first(),
                            role = authResponse.user.role,
                            email = authResponse.user.email,
                            company = authResponse.user.company
                        )
                        loadInitialData()
                        loginResult = UiResult.Success(Unit)
                        Log.d("AppViewModel", "Login successful")
                    }
                    is UiResult.Error -> {
                        loginResult = result
                        errorMsg = result.message
                        Log.e("AppViewModel", "Login error: ${result.message}")
                    }
                    is UiResult.Loading -> {}
                }
            } catch (e: Exception) {
                val result = ErrorParser.handleException<Unit>(e)
                loginResult = result
                if (result is UiResult.Error) {
                    errorMsg = result.message
                    Log.e("AppViewModel", "Login exception: ${result.message}", e)
                }
            } finally {
                isLoading = false
            }
        }
    }

    var registerResult by mutableStateOf<UiResult<Unit>?>(null); private set
    
    fun register(
        email: String,
        password: String,
        role: String,
        company: String?
    ) {
        viewModelScope.launch {
            registerResult = UiResult.Loading
            isLoading = true
            errorMsg = null
            try {
                val apiRole = role.lowercase() // "employer" or "candidate"
                val response = api.register(RegisterRequest(email, password, apiRole, company))
                val result = ErrorParser.handleResponse(response)
                when (result) {
                    is UiResult.Success -> {
                        val authResponse = result.data
                        TokenStorage.saveToken(
                            context,
                            authResponse.token,
                            authResponse.user.id,
                            authResponse.user.email,
                            authResponse.user.role
                        )
                        currentUser = User(
                            id = authResponse.user.id,
                            name = email.split("@").first(),
                            role = authResponse.user.role,
                            email = authResponse.user.email,
                            company = authResponse.user.company
                        )
                        loadInitialData()
                        registerResult = UiResult.Success(Unit)
                        Log.d("AppViewModel", "Registration successful")
                    }
                    is UiResult.Error -> {
                        registerResult = result
                        errorMsg = result.message
                        Log.e("AppViewModel", "Registration error: ${result.message}")
                    }
                    is UiResult.Loading -> {}
                }
            } catch (e: Exception) {
                val result = ErrorParser.handleException<Unit>(e)
                registerResult = result
                if (result is UiResult.Error) {
                    errorMsg = result.message
                    Log.e("AppViewModel", "Registration exception: ${result.message}", e)
                }
            } finally {
                isLoading = false
            }
        }
    }

    fun logout(onComplete: () -> Unit = {}) {
        TokenStorage.clear(context)
        currentUser = null
        profile = null
        allVacancies.clear()
        myVacancies.clear()
        remoteVacancies.clear()
        currentResume = null
        resumes.clear()
        myApplications.clear()
        vacancyApplications.clear()
        chats.clear()
        _messagesByChat.clear()
        selectedVacancy = null
        lastQuery = ""
        errorMsg = null
        isLoading = false
        // Employer resumes / respond state — чтобы не показывать «гостя» и старые данные
        employerResumes.clear()
        employerResumesLoading = false
        employerResumesError = null
        employerResumeSearchQuery = ""
        respondToResumeResult = null
        createApplicationResult = null
        chatApplicationResult = null
        loginResult = null
        registerResult = null
        onComplete()
    }

    // Profile
    fun loadProfile() {
        viewModelScope.launch {
            try {
                val response = api.getProfile()
                if (response.isSuccessful && response.body() != null) {
                    profile = response.body()!!
                    // Update currentUser with profile data
                    currentUser = currentUser?.copy(
                        name = response.body()!!.fullName ?: response.body()!!.email.split("@").first(),
                        company = response.body()!!.companyName
                    )
                }
            } catch (e: Exception) {
                // Silent fail
            }
        }
    }

    fun updateProfile(
        fullName: String? = null,
        companyName: String? = null,
        about: String? = null,
        contacts: String? = null,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            isLoading = true
            try {
                val response = api.updateProfile(
                    UpdateProfileRequest(fullName, companyName, about, contacts)
                )
                if (response.isSuccessful && response.body() != null) {
                    profile = response.body()!!
                    currentUser = currentUser?.copy(
                        name = response.body()!!.fullName ?: response.body()!!.email.split("@").first(),
                        company = response.body()!!.companyName
                    )
                    onSuccess()
                } else {
                    onError("Failed to update profile")
                }
            } catch (e: Exception) {
                onError(e.message ?: "Network error")
            } finally {
                isLoading = false
            }
        }
    }

    // Vacancies
    fun loadAllVacancies() {
        viewModelScope.launch {
            isLoading = true
            errorMsg = null
            try {
                val response = api.getAllVacancies()
                if (response.isSuccessful && response.body() != null) {
                    allVacancies.clear()
                    allVacancies.addAll(response.body()!!.map { it.toVacancy(context) })
                } else {
                    errorMsg = "Failed to load vacancies"
                }
            } catch (e: Exception) {
                errorMsg = e.message ?: "Network error"
            } finally {
                isLoading = false
            }
        }
    }

    fun searchVacancies(query: String) {
        if (query.isBlank()) return
        lastQuery = query
        isLoading = true
        errorMsg = null
        remoteVacancies.clear()

        viewModelScope.launch {
            try {
                val response = api.searchVacancies(query)
                if (response.isSuccessful && response.body() != null) {
                    remoteVacancies.clear()
                    remoteVacancies.addAll(response.body()!!.map { it.toVacancy(context) })
                    // История добавляется в UI через debounce
                } else {
                    errorMsg = "Search failed"
                }
            } catch (e: Exception) {
                errorMsg = e.message ?: "Network error"
            } finally {
                isLoading = false
            }
        }
    }

    fun loadVacancy(id: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            isLoading = true
            try {
                val response = api.getVacancy(id)
                if (response.isSuccessful && response.body() != null) {
                    selectedVacancy = response.body()!!.toVacancy(context)
                    onSuccess()
                } else {
                    onError("Vacancy not found")
                }
            } catch (e: Exception) {
                onError(e.message ?: "Network error")
            } finally {
                isLoading = false
            }
        }
    }

    fun loadMyVacancies() {
        viewModelScope.launch {
            isLoading = true
            try {
                val response = api.getMyVacancies()
                if (response.isSuccessful && response.body() != null) {
                    myVacancies.clear()
                    myVacancies.addAll(response.body()!!.map { it.toVacancy(context) })
                }
            } catch (e: Exception) {
                errorMsg = e.message ?: "Network error"
            } finally {
                isLoading = false
            }
        }
    }

    var createVacancyResult by mutableStateOf<UiResult<String>?>(null); private set
    
    fun createVacancy(
        title: String,
        description: String,
        location: String?,
        salaryFrom: Int?,
        salaryTo: Int?
    ) {
        viewModelScope.launch {
            createVacancyResult = UiResult.Loading
            isLoading = true
            errorMsg = null
            try {
                val response = api.createVacancy(
                    CreateVacancyRequest(title, description, location, salaryFrom, salaryTo)
                )
                val result = ErrorParser.handleResponse(response)
                when (result) {
                    is UiResult.Success -> {
                        val vacancy = result.data.toVacancy(context)
                        myVacancies.add(0, vacancy)
                        createVacancyResult = UiResult.Success(vacancy.id)
                        // Обновляем список для синхронизации с сервером (неблокирующий вызов)
                        viewModelScope.launch {
                            try {
                                val refreshResponse = api.getMyVacancies()
                                if (refreshResponse.isSuccessful && refreshResponse.body() != null) {
                                    myVacancies.clear()
                                    myVacancies.addAll(refreshResponse.body()!!.map { it.toVacancy(context) })
                                }
                            } catch (e: Exception) {
                                // Silent fail - локальное состояние уже обновлено
                            }
                        }
                        Log.d("AppViewModel", "Vacancy created successfully")
                    }
                    is UiResult.Error -> {
                        createVacancyResult = result
                        errorMsg = result.message
                        Log.e("AppViewModel", "Create vacancy error: ${result.message}")
                    }
                    is UiResult.Loading -> {}
                }
            } catch (e: Exception) {
                val result = ErrorParser.handleException<String>(e)
                createVacancyResult = result
                if (result is UiResult.Error) {
                    errorMsg = result.message
                    Log.e("AppViewModel", "Create vacancy exception: ${result.message}", e)
                }
            } finally {
                isLoading = false
            }
        }
    }

    var updateVacancyResult by mutableStateOf<UiResult<Unit>?>(null); private set
    
    fun updateVacancy(
        id: String,
        title: String?,
        description: String?,
        location: String?,
        salaryFrom: Int?,
        salaryTo: Int?
    ) {
        viewModelScope.launch {
            updateVacancyResult = UiResult.Loading
            isLoading = true
            errorMsg = null
            try {
                val response = api.updateVacancy(
                    id,
                    UpdateVacancyRequest(title, description, location, salaryFrom, salaryTo)
                )
                val result = ErrorParser.handleResponse(response)
                when (result) {
                    is UiResult.Success -> {
                        loadMyVacancies() // Обновляем список вакансий
                        updateVacancyResult = UiResult.Success(Unit)
                        Log.d("AppViewModel", "Vacancy updated successfully")
                    }
                    is UiResult.Error -> {
                        updateVacancyResult = result
                        errorMsg = result.message
                        Log.e("AppViewModel", "Update vacancy error: ${result.message}")
                    }
                    is UiResult.Loading -> {}
                }
            } catch (e: Exception) {
                val result = ErrorParser.handleException<Unit>(e)
                updateVacancyResult = result
                if (result is UiResult.Error) {
                    errorMsg = result.message
                    Log.e("AppViewModel", "Update vacancy exception: ${result.message}", e)
                }
            } finally {
                isLoading = false
            }
        }
    }

    // Resumes
    fun loadMyResume() {
        // Используем loadAllResumes для обратной совместимости
        loadAllResumes()
    }

    fun createResume(
        fullName: String,
        position: String,
        skills: String,
        experience: String,
        education: String,
        contacts: String,
        onResult: (UiResult<String>) -> Unit
    ) {
        viewModelScope.launch {
            onResult(UiResult.Loading)
            isLoading = true
            errorMsg = null
            try {
                val response = api.createResume(
                    CreateResumeRequest(fullName, position, skills, experience, education, contacts)
                )
                val result = ErrorParser.handleResponse(response)
                when (result) {
                    is UiResult.Success -> {
                        val savedResume = result.data.toResume()
                        // Обновляем список резюме
                        val index = resumes.indexOfFirst { it.id == savedResume.id }
                        if (index >= 0) {
                            resumes[index] = savedResume
                        } else {
                            resumes.add(savedResume)
                        }
                        currentResume = savedResume
                        onResult(UiResult.Success(savedResume.id))
                        Log.d("AppViewModel", "Resume created successfully: ${savedResume.id}")
                    }
                    is UiResult.Error -> {
                        onResult(result)
                        errorMsg = result.message
                        Log.e("AppViewModel", "Create resume error: ${result.message}")
                    }
                    is UiResult.Loading -> {}
                }
            } catch (e: Exception) {
                val result = ErrorParser.handleException<String>(e)
                onResult(result)
                if (result is UiResult.Error) {
                    errorMsg = result.message
                    Log.e("AppViewModel", "Create resume exception: ${result.message}", e)
                }
            } finally {
                isLoading = false
            }
        }
    }

    fun updateResume(
        id: String,
        fullName: String?,
        position: String?,
        skills: String?,
        experience: String?,
        education: String?,
        contacts: String?,
        onResult: (UiResult<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            onResult(UiResult.Loading)
            isLoading = true
            errorMsg = null
            try {
                val response = api.updateResume(
                    id,
                    UpdateResumeRequest(fullName, position, skills, experience, education, contacts)
                )
                val result = ErrorParser.handleResponse(response)
                when (result) {
                    is UiResult.Success -> {
                        val savedResume = result.data.toResume()
                        // Обновляем список резюме
                        val index = resumes.indexOfFirst { it.id == savedResume.id }
                        if (index >= 0) {
                            resumes[index] = savedResume
                        } else {
                            resumes.add(savedResume)
                        }
                        currentResume = savedResume
                        onResult(UiResult.Success(Unit))
                        Log.d("AppViewModel", "Resume updated successfully: $id")
                    }
                    is UiResult.Error -> {
                        onResult(result)
                        errorMsg = result.message
                        Log.e("AppViewModel", "Update resume error: ${result.message}")
                    }
                    is UiResult.Loading -> {}
                }
            } catch (e: Exception) {
                val result = ErrorParser.handleException<Unit>(e)
                onResult(result)
                if (result is UiResult.Error) {
                    errorMsg = result.message
                    Log.e("AppViewModel", "Update resume exception: ${result.message}", e)
                }
            } finally {
                isLoading = false
            }
        }
    }

    // Applications
    var createApplicationResult by mutableStateOf<UiResult<String>?>(null); private set // chatId

    /** Сбрасывает результат отклика на вакансию, чтобы не триггерить автопереход в чат при заходе на экраны списков. */
    fun clearCreateApplicationResult() {
        createApplicationResult = null
    }

    fun createApplication(
        vacancyId: String,
        resumeId: String,
        message: String? = null
    ) {
        viewModelScope.launch {
            createApplicationResult = UiResult.Loading
            isLoading = true
            errorMsg = null
            try {
                val response = api.createApplication(
                    CreateApplicationRequest(vacancyId, resumeId, message)
                )
                val result = ErrorParser.handleResponse(response)
                when (result) {
                    is UiResult.Success -> {
                        val application = result.data
                        loadMyApplications()
                        loadMyChats() // Refresh chats
                        createApplicationResult = UiResult.Success(application.chatId ?: "")
                        Log.d("AppViewModel", "Application created successfully, chatId: ${application.chatId}")
                    }
                    is UiResult.Error -> {
                        createApplicationResult = result
                        errorMsg = result.message
                        Log.e("AppViewModel", "Create application error: ${result.message}")
                    }
                    is UiResult.Loading -> {}
                }
            } catch (e: Exception) {
                val result = ErrorParser.handleException<String>(e)
                createApplicationResult = result
                if (result is UiResult.Error) {
                    errorMsg = result.message
                    Log.e("AppViewModel", "Create application exception: ${result.message}", e)
                }
            } finally {
                isLoading = false
            }
        }
    }

    fun loadMyApplications() {
        viewModelScope.launch {
            try {
                val response = api.getMyApplications()
                if (response.isSuccessful && response.body() != null) {
                    myApplications.clear()
                    myApplications.addAll(response.body()!!.map { it.toApplication() })
                }
            } catch (e: Exception) {
                // Silent fail
            }
        }
    }

    fun loadApplicationsByVacancy(vacancyId: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            isLoading = true
            try {
                val response = api.getApplicationsByVacancy(vacancyId)
                if (response.isSuccessful && response.body() != null) {
                    vacancyApplications.clear()
                    vacancyApplications.addAll(response.body()!!.map { it.toApplication() })
                } else {
                    onError("Failed to load applications")
                }
            } catch (e: Exception) {
                onError(e.message ?: "Network error")
            } finally {
                isLoading = false
            }
        }
    }

    fun updateApplicationStatus(
        id: String,
        status: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            isLoading = true
            try {
                val response = api.updateApplicationStatus(id, UpdateApplicationStatusRequest(status))
                if (response.isSuccessful && response.body() != null) {
                    loadApplicationsByVacancy(selectedVacancy?.id ?: "", onError)
                    onSuccess()
                } else {
                    onError("Failed to update status")
                }
            } catch (e: Exception) {
                onError(e.message ?: "Network error")
            } finally {
                isLoading = false
            }
        }
    }

    // Chats
    fun loadMyChats() {
        viewModelScope.launch {
            try {
                val response = api.getMyChats()
                if (response.isSuccessful && response.body() != null) {
                    chats.clear()
                    chats.addAll(response.body()!!.map { it.toChat(context) })
                }
            } catch (e: Exception) {
                // Silent fail
            }
        }
    }

    fun loadMessages(chatId: String) {
        viewModelScope.launch {
            try {
                val response = api.getChatMessages(chatId)
                if (response.isSuccessful && response.body() != null) {
                    val list = ensureMessagesList(chatId)
                    val messages = response.body()!!.map { it.toMessage(context) }
                    list.clear()
                    list.addAll(messages)
                }
            } catch (e: Exception) {
                Log.e("AppViewModel", "Failed to load messages: ${e.message}", e)
            }
        }
    }

    var chatApplicationResult by mutableStateOf<UiResult<ApplicationDto>?>(null); private set

    fun loadChatApplication(chatId: String) {
        viewModelScope.launch {
            chatApplicationResult = null
            try {
                val response = api.getChatApplication(chatId)
                val result = ErrorParser.handleResponse(response)
                when (result) {
                    is UiResult.Success -> chatApplicationResult = UiResult.Success(result.data)
                    is UiResult.Error -> chatApplicationResult = UiResult.Error(result.message, result.code)
                    is UiResult.Loading -> chatApplicationResult = UiResult.Loading
                }
            } catch (e: Exception) {
                chatApplicationResult = ErrorParser.handleException(e)
            }
        }
    }

    fun updateChatApplicationStatus(chatId: String, status: String, onError: (String) -> Unit = {}) {
        viewModelScope.launch {
            try {
                val response = api.updateChatApplicationStatus(chatId, UpdateApplicationStatusRequest(status))
                val result = ErrorParser.handleResponse(response)
                when (result) {
                    is UiResult.Success -> {
                        chatApplicationResult = UiResult.Success(result.data)
                        loadMessages(chatId)
                    }
                    is UiResult.Error -> onError(result.message)
                    is UiResult.Loading -> {}
                }
            } catch (e: Exception) {
                val res = ErrorParser.handleException<ApplicationDto>(e)
                if (res is UiResult.Error) onError(res.message)
            }
        }
    }

    // Для обратной совместимости
    fun loadChatMessages(chatId: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            isLoading = true
            try {
                val response = api.getChatMessages(chatId)
                if (response.isSuccessful && response.body() != null) {
                    val list = ensureMessagesList(chatId)
                    val messages = response.body()!!.map { it.toMessage(context) }
                    list.clear()
                    list.addAll(messages)
                } else {
                    onError("Failed to load messages")
                }
            } catch (e: Exception) {
                onError(e.message ?: "Network error")
            } finally {
                isLoading = false
            }
        }
    }

    fun deleteResume(id: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            isLoading = true
            errorMsg = null
            try {
                val response = api.deleteResume(id)
                if (response.isSuccessful) {
                    // Удаляем из локального списка
                    resumes.removeAll { it.id == id }
                    if (currentResume?.id == id) {
                        currentResume = null
                    }
                    loadAllResumes() // Обновляем список
                    onSuccess()
                    Log.d("AppViewModel", "Resume deleted successfully: $id")
                } else {
                    val error = ErrorParser.handleResponse<Unit>(response)
                    val errorMsg = if (error is UiResult.Error) error.message else "Failed to delete resume"
                    onError(errorMsg)
                    Log.e("AppViewModel", "Delete resume error: $errorMsg")
                }
            } catch (e: Exception) {
                val errorMsg = e.message ?: "Network error"
                onError(errorMsg)
                Log.e("AppViewModel", "Delete resume exception: $errorMsg", e)
            } finally {
                isLoading = false
            }
        }
    }

    fun deleteVacancy(id: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            isLoading = true
            errorMsg = null
            try {
                val response = api.deleteVacancy(id)
                if (response.isSuccessful) {
                    // Удаляем из локального списка
                    myVacancies.removeAll { it.id == id }
                    if (selectedVacancy?.id == id) {
                        selectedVacancy = null
                    }
                    loadMyVacancies() // Обновляем список
                    onSuccess()
                    Log.d("AppViewModel", "Vacancy deleted successfully: $id")
                } else {
                    val error = ErrorParser.handleResponse<Unit>(response)
                    val errorMsg = if (error is UiResult.Error) error.message else "Failed to delete vacancy"
                    onError(errorMsg)
                    Log.e("AppViewModel", "Delete vacancy error: $errorMsg")
                }
            } catch (e: Exception) {
                val errorMsg = e.message ?: "Network error"
                onError(errorMsg)
                Log.e("AppViewModel", "Delete vacancy exception: $errorMsg", e)
            } finally {
                isLoading = false
            }
        }
    }

    fun sendMessage(chatId: String, text: String, onError: (String) -> Unit) {
        val list = ensureMessagesList(chatId)
        val currentUserId = TokenStorage.getUserId(context)
        
        // Оптимистичное сообщение
        val tempId = "local-${System.currentTimeMillis()}"
        val now = java.time.Instant.now().toString()
        val optimistic = Message(
            id = tempId,
            chatId = chatId,
            from = "You",
            text = text,
            time = now.substringAfterLast("T").substringBeforeLast(".").take(5)
        )
        list.add(optimistic)
        
        viewModelScope.launch {
            try {
                val response = api.sendMessage(chatId, SendMessageRequest(text))
                if (response.isSuccessful && response.body() != null) {
                    val sentMessage = response.body()!!.toMessage(context)
                    // Заменяем оптимистичное сообщение на реальное
                    val idx = list.indexOfFirst { it.id == tempId }
                    if (idx >= 0) {
                        list[idx] = sentMessage
                    } else {
                        // Если не нашли, просто добавляем
                        list.add(sentMessage)
                    }
                } else {
                    // Удаляем оптимистичное сообщение при ошибке
                    val idx = list.indexOfFirst { it.id == tempId }
                    if (idx >= 0) {
                        list.removeAt(idx)
                    }
                    onError("Failed to send message")
                }
            } catch (e: Exception) {
                // Удаляем оптимистичное сообщение при ошибке
                val idx = list.indexOfFirst { it.id == tempId }
                if (idx >= 0) {
                    list.removeAt(idx)
                }
                onError(e.message ?: "Network error")
            }
        }
    }

    // Helpers
    fun clearSearch() {
        lastQuery = ""
        errorMsg = null
        isLoading = false
        remoteVacancies.clear()
    }

    fun clearResumeSearch() {
        employerResumeSearchQuery = ""
        employerResumesError = null
        employerResumesLoading = false
        employerResumes.clear()
    }

    fun chatsForCurrentRole(): List<Chat> = chats

    // Employer resumes methods
    fun loadAllResumesForEmployer() {
        viewModelScope.launch {
            employerResumesLoading = true
            employerResumesError = null
            try {
                val response = api.getAllResumes()
                val result = ErrorParser.handleResponse<List<ResumeDto>>(response)
                when (result) {
                    is UiResult.Success -> {
                        employerResumes.clear()
                        employerResumes.addAll(result.data.map { it.toResume() })
                        employerResumesError = null
                    }
                    is UiResult.Error -> {
                        employerResumesError = result.message
                    }
                    is UiResult.Loading -> {}
                }
            } catch (e: Exception) {
                val result = ErrorParser.handleException<List<ResumeDto>>(e)
                employerResumesError = if (result is UiResult.Error) result.message else "Network error"
            } finally {
                employerResumesLoading = false
            }
        }
    }

    fun searchResumesForEmployer(query: String) {
        viewModelScope.launch {
            employerResumesLoading = true
            employerResumesError = null
            employerResumeSearchQuery = query
            try {
                val response = api.searchResumes(query)
                val result = ErrorParser.handleResponse<List<ResumeDto>>(response)
                when (result) {
                    is UiResult.Success -> {
                        employerResumes.clear()
                        employerResumes.addAll(result.data.map { it.toResume() })
                        employerResumesError = null
                    }
                    is UiResult.Error -> {
                        employerResumesError = result.message
                    }
                    is UiResult.Loading -> {}
                }
            } catch (e: Exception) {
                val result = ErrorParser.handleException<List<ResumeDto>>(e)
                employerResumesError = if (result is UiResult.Error) result.message else "Network error"
            } finally {
                employerResumesLoading = false
            }
        }
    }

    var respondToResumeResult by mutableStateOf<UiResult<String>?>(null); private set

    /** Сбрасывает результат отклика на резюме, чтобы не триггерить автопереход в чат при заходе на экраны списков. */
    fun clearRespondToResumeResult() {
        respondToResumeResult = null
    }

    fun loadResumeForEmployer(resumeId: String, onSuccess: (Resume) -> Unit) {
        viewModelScope.launch {
            try {
                val response = api.getResume(resumeId)
                val result = ErrorParser.handleResponse<ResumeDto>(response)
                when (result) {
                    is UiResult.Success -> {
                        onSuccess(result.data.toResume())
                    }
                    is UiResult.Error -> {
                        Log.e("AppViewModel", "Failed to load resume: ${result.message}")
                    }
                    is UiResult.Loading -> {}
                }
            } catch (e: Exception) {
                Log.e("AppViewModel", "Failed to load resume: ${e.message}", e)
            }
        }
    }

    fun respondToResume(resumeId: String, vacancyId: String, onSuccess: (String) -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            respondToResumeResult = UiResult.Loading
            try {
                val response = api.respondToResume(resumeId, RespondToResumeBody(vacancyId))
                val result = ErrorParser.handleResponse<RespondToResumeResponse>(response)
                when (result) {
                    is UiResult.Success -> {
                        val chatId = result.data.chatId
                        respondToResumeResult = UiResult.Success(chatId)
                        loadMyChats()
                        onSuccess(chatId)
                    }
                    is UiResult.Error -> {
                        respondToResumeResult = UiResult.Error(result.message, result.code)
                        onError(result.message)
                    }
                    is UiResult.Loading -> {}
                }
            } catch (e: Exception) {
                val result = ErrorParser.handleException<RespondToResumeResponse>(e)
                val errorMsg = if (result is UiResult.Error) result.message else "Network error"
                respondToResumeResult = if (result is UiResult.Error) UiResult.Error(result.message, result.code) else null
                onError(errorMsg)
            }
        }
    }

    // Filters
    var vacancyFilter by mutableStateOf(VacancyFilter()); private set
    fun updateVacancyFilter(query: String? = null, schedule: String? = vacancyFilter.schedule, minSalary: Int? = vacancyFilter.minSalary) {
        vacancyFilter = vacancyFilter.copy(query = query ?: vacancyFilter.query, schedule = schedule, minSalary = minSalary)
    }
    fun resetVacancyFilter() { vacancyFilter = VacancyFilter() }

    val selectedSchedules = mutableStateListOf<String>()
    fun toggleScheduleFilter(s: String) {
        if (selectedSchedules.contains(s)) selectedSchedules.remove(s) else selectedSchedules.add(s)
    }
    fun clearScheduleFilter() = selectedSchedules.clear()

    fun filteredVacancies(): List<Vacancy> {
        val source = if (lastQuery.isNotBlank()) remoteVacancies else allVacancies
        val q = vacancyFilter.query.trim().lowercase()

        return source.filter { v ->
            val okQuery = q.isEmpty() ||
                    v.title.lowercase().contains(q) ||
                    v.company.lowercase().contains(q)

            val okSchedule = if (selectedSchedules.isNotEmpty()) {
                val sch = v.schedule ?: ""
                sch in selectedSchedules
            } else {
                true
            }

            val okSalary = vacancyFilter.minSalary?.let { parseSalary(v.salary) >= it } ?: true
            okQuery && okSchedule && okSalary
        }
    }

    private fun parseSalary(s: String?): Int = s?.filter { it.isDigit() }?.toIntOrNull() ?: 0

    // Missing methods for UI
    fun getResume(id: String): Resume? = resumes.find { it.id == id } ?: currentResume?.takeIf { it.id == id }
    
    var upsertResumeResult by mutableStateOf<UiResult<String>?>(null); private set
    
    fun upsertResume(resume: Resume) {
        viewModelScope.launch {
            upsertResumeResult = UiResult.Loading
            isLoading = true
            errorMsg = null
            try {
                val result = if (resume.id.isEmpty() || getResume(resume.id) == null) {
                    // Create new
                    val response = api.createResume(
                        CreateResumeRequest(
                            fullName = resume.userName,
                            position = resume.desiredPosition ?: "",
                            skills = resume.skills ?: "",
                            experience = resume.experience ?: "",
                            education = resume.education ?: "",
                            contacts = "" // TODO: Add contacts field
                        )
                    )
                    ErrorParser.handleResponse(response)
                } else {
                    // Update existing
                    val response = api.updateResume(
                        resume.id,
                        UpdateResumeRequest(
                            fullName = resume.userName,
                            position = resume.desiredPosition,
                            skills = resume.skills,
                            experience = resume.experience,
                            education = resume.education,
                            contacts = null
                        )
                    )
                    ErrorParser.handleResponse(response)
                }
                
                when (result) {
                    is UiResult.Success -> {
                        val savedResume = result.data.toResume()
                        currentResume = savedResume
                        val index = resumes.indexOfFirst { it.id == savedResume.id }
                        if (index >= 0) {
                            resumes[index] = savedResume
                        } else {
                            resumes.add(savedResume)
                        }
                        upsertResumeResult = UiResult.Success(savedResume.id)
                        Log.d("AppViewModel", "Resume saved successfully")
                    }
                    is UiResult.Error -> {
                        upsertResumeResult = result
                        errorMsg = result.message
                        Log.e("AppViewModel", "Upsert resume error: ${result.message}")
                    }
                    is UiResult.Loading -> {}
                }
            } catch (e: Exception) {
                val result = ErrorParser.handleException<String>(e)
                upsertResumeResult = result
                if (result is UiResult.Error) {
                    errorMsg = result.message
                    Log.e("AppViewModel", "Upsert resume exception: ${result.message}", e)
                }
            } finally {
                isLoading = false
            }
        }
    }
    
    // Удален respondToVacancy - теперь используется createApplication напрямую с выбором резюме
    
    fun toggleRole() {
        // Not implemented - role is fixed after registration
    }
    
    val vacancies: List<Vacancy>
        get() = if (lastQuery.isNotBlank()) remoteVacancies else allVacancies
}

// Extension functions to convert DTOs to models
private fun VacancyDto.toVacancy(context: Context): Vacancy {
    val salaryStr = when {
        salaryFrom != null && salaryTo != null -> "$salaryFrom-$salaryTo"
        salaryFrom != null -> salaryFrom.toString()
        salaryTo != null -> salaryTo.toString()
        else -> null
    }
    val companyName = companyName?.takeIf { it.isNotBlank() } 
        ?: context.getString(R.string.not_specified)
    return Vacancy(
        id = id,
        title = title,
        company = companyName,
        salary = salaryStr,
        schedule = null, // Not in API
        description = description
    )
}

private fun ResumeDto.toResume(): Resume {
    return Resume(
        id = id,
        userName = fullName,
        desiredPosition = position,
        about = experience,
        skills = skills,
        desiredSalary = null,
        experience = experience,
        education = education
    )
}

private fun ApplicationDto.toApplication(): com.example.wantwork.model.Application {
    return com.example.wantwork.model.Application(
        id = id,
        vacancyId = vacancyId,
        candidateId = candidateId,
        resumeId = resumeId,
        status = status,
        message = message
    )
}

private fun ChatDto.toChat(context: Context): Chat {
    // Формируем человекочитаемое название чата: "Вакансия — Компания"
    val displayTitle = "$vacancyTitle — $companyName"
    val displaySubtitle = lastMessageText ?: "Нет сообщений"
    
    return Chat(
        id = id,
        title = displayTitle,
        subtitle = displaySubtitle
    )
}

private fun MessageDto.toMessage(context: Context): Message {
    val time = createdAt.substringAfterLast("T").substringBeforeLast(".").take(5)
    val isMe = senderId == TokenStorage.getUserId(context)
    return Message(
        id = id,
        chatId = chatId,
        from = if (isMe) "You" else senderId, // TODO: Get sender name
        text = text,
        time = time
    )
}
