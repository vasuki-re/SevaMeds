package vasuki.sevameds.data

import kotlinx.coroutines.flow.StateFlow
import vasuki.sevameds.model.DispatchProofSubmission
import vasuki.sevameds.model.ManufacturerBatch
import vasuki.sevameds.model.MedicineOffer
import vasuki.sevameds.model.OrganisationAccount
import vasuki.sevameds.model.ReceiptProofSubmission
import vasuki.sevameds.model.SupplyOrder

interface SupplyRepository {
    val offers: StateFlow<List<MedicineOffer>>
    val batches: StateFlow<List<ManufacturerBatch>>
    val orders: StateFlow<List<SupplyOrder>>

    suspend fun requestOffer(offerId: String, ngoAccount: OrganisationAccount): Result<SupplyOrder>
    suspend fun submitBatch(
        medicine: String,
        strength: String,
        form: String,
        quantity: Int,
        expiry: String,
        account: OrganisationAccount
    ): Result<ManufacturerBatch>
    suspend fun submitDispatchProof(
        account: OrganisationAccount,
        submission: DispatchProofSubmission
    ): Result<SupplyOrder>
    suspend fun submitReceiptProof(
        account: OrganisationAccount,
        submission: ReceiptProofSubmission
    ): Result<SupplyOrder>
}
