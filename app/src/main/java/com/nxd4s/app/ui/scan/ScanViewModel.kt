package com.nxd4s.app.ui.scan

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nxd4s.app.NxD4sApplication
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
    private val repository = (application as NxD4sApplication).scanRepository
    private val weights get() = getApplication<NxD4sApplication>().weights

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

    /** Runs NxD4S on a photo and saves the scan to history. [source] is "camera" or "gallery". */
    fun process(uri: Uri, source: String) {
        if (_processing.value) return
        _processing.value = true
        viewModelScope.launch {
            try {
                val photo = withContext(Dispatchers.IO) {
                    PhotoDecoder.decode(getApplication<Application>().contentResolver, uri)
                }
                val output = withContext(Dispatchers.Default) { ScanProcessor.process(photo.photo, weights) }
                repository.save(output, source, photo.originalWidth, photo.originalHeight)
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

    /** Shows a saved scan from history. */
    fun open(id: Long) {
        if (_processing.value) return
        _processing.value = true
        viewModelScope.launch {
            try {
                val output = repository.load(id)
                if (output == null) {
                    _events.send(ScanEvent.Failed)
                } else {
                    _current.value = output
                    _events.send(ScanEvent.Opened)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Opening scan failed: ${e.javaClass.simpleName}")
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
    /** A new photo was processed: show its steps. */
    data object Ready : ScanEvent
    /** A saved scan was opened: show its final output. */
    data object Opened : ScanEvent
    data object Failed : ScanEvent
}
