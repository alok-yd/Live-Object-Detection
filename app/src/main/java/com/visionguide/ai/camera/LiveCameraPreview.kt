package com.visionguide.ai.camera

import android.content.Context
import android.graphics.Paint
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.LifecycleOwner
import com.visionguide.ai.detection.OnDeviceObjectDetector
import com.visionguide.ai.domain.DetectedObject
import java.util.concurrent.Executors
import kotlin.math.max

@Composable
fun LiveCameraPreview(
    active: Boolean,
    lifecycleOwner: LifecycleOwner,
    detections: List<DetectedObject>,
    onDetections: (List<DetectedObject>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val callback = rememberUpdatedState(onDetections)
    val detector = remember { OnDeviceObjectDetector() }
    val executor = remember { Executors.newSingleThreadExecutor() }
    val cameraController = remember(context) {
        LifecycleCameraController(context).apply {
            cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            setImageAnalysisBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { viewContext: Context ->
                PreviewView(viewContext).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    this.controller = cameraController
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        DetectionOverlay(detections = detections, modifier = Modifier.fillMaxSize())
    }

    LaunchedEffect(active, cameraController, lifecycleOwner, detector) {
        if (active) {
            cameraController.setImageAnalysisAnalyzer(executor) { image ->
                detector.analyze(image) { results -> callback.value(results) }
            }
            cameraController.bindToLifecycle(lifecycleOwner)
        } else {
            cameraController.clearImageAnalysisAnalyzer()
            cameraController.unbind()
            onDetections(emptyList())
        }
    }

    DisposableEffect(cameraController, detector, executor) {
        onDispose {
            cameraController.clearImageAnalysisAnalyzer()
            cameraController.unbind()
            detector.close()
            executor.shutdown()
        }
    }
}

@Composable
private fun DetectionOverlay(detections: List<DetectedObject>, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val first = detections.firstOrNull() ?: return@Canvas
        val frameWidth = first.sourceWidth.toFloat().coerceAtLeast(1f)
        val frameHeight = first.sourceHeight.toFloat().coerceAtLeast(1f)
        val scale = max(size.width / frameWidth, size.height / frameHeight)
        val offsetX = (size.width - frameWidth * scale) / 2f
        val offsetY = (size.height - frameHeight * scale) / 2f
        val paint = Paint().apply {
            color = android.graphics.Color.WHITE
            textSize = 13.dp.toPx()
            isAntiAlias = true
            style = Paint.Style.FILL
        }
        detections.forEach { item ->
            val left = item.left * scale + offsetX
            val top = item.top * scale + offsetY
            val right = item.right * scale + offsetX
            val bottom = item.bottom * scale + offsetY
            if (right > left && bottom > top) {
                drawRect(
                    color = Color(0xFF64E8C2),
                    topLeft = androidx.compose.ui.geometry.Offset(left, top),
                    size = androidx.compose.ui.geometry.Size(right - left, bottom - top),
                    style = Stroke(width = 2.dp.toPx())
                )
                drawContext.canvas.nativeCanvas.drawText(
                    "${item.label} ${(item.confidence * 100).toInt()}%",
                    left.coerceAtLeast(0f),
                    (top - 6.dp.toPx()).coerceAtLeast(14.dp.toPx()),
                    paint
                )
            }
        }
    }
}
