package com.cassie.oneday.ui.settings

import android.app.Activity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.cassie.oneday.ui.design.OneDayCanvas
import com.cassie.oneday.BuildConfig
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.R
import com.cassie.oneday.i18n.AppLanguage
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.account
import com.cassie.oneday.i18n.appearance
import com.cassie.oneday.i18n.deleteAccount
import com.cassie.oneday.i18n.deletingAccount
import com.cassie.oneday.i18n.displayAndLanguage
import com.cassie.oneday.i18n.done
import com.cassie.oneday.i18n.editNameHint
import com.cassie.oneday.i18n.language
import com.cassie.oneday.i18n.meTitle
import com.cassie.oneday.i18n.privacyPolicy
import com.cassie.oneday.i18n.signOut
import com.cassie.oneday.i18n.signedOutTitle
import com.cassie.oneday.i18n.skinTitle
import com.cassie.oneday.i18n.yourNamePlaceholder
import com.cassie.oneday.ui.avatar.MyAvatarPicker
import com.cassie.oneday.ui.rooms.OneDayMint
import com.cassie.oneday.ui.design.glassSurface
import com.cassie.oneday.ui.shell.Routes
import com.cassie.oneday.ui.theme.AppSkin
import com.cassie.oneday.ui.theme.OneDay

// Ports Views/Settings/SettingsView.swift, SettingsRows.swift and SettingsOptionPage.swift.
// Android only ever has Google and email sign-in (see PORTING.md), so there's no Apple row or button.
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
    var skin by remember { mutableStateOf(savedSkin(context)) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDeleteFailed by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun restart() { (context as? Activity)?.recreate() }

    OneDayCanvas(seed = 5) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                SettingsTopBar(onDone = { nav.popBackStack() })
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp).padding(top = 4.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (signedIn) {
                        IdentityRow(displayName) { account.setDisplayName(it) }
                    } else {
                        SignedOutCard(onEmail = { nav.navigate(Routes.EMAIL_SIGN_IN) })
                    }

                    SettingsGroup(Strings.displayAndLanguage) {
                        SettingsOptionRow(
                            Icons.Filled.Contrast, Strings.appearance, appearance.displayName(),
                            AppAppearance.entries, { it.displayName() },
                        ) {
                            appearance = it
                            saveAppearance(context, it)
                            restart()
                        }
                        SettingsRowDivider()
                        SettingsOptionRow(
                            Icons.Outlined.Palette, Strings.skinTitle, skin.displayName(),
                            AppSkin.entries, { it.displayName() },
                        ) {
                            skin = it
                            saveSkin(context, it)
                            restart()
                        }
                        SettingsRowDivider()
                        SettingsOptionRow(
                            Icons.Filled.Language, Strings.language, language.displayName(),
                            AppLanguage.entries, { it.displayName() },
                        ) {
                            language = it
                            saveLanguage(context, it)
                            restart()
                        }
                    }

                    if (signedIn) {
                        SettingsGroup(Strings.account) {
                            SettingsStaticRow(Icons.Filled.Verified, signedInLabel(session?.userId), OneDayMint)
                            SettingsRowDivider()
                            SettingsButtonRow(
                                Icons.AutoMirrored.Filled.Logout, Strings.signOut,
                                onClick = { showSignOutConfirm = true }, accent = OneDay.colors.ink,
                            )
                            SettingsRowDivider()
                            SettingsButtonRow(
                                Icons.Filled.Delete, Strings.deleteAccount,
                                onClick = { showDeleteConfirm = true }, accent = Color.Red, destructive = true, enabled = !deleting,
                            )
                        }
                    }

                    SmallPrint(uriHandler)
                }
            }

            if (deleting) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(color = OneDay.colors.inkSoft)
                        Text(Strings.deletingAccount, color = OneDay.colors.inkSoft, fontSize = 15.sp)
                    }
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

// iOS presents settings as a sheet with an inline title and a Done button on the trailing side.
@Composable
private fun SettingsTopBar(onDone: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp)) {
        Text(
            Strings.meTitle, color = OneDay.colors.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.Center),
        )
        Box(
            Modifier.align(Alignment.CenterEnd).defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                .clickable(onClick = onDone).padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) { Text(Strings.done, color = OneDay.colors.brandText, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
    }
}

@Composable
private fun IdentityRow(displayName: String, onCommit: (String) -> Unit) {
    var draft by remember { mutableStateOf(displayName) }
    var focused by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(displayName) { if (!focused) draft = displayName }
    val nameStyle = TextStyle(color = OneDay.colors.ink, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
    val hint = Strings.editNameHint

    Row(
        Modifier.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        MyAvatarPicker(54.dp)
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            BasicTextField(
                value = draft,
                onValueChange = { draft = it },
                textStyle = nameStyle,
                singleLine = true,
                cursorBrush = SolidColor(OneDay.colors.brand),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                modifier = Modifier.width(IntrinsicSize.Min).focusRequester(focus)
                    .semantics { contentDescription = hint }
                    .onFocusChanged {
                        if (focused && !it.isFocused) {
                            onCommit(draft.trim())
                            draft = draft.trim()
                        }
                        focused = it.isFocused
                    },
                decorationBox = { inner ->
                    Box {
                        if (draft.isEmpty()) Text(Strings.yourNamePlaceholder, style = nameStyle.copy(color = OneDay.colors.inkFaint))
                        inner()
                    }
                },
            )
            if (!focused) {
                Box(Modifier.size(32.dp).clickable { focus.requestFocus() }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Edit, null, Modifier.size(16.dp), tint = OneDay.colors.inkFaint)
                }
            }
        }
    }
}

@Composable
private fun SignedOutCard(onEmail: () -> Unit) {
    var error by remember { mutableStateOf<String?>(null) }
    Column(
        Modifier.fillMaxWidth().glassSurface(RoundedCornerShape(22.dp)).padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(painterResource(R.drawable.mascot_cream), null, Modifier.size(64.dp))
        Spacer(Modifier.height(10.dp))
        Text(Strings.signedOutTitle, color = OneDay.colors.ink, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(14.dp))
        GoogleCapsuleButton(46.dp, onSignedIn = { error = null }, onError = { error = it })
        Spacer(Modifier.height(10.dp))
        EmailCapsuleButton(46.dp) { error = null; onEmail() }
        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = Color.Red, fontSize = 13.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun SmallPrint(uriHandler: UriHandler) {
    val url = if (Strings.isChinese) "https://1day.liangyue.site/zh/privacy" else "https://1day.liangyue.site/privacy"
    val version = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            Strings.privacyPolicy, color = OneDay.colors.brandText, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.clickable { uriHandler.openUri(url) },
        )
        Text("·", color = OneDay.colors.inkFaint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text(version, color = OneDay.colors.inkFaint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

private fun signedInLabel(userId: String?): String =
    if (userId?.startsWith("email:") == true) {
        Strings.pick("已用邮箱登录", "Signed in with email")
    } else {
        Strings.pick("已用 Google 登录", "Signed in with Google")
    }
