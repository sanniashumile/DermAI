package com.skinai.app.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.core.content.ContextCompat
import com.skinai.app.AnalysisUiState
import com.skinai.app.AppViewModel
import com.skinai.app.R
import com.skinai.app.SkinAIApplication
import com.skinai.app.data.model.ScanCategory
import com.skinai.app.ml.PhotoIssue
import com.skinai.app.ml.PhotoQuality
import com.skinai.app.ml.SpotMeasure
import com.skinai.app.ui.components.PrimaryButton
import com.skinai.app.ui.components.TintButton
import com.skinai.app.ui.theme.Derm
import com.skinai.app.ui.theme.Ink
import java.util.concurrent.Executors

/**
 * Guided capture: live camera with a circle to frame the spot, light, focus and (for moles)
 * distance checks,
 * then analysis. A photo can also come from the gallery. A poor photo shows how to retake it.
 */
@Composable
fun ScanScreen(
    category: ScanCategory,
    spotId: Long?,
    viewModel: AppViewModel,
    onBack: () -> Unit,
    onResult: (Long) -> Unit,
    onFindDoctor: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.analysisState.collectAsState()
    var hasCamera by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasCamera = it }
    LaunchedEffect(Unit) { if (!hasCamera) permission.launch(Manifest.permission.CAMERA) }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { (context.applicationContext as SkinAIApplication).analysisRepository.loadBitmap(it) }
            ?.let { viewModel.analyze(it, category, spotId) }
    }

    LaunchedEffect(state) {
        val s = state
        if (s is AnalysisUiState.Success) onResult(s.scanId)
    }

    when (val s = state) {
        is AnalysisUiState.PoorPhoto -> UnclearPhoto(
            issues = s.issues,
            onRetake = { viewModel.resetAnalysisState() },
            onFindDoctor = onFindDoctor,
            onBack = onBack
        )
        else -> CameraView(
            category = category,
            // Re-checking a tracked spot: its latest photo is shown faintly over the camera
            lastPhoto = spotId?.let { id -> viewModel.spots.value.firstOrNull { it.spot.id == id }?.latest?.imagePath },
            hasCamera = hasCamera,
            busy = s is AnalysisUiState.Loading,
            error = (s as? AnalysisUiState.Error)?.message,
            onBack = onBack,
            onGallery = { gallery.launch("image/*") },
            onCaptured = { viewModel.analyze(it, category, spotId) }
        )
    }
}

@Composable
private fun CameraView(
    category: ScanCategory,
    lastPhoto: String?,
    hasCamera: Boolean,
    busy: Boolean,
    error: String?,
    onBack: () -> Unit,
    onGallery: () -> Unit,
    onCaptured: (Bitmap) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var lightOk by remember { mutableStateOf<Boolean?>(null) }
    var tooBright by remember { mutableStateOf(false) }
    var glare by remember { mutableStateOf(false) }
    var focusOk by remember { mutableStateOf<Boolean?>(null) }
    // Distance is checked for moles and spots only; rashes and skin-care photos have no single spot
    val checkDistance = category == ScanCategory.MOLE_CHECK
    var distance by remember { mutableStateOf<SpotMeasure.Distance?>(null) }
    val imageCapture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build() }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) { onDispose { analysisExecutor.shutdown() } }
    // Back camera by default; the switch button flips to the front camera (for face and hard to reach spots)
    var useFront by remember { mutableStateOf(false) }
    var hasFront by remember { mutableStateOf(false) }
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    // Torch (the phone's lamp) for dark rooms; only on cameras that have one
    var camera by remember { mutableStateOf<androidx.camera.core.Camera?>(null) }
    var torchOn by remember { mutableStateOf(false) }

    LaunchedEffect(previewView, useFront, hasCamera) {
        val view = previewView ?: return@LaunchedEffect
        if (!hasCamera) return@LaunchedEffect
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            val provider = providerFuture.get()
            hasFront = try { provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) } catch (e: Exception) { false }
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            var last = 0L
            analysis.setAnalyzer(analysisExecutor) { image ->
                val now = System.currentTimeMillis()
                if (now - last > 400) {
                    last = now
                    val report = lumaReport(image)
                    val dist = if (checkDistance) {
                        val (luma, side) = centreLuma(image)
                        SpotMeasure.distance(luma, side)
                    } else null
                    ContextCompat.getMainExecutor(context).execute {
                        lightOk = report.lightOk
                        tooBright = report.brightness > PhotoQuality.MAX_BRIGHTNESS
                        glare = report.hasGlare
                        focusOk = report.focusOk
                        distance = dist
                    }
                }
                image.close()
            }
            val selector = if (useFront && hasFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
            try {
                provider.unbindAll()
                torchOn = false
                camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture, analysis)
            } catch (e: Exception) {
                // camera unavailable; the gallery button still works
            }
        }, ContextCompat.getMainExecutor(context))
    }

    Box(Modifier.fillMaxSize().background(Ink)) {
        if (hasCamera) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        // Tap to focus (and set the light level) on that point
                        setOnTouchListener { v, event ->
                            if (event.action == android.view.MotionEvent.ACTION_UP) {
                                val point = meteringPointFactory.createPoint(event.x, event.y)
                                camera?.cameraControl?.startFocusAndMetering(
                                    androidx.camera.core.FocusMeteringAction.Builder(point).build()
                                )
                                v.performClick()
                            }
                            true
                        }
                    }.also { previewView = it }
                }
            )
            // The last photo of this spot, faint, so the new one is taken from the same distance and angle.
            // A captured photo is the centre square of the 4:3 camera frame, so it is drawn at that size.
            var showLast by remember { mutableStateOf(true) }
            if (lastPhoto != null && showLast && !useFront) {
                BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val side = maxOf(maxWidth, maxHeight * 0.75f)
                    AsyncImage(
                        model = lastPhoto, contentDescription = null, contentScale = ContentScale.Crop,
                        modifier = Modifier.requiredSize(side).alpha(0.35f)
                    )
                }
            }
            FrameOverlay(Modifier.fillMaxSize())
            if (lastPhoto != null && !useFront) {
                Text(
                    stringResource(if (showLast) R.string.scan_last_photo_hide else R.string.scan_last_photo_show),
                    modifier = Modifier.align(Alignment.Center).padding(top = 300.dp)
                        .clip(CircleShape).background(Color(0xCC12282D))
                        .clickable(role = Role.Switch) { showLast = !showLast }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold
                )
            }
        }

        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(Icons.Rounded.Close, stringResource(R.string.back), onBack)
                Text(
                    stringResource(categoryTitle(category)),
                    modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                    color = Color.White, style = MaterialTheme.typography.titleMedium
                )
                val cam = camera
                if (hasCamera && cam != null && cam.cameraInfo.hasFlashUnit()) {
                    RoundIcon(if (torchOn) Icons.Rounded.FlashlightOff else Icons.Rounded.FlashlightOn, stringResource(R.string.scan_torch), {
                        torchOn = !torchOn
                        cam.cameraControl.enableTorch(torchOn)
                    })
                } else {
                    Spacer(Modifier.size(48.dp))
                }
            }
            Text(
                stringResource(
                    when {
                        !hasCamera -> R.string.scan_no_camera
                        lastPhoto != null && !useFront -> R.string.scan_line_up_last
                        else -> R.string.scan_frame_hint
                    }
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 8.dp),
                textAlign = TextAlign.Center, color = Color.White, fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.weight(1f))

            if (hasCamera) {
                Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.Center) {
                    CheckChip(
                        icon = Icons.Rounded.LightMode,
                        ok = lightOk,
                        text = stringResource(
                            when (lightOk) {
                                true -> R.string.scan_light_ok
                                false -> when {
                                    tooBright -> R.string.scan_light_bright
                                    glare -> R.string.scan_light_glare
                                    else -> R.string.scan_light_dark
                                }
                                null -> R.string.scan_checking
                            }
                        )
                    )
                    Spacer(Modifier.width(8.dp))
                    CheckChip(
                        icon = Icons.Rounded.CenterFocusStrong,
                        ok = focusOk,
                        text = stringResource(
                            when (focusOk) {
                                true -> R.string.scan_focus_ok
                                false -> R.string.scan_focus_bad
                                null -> R.string.scan_checking
                            }
                        )
                    )
                }
                if (checkDistance) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.Center) {
                        CheckChip(
                            icon = Icons.Rounded.Straighten,
                            ok = when (distance) {
                                SpotMeasure.Distance.OK -> true
                                null -> null
                                else -> false
                            },
                            text = stringResource(
                                when (distance) {
                                    SpotMeasure.Distance.OK -> R.string.scan_distance_ok
                                    SpotMeasure.Distance.MOVE_CLOSER -> R.string.scan_distance_closer
                                    SpotMeasure.Distance.MOVE_BACK -> R.string.scan_distance_back
                                    SpotMeasure.Distance.NO_SPOT -> R.string.scan_distance_none
                                    null -> R.string.scan_checking
                                }
                            )
                        )
                    }
                }
            }
            if (error != null) {
                Text(error, color = Color(0xFFF4B8C0), modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp))
            }

            Row(
                Modifier.fillMaxWidth().background(Ink).padding(horizontal = 28.dp, vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RoundIcon(Icons.Rounded.Image, stringResource(R.string.scan_gallery), onGallery, square = true)
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.size(78.dp).clip(CircleShape).border(4.dp, Color.White, CircleShape)
                        .clickable(enabled = hasCamera && !busy, role = Role.Button) {
                            takePhoto(context, imageCapture, onCaptured)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (busy) CircularProgressIndicator(color = Color.White)
                    else Box(Modifier.size(60.dp).clip(CircleShape).background(if (hasCamera) Color.White else Color(0x55FFFFFF)))
                }
                Spacer(Modifier.weight(1f))
                if (hasCamera && hasFront) {
                    RoundIcon(Icons.Rounded.Cameraswitch, stringResource(R.string.scan_switch_camera), {
                        lightOk = null; focusOk = null; distance = null
                        useFront = !useFront
                    })
                } else {
                    Spacer(Modifier.size(52.dp))
                }
            }
        }

        if (busy) {
            Text(
                stringResource(R.string.scan_analyzing),
                modifier = Modifier.align(Alignment.Center).clip(RoundedCornerShape(12.dp)).background(Color(0xCC12282D)).padding(16.dp),
                color = Color.White
            )
        }
    }
}

/** Dark mask with a dashed circle where the spot should go. */
@Composable
private fun FrameOverlay(modifier: Modifier) {
    Canvas(modifier) {
        val r = size.minDimension * 0.33f
        val c = Offset(size.width / 2, size.height * 0.45f)
        val mask = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(Offset.Zero, size))
            addOval(Rect(c, r))
        }
        drawPath(mask, Color(0x9E0F1F23))
        drawCircle(Color.White, r, c, style = Stroke(width = 4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 20f))))
    }
}

@Composable
private fun CheckChip(icon: ImageVector, ok: Boolean?, text: String) {
    val bg = if (ok == false) Color(0xFFFBF1D9) else Color(0xFF12282D)
    val fg = if (ok == false) Color(0xFF5C4000) else Color.White
    Row(
        Modifier.clip(CircleShape).background(bg).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(if (ok == true) Icons.Rounded.Check else icon, contentDescription = null, tint = if (ok == true) Color(0xFF7FD1A4) else fg, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = fg, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun RoundIcon(icon: ImageVector, label: String, onClick: () -> Unit, square: Boolean = false) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(52.dp).clip(if (square) RoundedCornerShape(14.dp) else CircleShape),
        colors = IconButtonDefaults.iconButtonColors(containerColor = Color(0x33FFFFFF), contentColor = Color.White)
    ) { Icon(icon, contentDescription = label) }
}

/** Shown when the photo itself is the problem. */
@Composable
fun UnclearPhoto(issues: List<PhotoIssue>, onRetake: () -> Unit, onFindDoctor: () -> Unit, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.back)) }
        }
        Box(
            Modifier.size(120.dp).clip(RoundedCornerShape(30.dp)).background(Derm.colors.amber.container),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.PhotoCamera, contentDescription = null, tint = Derm.colors.amber.content, modifier = Modifier.size(48.dp)) }
        Text(stringResource(R.string.unclear_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        val reason = when {
            PhotoIssue.TOO_DARK in issues -> R.string.unclear_dark
            PhotoIssue.TOO_BRIGHT in issues -> R.string.unclear_bright
            PhotoIssue.GLARE in issues -> R.string.unclear_glare
            else -> R.string.unclear_blurry
        }
        // What to do about this photo's own problem first, then the general tips
        val fixes = buildList {
            if (PhotoIssue.TOO_DARK in issues) add(R.string.fix_dark)
            if (PhotoIssue.TOO_BRIGHT in issues) add(R.string.fix_bright)
            if (PhotoIssue.GLARE in issues) add(R.string.fix_glare)
            if (PhotoIssue.BLURRY in issues) add(R.string.fix_blurry)
        }
        Text(stringResource(reason), style = MaterialTheme.typography.bodyLarge, color = Derm.colors.muted, textAlign = TextAlign.Center)
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            fixes.forEach { Text("• " + stringResource(it), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) }
            Text("• " + stringResource(R.string.unclear_tip_light), style = MaterialTheme.typography.bodyMedium)
            Text("• " + stringResource(R.string.unclear_tip_distance), style = MaterialTheme.typography.bodyMedium)
            Text("• " + stringResource(R.string.unclear_tip_one_spot), style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(8.dp))
        PrimaryButton(stringResource(R.string.unclear_retake), onRetake, Modifier.fillMaxWidth())
        TintButton(stringResource(R.string.doctor_find), onFindDoctor, Modifier.fillMaxWidth())
        Text(stringResource(R.string.unclear_doctor_note), style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted, textAlign = TextAlign.Center)
    }
}

fun categoryTitle(category: ScanCategory): Int = when (category) {
    ScanCategory.MOLE_CHECK -> R.string.category_mole_title
    ScanCategory.GENERAL_CHECK -> R.string.category_general_title
    ScanCategory.COSMETIC_CHECK -> R.string.category_cosmetic_title
}

/**
 * The centre square of a camera frame's luminance, sampled to [side] x [side]. The photo sent
 * to the model is this same centre square, so the spot's size here matches what the model sees.
 */
private fun centreLuma(image: ImageProxy, side: Int = 160): Pair<FloatArray, Int> {
    val plane = image.planes[0]
    val buffer = plane.buffer
    val rowStride = plane.rowStride
    val pixelStride = plane.pixelStride
    val square = minOf(image.width, image.height)
    val x0 = (image.width - square) / 2
    val y0 = (image.height - square) / 2
    val luma = FloatArray(side * side)
    for (y in 0 until side) for (x in 0 until side) {
        val sx = x0 + x * square / side
        val sy = y0 + y * square / side
        val index = sy * rowStride + sx * pixelStride
        luma[y * side + x] = if (index < buffer.limit()) (buffer.get(index).toInt() and 0xFF).toFloat() else 0f
    }
    return luma to side
}

/** Luminance checks on a camera frame, sampled down to about 160 x 120. */
private fun lumaReport(image: ImageProxy): PhotoQuality.Report {
    val plane = image.planes[0]
    val buffer = plane.buffer
    val rowStride = plane.rowStride
    val pixelStride = plane.pixelStride
    val w = 160
    val h = 120
    val stepX = (image.width / w).coerceAtLeast(1)
    val stepY = (image.height / h).coerceAtLeast(1)
    val luma = FloatArray(w * h)
    for (y in 0 until h) for (x in 0 until w) {
        val index = (y * stepY) * rowStride + (x * stepX) * pixelStride
        luma[y * w + x] = if (index < buffer.limit()) (buffer.get(index).toInt() and 0xFF).toFloat() else 0f
    }
    return PhotoQuality.checkLuma(luma, w, h)
}

private fun takePhoto(context: Context, capture: ImageCapture, onCaptured: (Bitmap) -> Unit) {
    capture.takePicture(ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageCapturedCallback() {
        override fun onCaptureSuccess(image: ImageProxy) {
            val rotation = image.imageInfo.rotationDegrees
            val raw = image.toBitmap()
            image.close()
            val upright = if (rotation == 0) raw else
                Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(rotation.toFloat()) }, true)
            // Keep the centre square, where the circle guide is, at a sensible size for analysis
            val side = minOf(upright.width, upright.height)
            val square = Bitmap.createBitmap(upright, (upright.width - side) / 2, (upright.height - side) / 2, side, side)
            val scaled = if (side > 1024) Bitmap.createScaledBitmap(square, 1024, 1024, true) else square
            onCaptured(scaled.copy(Bitmap.Config.ARGB_8888, false))
        }

        override fun onError(exception: ImageCaptureException) {
            // nothing captured; the user can try again
        }
    })
}
