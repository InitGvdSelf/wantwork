package com.example.wantwork.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.example.wantwork.R
import com.example.wantwork.vm.AppViewModel

@Composable
fun ResumeListScreen(
    vm: AppViewModel,
    onAdd: ()->Unit,
    onOpen: (String)->Unit,   // просмотр
    onEdit: (String)->Unit
) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.my_resumes_title), style = MaterialTheme.typography.titleLarge)
            Button(onClick = onAdd) { Text(stringResource(R.string.add_more)) }
        }
        Spacer(Modifier.height(8.dp))
        if (vm.resumes.isEmpty()) {
            Text(stringResource(R.string.no_resumes))
        } else {
            LazyColumn {
                items(vm.resumes, key = { it.id }) { r ->
                    ElevatedCard(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .clickable { onOpen(r.id) }
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text(r.desiredPosition, style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.desired_salary_short, r.desiredSalary ?: stringResource(R.string.dash)))
                            Text(stringResource(R.string.skills_short, r.skills))
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { onOpen(r.id) }) { Text(stringResource(R.string.view)) }
                                Button(onClick = { onEdit(r.id) }) { Text(stringResource(R.string.edit)) }
                            }
                        }
                    }
                }
            }
        }
    }
}