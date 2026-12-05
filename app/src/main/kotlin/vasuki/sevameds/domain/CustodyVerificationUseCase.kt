package vasuki.sevameds.domain

import vasuki.sevameds.ml.SealNumberParser
import vasuki.sevameds.model.CustodyStage
import vasuki.sevameds.model.DispatchProofSubmission
import vasuki.sevameds.model.IntegrityStatus
import vasuki.sevameds.model.OrganisationAccount
import vasuki.sevameds.model.ReceiptProofSubmission
import vasuki.sevameds.model.SealComparisonOutcome
import vasuki.sevameds.model.SupplyOrder
import vasuki.sevameds.model.UserRole

data class CustodyValidationResult(
    val error: String? = null
) {
    val isValid: Boolean
        get() = error == null
}

class CustodyVerificationUseCase {

    fun validateDispatch(
        order: SupplyOrder,
        account: OrganisationAccount,
        submission: DispatchProofSubmission
    ): CustodyValidationResult {
        if (account.role != UserRole.MANUFACTURER) {
            return CustodyValidationResult("Only manufacturers can lock dispatch photo proof")
        }
        if (order.stage != CustodyStage.DISPATCH_PROOF_PENDING) {
            return CustodyValidationResult("Dispatch proof has already been recorded for this order")
        }
        if (submission.photoUri.isBlank() || submission.sha256Digest.length != 64) {
            return CustodyValidationResult("Click a live photo of the sealed pack before dispatching")
        }
        if (!SealNumberParser.isValidSealFormat(submission.scannedSealCode)) {
            return CustodyValidationResult("Scan or enter the physical seal number (4–24 characters)")
        }
        return CustodyValidationResult()
    }

    fun validateReceipt(
        order: SupplyOrder,
        account: OrganisationAccount,
        submission: ReceiptProofSubmission
    ): CustodyValidationResult {
        if (account.role != UserRole.NGO) {
            return CustodyValidationResult("Only the receiving NGO can upload delivery receipt proof")
        }
        if (order.stage != CustodyStage.IN_TRANSIT_VERIFIED || order.dispatchProof == null) {
            return CustodyValidationResult("Manufacturer dispatch proof is required before confirming receipt")
        }
        if (submission.photoUri.isBlank() || submission.sha256Digest.length != 64) {
            return CustodyValidationResult("Click a live photo of the received supply before uploading")
        }
        if (submission.matchesDispatch) {
            val scanned = submission.scannedSealCode.orEmpty()
            if (!SealNumberParser.matchesSeal(order.dispatchProof.sealCode, scanned)) {
                return CustodyValidationResult(
                    "Scanned seal does not match ${order.dispatchProof.sealCode}. Rescan or report an issue."
                )
            }
        } else if (submission.notes.trim().length < 4) {
            return CustodyValidationResult("Add a short note describing the issue or tampering")
        }
        return CustodyValidationResult()
    }

    fun evaluateScannedReceiptSeal(
        expectedSeal: String,
        scannedSeal: String?
    ): SealComparisonOutcome {
        if (scannedSeal.isNullOrBlank()) return SealComparisonOutcome.UNREADABLE
        return if (SealNumberParser.matchesSeal(expectedSeal, scannedSeal)) {
            SealComparisonOutcome.MATCHED
        } else {
            SealComparisonOutcome.MISMATCH
        }
    }

    fun resolveReceiptOutcome(
        matchesDispatch: Boolean
    ): Pair<CustodyStage, IntegrityStatus> {
        return if (matchesDispatch) {
            CustodyStage.DELIVERY_VERIFIED to IntegrityStatus.CHAIN_VERIFIED
        } else {
            CustodyStage.DISPUTED to IntegrityStatus.MISMATCH_FLAGGED
        }
    }
}
