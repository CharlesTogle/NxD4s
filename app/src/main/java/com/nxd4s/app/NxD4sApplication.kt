package com.nxd4s.app

import android.app.Application
import com.nxd4s.app.data.AppDatabase
import com.nxd4s.app.data.ScanFileStore
import com.nxd4s.app.data.ScanRepository

/** Holds app-wide singletons. */
class NxD4sApplication : Application() {
    val scanRepository by lazy {
        ScanRepository(AppDatabase.create(this).scanDao(), ScanFileStore(filesDir))
    }
}
