package com.example.wantwork.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.wantwork.R
import com.example.wantwork.model.Resume

@Composable
fun ResumePickerDialog(
    resumes: List<Resume>,
    onResumeSelected: (Resume) -> Unit,
    onDismiss: () -> Unit,
    onCreateResume: () -> Unit
) {
    var selectedResume by remember { mutableStateOf<Resume?>(null) }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.select_resume_title)) },
        text = {
            if (resumes.isEmpty()) {
                Column {
                    Text(stringResource(R.string.no_resume_dialog_message))
                }
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 400.dp)
                ) {
                    items(resumes, key = { it.id }) { resume ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable { selectedResume = resume },
                            colors = CardDefaults.cardColors(
                                containerColor = if (selectedResume?.id == resume.id) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            )
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Text(
                                    text = resume.userName,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                if (resume.desiredPosition.isNotBlank()) {
                                    Text(
                                        text = resume.desiredPosition,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                if (resume.skills.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Навыки: ${resume.skills}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (resumes.isEmpty()) {
                Button(onClick = onCreateResume) {
                    Text("Создать резюме")
                }
            } else {
                Button(
                    onClick = {
                        selectedResume?.let { onResumeSelected(it) }
                    },
                    enabled = selectedResume != null
                ) {
                    Text(stringResource(R.string.respond))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
