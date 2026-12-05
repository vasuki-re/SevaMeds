package vasuki.sevameds.ml

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import vasuki.sevameds.model.SealCaptureMethod
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class SealScannerEngine : AutoCloseable {

    private val textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val barcodeScanner = BarcodeScanning.getClient(
        BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_QR_CODE,
                Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_CODE_39,
                Barcode.FORMAT_DATA_MATRIX,
                Barcode.FORMAT_EAN_13
            )
            .build()
    )

    suspend fun scanImageUri(context: Context, uri: Uri): Result<ParsedSealResult?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val image = InputImage.fromFilePath(context, uri)
                val barcodes = barcodeScanner.process(image).await()
                val barcodeResult = barcodes
                    .asSequence()
                    .mapNotNull { SealNumberParser.extractFromBarcode(it.rawValue) }
                    .firstOrNull()
                if (barcodeResult != null) {
                    return@runCatching barcodeResult.copy(method = SealCaptureMethod.MLKIT_BARCODE)
                }

                val visionText = textRecognizer.process(image).await()
                SealNumberParser.extractFromText(
                    ocrText = visionText.text,
                    method = SealCaptureMethod.MLKIT_PHOTO_SCAN
                )
            }
        }

    fun createFrameAnalyzer(
        onSealLocked: (ParsedSealResult) -> Unit,
        onCandidateObserved: (String?) -> Unit
    ): ImageAnalysis.Analyzer {
        val isBusy = AtomicBoolean(false)
        var lastAnalysisAtMs = 0L
        var previousKey: String? = null
        var streakCount = 0

        return object : ImageAnalysis.Analyzer {
            @OptIn(ExperimentalGetImage::class)
            override fun analyze(imageProxy: ImageProxy) {
                val now = System.currentTimeMillis()
                val mediaImage = imageProxy.image
                if (mediaImage == null || now - lastAnalysisAtMs < 250L || !isBusy.compareAndSet(false, true)) {
                    imageProxy.close()
                    return
                }

                lastAnalysisAtMs = now
                val inputImage = InputImage.fromMediaImage(
                    mediaImage,
                    imageProxy.imageInfo.rotationDegrees
                )

                barcodeScanner.process(inputImage)
                    .addOnSuccessListener { barcodes ->
                        val barcodeHit = barcodes
                            .asSequence()
                            .mapNotNull { SealNumberParser.extractFromBarcode(it.rawValue) }
                            .firstOrNull()
                        if (barcodeHit != null) {
                            onCandidateObserved(barcodeHit.primaryCode)
                            onSealLocked(barcodeHit)
                            isBusy.set(false)
                            imageProxy.close()
                            return@addOnSuccessListener
                        }

                        textRecognizer.process(inputImage)
                            .addOnSuccessListener { visionText ->
                                val parsed = SealNumberParser.extractFromText(
                                    ocrText = visionText.text,
                                    method = SealCaptureMethod.MLKIT_LIVE_OCR
                                )
                                if (parsed == null) {
                                    previousKey = null
                                    streakCount = 0
                                    onCandidateObserved(null)
                                } else {
                                    val key = SealNumberParser.compactKey(parsed.primaryCode)
                                    streakCount = if (key == previousKey) streakCount + 1 else 1
                                    previousKey = key
                                    onCandidateObserved(parsed.primaryCode)
                                    if (streakCount >= 2 || parsed.primaryCode.startsWith("SEAL-")) {
                                        onSealLocked(parsed)
                                    }
                                }
                            }
                            .addOnCompleteListener {
                                isBusy.set(false)
                                imageProxy.close()
                            }
                    }
                    .addOnFailureListener {
                        textRecognizer.process(inputImage)
                            .addOnSuccessListener { visionText ->
                                val parsed = SealNumberParser.extractFromText(
                                    ocrText = visionText.text,
                                    method = SealCaptureMethod.MLKIT_LIVE_OCR
                                )
                                if (parsed != null) {
                                    onCandidateObserved(parsed.primaryCode)
                                    onSealLocked(parsed)
                                }
                            }
                            .addOnCompleteListener {
                                isBusy.set(false)
                                imageProxy.close()
                            }
                    }
            }
        }
    }

    override fun close() {
        textRecognizer.close()
        barcodeScanner.close()
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { result ->
        if (continuation.isActive) {
            continuation.resume(result)
        }
    }
    addOnFailureListener { exception ->
        if (continuation.isActive) {
            continuation.resumeWithException(exception)
        }
    }
    addOnCanceledListener {
        if (continuation.isActive) {
            continuation.cancel()
        }
    }
}
