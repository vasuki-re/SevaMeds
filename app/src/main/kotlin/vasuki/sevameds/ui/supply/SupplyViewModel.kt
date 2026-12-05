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
import vasuki.sevameds.model.CustodyCheckpoint
import vasuki.sevameds.model.CustodyStage
import vasuki.sevameds.model.DispatchProofSubmission
import vasuki.sevameds.model.ManufacturerBatch
import vasuki.sevameds.model.MedicineOffer
import vasuki.sevameds.model.OrganisationAccount
import vasuki.sevameds.model.ReceiptProofSubmission
import vasuki.sevameds.model.SupplyOrder

data class CaptureSheetUiState(
    val order: SupplyOrder,
    val checkpoint: CustodyCheckpoint,
    val capturedPhotoUri: String? = null,
    val capturedSha256: String? = null,
    val matchesDispatch: Boolean = true,
    val notes: String = "",
    val isHashingPhoto: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null
)

class SupplyViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: SupplyRepository = FakeSupplyRepository()
    private val photoStorage = CustodyPhotoStorage(application.applicationContext)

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

    fun onPhotoCaptured(uri: Uri?, success: Boolean) {
        if (!success || uri == null) {
            photoStorage.deleteIfUnused(uri)
            _captureSheetState.update { state ->
                state?.copy(
                    isHashingPhoto = false,
                    errorMessage = "Camera capture cancelled. Live photo is required for verification."
                )
            }
            return
        }

        _captureSheetState.update { it?.copy(isHashingPhoto = true, errorMessage = null) }
        viewModelScope.launch {
            photoStorage.finalizeCapturedPhoto(uri)
                .onSuccess { artifact ->
                    _captureSheetState.update { state ->
                        state?.copy(
                            capturedPhotoUri = artifact.uriString,
                            capturedSha256 = artifact.sha256Digest,
                            isHashingPhoto = false,
                            errorMessage = null
                        )
                    }
                }
                .onFailure { error ->
                    photoStorage.deleteIfUnused(uri)
                    _captureSheetState.update { state ->
                        state?.copy(
                            isHashingPhoto = false,
                            errorMessage = error.message ?: "Failed to verify captured photo"
                        )
                    }
                }
        }
    }

    fun onCameraLaunchFailed(message: String) {
        _captureSheetState.update { it?.copy(errorMessage = message) }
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

        _captureSheetState.update { it?.copy(isSubmitting = true, errorMessage = null) }
        viewModelScope.launch {
            val result = when (current.checkpoint) {
                CustodyCheckpoint.DISPATCH -> repository.submitDispatchProof(
                    account = account,
                    submission = DispatchProofSubmission(
                        orderId = current.order.id,
                        photoUri = photoUri,
                        sha256Digest = sha256,
                        notes = current.notes
                    )
                )
                CustodyCheckpoint.RECEIPT -> repository.submitReceiptProof(
                    account = account,
                    submission = ReceiptProofSubmission(
                        orderId = current.order.id,
                        photoUri = photoUri,
                        sha256Digest = sha256,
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
                            "Dispatch photo locked. Ready for courier handoff."
                        CustodyStage.DELIVERY_VERIFIED ->
                            "Receipt photo verified. Full chain of custody sealed."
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
}
