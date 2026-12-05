package vasuki.sevameds.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import vasuki.sevameds.domain.CustodyVerificationUseCase
import vasuki.sevameds.ml.SealNumberParser
import vasuki.sevameds.model.CustodyCheckpoint
import vasuki.sevameds.model.CustodyStage
import vasuki.sevameds.model.DispatchProofSubmission
import vasuki.sevameds.model.IntegrityStatus
import vasuki.sevameds.model.ManufacturerBatch
import vasuki.sevameds.model.MedicineOffer
import vasuki.sevameds.model.OrganisationAccount
import vasuki.sevameds.model.PhotoEvidence
import vasuki.sevameds.model.ReceiptProofSubmission
import vasuki.sevameds.model.SealCaptureMethod
import vasuki.sevameds.model.SupplyOrder
import vasuki.sevameds.model.UserRole
import java.util.UUID

class FakeSupplyRepository(
    private val custodyVerification: CustodyVerificationUseCase = CustodyVerificationUseCase()
) : SupplyRepository {

    override val offers: StateFlow<List<MedicineOffer>> = SharedStore.offers.asStateFlow()
    override val batches: StateFlow<List<ManufacturerBatch>> = SharedStore.batches.asStateFlow()
    override val orders: StateFlow<List<SupplyOrder>> = SharedStore.orders.asStateFlow()

    override suspend fun requestOffer(
        offerId: String,
        ngoAccount: OrganisationAccount
    ): Result<SupplyOrder> = withContext(Dispatchers.IO) {
        delay(220)
        val offer = SharedStore.offers.value.firstOrNull { it.id == offerId }
            ?: return@withContext Result.failure(IllegalArgumentException("Offer not found"))

        val newOrder = SupplyOrder(
            id = "ord-${UUID.randomUUID().toString().take(8)}",
            offerId = offer.id,
            medicine = "${offer.name} ${offer.strength}",
            quantity = offer.quantity,
            expiry = offer.expiry,
            batchCode = offer.batchCode,
            manufacturerName = offer.supplier,
            ngoName = ngoAccount.name,
            courierPartner = "SwiftRoute Logistics",
            stage = CustodyStage.DISPATCH_PROOF_PENDING,
            integrityStatus = IntegrityStatus.PENDING_DISPATCH
        )

        SharedStore.offers.update { current ->
            current.map { item -> if (item.id == offerId) item.copy(status = "Requested") else item }
        }
        SharedStore.orders.update { current -> listOf(newOrder) + current }
        Result.success(newOrder)
    }

    override suspend fun submitBatch(
        medicine: String,
        strength: String,
        form: String,
        quantity: Int,
        expiry: String,
        account: OrganisationAccount
    ): Result<ManufacturerBatch> = withContext(Dispatchers.IO) {
        delay(220)
        val cleanName = medicine.trim()
        val cleanStrength = strength.trim().ifBlank { "Standard" }
        val cleanForm = form.trim().ifBlank { "Packs" }
        val batchCode = "BATCH-${cleanName.take(3).uppercase()}-${(1000..9999).random()}"
        val batchId = "batch-${UUID.randomUUID().toString().take(8)}"

        val batch = ManufacturerBatch(
            id = batchId,
            medicine = "$cleanName $cleanStrength",
            quantity = quantity,
            expiry = expiry.trim(),
            daysLeft = 12,
            batchCode = batchCode,
            requests = 0,
            status = "Open to requests"
        )
        val offer = MedicineOffer(
            id = "offer-$batchId",
            name = cleanName,
            strength = cleanStrength,
            form = cleanForm,
            quantity = quantity,
            expiry = expiry.trim(),
            daysLeft = 12,
            location = account.city,
            supplier = account.name,
            batchCode = batchCode
        )

        SharedStore.batches.update { current -> listOf(batch) + current }
        SharedStore.offers.update { current -> listOf(offer) + current }
        Result.success(batch)
    }

    override suspend fun submitDispatchProof(
        account: OrganisationAccount,
        submission: DispatchProofSubmission
    ): Result<SupplyOrder> = withContext(Dispatchers.IO) {
        delay(280)
        val order = SharedStore.orders.value.firstOrNull { it.id == submission.orderId }
            ?: return@withContext Result.failure(IllegalArgumentException("Order not found"))

        val validation = custodyVerification.validateDispatch(order, account, submission)
        if (!validation.isValid) {
            return@withContext Result.failure(IllegalStateException(validation.error))
        }
        val normalizedSeal = SealNumberParser.normalize(submission.scannedSealCode)
        val evidence = PhotoEvidence(
            id = "ev-disp-${UUID.randomUUID().toString().take(8)}",
            checkpoint = CustodyCheckpoint.DISPATCH,
            photoUri = submission.photoUri,
            sha256Digest = submission.sha256Digest,
            batchCode = order.batchCode,
            sealCode = normalizedSeal,
            capturedByOrg = account.name,
            capturedByRole = UserRole.MANUFACTURER,
            capturedAtEpochMs = System.currentTimeMillis(),
            captureSource = "Live camera",
            scanMethod = submission.scanMethod,
            sealIntact = true,
            notes = submission.notes.trim()
        )
        val updated = order.copy(
            stage = CustodyStage.IN_TRANSIT_VERIFIED,
            integrityStatus = IntegrityStatus.DISPATCH_SEALED,
            dispatchProof = evidence
        )
        SharedStore.orders.update { current ->
            current.map { item -> if (item.id == updated.id) updated else item }
        }
        Result.success(updated)
    }

    override suspend fun submitReceiptProof(
        account: OrganisationAccount,
        submission: ReceiptProofSubmission
    ): Result<SupplyOrder> = withContext(Dispatchers.IO) {
        delay(320)
        val order = SharedStore.orders.value.firstOrNull { it.id == submission.orderId }
            ?: return@withContext Result.failure(IllegalArgumentException("Order not found"))

        val validation = custodyVerification.validateReceipt(order, account, submission)
        if (!validation.isValid) {
            return@withContext Result.failure(IllegalStateException(validation.error))
        }

        val (nextStage, nextIntegrity) = custodyVerification.resolveReceiptOutcome(
            matchesDispatch = submission.matchesDispatch
        )
        val recordedSeal = submission.scannedSealCode
            ?.let(SealNumberParser::normalize)
            ?.takeIf { it.isNotBlank() }
            ?: "UNREADABLE"

        val evidence = PhotoEvidence(
            id = "ev-recv-${UUID.randomUUID().toString().take(8)}",
            checkpoint = CustodyCheckpoint.RECEIPT,
            photoUri = submission.photoUri,
            sha256Digest = submission.sha256Digest,
            batchCode = order.batchCode,
            sealCode = recordedSeal,
            capturedByOrg = account.name,
            capturedByRole = UserRole.NGO,
            capturedAtEpochMs = System.currentTimeMillis(),
            captureSource = "Live camera",
            scanMethod = submission.scanMethod,
            sealIntact = submission.matchesDispatch,
            notes = submission.notes.trim()
        )
        val updated = order.copy(
            stage = nextStage,
            integrityStatus = nextIntegrity,
            receiptProof = evidence
        )
        SharedStore.orders.update { current ->
            current.map { item -> if (item.id == updated.id) updated else item }
        }
        Result.success(updated)
    }

    private object SharedStore {
        val offers = MutableStateFlow(
            listOf(
                MedicineOffer(
                    id = "amox",
                    name = "Amoxicillin",
                    strength = "500 mg",
                    form = "Capsules",
                    quantity = 120,
                    expiry = "18 Dec 2026",
                    daysLeft = 13,
                    location = "Bengaluru",
                    supplier = "Kaveri Pharma",
                    batchCode = "BATCH-AMX-2612"
                ),
                MedicineOffer(
                    id = "ors",
                    name = "ORS Sachets",
                    strength = "21 g",
                    form = "Powder",
                    quantity = 250,
                    expiry = "20 Dec 2026",
                    daysLeft = 15,
                    location = "Mysuru",
                    supplier = "Asha Healthworks",
                    batchCode = "BATCH-ORS-2620"
                ),
                MedicineOffer(
                    id = "paracetamol",
                    name = "Paracetamol",
                    strength = "650 mg",
                    form = "Tablets",
                    quantity = 80,
                    expiry = "16 Dec 2026",
                    daysLeft = 11,
                    location = "Bengaluru",
                    supplier = "Kaveri Pharma",
                    batchCode = "BATCH-PCM-2616",
                    status = "Requested"
                )
            )
        )

        val batches = MutableStateFlow(
            listOf(
                ManufacturerBatch(
                    id = "batch-amox",
                    medicine = "Amoxicillin 500 mg",
                    quantity = 120,
                    expiry = "18 Dec 2026",
                    daysLeft = 13,
                    batchCode = "BATCH-AMX-2612",
                    requests = 2,
                    status = "Open to requests"
                ),
                ManufacturerBatch(
                    id = "batch-ors",
                    medicine = "ORS Sachets 21 g",
                    quantity = 250,
                    expiry = "20 Dec 2026",
                    daysLeft = 15,
                    batchCode = "BATCH-ORS-2620",
                    requests = 4,
                    status = "Open to requests"
                ),
                ManufacturerBatch(
                    id = "batch-azith",
                    medicine = "Azithromycin 250 mg",
                    quantity = 60,
                    expiry = "28 Dec 2026",
                    daysLeft = 23,
                    batchCode = "BATCH-AZM-2628",
                    requests = 1,
                    status = "Needs verification"
                )
            )
        )

        val orders = MutableStateFlow(
            listOf(
                SupplyOrder(
                    id = "ord-amox-101",
                    offerId = "amox",
                    medicine = "Amoxicillin 500 mg",
                    quantity = 60,
                    expiry = "18 Dec 2026",
                    batchCode = "BATCH-AMX-2612",
                    manufacturerName = "Kaveri Pharma",
                    ngoName = "Sahara Community Clinic",
                    courierPartner = "SwiftRoute Logistics",
                    stage = CustodyStage.DISPATCH_PROOF_PENDING,
                    integrityStatus = IntegrityStatus.PENDING_DISPATCH
                ),
                SupplyOrder(
                    id = "ord-pcm-102",
                    offerId = "paracetamol",
                    medicine = "Paracetamol 650 mg",
                    quantity = 40,
                    expiry = "16 Dec 2026",
                    batchCode = "BATCH-PCM-2616",
                    manufacturerName = "Kaveri Pharma",
                    ngoName = "Sahara Community Clinic",
                    courierPartner = "SwiftRoute Logistics",
                    stage = CustodyStage.IN_TRANSIT_VERIFIED,
                    integrityStatus = IntegrityStatus.DISPATCH_SEALED,
                    dispatchProof = PhotoEvidence(
                        id = "ev-disp-seed-1",
                        checkpoint = CustodyCheckpoint.DISPATCH,
                        photoUri = null,
                        sha256Digest = "7f8b3c2e9104d5a6f01b2c3d4e5f6a7b8c9d0e1f2a3b4c5d6e7f8091a2b3c4d5",
                        batchCode = "BATCH-PCM-2616",
                        sealCode = "SEAL-KVR-4091",
                        capturedByOrg = "Kaveri Pharma",
                        capturedByRole = UserRole.MANUFACTURER,
                        capturedAtEpochMs = System.currentTimeMillis() - 10_800_000L,
                        captureSource = "Live camera",
                        sealIntact = true,
                        notes = "Sealed carton with hologram tape and batch label photographed at dispatch bay."
                    )
                ),
                SupplyOrder(
                    id = "ord-azm-103",
                    offerId = "azith",
                    medicine = "Azithromycin 250 mg",
                    quantity = 30,
                    expiry = "28 Dec 2026",
                    batchCode = "BATCH-AZM-2628",
                    manufacturerName = "Asha Healthworks",
                    ngoName = "Mysuru Relief Network",
                    courierPartner = "SwiftRoute Logistics",
                    stage = CustodyStage.IN_TRANSIT_VERIFIED,
                    integrityStatus = IntegrityStatus.DISPATCH_SEALED,
                    dispatchProof = PhotoEvidence(
                        id = "ev-disp-seed-2",
                        checkpoint = CustodyCheckpoint.DISPATCH,
                        photoUri = null,
                        sha256Digest = "1c9e4a7b2205d8f3a1b4c7d9e2f5a8b1c4d7e0f3a6b9c2d5e8f1a4b7c0d3e6f9",
                        batchCode = "BATCH-AZM-2628",
                        sealCode = "SEAL-ASH-3318",
                        capturedByOrg = "Asha Healthworks",
                        capturedByRole = UserRole.MANUFACTURER,
                        capturedAtEpochMs = System.currentTimeMillis() - 7_200_000L,
                        captureSource = "Live camera",
                        sealIntact = true,
                        notes = "Outer tamper seal applied and photographed before courier handoff."
                    )
                ),
                SupplyOrder(
                    id = "ord-ors-104",
                    offerId = "ors",
                    medicine = "ORS Sachets 21 g",
                    quantity = 100,
                    expiry = "20 Dec 2026",
                    batchCode = "BATCH-ORS-2620",
                    manufacturerName = "Asha Healthworks",
                    ngoName = "Mysuru Relief Network",
                    courierPartner = "SwiftRoute Logistics",
                    stage = CustodyStage.DELIVERY_VERIFIED,
                    integrityStatus = IntegrityStatus.CHAIN_VERIFIED,
                    dispatchProof = PhotoEvidence(
                        id = "ev-disp-seed-3",
                        checkpoint = CustodyCheckpoint.DISPATCH,
                        photoUri = null,
                        sha256Digest = "9d4b6e8f1a2c3d4e5f6a7b8c9d0e1f2a3b4c5d6e7f8a9b0c1d2e3f4a5b6c7d8e",
                        batchCode = "BATCH-ORS-2620",
                        sealCode = "SEAL-ASH-7720",
                        capturedByOrg = "Asha Healthworks",
                        capturedByRole = UserRole.MANUFACTURER,
                        capturedAtEpochMs = System.currentTimeMillis() - 86_400_000L,
                        captureSource = "Live camera",
                        sealIntact = true,
                        notes = "Carton sealed at Mysuru plant."
                    ),
                    receiptProof = PhotoEvidence(
                        id = "ev-recv-seed-3",
                        checkpoint = CustodyCheckpoint.RECEIPT,
                        photoUri = null,
                        sha256Digest = "3e5a7c9d1b2f4a6c8e0d2b4f6a8c0e2d4f6a8b0c2e4d6f8a0b2c4e6d8f0a2b4c",
                        batchCode = "BATCH-ORS-2620",
                        sealCode = "SEAL-ASH-7720",
                        capturedByOrg = "Mysuru Relief Network",
                        capturedByRole = UserRole.NGO,
                        capturedAtEpochMs = System.currentTimeMillis() - 43_200_000L,
                        captureSource = "Live camera",
                        sealIntact = true,
                        notes = "Seal matched SEAL-ASH-7720 and all packs intact on arrival."
                    )
                ),
                SupplyOrder(
                    id = "ord-ors-105",
                    offerId = "ors",
                    medicine = "ORS Sachets 21 g",
                    quantity = 50,
                    expiry = "20 Dec 2026",
                    batchCode = "BATCH-ORS-2620",
                    manufacturerName = "Asha Healthworks",
                    ngoName = "Mysuru Relief Network",
                    courierPartner = "SwiftRoute Logistics",
                    stage = CustodyStage.DISPATCH_PROOF_PENDING,
                    integrityStatus = IntegrityStatus.PENDING_DISPATCH
                )
            )
        )
    }
}
