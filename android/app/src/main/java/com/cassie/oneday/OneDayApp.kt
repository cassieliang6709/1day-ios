package com.cassie.oneday

import android.app.Application
import com.cassie.oneday.api.EmailAuth
import com.cassie.oneday.api.OneDayApi
import com.cassie.oneday.api.RoomApi
import com.cassie.oneday.api.SessionStore
import com.cassie.oneday.data.AccountStore
import com.cassie.oneday.data.ClipLibrary

class OneDayApp : Application() {
    lateinit var sessions: SessionStore
        private set
    lateinit var api: OneDayApi
        private set
    lateinit var emailAuth: EmailAuth
        private set
    lateinit var rooms: RoomApi
        private set
    lateinit var account: AccountStore
        private set
    lateinit var library: ClipLibrary
        private set
    lateinit var avatar: com.cassie.oneday.data.avatar.AvatarStore
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        com.cassie.oneday.ui.settings.applySavedLanguage(this)
        sessions = SessionStore(this)
        api = OneDayApi(sessions)
        emailAuth = EmailAuth(api, sessions, OneDayApi.defaultClient())
        rooms = RoomApi(api)
        account = AccountStore(this, sessions)
        library = ClipLibrary(this)
        avatar = com.cassie.oneday.data.avatar.AvatarStore(this)
    }

    companion object {
        lateinit var instance: OneDayApp
            private set
    }
}
