package com.cassie.oneday.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.cassie.oneday.ui.camera.CameraScreen
import com.cassie.oneday.ui.design.FloatingTabBar
import com.cassie.oneday.ui.mine.FilmScreen
import com.cassie.oneday.ui.mine.MineScreen
import com.cassie.oneday.ui.room.RoomScreen
import com.cassie.oneday.ui.rooms.RoomsScreen
import com.cassie.oneday.ui.settings.SettingsScreen
import com.cassie.oneday.ui.settings.EmailSignInScreen
import com.cassie.oneday.ui.settings.SignInScreen
import com.cassie.oneday.ui.social.ChatScreen
import com.cassie.oneday.ui.social.CreateRoomScreen
import com.cassie.oneday.ui.social.JoinRoomScreen
import com.cassie.oneday.ui.social.PersonScreen
import com.cassie.oneday.ui.theme.OneDay

@Composable
fun RootShell(
    pendingJoin: String?,
    onJoinHandled: () -> Unit,
    startTab: Tab = Tab.ROOMS,
    openOnStart: String? = null,
) {
    val nav = rememberNavController()
    // Screenshot tests land on one page without tapping through the app.
    LaunchedEffect(openOnStart) { openOnStart?.let { nav.navigate(it) } }
    LaunchedEffect(pendingJoin) {
        if (pendingJoin != null) {
            nav.navigate(Routes.join(pendingJoin))
            onJoinHandled()
        }
    }
    NavHost(
        navController = nav,
        startDestination = Routes.TABS,
        modifier = Modifier.fillMaxSize().background(OneDay.colors.canvas).statusBarsPadding(),
    ) {
        composable(Routes.TABS) { Tabs(nav, startTab, it.savedStateHandle) }
        composable(Routes.ROOM) { RoomScreen(it.arguments?.getString("code").orEmpty(), nav) }
        composable(Routes.CHAT) { ChatScreen(it.arguments?.getString("code").orEmpty(), nav) }
        composable(Routes.PERSON) {
            PersonScreen(it.arguments?.getString("code").orEmpty(), it.arguments?.getString("author").orEmpty(), nav)
        }
        composable(Routes.SETTINGS) { SettingsScreen(nav) }
        composable(Routes.SIGN_IN) { SignInScreen(nav) }
        composable(Routes.EMAIL_SIGN_IN) { EmailSignInScreen(nav) }
        composable(Routes.MINE) { MineScreen(nav) }
        composable(Routes.FILM) { FilmScreen(nav) }
        composable("join") { JoinRoomScreen(null, nav) }
        composable(Routes.JOIN) { JoinRoomScreen(it.arguments?.getString("code"), nav) }
        composable(Routes.CREATE) { CreateRoomScreen(nav) }
    }
}

@Composable
private fun Tabs(nav: NavHostController, startTab: Tab, state: SavedStateHandle) {
    var tab by rememberSaveable { mutableStateOf(startTab) }
    val requested by state.getStateFlow<String?>(Routes.TAB_REQUEST, null).collectAsState()
    LaunchedEffect(requested) {
        requested?.let {
            tab = Tab.valueOf(it)
            state[Routes.TAB_REQUEST] = null
        }
    }
    var hideBar by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(OneDay.colors.canvas)) {
        when (tab) {
            Tab.CAMERA -> CameraScreen(nav, onClose = { tab = Tab.ROOMS }, onRecordingChange = { hideBar = it })
            Tab.ROOMS -> RoomsScreen(nav)
        }
        if (!hideBar) {
            FloatingTabBar(
                selected = tab,
                onSelect = { tab = it },
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 6.dp),
            )
        }
    }
}
