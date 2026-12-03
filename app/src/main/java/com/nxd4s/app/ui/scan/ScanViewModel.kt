package com.nxd4s.app.ui.scan

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nxd4s.app.scan.PhotoDecoder
import com.nxd4s.app.scan.ScanOutput
import com.nxd4s.app.scan.ScanProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Holds the scan being viewed and runs the pipeline off the main thread. */
class ScanViewModel(application: Application) : AndroidViewModel(application) {

    private val _processing = MutableStateFlow(false)
    val processing: StateFlow<Boolean> = _processing

    private val _current = MutableStateFlow<ScanOutput?>(null)
    /** The scan shown on the steps and result screens. */
    val current: StateFlow<ScanOutput?> = _current

    private val _events = Channel<ScanEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    /** A content Uri the camera app writes the next photo to. */
    fun newCaptureUri(): Uri {
        val app = getApplication<Application>()
        val file = File(app.cacheDir, "captures/capture.jpg").apply { parentFile?.mkdirs() }
        return FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
    }

    fun process(uri: Uri) {
        if (_processing.value) return
        _processing.value = true
        viewModelScope.launch {
            try {
                val output = withContext(Dispatchers.Default) {
                    ScanProcessor.process(PhotoDecoder.decodeSquare(getApplication<Application>().contentResolver, uri))
                }
                _current.value = output
                _events.send(ScanEvent.Ready)
            } catch (e: Exception) {
                // No image content or Uri in the log: photos are health data.
                Log.w(TAG, "Processing failed: ${e.javaClass.simpleName}")
                _events.send(ScanEvent.Failed)
            } finally {
                _processing.value = false
            }
        }
    }

    private companion object {
        const val TAG = "ScanViewModel"
    }
}

sealed interface ScanEvent {
    data object Ready : ScanEvent
    data object Failed : ScanEvent
}
