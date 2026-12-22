package com.cassie.oneday.ui.design

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

// One provider for every file handed to another app (film export, invite card, avatar photo).
// The authority follows the package name so the dev and release builds can be installed together.
object SharedFiles {
    fun uri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun cacheFile(context: Context, folder: String, name: String): File =
        File(context.cacheDir, folder).apply { mkdirs() }.resolve(name)
}
