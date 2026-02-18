package com.example.wantwork.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.example.wantwork.R
import com.example.wantwork.vm.AppViewModel

@Composable
fun ChatsScreen(
    vm: AppViewModel,
    onOpen: (String) -> Unit
) {
    LaunchedEffect(Unit) {
        vm.loadMyChats()
    }
    val list = vm.chatsForCurrentRole()
    LazyColumn(Modifier.padding(16.dp)) {
        items(list, key = { it.id }) { c ->
            Card(
                modifier = Modifier
                    .padding(bottom = 12.dp)
                    .clickable { onOpen(c.id) }
            ) {
                ListItem(
                    headlineContent = { Text(c.title) },   // кандидат или компания
                    supportingContent = { Text(c.subtitle) }, // позиция
                    leadingContent = { Icon(Icons.Filled.AccountCircle, contentDescription = stringResource(R.string.content_description_account)) },
                    trailingContent = { Text(stringResource(R.string.time)) }
                )
            }
        }
    }
}