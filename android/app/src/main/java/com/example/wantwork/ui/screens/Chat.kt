package com.example.wantwork.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.example.wantwork.R
import com.example.wantwork.network.UiResult
import com.example.wantwork.vm.AppViewModel

private fun statusLabel(status: String): String = when (status) {
    "sent" -> "Отправлен"
    "in_review" -> "На рассмотрении"
    "accepted" -> "Принят"
    "rejected" -> "Отклонён"
    else -> status
}

@Composable
fun ChatScreen(vm: AppViewModel, chatId: String) {
    var text by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showStatusDialog by remember { mutableStateOf(false) }

    LaunchedEffect(chatId) {
        vm.loadMessages(chatId)
        vm.loadChatApplication(chatId)
    }

    val appResult = vm.chatApplicationResult
    val application = (appResult as? UiResult.Success)?.data
    val role = vm.currentUser?.role
    val initiator = application?.initiatorRole ?: "candidate"
    val canChangeStatus = when (initiator) {
        "candidate" -> role == "employer"
        "employer" -> role == "candidate"
        else -> role == "employer"
    }

    Column(Modifier.fillMaxSize()) {
        if (application != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AssistChip(
                    onClick = { /* no-op */ },
                    label = { Text("Статус: ${statusLabel(application.status)}") }
                )
                if (canChangeStatus) {
                    Button(onClick = { showStatusDialog = true }) {
                        Text("Изменить статус")
                    }
                }
            }
        }
        LazyColumn(Modifier.weight(1f).padding(16.dp)) {
            val msgs = vm.messages(chatId)
            items(msgs, key = { it.id }) { m ->
                val isMe = m.from == "You"
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start
                ) {
                    Surface(tonalElevation = 1.dp) {
                        Column(Modifier.padding(12.dp)) {
                            Text(m.text)
                            Spacer(Modifier.height(4.dp))
                            Text(m.time, textAlign = TextAlign.End)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        if (errorMessage != null) {
            Text(
                text = errorMessage!!,
                color = androidx.compose.material3.MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = { 
                    text = it
                    errorMessage = null // Сбрасываем ошибку при вводе
                },
                placeholder = { Text(stringResource(R.string.type_message)) },
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = {
                if (text.isNotBlank()) {
                    val messageText = text
                    text = "" // Очищаем поле сразу
                    vm.sendMessage(chatId, messageText) { error ->
                        errorMessage = error
                    }
                }
            }) { Icon(Icons.Filled.Send, contentDescription = stringResource(R.string.content_description_send)) }
        }
    }

    if (showStatusDialog) {
        var selectedStatus by remember(showStatusDialog, application?.status) {
            mutableStateOf(application?.status ?: "sent")
        }
        val statuses = listOf("sent", "in_review", "accepted", "rejected")
        AlertDialog(
            onDismissRequest = { showStatusDialog = false },
            title = { Text("Изменить статус отклика") },
            text = {
                Column {
                    statuses.forEach { status ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            androidx.compose.material3.RadioButton(
                                selected = selectedStatus == status,
                                onClick = { selectedStatus = status }
                            )
                            Text(
                                statusLabel(status),
                                Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showStatusDialog = false
                        vm.updateChatApplicationStatus(chatId, selectedStatus) { err ->
                            errorMessage = err
                        }
                    }
                ) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showStatusDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}