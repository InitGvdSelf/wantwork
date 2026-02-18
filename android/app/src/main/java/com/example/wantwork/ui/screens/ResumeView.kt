package com.example.wantwork.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.example.wantwork.R
import com.example.wantwork.vm.AppViewModel
import androidx.compose.ui.Alignment

@Composable
fun ResumeViewScreen(
    vm: AppViewModel, 
    resumeId: String, 
    onEdit: (String)->Unit,
    onDeleted: () -> Unit = {}
) {
    val r = vm.getResume(resumeId)
    var showDeleteDialog by remember { mutableStateOf(false) }
    
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(stringResource(R.string.resume), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(12.dp))
        if (r == null) {
            Text(stringResource(R.string.not_found))
            return@Column
        }
        ElevatedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(stringResource(R.string.candidate_name, r.userName))
                Text(stringResource(R.string.desired_position_label, r.desiredPosition))
                Text(stringResource(R.string.desired_salary_label, r.desiredSalary ?: stringResource(R.string.dash)))
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.about_me_label)); Text(r.about)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.skills_label)); Text(r.skills)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.experience_label)); Text(r.experience)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.education_label)); Text(r.education)
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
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
                    Button(onClick = { onEdit(r.id) }) { 
                        Text(stringResource(R.string.edit)) 
                    }
                }
            }
        }
    }
    
    // Диалог подтверждения удаления
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Удалить резюме?") },
            text = { Text("Это действие нельзя отменить. Резюме будет удалено навсегда.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        vm.deleteResume(
                            id = resumeId,
                            onSuccess = {
                                onDeleted()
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
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}