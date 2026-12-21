package com.gungun.music

import android.app.Application
import com.gungun.music.crash.CrashReporter
import com.gungun.music.data.extension.ExtensionManager
import com.gungun.music.data.local.db.GungunDatabase
import com.gungun.music.data.local.media.MediaStoreScanner
import com.gungun.music.data.local.prefs.GungunPreferences
import com.gungun.music.data.repository.LibraryRepository
import com.gungun.music.player.GungunPlayerManager

class GungunApplication : Application() {
    lateinit var database: GungunDatabase
        private set
    lateinit var preferences: GungunPreferences
        private set
    lateinit var libraryRepository: LibraryRepository
        private set
    lateinit var extensionManager: ExtensionManager
        private set
    lateinit var playerManager: GungunPlayerManager
        private set
    lateinit var crashReporter: CrashReporter
        private set

    override fun onCreate() {
        super.onCreate()
        crashReporter = CrashReporter.create(this).also {
            it.installUncaughtExceptionHandler()
        }
        database = GungunDatabase.getInstance(this)
        preferences = GungunPreferences(this)
        libraryRepository = LibraryRepository(database, MediaStoreScanner(this))
        extensionManager = ExtensionManager(this, database.extensionDao())
        playerManager = GungunPlayerManager(
            context = this,
            repository = libraryRepository,
            streamingResolver = extensionManager
        )
    }
}
