package xyz.aezdek.famloc.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.lifecycle.HiltViewModel
import xyz.aezdek.famloc.data.CredentialStore
import xyz.aezdek.famloc.ui.add.AddMemberScreen
import xyz.aezdek.famloc.ui.home.HomeScreen
import xyz.aezdek.famloc.ui.setup.SetupScreen
import javax.inject.Inject

@HiltViewModel
class RootViewModel @Inject constructor(store: CredentialStore) : ViewModel() {
    val credentials = store.state
}

@Composable
fun FamLocRoot(vm: RootViewModel = hiltViewModel()) {
    val credentials by vm.credentials.collectAsStateWithLifecycle()
    if (credentials == null) {
        SetupScreen()
        return
    }
    val nav = rememberNavController()
    NavHost(nav, startDestination = "home") {
        composable("home") { HomeScreen(onAddMember = { nav.navigate("add") }) }
        composable("add") { AddMemberScreen(onDone = { nav.popBackStack() }) }
    }
}
