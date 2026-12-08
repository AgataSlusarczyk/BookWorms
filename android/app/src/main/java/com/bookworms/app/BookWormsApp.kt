package com.bookworms.app

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import com.bookworms.app.data.SavedData
import com.bookworms.app.data.auth.Session
import okio.Path.Companion.toOkioPath

// Runs before any screen, so the saved login is already there when the first screen asks for it.
class BookWormsApp : Application(), SingletonImageLoader.Factory {
    override fun onCreate() {
        super.onCreate()
        Session.init(this)
        SavedData.init(this)
    }

    // Covers and profile photos stay on the phone after they're downloaded once, so they still show
    // when the server can't be reached. They're kept in the app's own files, not in its cache folder:
    // Android and phone cleaners empty the cache whenever they like, and then the pictures are gone.
    // When the space is full, the pictures not looked at for the longest go first.
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .diskCache {
                DiskCache.Builder()
                    .directory(filesDir.resolve("images").toOkioPath())
                    .maxSizeBytes(ImageSpaceBytes)
                    .build()
            }
            .build()

    private companion object {
        const val ImageSpaceBytes = 200L * 1024 * 1024
    }
}
