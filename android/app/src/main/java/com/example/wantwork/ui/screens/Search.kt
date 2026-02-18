package com.example.wantwork.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.example.wantwork.R
import com.example.wantwork.vm.AppViewModel

@Composable
fun SearchScreen(
    vm: AppViewModel,
    onRespond: (vacancyId: String) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        OutlinedTextField(
            value = "",
            onValueChange = {},
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text("Position") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        LazyColumn {
            items(vm.vacancies, key = { it.id }) { v ->
                Card(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .clickable { /* открыть детали при желании */ }
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(Modifier.fillMaxWidth()) {
                            Text(v.title, modifier = Modifier.weight(1f))
                            Text("Vacancy")
                        }
                        Text(v.company)
                        Spacer(Modifier.height(8.dp))
                        Text("Info:")
                        Text("Salary: ${v.salary ?: "—"}")
                        Text("Work Schedule: ${v.schedule ?: "—"}")
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { onRespond(v.id) },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text(stringResource(R.string.respond))
                        }
                    }
                }
            }
        }
    }
}