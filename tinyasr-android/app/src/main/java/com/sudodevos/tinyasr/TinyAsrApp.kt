package com.sudodevos.tinyasr

import android.app.Application
import com.sudodevos.tinyasr.core.data.TranscriptDatabase
import com.sudodevos.tinyasr.core.engine.ModelRepository
import com.sudodevos.tinyasr.core.engine.TinyAsrEngine

class TinyAsrApp : Application() {
    lateinit var engine: TinyAsrEngine
        private set
    lateinit var modelRepository: ModelRepository
        private set
    lateinit var database: TranscriptDatabase
        private set

    override fun onCreate() {
        super.onCreate()
        engine = TinyAsrEngine()
        modelRepository = ModelRepository(this)
        database = TranscriptDatabase.getInstance(this)
    }
}
