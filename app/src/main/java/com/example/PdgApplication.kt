package com.example

import android.app.Application
import com.example.data.AssetManifestRepository
import com.example.data.local.CareerRepository
import com.example.data.local.PdgDatabase
import com.example.data.local.SettingsStore
import com.example.game.audio.PdgAudioEngine

class PdgApplication : Application() {
    val database by lazy { PdgDatabase.getInstance(this) }
    val settingsStore by lazy { SettingsStore(this) }
    val assetManifestRepository by lazy { AssetManifestRepository(this) }
    val careerRepository by lazy { CareerRepository(database.pdgDao()) }
    val audioEngine by lazy { PdgAudioEngine(this) }

    override fun onTerminate() {
        super.onTerminate()
        audioEngine.release()
    }
}
