package com.nxd4s.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.nxd4s.app.R
import com.nxd4s.app.ui.home.HistoryViewModel
import com.nxd4s.app.ui.home.HomeScreen
import com.nxd4s.app.ui.home.SOURCE_CAMERA
import com.nxd4s.app.ui.home.SOURCE_GALLERY
import com.nxd4s.app.ui.scan.ResultScreen
import com.nxd4s.app.ui.scan.ScanEvent
import com.nxd4s.app.ui.scan.ScanViewModel
import com.nxd4s.app.ui.scan.StepsScreen

private object Routes {
    const val HOME = "home"
    const val STEPS = "steps"
    const val RESULT = "result"
}

@Composable
fun NxD4sApp(scanViewModel: ScanViewModel = viewModel(), historyViewModel: HistoryViewModel = viewModel()) {
    val navController = rememberNavController()
    val processing by scanViewModel.processing.collectAsStateWithLifecycle()
    val current by scanViewModel.current.collectAsStateWithLifecycle()
    val history by historyViewModel.scans.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val errorMessage = stringResource(R.string.error_image)

    var pendingCapture by rememberSaveable { mutableStateOf<Uri?>(null) }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val uri = pendingCapture
        pendingCapture = null
        if (saved && uri != null) scanViewModel.process(uri, SOURCE_CAMERA)
    }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scanViewModel.process(uri, SOURCE_GALLERY)
    }

    LaunchedEffect(Unit) {
        scanViewModel.events.collect { event ->
            when (event) {
                ScanEvent.Ready -> navController.navigate(Routes.STEPS) { launchSingleTop = true }
                ScanEvent.Opened -> navController.navigate(Routes.RESULT) { launchSingleTop = true }
                ScanEvent.Failed -> snackbarHostState.showSnackbar(errorMessage)
            }
        }
    }

    NavHost(navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                processing = processing,
                snackbarHostState = snackbarHostState,
                history = history,
                thumbnail = historyViewModel::thumbnail,
                onOpenScan = { scanViewModel.open(it.id) },
                onDeleteScan = historyViewModel::delete,
                onTakePhoto = {
                    val uri = scanViewModel.newCaptureUri()
                    pendingCapture = uri
                    takePicture.launch(uri)
                },
                onChoosePhoto = {
                    pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
            )
        }
        composable(Routes.STEPS) {
            current?.let { output ->
                StepsScreen(
                    output = output,
                    onBack = { navController.popBackStack() },
                    onViewResult = { navController.navigate(Routes.RESULT) },
                )
            }
        }
        composable(Routes.RESULT) {
            current?.let { output ->
                ResultScreen(
                    output = output,
                    onBack = { navController.popBackStack() },
                    onViewSteps = {
                        if (!navController.popBackStack(Routes.STEPS, inclusive = false)) {
                            navController.navigate(Routes.STEPS)
                        }
                    },
                    onDone = { navController.popBackStack(Routes.HOME, inclusive = false) },
                )
            }
        }
    }
}
