package vasuki.sevameds.ui.supply

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import vasuki.sevameds.data.CustodyPhotoStorage
import vasuki.sevameds.data.FakeSupplyRepository
import vasuki.sevameds.data.SupplyRepository
import vasuki.sevameds.domain.CustodyVerificationUseCase
import vasuki.sevameds.ml.SealNumberParser
import vasuki.sevameds.ml.SealScannerEngine
import vasuki.sevameds.model.CustodyCheckpoint
import vasuki.sevameds.model.CustodyStage
import vasuki.sevameds.model.DispatchProofSubmission
import vasuki.sevameds.model.ManufacturerBatch
import vasuki.sevameds.model.MedicineOffer
import vasuki.sevameds.model.OrganisationAccount
import vasuki.sevameds.model.ReceiptProofSubmission
import vasuki.sevameds.model.SealCaptureMethod
import vasuki.sevameds.model.SealComparisonOutcome
import vasuki.sevameds.model.SupplyOrder
import java.io.File

data class CaptureSheetUiState(
    val order: SupplyOrder,
    val checkpoint: CustodyCheckpoint,
    val capturedPhotoUri: String? = null,
    val capturedSha256: String? = null,
    val scannedSealCode: String? = null,
    val sealCandidates: List<String> = emptyList(),
    val scanMethod: SealCaptureMethod = SealCaptureMethod.MLKIT_LIVE_OCR,
    val sealComparison: SealComparisonOutcome? = null,
    val hasNearOcrAmbiguity: Boolean = false,
    val matchesDispatch: Boolean = true,
    val notes: String = "",
    val isHashingPhoto: Boolean = false,
    val isScanningPhoto: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null
)

class SupplyViewModel(application: Application) : AndroidViewModel(application) {

    private val custodyVerification = CustodyVerificationUseCase()
    private val repository: SupplyRepository = FakeSupplyRepository(custodyVerification)
    private val photoStorage = CustodyPhotoStorage(application.applicationContext)
    private val sealScanner = SealScannerEngine()

    val offers: StateFlow<List<MedicineOffer>> = repository.offers.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = repository.offers.value
    )

    val batches: StateFlow<List<ManufacturerBatch>> = repository.batches.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = repository.batches.value
    )

    val orders: StateFlow<List<SupplyOrder>> = repository.orders.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = repository.orders.value
    )

    private val _captureSheetState = MutableStateFlow<CaptureSheetUiState?>(null)
    val captureSheetState: StateFlow<CaptureSheetUiState?> = _captureSheetState.asStateFlow()

    private val _auditOrder = MutableStateFlow<SupplyOrder?>(null)
    val auditOrder: StateFlow<SupplyOrder?> = _auditOrder.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun requestOffer(offer: MedicineOffer, account: OrganisationAccount) {
        viewModelScope.launch {
            repository.requestOffer(offer.id, account)
                .onSuccess {
                    _statusMessage.value = "Request sent to ${offer.supplier}. Dispatch photo required before transit."
                }
                .onFailure { error ->
                    _statusMessage.value = error.message ?: "Could not place supply request"
                }
        }
    }

    fun submitBatch(
        medicine: String,
        strength: String,
        form: String,
        quantity: Int,
        expiry: String,
        account: OrganisationAccount
    ) {
        viewModelScope.launch {
            repository.submitBatch(medicine, strength, form, quantity, expiry, account)
                .onSuccess {
                    _statusMessage.value = "Batch ${it.batchCode} listed for NGO requests"
                }
                .onFailure { error ->
                    _statusMessage.value = error.message ?: "Failed to list batch"
                }
        }
    }

    fun openDispatchCapture(order: SupplyOrder) {
        _captureSheetState.value = CaptureSheetUiState(
            order = order,
            checkpoint = CustodyCheckpoint.DISPATCH
        )
    }

    fun openReceiptCapture(order: SupplyOrder) {
        _captureSheetState.value = CaptureSheetUiState(
            order = order,
            checkpoint = CustodyCheckpoint.RECEIPT,
            matchesDispatch = true
        )
    }

    fun dismissCaptureSheet() {
        _captureSheetState.value = null
    }

    fun openAuditDialog(order: SupplyOrder) {
        _auditOrder.value = order
    }

    fun dismissAuditDialog() {
        _auditOrder.value = null
    }

    fun createCameraDestinationUri(orderId: String, checkpoint: CustodyCheckpoint): Uri {
        return photoStorage.createCaptureUri("${checkpoint.name.lowercase()}_$orderId")
    }

    fun createCameraFileAndUri(orderId: String, checkpoint: CustodyCheckpoint): Pair<File, Uri> {
        return photoStorage.createCaptureFileAndUri("${checkpoint.name.lowercase()}_$orderId")
    }

    fun onLiveScannerCaptured(
        uri: Uri,
        scannedCode: String?,
        method: SealCaptureMethod,
        candidates: List<String>
    ) {
        processCapturedUri(
            uri = uri,
            presetCode = scannedCode,
            presetMethod = method,
            presetCandidates = candidates
        )
    }

    fun onPhotoCaptured(uri: Uri?, success: Boolean) {
        if (!success || uri == null) {
            photoStorage.deleteIfUnused(uri)
            _captureSheetState.update { state ->
                state?.copy(
                    isHashingPhoto = false,
                    isScanningPhoto = false,
                    errorMessage = "Camera capture cancelled. Live photo is required for verification."
                )
            }
            return
        }
        processCapturedUri(
            uri = uri,
            presetCode = null,
            presetMethod = SealCaptureMethod.MLKIT_PHOTO_SCAN,
            presetCandidates = emptyList()
        )
    }

    private fun processCapturedUri(
        uri: Uri,
        presetCode: String?,
        presetMethod: SealCaptureMethod,
        presetCandidates: List<String>
    ) {
        _captureSheetState.update {
            it?.copy(
                isHashingPhoto = true,
                isScanningPhoto = presetCode.isNullOrBlank(),
                errorMessage = null
            )
        }
        viewModelScope.launch {
            val hashResult = photoStorage.finalizeCapturedPhoto(uri)
            if (hashResult.isFailure) {
                photoStorage.deleteIfUnused(uri)
                _captureSheetState.update { state ->
                    state?.copy(
                        isHashingPhoto = false,
                        isScanningPhoto = false,
                        errorMessage = hashResult.exceptionOrNull()?.message ?: "Failed to verify captured photo"
                    )
                }
                return@launch
            }

            val artifact = hashResult.getOrThrow()
            val scanResult = if (!presetCode.isNullOrBlank()) {
                null
            } else {
                sealScanner.scanImageUri(getApplication(), uri).getOrNull()
            }

            val resolvedCode = presetCode?.takeIf { it.isNotBlank() } ?: scanResult?.primaryCode
            val resolvedCandidates = if (presetCandidates.isNotEmpty()) {
                presetCandidates
            } else {
                scanResult?.candidates.orEmpty()
            }
            val resolvedMethod = when {
                !presetCode.isNullOrBlank() -> presetMethod
                scanResult != null -> scanResult.method
                else -> SealCaptureMethod.UNREADABLE_SEAL
            }

            _captureSheetState.update { state ->
                if (state == null) return@update null
                applySealState(
                    state = state.copy(
                        capturedPhotoUri = artifact.uriString,
                        capturedSha256 = artifact.sha256Digest,
                        isHashingPhoto = false,
                        isScanningPhoto = false,
                        errorMessage = null
                    ),
                    sealCode = resolvedCode,
                    candidates = resolvedCandidates,
                    method = resolvedMethod
                )
            }
        }
    }

    fun onCameraLaunchFailed(message: String) {
        _captureSheetState.update { it?.copy(errorMessage = message) }
    }

    fun onSelectSealCandidate(code: String) {
        _captureSheetState.update { state ->
            if (state == null) return@update null
            applySealState(
                state = state.copy(errorMessage = null),
                sealCode = code,
                candidates = state.sealCandidates,
                method = state.scanMethod
            )
        }
    }

    fun onManualSealChanged(code: String) {
        _captureSheetState.update { state ->
            if (state == null) return@update null
            val cleaned = code.uppercase().take(24)
            applySealState(
                state = state.copy(errorMessage = null),
                sealCode = cleaned.ifBlank { null },
                candidates = state.sealCandidates,
                method = SealCaptureMethod.MANUAL_ENTRY
            )
        }
    }

    fun onMatchesDispatchChanged(matches: Boolean) {
        _captureSheetState.update { it?.copy(matchesDispatch = matches, errorMessage = null) }
    }

    fun onNotesChanged(notes: String) {
        _captureSheetState.update { it?.copy(notes = notes, errorMessage = null) }
    }

    fun submitActiveProof(account: OrganisationAccount) {
        val current = _captureSheetState.value ?: return
        val photoUri = current.capturedPhotoUri
        val sha256 = current.capturedSha256
        if (photoUri.isNullOrBlank() || sha256.isNullOrBlank()) {
            _captureSheetState.update {
                it?.copy(errorMessage = "Click a live photo first to lock the custody record")
            }
            return
        }

        val sealCode = current.scannedSealCode.orEmpty().trim()
        if (current.checkpoint == CustodyCheckpoint.DISPATCH && !SealNumberParser.isValidSealFormat(sealCode)) {
            _captureSheetState.update {
                it?.copy(errorMessage = "Scan or enter the physical seal number before dispatching")
            }
            return
        }

        _captureSheetState.update { it?.copy(isSubmitting = true, errorMessage = null) }
        viewModelScope.launch {
            val result = when (current.checkpoint) {
                CustodyCheckpoint.DISPATCH -> repository.submitDispatchProof(
                    account = account,
                    submission = DispatchProofSubmission(
                        orderId = current.order.id,
                        photoUri = photoUri,
                        sha256Digest = sha256,
                        scannedSealCode = sealCode,
                        scanMethod = current.scanMethod,
                        notes = current.notes
                    )
                )
                CustodyCheckpoint.RECEIPT -> repository.submitReceiptProof(
                    account = account,
                    submission = ReceiptProofSubmission(
                        orderId = current.order.id,
                        photoUri = photoUri,
                        sha256Digest = sha256,
                        scannedSealCode = sealCode.ifBlank { null },
                        scanMethod = current.scanMethod,
                        matchesDispatch = current.matchesDispatch,
                        notes = current.notes
                    )
                )
            }

            result
                .onSuccess { updatedOrder ->
                    _captureSheetState.value = null
                    _statusMessage.value = when (updatedOrder.stage) {
                        CustodyStage.IN_TRANSIT_VERIFIED ->
                            "Dispatch photo & seal ${updatedOrder.dispatchProof?.sealCode.orEmpty()} locked."
                        CustodyStage.DELIVERY_VERIFIED ->
                            "Seal matched & receipt photo verified. Chain sealed."
                        CustodyStage.DISPUTED ->
                            "Issue reported. Supply placed under compliance hold."
                        CustodyStage.DISPATCH_PROOF_PENDING ->
                            "Custody updated."
                    }
                }
                .onFailure { error ->
                    _captureSheetState.update { state ->
                        state?.copy(
                            isSubmitting = false,
                            errorMessage = error.message ?: "Verification failed"
                        )
                    }
                }
        }
    }

    suspend fun loadPreviewBitmap(uriString: String?): Bitmap? {
        if (uriString.isNullOrBlank()) return null
        return photoStorage.loadDownsampledBitmap(uriString)
    }

    override fun onCleared() {
        sealScanner.close()
        super.onCleared()
    }

    private fun applySealState(
        state: CaptureSheetUiState,
        sealCode: String?,
        candidates: List<String>,
        method: SealCaptureMethod
    ): CaptureSheetUiState {
        if (state.checkpoint == CustodyCheckpoint.DISPATCH) {
            return state.copy(
                scannedSealCode = sealCode,
                sealCandidates = candidates,
                scanMethod = method
            )
        }

        val expectedSeal = state.order.dispatchProof?.sealCode.orEmpty()
        val outcome = custodyVerification.evaluateScannedReceiptSeal(expectedSeal, sealCode)
        val ambiguity = if (!sealCode.isNullOrBlank() && outcome == SealComparisonOutcome.MISMATCH) {
            SealNumberParser.hasNearOcrAmbiguity(expectedSeal, sealCode)
        } else {
            false
        }
        val autoMatches = outcome == SealComparisonOutcome.MATCHED
        return state.copy(
            scannedSealCode = sealCode,
            sealCandidates = candidates,
            scanMethod = if (sealCode.isNullOrBlank() && method != SealCaptureMethod.MANUAL_ENTRY) {
                SealCaptureMethod.UNREADABLE_SEAL
            } else {
                method
            },
            sealComparison = outcome,
            hasNearOcrAmbiguity = ambiguity,
            matchesDispatch = autoMatches
        )
    }
}
