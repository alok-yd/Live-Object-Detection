package com.visionguide.ai.detection

import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.ObjectDetector
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import com.visionguide.ai.domain.DetectedObject
import java.util.concurrent.atomic.AtomicBoolean

class OnDeviceObjectDetector {
    private val processing = AtomicBoolean(false)
    private val detector: ObjectDetector = ObjectDetection.getClient(
        ObjectDetectorOptions.Builder()
            .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
            .enableClassification()
            .build()
    )

    fun analyze(imageProxy: ImageProxy, onDetections: (List<DetectedObject>) -> Unit) {
        if (!processing.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            processing.set(false)
            return
        }

        try {
            val rotation = imageProxy.imageInfo.rotationDegrees
            val orientedWidth = if (rotation == 90 || rotation == 270) imageProxy.height else imageProxy.width
            val orientedHeight = if (rotation == 90 || rotation == 270) imageProxy.width else imageProxy.height
            val input = InputImage.fromMediaImage(mediaImage, rotation)

            detector.process(input)
                .addOnSuccessListener { objects ->
                    val results = objects.map { detected ->
                        val label = detected.labels.firstOrNull()
                        val box = detected.boundingBox
                        DetectedObject(
                            trackingId = detected.trackingId,
                            label = label?.text ?: "Object",
                            confidence = label?.confidence ?: 0f,
                            left = box.left.toFloat().coerceIn(0f, orientedWidth.toFloat()),
                            top = box.top.toFloat().coerceIn(0f, orientedHeight.toFloat()),
                            right = box.right.toFloat().coerceIn(0f, orientedWidth.toFloat()),
                            bottom = box.bottom.toFloat().coerceIn(0f, orientedHeight.toFloat()),
                            sourceWidth = orientedWidth,
                            sourceHeight = orientedHeight
                        )
                    }
                    onDetections(results)
                }
                .addOnCompleteListener {
                    imageProxy.close()
                    processing.set(false)
                }
        } catch (_: Exception) {
            imageProxy.close()
            processing.set(false)
        }
    }

    fun close() = detector.close()
}
