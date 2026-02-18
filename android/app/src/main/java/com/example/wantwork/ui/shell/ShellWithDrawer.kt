@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.wantwork.ui.shell

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.compose.ui.res.stringResource
import com.example.wantwork.R
import com.example.wantwork.vm.AppViewModel
import kotlinx.coroutines.launch

@Composable
fun ShellWithDrawer(
    nav: NavHostController,
    vm: AppViewModel,
    onLogout: () -> Unit,
    content: @Composable () -> Unit
) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val user = vm.currentUser

    // Заголовок: компания у работодателя, иначе название приложения
    val titleText = if (user?.role == "employer") {
        user.company ?: vm.profile?.companyName ?: stringResource(R.string.app_title)
    } else {
        stringResource(R.string.app_title)
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Box(Modifier.fillMaxSize()) {

                    Column(Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.AccountCircle, contentDescription = stringResource(R.string.content_description_account))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(user?.name ?: stringResource(R.string.guest))
                                val subtitle = when (user?.role) {
                                    "employer" -> stringResource(R.string.employer_role, user.company ?: "")
                                    "candidate" -> stringResource(R.string.candidate_role)
                                    else -> ""
                                }
                                if (subtitle.isNotBlank())
                                    Text(subtitle, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        HorizontalDivider()

                        if (user?.role == "employer") {
                            DrawerItem(stringResource(R.string.postings)) { nav.navigate("postings") }
                            DrawerItem("Резюме") { nav.navigate("resumes/browse") }
                            DrawerItem(stringResource(R.string.chats))     { nav.navigate("chats") }
                            DrawerItem(stringResource(R.string.profile))   { nav.navigate("profile") }
                        } else {
                            DrawerItem(stringResource(R.string.vacancies)) { nav.navigate("vacancies") }
                            DrawerItem(stringResource(R.string.chats))     { nav.navigate("chats") }
                            DrawerItem(stringResource(R.string.profile))   { nav.navigate("profile") }
                        }

                        HorizontalDivider()

                        // Кнопка "Выйти"
                        if (user != null) {
                            DrawerItem(stringResource(R.string.menu_logout)) {
                                scope.launch { drawerState.close() }
                                vm.logout()
                                onLogout()
                            }
                            HorizontalDivider()
                        }

                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.dark_theme), modifier = Modifier.weight(1f))
                            Switch(checked = vm.darkTheme, onCheckedChange = { vm.toggleTheme() })
                        }

                        Spacer(Modifier.weight(1f))

                        Text(
                            stringResource(R.string.version),
                            modifier = Modifier
                                .padding(16.dp)
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onLongPress = {
                                            vm.toggleRole()
                                            if (vm.currentUser?.role == "employer") nav.navigate("postings")
                                            else nav.navigate("vacancies")
                                        }
                                    )
                                },
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    // невидимый хот-спот для свича роли
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .size(28.dp)
                            .alpha(0f)
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) {
                                vm.toggleRole()
                                if (vm.currentUser?.role == "employer") nav.navigate("postings")
                                else nav.navigate("vacancies")
                            }
                    )
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = { Text(titleText) },
                    navigationIcon = {
                    IconButton(onClick = { scope.launch { drawerState.open() } }) {
                        Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.content_description_menu))
                    }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary,
                        navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                        actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        ) { padding ->
            Box(Modifier.padding(padding)) { content() }
        }
    }
}

@Composable
private fun DrawerItem(text: String, onClick: () -> Unit) {
    Text(
        text,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp)
    )
}