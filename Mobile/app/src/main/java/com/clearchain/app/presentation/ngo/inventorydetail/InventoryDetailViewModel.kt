package com.clearchain.app.presentation.ngo.inventorydetail

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clearchain.app.R
import com.clearchain.app.data.remote.api.ListingApi
import com.clearchain.app.data.remote.api.PickupRequestApi
import com.clearchain.app.data.remote.dto.toDomain
import com.clearchain.app.data.remote.signalr.SignalRService
import com.clearchain.app.di.ApplicationScope
import com.clearchain.app.domain.model.InventoryStatus
import com.clearchain.app.domain.repository.InventoryRepository
import com.clearchain.app.domain.usecase.inventory.DistributeItemUseCase
import com.clearchain.app.util.ApiErrorUtils
import com.clearchain.app.util.UiEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import retrofit2.HttpException

@HiltViewModel
class InventoryDetailViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val inventoryRepository: InventoryRepository,
    private val distributeItemUseCase: DistributeItemUseCase,
    private val pickupRequestApi: PickupRequestApi,
    private val listingApi: ListingApi,
    private val signalRService: SignalRService,
    @ApplicationScope private val applicationScope: CoroutineScope
) : ViewModel() {

    private val _state = MutableStateFlow(InventoryDetailState())
    val state: StateFlow<InventoryDetailState> = _state.asStateFlow()

    private val _uiEvent = Channel<UiEvent>()
    val uiEvent = _uiEvent.receiveAsFlow()

    /** Room this screen joined, so it can be left when the screen goes away. */
    private var joinedItemId: String? = null

    override fun onCleared() {
        joinedItemId?.let { itemId ->
            applicationScope.launch {
                signalRService.leaveInventoryItemRoom(itemId)
            }
        }
    }

    /**
     * Joins the item's room: the server broadcasts per-item changes to `item_{id}`, so without it
     * an item edited on another device would leave this screen showing stale values.
     */
    private fun observeSignalR(itemId: String) {
        if (joinedItemId == itemId) return

        viewModelScope.launch { signalRService.joinInventoryItemRoom(itemId) }
        joinedItemId = itemId

        viewModelScope.launch {
            signalRService.inventoryItemExpired.collect { data ->
                if (data.id == itemId) {
                    _state.update { it.copy(item = data.toDomain()) }
                }
            }
        }
    }

    fun loadItem(itemId: String) {
        observeSignalR(itemId)
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            inventoryRepository.getInventoryItemById(itemId).fold(
                onSuccess = { item ->
                    _state.update { it.copy(item = item, isLoading = false) }
                    item.pickupRequestId?.let { requestId ->
                        loadRelatedRequest(requestId)
                    }
                },
                onFailure = { e ->
                    // A scanned label from another NGO, or a link with a bad id, isn't this NGO's to open.
                    val notTheirs = (e as? HttpException)?.code()?.let { it in NOT_FOUND_CODES } == true
                    val msg = if (notTheirs) {
                        context.getString(R.string.error_item_not_in_inventory)
                    } else {
                        e.message ?: context.getString(R.string.error_load_item_failed)
                    }
                    _state.update { it.copy(error = msg, isLoading = false) }
                    _uiEvent.send(UiEvent.ShowSnackbar(msg))
                }
            )
        }
    }

    /** Marks the item distributed once; the screen asks first. A second call while one runs does nothing. */
    fun distribute() {
        val item = _state.value.item ?: return
        if (_state.value.isDistributing || item.status != InventoryStatus.ACTIVE) return
        _state.update { it.copy(isDistributing = true) }
        viewModelScope.launch {
            distributeItemUseCase(item.id).fold(
                onSuccess = { distributed ->
                    _state.update { it.copy(item = distributed, isDistributing = false) }
                    _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.snack_item_distributed)))
                },
                onFailure = { e ->
                    _state.update { it.copy(isDistributing = false) }
                    val fallback = context.getString(R.string.error_distribute_item_failed)
                    _uiEvent.send(UiEvent.ShowSnackbar(ApiErrorUtils.messageOr(e, fallback)))
                }
            )
        }
    }

    fun showQrSheet() = _state.update { it.copy(showQrSheet = true) }
    fun dismissQrSheet() = _state.update { it.copy(showQrSheet = false) }

    private fun loadRelatedRequest(requestId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoadingRequest = true) }
            try {
                val response = pickupRequestApi.getPickupRequestById(requestId)
                val request = response.data.toDomain()
                _state.update { it.copy(relatedRequest = request, isLoadingRequest = false) }
                loadMoreFromStore(request.groceryId, request.listingId)
            } catch (e: Exception) {
                _state.update { it.copy(isLoadingRequest = false) }
            }
        }
    }

    private fun loadMoreFromStore(groceryId: String, excludeListingId: String) {
        viewModelScope.launch {
            runCatching {
                listingApi.getAllListings(status = "open", groceryId = groceryId, pageSize = 6)
                    .data
                    .map { it.toDomain() }
                    .filterNot { it.id == excludeListingId }
            }.onSuccess { listings ->
                _state.update { it.copy(moreFromStore = listings) }
            }
        }
    }
}

/** HTTP codes that mean the item isn't this NGO's: not found, or an id the server can't read. */
private val NOT_FOUND_CODES = setOf(404, 400)
