package com.medai.assist.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.medai.assist.data.model.Detection
import com.medai.assist.data.model.DetectionResult
import com.medai.assist.data.model.SkinDiseaseInfo
import com.medai.assist.data.model.SkinDiseaseLabels
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.support.common.FileUtil
import java.nio.ByteBuffer
import java.nio.ByteOrder

class SkinDiseaseClassifier(private val context: Context) {
    private var interpreter: Interpreter? = null
    private val modelPath = "best_float32.tflite"
    private val inputSize = 640
    private val confThreshold = 0.25f
    private val iouThreshold  = 0.45f
    private val useSigmoid    = false
    private val maxDetections = 50

    fun loadModel() {
        Log.d("MODEL_DEBUG", "MODEL LOADING...")
        try {
            val model = FileUtil.loadMappedFile(context, modelPath)
            interpreter = Interpreter(model, Interpreter.Options().apply { setNumThreads(4) })

            val inputShape = interpreter?.getInputTensor(0)?.shape()
            val outputShape = interpreter?.getOutputTensor(0)?.shape()
            val dtype = interpreter?.getInputTensor(0)?.dataType()

            Log.d("MODEL_DEBUG", "Input shape: ${inputShape?.joinToString()}")
            Log.d("MODEL_DEBUG", "Output shape: ${outputShape?.joinToString()}")
            Log.d("MODEL_DEBUG", "Datatype: $dtype")

        } catch (e: Exception) {
            Log.e("SkinClassifier", "Model load FAILED: ${e.message}", e)
        }
    }

    fun detect(imageUri: Uri): DetectionResult {
        if (interpreter == null) loadModel()
        val interp = interpreter ?: return DetectionResult(emptyList(), 0, 0)

        val bitmap = try {
            context.contentResolver.openInputStream(imageUri)?.use { BitmapFactory.decodeStream(it) }
        } catch (e: Exception) {
            null
        } ?: return DetectionResult(emptyList(), 0, 0)

        val origWidth = bitmap.width
        val origHeight = bitmap.height

        val inputBuffer = preprocessBitmap(bitmap)

        val outputShape = interp.getOutputTensor(0).shape()
        val outputSize = outputShape.fold(1) { acc, i -> acc * i }
        val outputBuffer = ByteBuffer.allocateDirect(outputSize * 4).apply {
            order(ByteOrder.nativeOrder())
        }

        interp.run(inputBuffer, outputBuffer)
        outputBuffer.rewind()

        val rawData = FloatArray(outputSize)
        outputBuffer.asFloatBuffer().get(rawData)

        val dim1 = outputShape[1]
        val dim2 = outputShape[2]
        Log.d("SkinClassifier", "Output shape: [${outputShape.toList()}], rawData size: ${rawData.size}")
        Log.d("SkinClassifier", "Raw max score: ${rawData.max()}, min: ${rawData.min()}")
        val detections = parseDetections(rawData, dim1, dim2)
        Log.d("SkinClassifier", "Detections before NMS: ${detections.size}")

        val nmsResult = applyNMS(detections)
        Log.d("SkinClassifier", "Detections after NMS: ${nmsResult.size}")

        val finalDetections = nmsResult
            .sortedByDescending { it.confidence }
            .take(maxDetections)

        Log.d("SkinClassifier", "Final detections: ${finalDetections.size}")
        return DetectionResult(
            detections = finalDetections,
            imageWidth = origWidth,
            imageHeight = origHeight
        )

    }

    private fun preprocessBitmap(bitmap: Bitmap): ByteBuffer {
        val resized = Bitmap.createScaledBitmap(bitmap, inputSize, inputSize, true)
        val buffer = ByteBuffer.allocateDirect(1 * inputSize * inputSize * 3 * 4).apply {
            order(ByteOrder.nativeOrder())
        }
        val pixels = IntArray(inputSize * inputSize)
        resized.getPixels(pixels, 0, inputSize, 0, 0, inputSize, inputSize)
        for (pixel in pixels) {
            buffer.putFloat(((pixel shr 16) and 0xFF) / 255.0f)
            buffer.putFloat(((pixel shr 8) and 0xFF) / 255.0f)
            buffer.putFloat((pixel and 0xFF) / 255.0f)
        }
        buffer.rewind()
        return buffer
    }

    private fun sigmoid(x: Float) = 1f / (1f + kotlin.math.exp(-x))

    private fun score(raw: Float) = if (useSigmoid) sigmoid(raw) else raw

    private fun parseDetections(rawData: FloatArray, dim1: Int, dim2: Int): List<Detection> {
        val detections = mutableListOf<Detection>()
        var globalMaxScore = 0f
        var globalMaxClass = -1

        if (dim1 < dim2) {
            // Standard YOLOv8 TFLite: [1, 4+numClasses, numAnchors]
            val numAnchors = dim2
            val numClasses = dim1 - 4
            Log.d("SkinClassifier", "Format: [features=$dim1, anchors=$numAnchors], numClasses=$numClasses")

            for (i in 0 until numAnchors) {
                val cx = rawData[0 * numAnchors + i]
                val cy = rawData[1 * numAnchors + i]
                val w = rawData[2 * numAnchors + i]
                val h = rawData[3 * numAnchors + i]

                var maxScore = confThreshold
                var maxClass = -1
                for (c in 0 until numClasses) {
                    val s = score(rawData[(4 + c) * numAnchors + i])
                    if (s > globalMaxScore) { globalMaxScore = s; globalMaxClass = c }
                    if (s > maxScore) { maxScore = s; maxClass = c }
                }
                if (maxClass >= 0) detections.add(buildDetection(maxClass, maxScore, cx, cy, w, h))
            }
        } else {
            // Transposed: [1, numAnchors, 4+numClasses]
            val numAnchors = dim1
            val numClasses = dim2 - 4
            Log.d("SkinClassifier", "Format: [anchors=$numAnchors, features=$dim2], numClasses=$numClasses")

            for (i in 0 until numAnchors) {
                val cx = rawData[i * dim2 + 0]
                val cy = rawData[i * dim2 + 1]
                val w = rawData[i * dim2 + 2]
                val h = rawData[i * dim2 + 3]

                var maxScore = confThreshold
                var maxClass = -1
                for (c in 0 until numClasses) {
                    val s = score(rawData[i * dim2 + 4 + c])
                    if (s > globalMaxScore) { globalMaxScore = s; globalMaxClass = c }
                    if (s > maxScore) { maxScore = s; maxClass = c }
                }
                if (maxClass >= 0) detections.add(buildDetection(maxClass, maxScore, cx, cy, w, h))
            }
        }

        Log.d("SkinClassifier", "Best score: $globalMaxScore class=$globalMaxClass threshold=$confThreshold useSigmoid=$useSigmoid detections=${detections.size}")
        return detections
    }

    private fun buildDetection(classIdx: Int, score: Float, cx: Float, cy: Float, w: Float, h: Float): Detection {
        val left = ((cx - w / 2) / inputSize).coerceIn(0f, 1f)
        val top = ((cy - h / 2) / inputSize).coerceIn(0f, 1f)
        val right = ((cx + w / 2) / inputSize).coerceIn(0f, 1f)
        val bottom = ((cy + h / 2) / inputSize).coerceIn(0f, 1f)
        val info = SkinDiseaseLabels.labels[classIdx] ?: SkinDiseaseInfo(
            code = "unknown",
            name = "Кожное состояние",
            description = "Обнаружено изменение кожи."
        )
        return Detection(classIdx, score, left, top, right, bottom, info)
    }

    private fun applyNMS(detections: List<Detection>): List<Detection> {
        if (detections.isEmpty()) return detections
        val sorted = detections.sortedByDescending { it.confidence }
        val suppressed = BooleanArray(sorted.size)
        val result = mutableListOf<Detection>()

        for (i in sorted.indices) {
            if (suppressed[i]) continue
            result.add(sorted[i])
            for (j in i + 1 until sorted.size) {
                if (!suppressed[j] && iou(sorted[i], sorted[j]) > iouThreshold) {
                    suppressed[j] = true
                }
            }
        }
        return result
    }

    private fun iou(a: Detection, b: Detection): Float {
        val il = maxOf(a.left, b.left)
        val it = maxOf(a.top, b.top)
        val ir = minOf(a.right, b.right)
        val ib = minOf(a.bottom, b.bottom)
        if (ir <= il || ib <= it) return 0f
        val inter = (ir - il) * (ib - it)
        val aArea = (a.right - a.left) * (a.bottom - a.top)
        val bArea = (b.right - b.left) * (b.bottom - b.top)
        return inter / (aArea + bArea - inter)
    }

    fun close() {
        interpreter?.close()
        interpreter = null
    }
}
