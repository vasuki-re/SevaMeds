package vasuki.sevameds.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vasuki.sevameds.model.CustodyCheckpoint
import vasuki.sevameds.model.CustodyStage
import vasuki.sevameds.model.DispatchProofSubmission
import vasuki.sevameds.model.IntegrityStatus
import vasuki.sevameds.model.OrganisationAccount
import vasuki.sevameds.model.PhotoEvidence
import vasuki.sevameds.model.ReceiptProofSubmission
import vasuki.sevameds.model.SealCaptureMethod
import vasuki.sevameds.model.SealComparisonOutcome
import vasuki.sevameds.model.SupplyOrder
import vasuki.sevameds.model.UserRole

class CustodyVerificationUseCaseTest {

    private val useCase = CustodyVerificationUseCase()

    private val manufacturer = OrganisationAccount(
        id = "mfg-1",
        name = "Kaveri Pharma",
        email = "dispatch@kaveri.org",
        city = "Bengaluru",
        role = UserRole.MANUFACTURER,
        verificationLabel = "Licensed"
    )

    private val ngo = OrganisationAccount(
        id = "ngo-1",
        name = "Sahara Community Clinic",
        email = "intake@sahara.org",
        city = "Bengaluru",
        role = UserRole.NGO,
        verificationLabel = "Verified"
    )

    private val validSha = "a".repeat(64)

    @Test
    fun validateDispatch_rejectsMissingSealCode() {
        val order = sampleOrder(CustodyStage.DISPATCH_PROOF_PENDING)
        val result = useCase.validateDispatch(
            order = order,
            account = manufacturer,
            submission = DispatchProofSubmission(
                orderId = order.id,
                photoUri = "content://photo.jpg",
                sha256Digest = validSha,
                scannedSealCode = ""
            )
        )
        assertFalse(result.isValid)
    }

    @Test
    fun validateDispatch_acceptsScannedSealAndPhoto() {
        val order = sampleOrder(CustodyStage.DISPATCH_PROOF_PENDING)
        val result = useCase.validateDispatch(
            order = order,
            account = manufacturer,
            submission = DispatchProofSubmission(
                orderId = order.id,
                photoUri = "content://photo.jpg",
                sha256Digest = validSha,
                scannedSealCode = "SEAL-KVR-4091",
                scanMethod = SealCaptureMethod.MLKIT_LIVE_OCR
            )
        )
        assertTrue(result.isValid)
    }

    @Test
    fun validateReceipt_acceptsMatchingScannedSeal() {
        val order = sampleOrder(CustodyStage.IN_TRANSIT_VERIFIED)
        val result = useCase.validateReceipt(
            order = order,
            account = ngo,
            submission = ReceiptProofSubmission(
                orderId = order.id,
                photoUri = "content://receipt.jpg",
                sha256Digest = validSha,
                scannedSealCode = "seal kvr 4091",
                matchesDispatch = true
            )
        )
        assertTrue(result.isValid)
        assertEquals(
            SealComparisonOutcome.MATCHED,
            useCase.evaluateScannedReceiptSeal("SEAL-KVR-4091", "seal kvr 4091")
        )
    }

    @Test
    fun validateReceipt_rejectsMismatchedSealMarkedAsMatching() {
        val order = sampleOrder(CustodyStage.IN_TRANSIT_VERIFIED)
        val result = useCase.validateReceipt(
            order = order,
            account = ngo,
            submission = ReceiptProofSubmission(
                orderId = order.id,
                photoUri = "content://receipt.jpg",
                sha256Digest = validSha,
                scannedSealCode = "SEAL-XYZ-9912",
                matchesDispatch = true
            )
        )
        assertFalse(result.isValid)
    }

    @Test
    fun validateReceipt_requiresNoteWhenReportingIssue() {
        val order = sampleOrder(CustodyStage.IN_TRANSIT_VERIFIED)
        val rejected = useCase.validateReceipt(
            order = order,
            account = ngo,
            submission = ReceiptProofSubmission(
                orderId = order.id,
                photoUri = "content://receipt.jpg",
                sha256Digest = validSha,
                scannedSealCode = "SEAL-XYZ-9912",
                matchesDispatch = false,
                notes = "no"
            )
        )
        assertFalse(rejected.isValid)

        val accepted = useCase.validateReceipt(
            order = order,
            account = ngo,
            submission = ReceiptProofSubmission(
                orderId = order.id,
                photoUri = "content://receipt.jpg",
                sha256Digest = validSha,
                scannedSealCode = "SEAL-XYZ-9912",
                matchesDispatch = false,
                notes = "Seal code does not match carton."
            )
        )
        assertTrue(accepted.isValid)
    }

    private fun sampleOrder(stage: CustodyStage): SupplyOrder {
        val dispatchProof = if (stage == CustodyStage.IN_TRANSIT_VERIFIED) {
            PhotoEvidence(
                id = "ev-1",
                checkpoint = CustodyCheckpoint.DISPATCH,
                photoUri = "content://disp.jpg",
                sha256Digest = validSha,
                batchCode = "BATCH-AMX-2612",
                sealCode = "SEAL-KVR-4091",
                capturedByOrg = manufacturer.name,
                capturedByRole = UserRole.MANUFACTURER,
                capturedAtEpochMs = 1L,
                captureSource = "Live camera"
            )
        } else {
            null
        }
        return SupplyOrder(
            id = "ord-1",
            offerId = "amox",
            medicine = "Amoxicillin 500 mg",
            quantity = 60,
            expiry = "18 Dec 2026",
            batchCode = "BATCH-AMX-2612",
            manufacturerName = manufacturer.name,
            ngoName = ngo.name,
            courierPartner = "SwiftRoute Logistics",
            stage = stage,
            integrityStatus = IntegrityStatus.PENDING_DISPATCH,
            dispatchProof = dispatchProof
        )
    }
}
