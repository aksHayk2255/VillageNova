package com.villagenova.app.data.repository

import com.villagenova.app.data.model.BarterCoordinationMethod
import com.villagenova.app.data.model.BarterRequest
import com.villagenova.app.data.model.BarterRequestStatus
import com.villagenova.app.data.model.CashAdjustmentDirection
import com.villagenova.app.data.model.Product
import com.villagenova.app.data.remote.AcceptBarterRequestBody
import com.villagenova.app.data.remote.ApiErrorParser
import com.villagenova.app.data.remote.CancelBarterRequestBody
import com.villagenova.app.data.remote.CoordinateBarterRequestBody
import com.villagenova.app.data.remote.CounterOfferRequestBody
import com.villagenova.app.data.remote.CreateMyBarterProductBody
import com.villagenova.app.data.remote.FlagBarterRequestBody
import com.villagenova.app.data.remote.RejectBarterRequestBody
import com.villagenova.app.data.remote.RespondCounterOfferBody
import com.villagenova.app.data.remote.VillageNovaApiService
import com.villagenova.app.utils.isRemoteOrHostedImageRef
import java.io.File
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Repository contract for Phase 9 Barter Hub discovery and Goods Exchange requests.
 */
interface BarterRepository {
    suspend fun getBarterProducts(
        category: String? = null,
        location: String? = null,
        search: String? = null,
        sort: String = "recent",
        nearLocation: String? = null
    ): Result<List<Product>>

    suspend fun getMyOwnedProducts(): Result<List<Product>>

    suspend fun createMyBarterProduct(
        name: String,
        description: String,
        category: String,
        price: Double,
        quantity: Int,
        unit: String,
        location: String
    ): Result<Product>

    suspend fun createBarterRequest(
        requestedProductId: String,
        offeredProductId: String,
        requestedQuantity: Int,
        offeredQuantity: Int,
        message: String,
        offeredProductDescription: String,
        cashAdjustmentAmount: Double,
        cashAdjustmentDirection: CashAdjustmentDirection,
        localImagePaths: List<String> = emptyList()
    ): Result<BarterRequest>

    suspend fun getSentRequests(statusFilter: BarterRequestStatus? = null): Result<List<BarterRequest>>
    suspend fun getReceivedRequests(statusFilter: BarterRequestStatus? = null): Result<List<BarterRequest>>
    suspend fun getRequestById(requestId: String): Result<BarterRequest>
    suspend fun acceptRequest(requestId: String, note: String = ""): Result<BarterRequest>
    suspend fun rejectRequest(requestId: String, reason: String = ""): Result<BarterRequest>
    suspend fun cancelRequest(requestId: String, reason: String = ""): Result<BarterRequest>
    suspend fun sendCounterOffer(
        requestId: String,
        offeredQuantity: Int,
        requestedQuantity: Int,
        cashAdjustmentAmount: Double,
        cashAdjustmentDirection: CashAdjustmentDirection,
        message: String,
        expiresInDays: Int
    ): Result<BarterRequest>

    suspend fun respondToCounterOffer(
        requestId: String,
        accept: Boolean,
        note: String = ""
    ): Result<BarterRequest>

    suspend fun updateCoordination(
        requestId: String,
        method: BarterCoordinationMethod,
        pickupLocation: String,
        notes: String
    ): Result<BarterRequest>

    suspend fun confirmCompletion(requestId: String): Result<BarterRequest>
    suspend fun flagForReview(requestId: String, reason: String): Result<BarterRequest>
}

/**
 * Retrofit-backed [BarterRepository] communicating with backend barter endpoints.
 */
class RemoteBarterRepository(
    private val apiService: VillageNovaApiService
) : BarterRepository {

    override suspend fun getBarterProducts(
        category: String?,
        location: String?,
        search: String?,
        sort: String,
        nearLocation: String?
    ): Result<List<Product>> {
        return try {
            val response = apiService.getBarterProducts(
                category = category?.takeIf { it.isNotBlank() },
                location = location?.takeIf { it.isNotBlank() },
                search = search?.takeIf { it.isNotBlank() },
                sort = sort,
                nearLocation = nearLocation?.takeIf { it.isNotBlank() }
            )
            val data = response.data
            if (response.success && data != null) {
                Result.success(data.products.map { it.toProduct() })
            } else {
                Result.failure(IllegalStateException(response.message ?: "Unable to load barter products."))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiErrorParser.extractMessage(t, "Unable to load barter products."), t))
        }
    }

    override suspend fun getMyOwnedProducts(): Result<List<Product>> {
        return try {
            val response = apiService.getMyBarterProducts()
            val data = response.data
            if (response.success && data != null) {
                Result.success(data.products.map { it.toProduct() })
            } else {
                Result.failure(IllegalStateException(response.message ?: "Unable to load your items."))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiErrorParser.extractMessage(t, "Unable to load your items."), t))
        }
    }

    override suspend fun createMyBarterProduct(
        name: String,
        description: String,
        category: String,
        price: Double,
        quantity: Int,
        unit: String,
        location: String
    ): Result<Product> {
        return try {
            val response = apiService.createMyBarterProduct(
                CreateMyBarterProductBody(
                    name = name.trim(),
                    description = description.trim(),
                    category = category,
                    price = price,
                    quantity = quantity,
                    unit = unit,
                    location = location.trim()
                )
            )
            val prod = response.data?.product
            if (response.success && prod != null) {
                Result.success(prod.toProduct())
            } else {
                Result.failure(IllegalStateException(response.message ?: "Unable to add barter item."))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiErrorParser.extractMessage(t, "Unable to add barter item."), t))
        }
    }

    override suspend fun createBarterRequest(
        requestedProductId: String,
        offeredProductId: String,
        requestedQuantity: Int,
        offeredQuantity: Int,
        message: String,
        offeredProductDescription: String,
        cashAdjustmentAmount: Double,
        cashAdjustmentDirection: CashAdjustmentDirection,
        localImagePaths: List<String>
    ): Result<BarterRequest> {
        return try {
            val textMedia = "text/plain".toMediaType()
            val fields = buildMap<String, RequestBody> {
                put("requestedProductId", requestedProductId.toRequestBody(textMedia))
                put("offeredProductId", offeredProductId.toRequestBody(textMedia))
                put("requestedQuantity", requestedQuantity.toString().toRequestBody(textMedia))
                put("offeredQuantity", offeredQuantity.toString().toRequestBody(textMedia))
                put("message", message.trim().toRequestBody(textMedia))
                put("offeredProductDescription", offeredProductDescription.trim().toRequestBody(textMedia))
                put("cashAdjustmentAmount", cashAdjustmentAmount.toString().toRequestBody(textMedia))
                put("cashAdjustmentDirection", cashAdjustmentDirection.name.toRequestBody(textMedia))
            }

            val parts = localImagePaths
                .filterNot(::isRemoteOrHostedImageRef)
                .mapNotNull { path ->
                    val file = File(path)
                    if (!file.exists() || file.length() == 0L) return@mapNotNull null
                    val body = file.asRequestBody("image/jpeg".toMediaTypeOrNull())
                    MultipartBody.Part.createFormData("images", file.name, body)
                }

            val response = apiService.createBarterRequest(fields, parts)
            val dto = response.data?.request
            if (response.success && dto != null) {
                Result.success(dto.toDomain())
            } else {
                Result.failure(IllegalStateException(response.message ?: "Unable to submit barter request."))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiErrorParser.extractMessage(t, "Unable to submit barter request."), t))
        }
    }

    override suspend fun getSentRequests(statusFilter: BarterRequestStatus?): Result<List<BarterRequest>> {
        return try {
            val response = apiService.getSentBarterRequests(statusFilter?.name)
            val data = response.data
            if (response.success && data != null) {
                Result.success(data.requests.map { it.toDomain() })
            } else {
                Result.failure(IllegalStateException(response.message ?: "Unable to load sent requests."))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiErrorParser.extractMessage(t, "Unable to load sent requests."), t))
        }
    }

    override suspend fun getReceivedRequests(statusFilter: BarterRequestStatus?): Result<List<BarterRequest>> {
        return try {
            val response = apiService.getReceivedBarterRequests(statusFilter?.name)
            val data = response.data
            if (response.success && data != null) {
                Result.success(data.requests.map { it.toDomain() })
            } else {
                Result.failure(IllegalStateException(response.message ?: "Unable to load received requests."))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiErrorParser.extractMessage(t, "Unable to load received requests."), t))
        }
    }

    override suspend fun getRequestById(requestId: String): Result<BarterRequest> {
        return try {
            val response = apiService.getBarterRequestById(requestId)
            val dto = response.data?.request
            if (response.success && dto != null) {
                Result.success(dto.toDomain())
            } else {
                Result.failure(IllegalStateException(response.message ?: "Unable to load barter request."))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiErrorParser.extractMessage(t, "Unable to load barter request."), t))
        }
    }

    override suspend fun acceptRequest(requestId: String, note: String): Result<BarterRequest> {
        return try {
            val response = apiService.acceptBarterRequest(
                requestId,
                AcceptBarterRequestBody(confirmed = true, note = note)
            )
            val dto = response.data?.request
            if (response.success && dto != null) {
                Result.success(dto.toDomain())
            } else {
                Result.failure(IllegalStateException(response.message ?: "Unable to accept request."))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiErrorParser.extractMessage(t, "Unable to accept request."), t))
        }
    }

    override suspend fun rejectRequest(requestId: String, reason: String): Result<BarterRequest> {
        return try {
            val response = apiService.rejectBarterRequest(
                requestId,
                RejectBarterRequestBody(reason = reason)
            )
            val dto = response.data?.request
            if (response.success && dto != null) {
                Result.success(dto.toDomain())
            } else {
                Result.failure(IllegalStateException(response.message ?: "Unable to reject request."))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiErrorParser.extractMessage(t, "Unable to reject request."), t))
        }
    }

    override suspend fun cancelRequest(requestId: String, reason: String): Result<BarterRequest> {
        return try {
            val response = apiService.cancelBarterRequest(
                requestId,
                CancelBarterRequestBody(reason = reason)
            )
            val dto = response.data?.request
            if (response.success && dto != null) {
                Result.success(dto.toDomain())
            } else {
                Result.failure(IllegalStateException(response.message ?: "Unable to cancel request."))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiErrorParser.extractMessage(t, "Unable to cancel request."), t))
        }
    }

    override suspend fun sendCounterOffer(
        requestId: String,
        offeredQuantity: Int,
        requestedQuantity: Int,
        cashAdjustmentAmount: Double,
        cashAdjustmentDirection: CashAdjustmentDirection,
        message: String,
        expiresInDays: Int
    ): Result<BarterRequest> {
        return try {
            val response = apiService.sendBarterCounterOffer(
                requestId,
                CounterOfferRequestBody(
                    offeredQuantity = offeredQuantity,
                    requestedQuantity = requestedQuantity,
                    cashAdjustmentAmount = cashAdjustmentAmount,
                    cashAdjustmentDirection = cashAdjustmentDirection.name,
                    message = message.trim(),
                    expiresInDays = expiresInDays
                )
            )
            val dto = response.data?.request
            if (response.success && dto != null) {
                Result.success(dto.toDomain())
            } else {
                Result.failure(IllegalStateException(response.message ?: "Unable to send counter-offer."))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiErrorParser.extractMessage(t, "Unable to send counter-offer."), t))
        }
    }

    override suspend fun respondToCounterOffer(
        requestId: String,
        accept: Boolean,
        note: String
    ): Result<BarterRequest> {
        return try {
            val response = apiService.respondToBarterCounterOffer(
                requestId,
                RespondCounterOfferBody(
                    action = if (accept) "ACCEPT" else "REJECT",
                    confirmed = accept,
                    note = note
                )
            )
            val dto = response.data?.request
            if (response.success && dto != null) {
                Result.success(dto.toDomain())
            } else {
                Result.failure(IllegalStateException(response.message ?: "Unable to respond to counter-offer."))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiErrorParser.extractMessage(t, "Unable to respond to counter-offer."), t))
        }
    }

    override suspend fun updateCoordination(
        requestId: String,
        method: BarterCoordinationMethod,
        pickupLocation: String,
        notes: String
    ): Result<BarterRequest> {
        return try {
            val response = apiService.updateBarterCoordination(
                requestId,
                CoordinateBarterRequestBody(
                    method = method.name,
                    pickupLocation = pickupLocation.trim(),
                    notes = notes.trim()
                )
            )
            val dto = response.data?.request
            if (response.success && dto != null) {
                Result.success(dto.toDomain())
            } else {
                Result.failure(IllegalStateException(response.message ?: "Unable to update coordination."))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiErrorParser.extractMessage(t, "Unable to update coordination."), t))
        }
    }

    override suspend fun confirmCompletion(requestId: String): Result<BarterRequest> {
        return try {
            val response = apiService.completeBarterRequest(requestId)
            val dto = response.data?.request
            if (response.success && dto != null) {
                Result.success(dto.toDomain())
            } else {
                Result.failure(IllegalStateException(response.message ?: "Unable to confirm completion."))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiErrorParser.extractMessage(t, "Unable to confirm completion."), t))
        }
    }

    override suspend fun flagForReview(requestId: String, reason: String): Result<BarterRequest> {
        return try {
            val response = apiService.flagBarterRequest(
                requestId,
                FlagBarterRequestBody(reason = reason.trim())
            )
            val dto = response.data?.request
            if (response.success && dto != null) {
                Result.success(dto.toDomain())
            } else {
                Result.failure(IllegalStateException(response.message ?: "Unable to flag exchange."))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(ApiErrorParser.extractMessage(t, "Unable to flag exchange."), t))
        }
    }
}
