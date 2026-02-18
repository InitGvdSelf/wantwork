package com.example.wantwork.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.example.wantwork.R
import com.example.wantwork.model.Resume
import com.example.wantwork.vm.AppViewModel

@Composable
fun ProfileScreen(
    vm: AppViewModel,
    onAddResume: ()->Unit = {},
    onOpenResume: (String)->Unit = {},
    onEditResume: (String)->Unit = {}
) {
    val user = vm.currentUser
    val profile = vm.profile
    val isEmployer = user?.role == "employer"
    
    LaunchedEffect(Unit) {
        vm.loadProfile()
        // Загружаем резюме при открытии/возврате на экран
        if (!isEmployer) {
            vm.loadAllResumes()
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {

        // Шапка
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.AccountCircle, contentDescription = null, modifier = Modifier.size(72.dp))
            Spacer(Modifier.width(12.dp))
            Column {
                Text(user?.name ?: stringResource(R.string.user), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(user?.role ?: "", style = MaterialTheme.typography.labelMedium)
            }
        }

        Spacer(Modifier.height(16.dp))

        if (!isEmployer) {
            // Основная инфа кандидата
            var fullName by remember { mutableStateOf(profile?.fullName ?: "") }
            var about by remember { mutableStateOf(profile?.about ?: "") }
            var contacts by remember { mutableStateOf(profile?.contacts ?: "") }
            
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text(stringResource(R.string.name)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = user?.email ?: "",
                        onValueChange = {},
                        label = { Text(stringResource(R.string.email)) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = false
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = about,
                        onValueChange = { about = it },
                        label = { Text(stringResource(R.string.about_me)) },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 4
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = contacts,
                        onValueChange = { contacts = it },
                        label = { Text(stringResource(R.string.contacts)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            vm.updateProfile(
                                fullName = fullName.takeIf { it.isNotBlank() },
                                about = about.takeIf { it.isNotBlank() },
                                contacts = contacts.takeIf { it.isNotBlank() },
                                onSuccess = {},
                                onError = {}
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.save))
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.my_resumes), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))

            if (vm.resumes.isEmpty()) {
                ElevatedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp)) {
                        Text(stringResource(R.string.no_resumes_yet), style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(6.dp))
                        Text(stringResource(R.string.no_resumes_hint))
                    }
                }
                Spacer(Modifier.weight(1f))
                Button(onClick = onAddResume, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.add_resume)) }
            } else {
                // Список и простая кнопка снизу
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                    items(vm.resumes, key = { it.id }) { r ->
                        SimpleResumeCard(
                            resume = r,
                            onOpen = { onOpenResume(r.id) },
                            onEdit = { onEditResume(r.id) }
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                }
                Button(onClick = onAddResume, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.add_more)) }
            }
        } else {
            // Профиль компании
            var companyName by remember { mutableStateOf(profile?.companyName ?: user?.company ?: "") }
            var about by remember { mutableStateOf(profile?.about ?: "") }
            var contacts by remember { mutableStateOf(profile?.contacts ?: "") }
            
            // Инициализируем companyName из профиля или currentUser при первой загрузке
            LaunchedEffect(profile) {
                if (profile != null) {
                    companyName = profile.companyName ?: user?.company ?: ""
                }
            }
            
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    OutlinedTextField(
                        value = companyName,
                        onValueChange = { 
                            // Не позволяем сделать company пустым
                            if (it.isNotBlank() || companyName.isNotBlank()) {
                                companyName = it
                            }
                        },
                        label = { Text(stringResource(R.string.company_name)) },
                        modifier = Modifier.fillMaxWidth(),
                        supportingText = { Text("Обязательное поле") }
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = about,
                        onValueChange = { about = it },
                        label = { Text(stringResource(R.string.description)) },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 4
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = contacts,
                        onValueChange = { contacts = it },
                        label = { Text(stringResource(R.string.contacts)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            // Проверяем, что company не пустое
                            if (companyName.isBlank()) {
                                return@Button
                            }
                            vm.updateProfile(
                                companyName = companyName,
                                about = about.takeIf { it.isNotBlank() },
                                contacts = contacts.takeIf { it.isNotBlank() },
                                onSuccess = {},
                                onError = {}
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = companyName.isNotBlank() && !vm.isLoading
                    ) {
                        Text(stringResource(R.string.save))
                    }
                }
            }
        }
    }
}

/* === ПРОСТАЯ карточка резюме (как было) === */
@Composable
private fun SimpleResumeCard(
    resume: Resume,
    onOpen: () -> Unit,
    onEdit: () -> Unit
) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Work, contentDescription = stringResource(R.string.content_description_work))
                Spacer(Modifier.width(8.dp))
                Text(resume.desiredPosition.ifBlank { stringResource(R.string.position_default) }, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.desired_salary_short, resume.desiredSalary ?: stringResource(R.string.dash)))
            Text(stringResource(R.string.skills_short, resume.skills.ifBlank { stringResource(R.string.dash) }))
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(onClick = onOpen, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.view)) }
                Button(onClick = onEdit, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.edit)) }
            }
        }
    }
}