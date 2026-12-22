package com.cassie.oneday.ui.settings

import android.app.Activity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.cassie.oneday.BuildConfig
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.R
import com.cassie.oneday.i18n.AppLanguage
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.ui.design.GoogleSignInButton
import com.cassie.oneday.ui.design.TextActionButton
import com.cassie.oneday.ui.shell.Routes
import com.cassie.oneday.ui.theme.OneDay
import com.cassie.oneday.ui.theme.OneDayRadius
import com.cassie.oneday.ui.theme.OneDaySpace
import com.cassie.oneday.ui.theme.OneDayType

// Ports Views/Settings/SettingsView.swift, SettingsRows.swift and SettingsOptionPage.swift.
// Android only ever has Google sign-in (see PORTING.md), so there's no Apple row or Apple button.
@Composable
fun SettingsScreen(nav: NavController) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val account = OneDayApp.instance.account
    val session by account.session.collectAsState()
    val displayName by account.displayName.collectAsState()
    val signedIn = session != null

    var language by remember { mutableStateOf(savedLanguage(context)) }
    var appearance by remember { mutableStateOf(savedAppearance(context)) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDeleteFailed by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize().background(OneDay.colors.canvas)) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = OneDaySpace.l, vertical = OneDaySpace.m),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(OneDaySpace.m),
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack, Strings.pick("返回", "Back"),
                    Modifier.size(24.dp).clickable { nav.popBackStack() }, tint = OneDay.colors.ink,
                )
                Text(Strings.pick("设置", "Settings"), style = OneDayType.title, color = OneDay.colors.ink)
            }

            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState())
                    .padding(horizontal = OneDaySpace.l).padding(bottom = OneDaySpace.xxl),
                verticalArrangement = Arrangement.spacedBy(OneDaySpace.l),
            ) {
                if (signedIn) {
                    IdentityRow(displayName) { account.setDisplayName(it) }
                } else {
                    SignedOutCard(onSignIn = { nav.navigate(Routes.SIGN_IN) }, onEmail = { nav.navigate(Routes.EMAIL_SIGN_IN) })
                }

                SettingsGroup(Strings.pick("显示与语言", "Display & Language")) {
                    SettingsOptionRow(
                        Icons.Filled.DarkMode, Strings.pick("外观", "Appearance"), appearance.displayName(),
                        AppAppearance.entries, { it.displayName() },
                    ) {
                        appearance = it
                        saveAppearance(context, it)
                        (context as? Activity)?.recreate()
                    }
                    SettingsRowDivider()
                    SettingsOptionRow(
                        Icons.Filled.Language, Strings.pick("语言", "Language"), language.displayName(),
                        AppLanguage.entries, { it.displayName() },
                    ) {
                        language = it
                        saveLanguage(context, it)
                        (context as? Activity)?.recreate()
                    }
                }

                if (signedIn) {
                    SettingsGroup(Strings.pick("账号", "Account")) {
                        SettingsStaticRow(
                            Icons.Filled.CheckCircle, signedInLabel(session?.userId),
                            OneDay.colors.brandText,
                        )
                        SettingsRowDivider()
                        SettingsButtonRow(
                            Icons.AutoMirrored.Filled.Logout, Strings.pick("退出登录", "Sign out"),
                            onClick = { showSignOutConfirm = true },
                        )
                        SettingsRowDivider()
                        SettingsButtonRow(
                            Icons.Filled.DeleteForever, Strings.pick("删除账号", "Delete account"),
                            onClick = { showDeleteConfirm = true }, destructive = true, enabled = !deleting,
                        )
                    }
                }

                SmallPrint(uriHandler)
            }
        }

        if (deleting) {
            Box(Modifier.fillMaxSize().background(OneDay.colors.canvas.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(OneDaySpace.s)) {
                    CircularProgressIndicator(color = OneDay.colors.brand)
                    Text(Strings.pick("正在删除…", "Deleting…"), style = OneDayType.subhead, color = OneDay.colors.ink)
                }
            }
        }
    }

    SettingsAccountDialogs(
        nav = nav, scope = scope,
        showSignOutConfirm = showSignOutConfirm, onSignOutConfirmChange = { showSignOutConfirm = it },
        showDeleteConfirm = showDeleteConfirm, onDeleteConfirmChange = { showDeleteConfirm = it },
        showDeleteFailed = showDeleteFailed, onDeleteFailedChange = { showDeleteFailed = it },
        onDeletingChange = { deleting = it },
    )
}

@Composable
private fun IdentityRow(displayName: String, onCommit: (String) -> Unit) {
    var draft by remember(displayName) { mutableStateOf(displayName) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OneDaySpace.m)) {
        Box(
            Modifier.size(54.dp).background(OneDay.colors.surfaceSoft, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.Person, null, Modifier.size(28.dp), tint = OneDay.colors.brandText) }
        BasicTextField(
            value = draft,
            onValueChange = { draft = it },
            textStyle = OneDayType.headline.copy(color = OneDay.colors.ink),
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onCommit(draft.trim()) }),
            decorationBox = { inner ->
                Box {
                    if (draft.isEmpty()) {
                        Text(Strings.pick("朋友看到的名字", "What friends see"), style = OneDayType.headline, color = OneDay.colors.inkFaint)
                    }
                    inner()
                }
            },
        )
    }
}

@Composable
private fun SignedOutCard(onSignIn: () -> Unit, onEmail: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(OneDay.colors.surface, RoundedCornerShape(OneDayRadius.card))
            .padding(horizontal = OneDaySpace.l, vertical = OneDaySpace.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(painterResource(R.drawable.mascot_cream), null, Modifier.size(64.dp))
        Spacer(Modifier.height(OneDaySpace.s))
        Text(Strings.pick("还没登录", "Not signed in"), style = OneDayType.headline, color = OneDay.colors.ink)
        Spacer(Modifier.height(OneDaySpace.m))
        GoogleSignInButton(onClick = onSignIn, height = 46)
        TextActionButton(Strings.pick("用邮箱登录", "Continue with email"), onClick = onEmail)
    }
}

@Composable
private fun SmallPrint(uriHandler: UriHandler) {
    val url = if (Strings.isChinese) "https://1day.liangyue.site/zh/privacy" else "https://1day.liangyue.site/privacy"
    val version = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
    Row(
        Modifier.fillMaxWidth().padding(top = OneDaySpace.s), horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            Strings.pick("隐私政策", "Privacy Policy"), style = OneDayType.caption, color = OneDay.colors.brandText,
            modifier = Modifier.clickable { uriHandler.openUri(url) },
        )
        Text("  ·  ", style = OneDayType.caption, color = OneDay.colors.inkFaint)
        Text(version, style = OneDayType.caption, color = OneDay.colors.inkFaint)
    }
}

private fun signedInLabel(userId: String?): String =
    if (userId?.startsWith("email:") == true) {
        Strings.pick("已用邮箱登录", "Signed in with email")
    } else {
        Strings.pick("已用 Google 登录", "Signed in with Google")
    }
