package com.nxd4s.app.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nxd4s.app.NxD4sApplication
import com.nxd4s.app.data.ScanEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class HistoryViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as NxD4sApplication).scanRepository

    /** Saved scans, newest first; null until the first load finishes. */
    val scans: StateFlow<List<ScanEntity>?> =
        repository.scans.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun delete(scan: ScanEntity) {
        viewModelScope.launch { repository.delete(scan) }
    }

    fun thumbnail(scan: ScanEntity): File = repository.thumbnail(scan)
}
