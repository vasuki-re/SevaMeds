package vasuki.sevameds.model

enum class CustodyStage(val label: String) {
    DISPATCH_PROOF_PENDING("Awaiting dispatch photo"),
    IN_TRANSIT_VERIFIED("Dispatched · Proof locked"),
    DELIVERY_VERIFIED("Chain verified"),
    DISPUTED("Flagged for review")
}

enum class IntegrityStatus(val label: String) {
    PENDING_DISPATCH("Dispatch photo required"),
    DISPATCH_SEALED("Sealed at dispatch"),
    CHAIN_VERIFIED("Dual-photo verified"),
    MISMATCH_FLAGGED("Issue reported on arrival")
}

enum class CustodyCheckpoint {
    DISPATCH,
    RECEIPT
}

enum class SealCaptureMethod(val label: String) {
    MLKIT_LIVE_OCR("ML Kit live text scan"),
    MLKIT_BARCODE("ML Kit barcode scan"),
    MLKIT_PHOTO_SCAN("ML Kit photo scan"),
    MANUAL_ENTRY("Manual correction"),
    UNREADABLE_SEAL("Seal unreadable / damaged")
}

enum class SealComparisonOutcome {
    MATCHED,
    MISMATCH,
    UNREADABLE
}

data class MedicineOffer(
    val id: String,
    val name: String,
    val strength: String,
    val form: String,
    val quantity: Int,
    val expiry: String,
    val daysLeft: Int,
    val location: String,
    val supplier: String,
    val batchCode: String,
    val status: String = "Available"
)

data class ManufacturerBatch(
    val id: String,
    val medicine: String,
    val quantity: Int,
    val expiry: String,
    val daysLeft: Int,
    val batchCode: String,
    val requests: Int,
    val status: String
)

data class PhotoEvidence(
    val id: String,
    val checkpoint: CustodyCheckpoint,
    val photoUri: String?,
    val sha256Digest: String,
    val batchCode: String,
    val sealCode: String,
    val capturedByOrg: String,
    val capturedByRole: UserRole,
    val capturedAtEpochMs: Long,
    val captureSource: String,
    val scanMethod: SealCaptureMethod = SealCaptureMethod.MLKIT_LIVE_OCR,
    val sealIntact: Boolean = true,
    val notes: String = ""
)

data class SupplyOrder(
    val id: String,
    val offerId: String,
    val medicine: String,
    val quantity: Int,
    val expiry: String,
    val batchCode: String,
    val manufacturerName: String,
    val ngoName: String,
    val courierPartner: String,
    val stage: CustodyStage,
    val integrityStatus: IntegrityStatus,
    val dispatchProof: PhotoEvidence? = null,
    val receiptProof: PhotoEvidence? = null
)

data class DispatchProofSubmission(
    val orderId: String,
    val photoUri: String,
    val sha256Digest: String,
    val scannedSealCode: String,
    val scanMethod: SealCaptureMethod = SealCaptureMethod.MLKIT_LIVE_OCR,
    val notes: String = ""
)

data class ReceiptProofSubmission(
    val orderId: String,
    val photoUri: String,
    val sha256Digest: String,
    val scannedSealCode: String? = null,
    val scanMethod: SealCaptureMethod = SealCaptureMethod.MLKIT_LIVE_OCR,
    val matchesDispatch: Boolean,
    val notes: String = ""
)
