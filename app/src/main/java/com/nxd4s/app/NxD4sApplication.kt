package com.nxd4s.app

import android.app.Application
import com.nxd4s.app.data.AppDatabase
import com.nxd4s.app.data.ScanFileStore
import com.nxd4s.app.data.ScanRepository
import com.nxd4s.app.pipeline.LogisticWeights

/** Holds app-wide singletons. */
class NxD4sApplication : Application() {
    val scanRepository by lazy {
        ScanRepository(AppDatabase.create(this).scanDao(), ScanFileStore(filesDir))
    }

    /** The fitted logistic predictor, written by reference/nxd4s_reference.py. */
    val weights: LogisticWeights by lazy {
        LogisticWeights.parse(assets.open("nxd4s_weights.json").bufferedReader().use { it.readText() })
    }
}
