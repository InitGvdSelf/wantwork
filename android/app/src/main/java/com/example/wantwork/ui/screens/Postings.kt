package com.example.wantwork.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.example.wantwork.R
import com.example.wantwork.vm.AppViewModel

@Composable
fun PostingsScreen(
    vm: AppViewModel,
    onCreateVacancy: ()->Unit,
    onOpenVacancy: (String)->Unit,
    onEditVacancy: (String)->Unit,
    onGoToChats: ()->Unit,
    onDeleteVacancy: (String)->Unit = {}
) {
    var showDeleteDialogFor by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        vm.loadMyVacancies()
    }
    val my = vm.myVacancies

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateVacancy,
                icon = { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.content_description_add)) },
                text = { Text(stringResource(R.string.create_vacancy)) }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 96.dp), // место под FAB
        ) {
            item { Spacer(Modifier.height(8.dp)) }

            items(my, key = { it.id }) { v ->
                ElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenVacancy(v.id) }
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(v.title, style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(4.dp))
                                Text(stringResource(R.string.salary_short, v.salary ?: stringResource(R.string.dash)) + " • " + stringResource(R.string.schedule_short, v.schedule ?: stringResource(R.string.dash)))
                                if (!v.description.isNullOrBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(v.description!!)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End) {
                            IconButton(
                                onClick = { showDeleteDialogFor = v.id },
                                modifier = Modifier.padding(end = 4.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Удалить",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                            Button(
                                onClick = { onEditVacancy(v.id) },
                                modifier = Modifier.padding(end = 8.dp)
                            ) {
                                Text(stringResource(R.string.edit))
                            }
                        }
                    }
                }
            }

            if (my.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.no_vacancies_yet),
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            }
        }
    }
    
    // Диалог подтверждения удаления
    showDeleteDialogFor?.let { vacancyId ->
        AlertDialog(
            onDismissRequest = { showDeleteDialogFor = null },
            title = { Text("Удалить вакансию?") },
            text = { Text("Это действие нельзя отменить. Вакансия и все связанные отклики будут удалены.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialogFor = null
                        vm.deleteVacancy(
                            id = vacancyId,
                            onSuccess = {
                                onDeleteVacancy(vacancyId)
                            },
                            onError = { error ->
                                // Ошибка будет показана через snackbar в MainActivity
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
                TextButton(onClick = { showDeleteDialogFor = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}
