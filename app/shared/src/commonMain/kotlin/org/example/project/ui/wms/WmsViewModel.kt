package org.example.project.ui.wms

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.random.Random
import org.example.project.data.ApiResult
import org.example.project.data.DemandRepository
import org.example.project.data.PurchaseOrderRepository
import org.example.project.data.SupplierRepository
import org.example.project.data.WmsRepository
import org.example.project.dto.ApiError
import org.example.project.dto.CreateDemandRequest
import org.example.project.dto.CreateNomenclatureBarcodeRequest
import org.example.project.dto.CreateNomenclatureRequest
import org.example.project.dto.CreateReceiptRequest
import org.example.project.dto.CreateSupplierClaimRequest
import org.example.project.dto.DemandLineInput
import org.example.project.dto.DemandPriority
import org.example.project.dto.DemandSourceType
import org.example.project.dto.ExpectedReceiptLineDto
import org.example.project.dto.LinkReceiptRequest
import org.example.project.dto.CreateReservationRequest
import org.example.project.dto.CreateStorageLocationRequest
import org.example.project.dto.CreateWarehouseRequest
import org.example.project.dto.NomenclatureDto
import org.example.project.dto.PostReceiptRequest
import org.example.project.dto.QuickReceiveOrderRequest
import org.example.project.dto.ReceiptDto
import org.example.project.dto.ReceiptLineInput
import org.example.project.dto.ReceiptSourceType
import org.example.project.dto.ReceiptStatus
import org.example.project.dto.ReleaseReservationRequest
import org.example.project.dto.ReservationDto
import org.example.project.dto.ReservationStatus
import org.example.project.dto.StockBalanceDto
import org.example.project.dto.StorageLocationDto
import org.example.project.dto.StorageLocationKind
import org.example.project.dto.StorageLocationPurpose
import org.example.project.dto.SupplierClaimType
import org.example.project.dto.CancelTransferRequest
import org.example.project.dto.CreateIssueOrderRequest
import org.example.project.dto.CreateReturnOrderRequest
import org.example.project.dto.CreateTransferRequest
import org.example.project.dto.InspectReturnLineRequest
import org.example.project.dto.IssueActionRequest
import org.example.project.dto.IssueLineInput
import org.example.project.dto.IssueOrderDto
import org.example.project.dto.IssuePickInput
import org.example.project.dto.IssueStatus
import org.example.project.dto.MarkTransferInTransitRequest
import org.example.project.dto.PickIssueRequest
import org.example.project.dto.ReceiveTransferRequest
import org.example.project.dto.RefuseIssueRequest
import org.example.project.dto.ReturnActionRequest
import org.example.project.dto.ReturnInspectionDecision
import org.example.project.dto.ReturnLineInput
import org.example.project.dto.ReturnOrderDto
import org.example.project.dto.ReturnStatus
import org.example.project.dto.ShipTransferRequest
import org.example.project.dto.TransferDto
import org.example.project.dto.TransferKind
import org.example.project.dto.TransferStatus
import org.example.project.dto.CancelWriteOffRequest
import org.example.project.dto.CreateWriteOffRequest
import org.example.project.dto.SetWriteOffLimitRequest
import org.example.project.dto.WriteOffActionRequest
import org.example.project.dto.WriteOffDto
import org.example.project.dto.WriteOffLineInput
import org.example.project.dto.WriteOffReasonType
import org.example.project.dto.WriteOffStatus
import org.example.project.dto.CancelInventoryRequest
import org.example.project.dto.CreateInventoryRequest
import org.example.project.dto.InventoryActionRequest
import org.example.project.dto.InventoryCountInput
import org.example.project.dto.InventoryDto
import org.example.project.dto.InventoryScopeType
import org.example.project.dto.InventoryStatus
import org.example.project.dto.SubmitInventoryCountsRequest
import org.example.project.dto.SuggestLocationDto
import org.example.project.dto.UpdateSerialCalibrationRequest

class WmsViewModel(
    private val repository: WmsRepository,
    private val currentUserId: Long,
    private val purchaseOrderRepository: PurchaseOrderRepository? = null,
    private val supplierRepository: SupplierRepository? = null,
    private val demandRepository: DemandRepository? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(WmsUiState())
    val uiState: StateFlow<WmsUiState> = _uiState.asStateFlow()

    init {
        loadWarehouses()
        loadNomenclature()
        loadReservations()
        loadStock()
    }

    /**
     * Refreshes ERP-owned data without putting the screen into its foreground
     * loading state.  Sync notifications can arrive while a user is editing a
     * dialog, so this deliberately never clears dialogs or forms and only
     * replaces data after each request has completed successfully.
     */
    private var syncVersion = 0L

    fun refreshFromSync() {
        val version = ++syncVersion
        refreshLogistics(version)
        viewModelScope.launch {
            val stateAtStart = _uiState.value
            val warehouses = repository.listWarehouses()
            val nomenclature = repository.listNomenclature()
            val stock = repository.getStock(
                stateAtStart.stockFilters.warehouseId,
                stateAtStart.stockFilters.nomenclatureId
            )
            val reservations = repository.listReservations(
                stateAtStart.reservationFilters.warehouseId,
                stateAtStart.reservationFilters.nomenclatureId,
                stateAtStart.reservationFilters.status
            )
            val receipts = repository.listReceipts(
                warehouseId = stateAtStart.receiptFilters.warehouseId,
                status = stateAtStart.receiptFilters.status
            )
            val expectedReceipts = repository.listExpectedReceipts()
            val movements = repository.listMovements(limit = 100)
            val lowStock = repository.listLowStock()
            val activeReceipt = if (documentCommandInFlight) null else {
                stateAtStart.currentReceipt?.let { repository.getReceipt(it.id) }
            }

            if (version != syncVersion) return@launch
            val current = _uiState.value
            _uiState.value = current.copy(
                warehouses = (warehouses as? ApiResult.Success)?.data ?: current.warehouses,
                nomenclature = (nomenclature as? ApiResult.Success)?.data ?: current.nomenclature,
                stock = if (current.stockFilters != stateAtStart.stockFilters) current.stock else (stock as? ApiResult.Success)?.data ?: current.stock,
                reservations = if (current.reservationFilters != stateAtStart.reservationFilters) current.reservations else (reservations as? ApiResult.Success)?.data ?: current.reservations,
                receipts = if (current.receiptFilters != stateAtStart.receiptFilters) current.receipts else (receipts as? ApiResult.Success)?.data ?: current.receipts,
                expectedReceipts = (expectedReceipts as? ApiResult.Success)?.data ?: current.expectedReceipts,
                expectedReceiptsLoaded = if (expectedReceipts is ApiResult.Success) true else current.expectedReceiptsLoaded,
                movements = (movements as? ApiResult.Success)?.data ?: current.movements,
                lowStock = (lowStock as? ApiResult.Success)?.data ?: current.lowStock,
                currentReceipt = if (current.currentReceipt?.id == stateAtStart.currentReceipt?.id && !documentCommandInFlight)
                    (activeReceipt as? ApiResult.Success)?.data ?: current.currentReceipt else current.currentReceipt,
                selectedNomenclature = current.selectedNomenclature?.let { selected ->
                    (nomenclature as? ApiResult.Success)?.data?.firstOrNull { it.id == selected.id } ?: selected
                },
                currentReservation = current.currentReservation?.let { selected ->
                    (reservations as? ApiResult.Success)?.data?.firstOrNull { it.id == selected.id } ?: selected
                }
            )
        }
    }

    private fun refreshLogistics(version: Long) {
        val state = _uiState.value
        viewModelScope.launch {
            when (state.selectedTab) {
                WmsTab.LOCATIONS -> {
                    val id = state.locationFilterWarehouseId ?: return@launch
                    val locations = repository.listLocations(id)
                    val current = _uiState.value
                    if (version == syncVersion && current.locationFilterWarehouseId == id && locations is ApiResult.Success) {
                        _uiState.value = current.copy(
                            locations = locations.data,
                            locationsByWarehouse = current.locationsByWarehouse + (id to locations.data)
                        )
                    }
                }
                WmsTab.TRANSFERS -> {
                    val rows = repository.listTransfers(null, null, state.transferStatusFilter)
                    val detail = state.selectedTransfer?.let { repository.getTransfer(it.id) }
                    val current = _uiState.value
                    if (version != syncVersion || current.transferStatusFilter != state.transferStatusFilter) return@launch
                    _uiState.value = current.copy(
                        transfers = (rows as? ApiResult.Success)?.data ?: current.transfers,
                        selectedTransfer = if (detail is ApiResult.Success && current.selectedTransfer?.id == detail.data.id &&
                            !documentCommandInFlight) detail.data else current.selectedTransfer
                    )
                }
                WmsTab.ISSUES -> {
                    val rows = repository.listIssues(null, state.issueStatusFilter)
                    val detail = state.selectedIssue?.let { repository.getIssue(it.id) }
                    val current = _uiState.value
                    if (version != syncVersion || current.issueStatusFilter != state.issueStatusFilter) return@launch
                    _uiState.value = current.copy(
                        issues = (rows as? ApiResult.Success)?.data ?: current.issues,
                        selectedIssue = if (detail is ApiResult.Success && current.selectedIssue?.id == detail.data.id &&
                            !documentCommandInFlight) detail.data else current.selectedIssue
                    )
                }
                WmsTab.RETURNS -> {
                    val rows = repository.listReturns(null, state.returnStatusFilter)
                    val detail = state.selectedReturn?.let { repository.getReturn(it.id) }
                    val current = _uiState.value
                    if (version != syncVersion || current.returnStatusFilter != state.returnStatusFilter) return@launch
                    _uiState.value = current.copy(
                        returns = (rows as? ApiResult.Success)?.data ?: current.returns,
                        selectedReturn = if (detail is ApiResult.Success && current.selectedReturn?.id == detail.data.id &&
                            !documentCommandInFlight) detail.data else current.selectedReturn
                    )
                }
                WmsTab.WRITE_OFFS -> {
                    val rows = repository.listWriteOffs(null, state.writeOffStatusFilter)
                    val detail = state.selectedWriteOff?.let { repository.getWriteOff(it.id) }
                    val current = _uiState.value
                    if (version != syncVersion || current.writeOffStatusFilter != state.writeOffStatusFilter) return@launch
                    _uiState.value = current.copy(
                        writeOffs = (rows as? ApiResult.Success)?.data ?: current.writeOffs,
                        selectedWriteOff = if (detail is ApiResult.Success && current.selectedWriteOff?.id == detail.data.id &&
                            !documentCommandInFlight) detail.data else current.selectedWriteOff
                    )
                }
                WmsTab.INVENTORIES -> {
                    val rows = repository.listInventories(null, state.inventoryStatusFilter)
                    val detail = state.selectedInventory?.let { repository.getInventory(it.id) }
                    val current = _uiState.value
                    if (version != syncVersion || current.inventoryStatusFilter != state.inventoryStatusFilter) return@launch
                    _uiState.value = current.copy(
                        inventories = (rows as? ApiResult.Success)?.data ?: current.inventories,
                        selectedInventory = if (detail is ApiResult.Success && current.selectedInventory?.id == detail.data.id &&
                            !documentCommandInFlight) detail.data else current.selectedInventory
                    )
                }
                else -> Unit
            }
        }
    }

    fun selectTab(tab: WmsTab) {
        _uiState.value = _uiState.value.copy(
            selectedTab = tab,
            operationError = null,
            successMessage = null,
            selectedNomenclature = null,
            currentReservation = null
        )
        when (tab) {
            WmsTab.WAREHOUSES -> loadWarehouses()
            WmsTab.LOCATIONS -> {
                val warehouseId = _uiState.value.locationFilterWarehouseId
                    ?: _uiState.value.warehouses.firstOrNull()?.id
                warehouseId?.let { loadLocations(it) }
            }
            WmsTab.NOMENCLATURE -> {
                loadNomenclature()
                // Остатки нужны колонке «Остаток» в списке номенклатуры.
                loadStock()
            }
            WmsTab.STOCK -> loadStock()
            WmsTab.RECEIPTS -> {
                loadReceipts()
                loadExpectedReceipts()
            }
            WmsTab.RESERVATIONS -> loadReservations()
            WmsTab.TRANSFERS -> loadTransfers()
            WmsTab.ISSUES -> loadIssues()
            WmsTab.RETURNS -> loadReturns()
            WmsTab.WRITE_OFFS -> loadWriteOffs()
            WmsTab.INVENTORIES -> loadInventories()
            WmsTab.MOVEMENTS -> loadMovementsAndLowStock()
        }
    }

    fun dismissError() {
        _uiState.value = _uiState.value.copy(operationError = null)
    }

    /** Идёт команда проведения/выдачи: повторный клик по кнопке игнорируется. */
    private var documentCommandInFlight = false

    fun showDialog(dialog: WmsDialog) {
        _uiState.value = _uiState.value.copy(activeDialog = dialog, operationError = null)
        if (dialog == WmsDialog.CreateLocation) {
            // Склад подставляется из фильтра страницы «Ячейки» (N-09).
            val form = _uiState.value.createLocationForm
            val filterWarehouse = _uiState.value.locationFilterWarehouseId
            if (filterWarehouse != null && form.warehouseId != filterWarehouse) {
                _uiState.value = _uiState.value.copy(
                    createLocationForm = form.copy(warehouseId = filterWarehouse, parentId = "")
                )
            }
        }
        // Формы выбирают документы-основания из списков, поэтому подгружаем их при открытии.
        when (dialog) {
            WmsDialog.CreateReturn -> if (_uiState.value.issues.isEmpty()) loadIssues()
            WmsDialog.CreateIssue -> if (_uiState.value.reservations.isEmpty()) loadReservations()
            else -> Unit
        }
    }

    fun dismissDialog() {
        _uiState.value = _uiState.value.copy(activeDialog = null, operationError = null)
    }

    /** В 1 клик создаёт рекламацию поставщику по проведённой приёмке с расхождениями. */
    fun createClaimFromReceipt(receipt: ReceiptDto) {
        val poRepo = purchaseOrderRepository ?: return
        val supRepo = supplierRepository ?: return
        val orderId = receipt.purchaseOrderId ?: return
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null, successMessage = null)
        viewModelScope.launch {
            when (val orderRes = poRepo.getOrder(orderId)) {
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = orderRes.error
                )
                is ApiResult.Success -> {
                    val order = orderRes.data
                    val discrepancyLines = receipt.lines.filter { line ->
                        val diff = kotlin.math.abs(
                            (line.expectedQuantity.toDoubleOrNull() ?: 0.0) -
                                (line.receivedQuantity.toDoubleOrNull() ?: 0.0)
                        )
                        (line.discrepancyKind != null && line.discrepancyKind?.name != "NONE") || diff > 0.0001
                    }
                    var totalAmount = 0.0
                    val descLines = discrepancyLines.map { line ->
                        val expected = line.expectedQuantity.toDoubleOrNull() ?: 0.0
                        val received = line.receivedQuantity.toDoubleOrNull() ?: 0.0
                        val diff = kotlin.math.abs(expected - received)
                        val orderLine = order.lines.firstOrNull { it.nomenclatureId == line.nomenclatureId }
                        val unitPrice = orderLine?.unitPrice?.toDoubleOrNull() ?: 0.0
                        totalAmount += diff * unitPrice
                        val nomLabel = line.nomenclatureCode?.takeIf { it.isNotBlank() }
                            ?: line.nomenclatureName?.takeIf { it.isNotBlank() }
                            ?: "№${line.nomenclatureId}"
                        "$nomLabel: ожидалось ${line.expectedQuantity}, принято ${line.receivedQuantity}"
                    }
                    val claimType = if (discrepancyLines.any { it.discrepancyKind?.name == "DAMAGE" || it.discrepancyKind?.name == "DEFECT" }) {
                        SupplierClaimType.DEFECT
                    } else {
                        SupplierClaimType.SHORTAGE
                    }
                    val roundedAmount = kotlin.math.round(totalAmount * 100.0) / 100.0
                    val description = buildString {
                        append("Приёмка ${receipt.number} по заказу ${order.number}")
                        if (descLines.isNotEmpty()) {
                            append(":\n")
                            append(descLines.joinToString("\n"))
                        }
                    }
                    when (val claimRes = supRepo.createClaim(
                        CreateSupplierClaimRequest(
                            supplierId = order.supplierId,
                            purchaseOrderId = order.id,
                            purchaseDeliveryId = receipt.purchaseDeliveryId,
                            receiptId = receipt.id,
                            claimType = claimType,
                            description = description,
                            claimAmount = roundedAmount.toString(),
                            currency = order.currency
                        )
                    )) {
                        is ApiResult.Success -> _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            successMessage = "Создана рекламация ${claimRes.data.number} поставщику ${order.supplierName}"
                        )
                        is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            operationError = claimRes.error
                        )
                    }
                }
            }
        }
    }

    fun loadWarehouses() {
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.listWarehouses()) {
                is ApiResult.Success -> _uiState.value = _uiState.value.copy(
                    warehouses = result.data,
                    isLoading = false,
                    operationError = null
                )
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    fun createWarehouse() {
        val form = _uiState.value.createWarehouseForm
        if (form.code.isBlank() || form.name.isBlank()) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Код и название склада обязательны")
            )
            return
        }
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.createWarehouse(
                CreateWarehouseRequest(
                    code = form.code.trim(),
                    name = form.name.trim(),
                    address = form.address.takeIf { it.isNotBlank() }?.trim()
                )
            )) {
                is ApiResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        createWarehouseForm = CreateWarehouseForm(),
                        activeDialog = null,
                        isLoading = false
                    )
                    loadWarehouses()
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    fun loadLocations(warehouseId: Long) {
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.listLocations(warehouseId)) {
                is ApiResult.Success -> {
                    val updatedMap = _uiState.value.locationsByWarehouse.toMutableMap()
                    updatedMap[warehouseId] = result.data
                    _uiState.value = _uiState.value.copy(
                        locations = result.data,
                        locationsByWarehouse = updatedMap,
                        locationFilterWarehouseId = warehouseId,
                        isLoading = false,
                        operationError = null
                    )
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }

    private val loadingWarehouseLocationIds = mutableSetOf<Long>()

    /** Подгружает ячейки склада в кэш (для карточек быстрой приёмки заказов). */
    fun ensureWarehouseLocationsLoaded(warehouseId: Long) {
        if (_uiState.value.locationsByWarehouse.containsKey(warehouseId)) return
        if (!loadingWarehouseLocationIds.add(warehouseId)) return
        viewModelScope.launch {
            try {
                when (val result = repository.listLocations(warehouseId)) {
                    is ApiResult.Success -> {
                        val updatedMap = _uiState.value.locationsByWarehouse.toMutableMap()
                        updatedMap[warehouseId] = result.data
                        _uiState.value = _uiState.value.copy(locationsByWarehouse = updatedMap)
                    }
                    is ApiResult.Error -> Unit
                }
            } finally {
                loadingWarehouseLocationIds.remove(warehouseId)
            }
        }
    }


    fun createLocation() {
        val form = _uiState.value.createLocationForm
        val warehouseId = form.warehouseId
        if (warehouseId == null || form.code.isBlank() || form.name.isBlank()) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Склад, код и название ячейки обязательны")
            )
            return
        }
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.createLocation(
                CreateStorageLocationRequest(
                    warehouseId = warehouseId,
                    parentId = form.parentId.toLongOrNull(),
                    code = form.code.trim(),
                    name = form.name.trim(),
                    kind = form.kind,
                    purpose = form.purpose,
                    capacity = form.capacity.takeIf { it.isNotBlank() }?.trim()
                )
            )) {
                is ApiResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        createLocationForm = CreateLocationForm(),
                        activeDialog = null,
                        isLoading = false
                    )
                    loadLocations(warehouseId)
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    fun loadNomenclature() {
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.listNomenclature()) {
                is ApiResult.Success -> _uiState.value = _uiState.value.copy(
                    nomenclature = result.data,
                    isLoading = false,
                    operationError = null
                )
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    fun createNomenclature() {
        val form = _uiState.value.createNomenclatureForm
        if (form.code.isBlank() || form.name.isBlank() || form.unit.isBlank()) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Код, название и единица измерения обязательны")
            )
            return
        }
        val barcodes = form.barcodes.filter { it.barcode.isNotBlank() }
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.createNomenclature(
                CreateNomenclatureRequest(
                    code = form.code.trim(),
                    name = form.name.trim(),
                    description = form.description.takeIf { it.isNotBlank() }?.trim(),
                    type = form.type,
                    unit = form.unit.trim(),
                    lotTracked = form.lotTracked,
                    serialTracked = form.serialTracked,
                    barcodes = barcodes
                )
            )) {
                is ApiResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        createNomenclatureForm = CreateNomenclatureForm(),
                        activeDialog = null,
                        isLoading = false
                    )
                    loadNomenclature()
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    fun archiveNomenclature(nomenclature: NomenclatureDto) {
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.archiveNomenclature(nomenclature.id)) {
                is ApiResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        selectedNomenclature = null
                    )
                    loadNomenclature()
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    /** Открывает карточку номенклатуры; данные карточка загружает сама (D-63). */
    fun selectNomenclature(nomenclature: NomenclatureDto?) {
        _uiState.value = _uiState.value.copy(
            selectedNomenclature = nomenclature,
            nomenclatureDetails = null,
            nomenclatureDetailsLoading = false,
            operationError = null
        )
    }

    /** Открывает карточку по id (из остатков и других вкладок раздела). */
    fun openNomenclature(id: Long) {
        _uiState.value.nomenclature.firstOrNull { it.id == id }?.let {
            selectNomenclature(it)
            return
        }
        // Позиция создана после загрузки списка (например, найдена глобальным поиском).
        viewModelScope.launch {
            when (val result = repository.listNomenclature()) {
                is ApiResult.Success -> {
                    _uiState.value = _uiState.value.copy(nomenclature = result.data)
                    result.data.firstOrNull { it.id == id }?.let { selectNomenclature(it) }
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(operationError = result.error)
            }
        }
    }

    fun updateNomenclatureSearch(value: String) {
        _uiState.value = _uiState.value.copy(nomenclatureSearch = value)
    }

    fun loadStock() {
        val filters = _uiState.value.stockFilters
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.getStock(filters.warehouseId, filters.nomenclatureId)) {
                is ApiResult.Success -> _uiState.value = _uiState.value.copy(
                    stock = result.data,
                    isLoading = false,
                    operationError = null
                )
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    fun createReceipt() {
        val form = _uiState.value.createReceiptForm
        val warehouseId = form.warehouseId
        if (warehouseId == null || form.lines.isEmpty()) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Выберите склад и добавьте хотя бы одну строку")
            )
            return
        }
        val validLines = form.lines.mapIndexed { index, line ->
            val nomId = line.nomenclatureId
            val locId = line.locationId
            val qty = line.expectedQuantity
            if (nomId == null || locId == null || qty.isBlank()) {
                _uiState.value = _uiState.value.copy(
                    operationError = ApiError("VALIDATION_ERROR", "В строке ${index + 1} не заполнены номенклатура, ячейка или ожидаемое количество")
                )
                return
            }
            if (_uiState.value.nomenclature.find { it.id == nomId }?.lotTracked == true && line.lotNumber.isBlank()) {
                _uiState.value = _uiState.value.copy(
                    operationError = ApiError("VALIDATION_ERROR", "В строке ${index + 1} укажите номер партии")
                )
                return
            }
            ReceiptLineInput(
                lineNo = line.lineNo,
                nomenclatureId = nomId,
                expectedQuantity = qty.trim(),
                receivedQuantity = line.receivedQuantity.takeIf { it.isNotBlank() }?.trim(),
                lotNumber = line.lotNumber.takeIf { it.isNotBlank() }?.trim(),
                locationId = locId,
                note = line.note.takeIf { it.isNotBlank() }?.trim(),
                purchaseOrderLineId = line.purchaseOrderLineId,
                discrepancyReason = line.discrepancyReason.takeIf { it.isNotBlank() }?.trim()
            )
        }
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.createReceipt(
                CreateReceiptRequest(
                    sourceType = form.sourceType,
                    sourceRef = form.sourceRef.takeIf { it.isNotBlank() }?.trim(),
                    sourceDocumentNo = form.sourceDocumentNo.takeIf { it.isNotBlank() }?.trim(),
                    sourceDocumentDate = form.sourceDocumentDate.takeIf { it.isNotBlank() }?.trim(),
                    purchaseOrderId = form.purchaseOrderId,
                    purchaseDeliveryId = form.purchaseDeliveryId,
                    warehouseId = warehouseId,
                    expectedAt = form.expectedAt.takeIf { it.isNotBlank() }?.trim(),
                    note = form.note.takeIf { it.isNotBlank() }?.trim(),
                    lines = validLines
                )
            )) {
                is ApiResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        createReceiptForm = CreateReceiptForm(),
                        currentReceipt = result.data,
                        activeDialog = null,
                        isLoading = false,
                        successMessage = "Приёмка ${result.data.number} создана"
                    )
                    loadReceipts()
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    fun openReceipt(id: Long) {
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.getReceipt(id)) {
                is ApiResult.Success -> _uiState.value = _uiState.value.copy(
                    currentReceipt = result.data,
                    isLoading = false,
                    operationError = null
                )
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    fun loadReceiptById() {
        val id = _uiState.value.loadReceiptId.toLongOrNull()
        if (id == null) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Введите числовой ID приёмки")
            )
            return
        }
        openReceipt(id)
    }

    fun selectReceipt(receipt: ReceiptDto) {
        _uiState.value = _uiState.value.copy(currentReceipt = receipt, operationError = null)
    }

    fun updateLoadReceiptId(value: String) {
        _uiState.value = _uiState.value.copy(loadReceiptId = value, operationError = null)
    }

    fun updateReceiptWarehouseFilter(warehouseId: Long?) {
        _uiState.value = _uiState.value.copy(
            receiptFilters = _uiState.value.receiptFilters.copy(warehouseId = warehouseId)
        )
        loadReceipts()
    }

    fun updateReceiptStatusFilter(status: ReceiptStatus?) {
        _uiState.value = _uiState.value.copy(
            receiptFilters = _uiState.value.receiptFilters.copy(status = status)
        )
        loadReceipts()
    }

    fun updateReceiptFilters(filters: ReceiptFilters) {
        _uiState.value = _uiState.value.copy(receiptFilters = filters)
        loadReceipts()
    }

    fun postReceipt() {
        val receipt = _uiState.value.currentReceipt ?: return
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.postReceipt(receipt.id, PostReceiptRequest(receipt.version))) {
                is ApiResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        currentReceipt = result.data,
                        isLoading = false,
                        operationError = null,
                        successMessage = "Приёмка ${result.data.number} проведена, остаток обновлён"
                    )
                    loadReceipts()
                    loadStock()
                    loadExpectedReceipts()
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    /** Склад вносит факт, ячейки и расхождения в поступление (в т. ч. по счёту от снабжения, D-61). */
    fun acceptReceiptLines(lines: List<org.example.project.dto.AcceptReceiptLineInput>) {
        val receipt = _uiState.value.currentReceipt ?: return
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.acceptReceiptLines(
                receipt.id,
                org.example.project.dto.AcceptReceiptLinesRequest(receipt.version, lines)
            )) {
                is ApiResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        currentReceipt = result.data,
                        isLoading = false,
                        successMessage = "Факт приёмки ${result.data.number} сохранён. Проверьте и проведите документ"
                    )
                    loadReceipts()
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }

    /** Сохраняет факт приёмки и сразу проводит документ в одной операции. */
    fun acceptAndPostReceipt(lines: List<org.example.project.dto.AcceptReceiptLineInput>) {
        val receipt = _uiState.value.currentReceipt ?: return
        if (documentCommandInFlight) return
        documentCommandInFlight = true
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            try {
                when (val acceptRes = repository.acceptReceiptLines(
                    receipt.id,
                    org.example.project.dto.AcceptReceiptLinesRequest(receipt.version, lines)
                )) {
                    is ApiResult.Success -> {
                        val updated = acceptRes.data
                        when (val postRes = repository.postReceipt(updated.id, PostReceiptRequest(updated.version))) {
                            is ApiResult.Success -> {
                                _uiState.value = _uiState.value.copy(
                                    currentReceipt = postRes.data,
                                    isLoading = false,
                                    operationError = null,
                                    successMessage = "Приёмка ${postRes.data.number} принята и проведена, остаток обновлён"
                                )
                                loadReceipts()
                                loadStock()
                                loadExpectedReceipts()
                            }
                            is ApiResult.Error -> {
                                _uiState.value = _uiState.value.copy(
                                    currentReceipt = updated,
                                    isLoading = false,
                                    operationError = postRes.error
                                )
                                loadReceipts()
                            }
                        }
                    }
                    is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        operationError = acceptRes.error
                    )
                }
            } finally {
                documentCommandInFlight = false
            }
        }
    }

    fun clearCurrentReceipt() {
        _uiState.value = _uiState.value.copy(currentReceipt = null)
    }

    fun dismissSuccess() {
        _uiState.value = _uiState.value.copy(successMessage = null)
    }

    /** Список приёмок: сервер фильтрует по складу и статусу. */
    fun loadReceipts() {
        val filters = _uiState.value.receiptFilters
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.listReceipts(warehouseId = filters.warehouseId, status = filters.status)) {
                is ApiResult.Success -> _uiState.value = _uiState.value.copy(
                    receipts = result.data,
                    isLoading = false,
                    operationError = null
                )
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    /** Ожидаемые к приёмке позиции: «заказано / поставлено / принято / осталось». */
    fun loadExpectedReceipts(purchaseOrderId: Long? = null) {
        _uiState.value = _uiState.value.copy(expectedReceiptsLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.listExpectedReceipts(purchaseOrderId)) {
                is ApiResult.Success -> _uiState.value = _uiState.value.copy(
                    expectedReceipts = result.data,
                    expectedReceiptsLoaded = true,
                    expectedReceiptsLoading = false
                )
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    expectedReceiptsLoading = false,
                    operationError = result.error
                )
            }
        }
    }

    fun hideExpectedReceipts() {
        _uiState.value = _uiState.value.copy(expectedReceipts = emptyList(), expectedReceiptsLoaded = false)
    }

    /** Приёмка оплаченного/отправленного заказа на склад в 1 клик (D-64). */
    fun quickReceiveOrder(orderId: Long, warehouseId: Long, locationId: Long) {
        if (documentCommandInFlight) return
        documentCommandInFlight = true
        _uiState.value = _uiState.value.copy(
            quickReceivingOrderId = orderId,
            operationError = null,
            successMessage = null
        )
        viewModelScope.launch {
            try {
                when (val result = repository.quickReceiveOrder(
                    QuickReceiveOrderRequest(
                        orderId = orderId,
                        warehouseId = warehouseId,
                        locationId = locationId
                    )
                )) {
                    is ApiResult.Success -> {
                        _uiState.value = _uiState.value.copy(
                            quickReceivingOrderId = null,
                            operationError = null,
                            successMessage = "Приёмка проведена, остатки обновлены, снабжение и ведущий уведомлены"
                        )
                        loadExpectedReceipts()
                        loadReceipts()
                        loadStock()
                    }
                    is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                        quickReceivingOrderId = null,
                        operationError = result.error
                    )
                }
            } finally {
                documentCommandInFlight = false
            }
        }
    }

    /** Открывает стандартный диалог приёмки с предзаполненным заказом (частичная приёмка / с расхождением). */
    fun openCreateReceiptForOrder(
        orderId: Long,
        orderNumber: String,
        lines: List<ExpectedReceiptLineDto>,
        warehouseId: Long?,
        locationId: Long?
    ) {
        val cachedLocations = warehouseId?.let { _uiState.value.locationsByWarehouse[it] }.orEmpty()
        val effectiveLocationId = locationId ?: defaultQuickReceiveLocationId(cachedLocations)
        val lineForms = lines
            .filter { (it.notAcceptedQuantity.replace(',', '.').toDoubleOrNull() ?: 0.0) > 0.0 }
            .mapIndexed { index, line ->
                CreateReceiptLineForm(
                    lineNo = index + 1,
                    nomenclatureId = line.nomenclatureId,
                    expectedQuantity = plainQuantity(line.notAcceptedQuantity),
                    receivedQuantity = "",
                    locationId = effectiveLocationId,
                    purchaseOrderLineId = line.orderLineId
                )
            }
        _uiState.value = _uiState.value.copy(
            createReceiptForm = CreateReceiptForm(
                sourceType = ReceiptSourceType.PURCHASE_ORDER,
                sourceDocumentNo = orderNumber,
                purchaseOrderId = orderId,
                warehouseId = warehouseId,
                lines = lineForms
            ),
            receiptLocations = cachedLocations,
            activeDialog = WmsDialog.CreateReceipt,
            operationError = null
        )
        warehouseId?.let { loadReceiptLocations(it) }
    }

    fun updateReceiptLinkOrderId(value: String) {
        _uiState.value = _uiState.value.copy(receiptLinkOrderId = value)
    }

    fun updateReceiptLinkDocumentNo(value: String) {
        _uiState.value = _uiState.value.copy(receiptLinkDocumentNo = value)
    }

    fun updateReceiptLinkReason(value: String) {
        _uiState.value = _uiState.value.copy(receiptLinkReason = value)
    }

    /**
     * Поздняя связь проведённой приёмки с заказом или накладной.
     * Остаток не пересоздаётся — меняется только учётная связь.
     */
    fun linkReceipt() {
        val receipt = _uiState.value.currentReceipt ?: return
        val orderId = _uiState.value.receiptLinkOrderId.trim().toLongOrNull()
        val documentNo = _uiState.value.receiptLinkDocumentNo.trim().takeIf { it.isNotEmpty() }
        val reason = _uiState.value.receiptLinkReason.trim()
        if (orderId == null && documentNo == null) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Укажите заказ или номер накладной")
            )
            return
        }
        if (reason.length < 5) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Обоснование связи должно быть содержательным")
            )
            return
        }
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.linkReceipt(
                receipt.id,
                LinkReceiptRequest(
                    purchaseOrderId = orderId,
                    purchaseDeliveryId = null,
                    sourceDocumentNo = documentNo,
                    reason = reason,
                    version = receipt.version
                )
            )) {
                is ApiResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        currentReceipt = result.data,
                        isLoading = false,
                        successMessage = "Приёмка связана с документами",
                        receiptLinkOrderId = "",
                        receiptLinkDocumentNo = "",
                        receiptLinkReason = ""
                    )
                    loadReceipts()
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    fun createReservation() {
        val form = _uiState.value.createReservationForm
        val warehouseId = form.warehouseId
        val nomenclatureId = form.nomenclatureId
        val locationId = form.locationId
        if (warehouseId == null || nomenclatureId == null || locationId == null || form.quantity.isBlank()) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Склад, номенклатура, ячейка и количество обязательны")
            )
            return
        }
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.createReservation(
                CreateReservationRequest(
                    reasonType = form.reasonType,
                    projectId = form.projectId.toLongOrNull(),
                    taskId = form.taskId.toLongOrNull(),
                    reasonNote = form.reasonNote.takeIf { it.isNotBlank() },
                    nomenclatureId = nomenclatureId,
                    warehouseId = warehouseId,
                    locationId = locationId,
                    lotId = form.lotId.toLongOrNull(),
                    serialId = form.serialId.toLongOrNull(),
                    quantity = form.quantity.trim(),
                    ownerId = currentUserId,
                    expiresAt = form.expiresAt.takeIf { it.isNotBlank() }
                )
            )) {
                is ApiResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        createReservationForm = CreateReservationForm(),
                        activeDialog = null,
                        isLoading = false
                    )
                    loadReservations()
                    loadStock()
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    fun loadReservations() {
        val filters = _uiState.value.reservationFilters
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.listReservations(filters.warehouseId, filters.nomenclatureId, filters.status)) {
                is ApiResult.Success -> _uiState.value = _uiState.value.copy(
                    reservations = result.data,
                    isLoading = false,
                    operationError = null
                )
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    fun selectReservation(reservation: ReservationDto?) {
        _uiState.value = _uiState.value.copy(currentReservation = reservation, operationError = null)
    }

    fun releaseReservation() {
        val reservation = _uiState.value.currentReservation ?: return
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.releaseReservation(
                reservation.id,
                ReleaseReservationRequest(reservation.version, _uiState.value.releaseReason.takeIf { it.isNotBlank() })
            )) {
                is ApiResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        currentReservation = result.data,
                        releaseReason = "",
                        isLoading = false
                    )
                    loadReservations()
                    loadStock()
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    fun clearCurrentReservation() {
        _uiState.value = _uiState.value.copy(currentReservation = null, releaseReason = "")
    }

    // ---------------- Перемещения (§8.6) ----------------

    fun loadTransfers() {
        val status = _uiState.value.transferStatusFilter
        _uiState.value = _uiState.value.copy(transfersLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.listTransfers(null, null, status)) {
                is ApiResult.Success -> _uiState.value = _uiState.value.copy(
                    transfers = result.data,
                    transfersLoading = false,
                    operationError = null
                )
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    transfersLoading = false,
                    operationError = result.error
                )
            }
        }
    }

    fun updateTransferStatusFilter(status: TransferStatus?) {
        _uiState.value = _uiState.value.copy(transferStatusFilter = status)
        loadTransfers()
    }

    fun selectTransfer(transfer: TransferDto?) {
        _uiState.value = _uiState.value.copy(
            selectedTransfer = transfer,
            transferReceiveQuantity = transfer?.quantity ?: "",
            operationError = null
        )
    }

    fun updateTransferReceiveQuantity(value: String) {
        _uiState.value = _uiState.value.copy(transferReceiveQuantity = value)
    }

    fun updateCreateTransferForm(form: CreateTransferForm) {
        _uiState.value = _uiState.value.copy(createTransferForm = form)
    }

    fun onTransferFromWarehouseChanged(warehouseId: Long?) {
        _uiState.value = _uiState.value.copy(
            createTransferForm = _uiState.value.createTransferForm.copy(
                fromWarehouseId = warehouseId,
                fromLocationId = null
            ),
            transferLocationsFrom = emptyList()
        )
        warehouseId?.let { id ->
            viewModelScope.launch {
                when (val result = repository.listLocations(id)) {
                    is ApiResult.Success -> _uiState.value = _uiState.value.copy(transferLocationsFrom = result.data)
                    is ApiResult.Error -> _uiState.value = _uiState.value.copy(operationError = result.error)
                }
            }
        }
    }

    fun onTransferToWarehouseChanged(warehouseId: Long?) {
        _uiState.value = _uiState.value.copy(
            createTransferForm = _uiState.value.createTransferForm.copy(
                toWarehouseId = warehouseId,
                toLocationId = null
            ),
            transferLocationsTo = emptyList()
        )
        warehouseId?.let { id ->
            viewModelScope.launch {
                when (val result = repository.listLocations(id)) {
                    is ApiResult.Success -> _uiState.value = _uiState.value.copy(transferLocationsTo = result.data)
                    is ApiResult.Error -> _uiState.value = _uiState.value.copy(operationError = result.error)
                }
            }
        }
    }

    fun createTransfer() {
        val form = _uiState.value.createTransferForm
        val fromWarehouseId = form.fromWarehouseId
        val fromLocationId = form.fromLocationId
        val toWarehouseId = form.toWarehouseId
        val toLocationId = form.toLocationId
        val nomenclatureId = form.nomenclatureId
        if (fromWarehouseId == null || fromLocationId == null || toWarehouseId == null ||
            toLocationId == null || nomenclatureId == null || form.quantity.isBlank()
        ) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError(
                    "VALIDATION_ERROR",
                    "Заполните склады, ячейки, номенклатуру и количество"
                )
            )
            return
        }
        if (fromWarehouseId == toWarehouseId && fromLocationId == toLocationId) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Ячейка-источник и ячейка-получатель совпадают")
            )
            return
        }
        val kind = if (fromWarehouseId == toWarehouseId) TransferKind.INTERNAL else TransferKind.INTER_WAREHOUSE
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.createTransfer(
                CreateTransferRequest(
                    kind = kind,
                    fromWarehouseId = fromWarehouseId,
                    fromLocationId = fromLocationId,
                    toWarehouseId = toWarehouseId,
                    toLocationId = toLocationId,
                    nomenclatureId = nomenclatureId,
                    lotId = form.lotId.toLongOrNull(),
                    serialId = form.serialId.toLongOrNull(),
                    quantity = form.quantity.trim(),
                    note = form.note.takeIf { it.isNotBlank() }?.trim(),
                    idempotencyKey = newIdempotencyKey()
                )
            )) {
                is ApiResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        createTransferForm = CreateTransferForm(),
                        activeDialog = null,
                        isLoading = false
                    )
                    loadTransfers()
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    fun shipTransfer() = transferCommand { id, version ->
        repository.shipTransfer(id, ShipTransferRequest(version, newIdempotencyKey()))
    }

    fun markTransferInTransit() = transferCommand { id, version ->
        repository.markTransferInTransit(id, MarkTransferInTransitRequest(version, newIdempotencyKey()))
    }

    fun receiveTransfer() {
        val transfer = _uiState.value.selectedTransfer ?: return
        val quantity = _uiState.value.transferReceiveQuantity.trim()
        if (quantity.isBlank()) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Укажите принятое количество")
            )
            return
        }
        transferCommand { id, version ->
            repository.receiveTransfer(
                id,
                ReceiveTransferRequest(
                    version = version,
                    receivedQuantity = quantity,
                    note = null,
                    idempotencyKey = newIdempotencyKey()
                )
            )
        }
    }

    fun cancelTransfer() {
        if (_uiState.value.transferCancelReason.isBlank()) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Укажите причину отмены")
            )
            return
        }
        val reason = _uiState.value.transferCancelReason.trim()
        transferCommand { id, version ->
            repository.cancelTransfer(id, CancelTransferRequest(version, reason, newIdempotencyKey()))
        }
    }

    fun updateTransferCancelReason(value: String) {
        _uiState.value = _uiState.value.copy(transferCancelReason = value)
    }

    private fun transferCommand(
        action: suspend (Long, Long) -> ApiResult<TransferDto>
    ) {
        val transfer = _uiState.value.selectedTransfer ?: return
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = action(transfer.id, transfer.version)) {
                is ApiResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        selectedTransfer = result.data,
                        transferReceiveQuantity = result.data.quantity,
                        transferCancelReason = "",
                        isLoading = false
                    )
                    loadTransfers()
                    loadStock()
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    // ---------------- Выдача (§8.8) ----------------

    fun loadIssues() {
        val status = _uiState.value.issueStatusFilter
        _uiState.value = _uiState.value.copy(issuesLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.listIssues(null, status)) {
                is ApiResult.Success -> _uiState.value = _uiState.value.copy(
                    issues = result.data,
                    issuesLoading = false,
                    operationError = null
                )
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    issuesLoading = false,
                    operationError = result.error
                )
            }
        }
    }

    fun updateIssueStatusFilter(status: IssueStatus?) {
        _uiState.value = _uiState.value.copy(issueStatusFilter = status)
        loadIssues()
    }

    fun selectIssue(issue: IssueOrderDto?) {
        _uiState.value = _uiState.value.copy(
            selectedIssue = issue,
            issuePickForms = emptyMap(),
            issueRefusalReason = "",
            operationError = null
        )
        // Ячейки нужны для формы отбора по строкам выбранного заказа.
        issue?.let { order ->
            viewModelScope.launch {
                when (val result = repository.listLocations(order.warehouseId)) {
                    is ApiResult.Success -> {
                        val activeLocations = result.data.filter { it.active && it.code != TRANSIT_LOCATION_CODE }
                        _uiState.value = _uiState.value.copy(issueLocations = result.data)
                        _uiState.value.selectedIssue?.let { current ->
                            if (current.id == order.id) applyDefaultIssuePickLocations(current, activeLocations)
                        }
                    }
                    is ApiResult.Error -> { }
                }
            }
            // Список выдач приходит без строк: карточке нужен полный документ.
            viewModelScope.launch {
                when (val result = repository.getIssue(order.id)) {
                    is ApiResult.Success -> if (_uiState.value.selectedIssue?.id == order.id) {
                        _uiState.value = _uiState.value.copy(selectedIssue = result.data)
                        val activeLocations = _uiState.value.issueLocations.filter { it.active && it.code != TRANSIT_LOCATION_CODE }
                        if (activeLocations.isNotEmpty()) {
                            applyDefaultIssuePickLocations(result.data, activeLocations)
                        }
                    }
                    is ApiResult.Error -> _uiState.value = _uiState.value.copy(operationError = result.error)
                }
            }
        }
    }

    /** Подставляет ячейку отбора по умолчанию: с наибольшим доступным остатком или единственную на складе. */
    private fun applyDefaultIssuePickLocations(
        issue: IssueOrderDto,
        activeLocations: List<org.example.project.dto.StorageLocationDto>
    ) {
        if (issue.status != IssueStatus.DRAFT || activeLocations.isEmpty()) return
        val stockOnWarehouse = _uiState.value.stock.filter { it.warehouseId == issue.warehouseId }
        val forms = _uiState.value.issuePickForms.toMutableMap()
        var changed = false
        issue.lines.forEach { line ->
            val remaining = (line.requestedQuantity.toDoubleOrNull() ?: 0.0) -
                line.picks.sumOf { it.quantity.toDoubleOrNull() ?: 0.0 }
            if (remaining <= 0.0) return@forEach
            val existing = forms[line.id]
            if (existing?.locationId != null) return@forEach
            val bestStockLocId = stockOnWarehouse
                .filter {
                    val avail = (it.physicalQty.toDoubleOrNull() ?: 0.0) - (it.reservedQty.toDoubleOrNull() ?: 0.0)
                    it.nomenclatureId == line.nomenclatureId && avail > 0.0
                }
                .maxByOrNull { (it.physicalQty.toDoubleOrNull() ?: 0.0) - (it.reservedQty.toDoubleOrNull() ?: 0.0) }
                ?.locationId
                ?.takeIf { id -> activeLocations.any { loc -> loc.id == id } }
            val fallbackLocId = bestStockLocId ?: activeLocations.singleOrNull()?.id
            if (fallbackLocId != null) {
                val qtyStr = existing?.quantity?.takeIf { it.isNotBlank() }
                    ?: if (remaining % 1.0 == 0.0) remaining.toLong().toString() else remaining.toString()
                forms[line.id] = (existing ?: IssuePickForm()).copy(locationId = fallbackLocId, quantity = qtyStr)
                changed = true
            }
        }
        if (changed) {
            _uiState.value = _uiState.value.copy(issuePickForms = forms)
        }
    }

    fun updateCreateIssueForm(form: CreateIssueForm) {
        _uiState.value = _uiState.value.copy(createIssueForm = form)
    }

    fun onIssueWarehouseChanged(warehouseId: Long?) {
        _uiState.value = _uiState.value.copy(
            createIssueForm = _uiState.value.createIssueForm.copy(warehouseId = warehouseId),
            issueLocations = emptyList()
        )
        warehouseId?.let { id ->
            viewModelScope.launch {
                when (val result = repository.listLocations(id)) {
                    is ApiResult.Success -> _uiState.value = _uiState.value.copy(issueLocations = result.data)
                    is ApiResult.Error -> { }
                }
            }
        }
    }

    fun addIssueLine() {
        val form = _uiState.value.createIssueForm
        val nextLineNo = (form.lines.maxOfOrNull { it.lineNo } ?: 0) + 1
        _uiState.value = _uiState.value.copy(
            createIssueForm = form.copy(lines = form.lines + CreateIssueLineForm(lineNo = nextLineNo))
        )
    }

    fun updateIssueLine(index: Int, line: CreateIssueLineForm) {
        val form = _uiState.value.createIssueForm
        if (index !in form.lines.indices) return
        val lines = form.lines.toMutableList()
        lines[index] = line
        _uiState.value = _uiState.value.copy(createIssueForm = form.copy(lines = lines))
    }

    fun removeIssueLine(index: Int) {
        val form = _uiState.value.createIssueForm
        if (index !in form.lines.indices) return
        val lines = form.lines.toMutableList()
        lines.removeAt(index)
        _uiState.value = _uiState.value.copy(createIssueForm = form.copy(lines = lines))
    }

    fun createIssue() {
        val form = _uiState.value.createIssueForm
        val warehouseId = form.warehouseId
        val lines = form.lines.mapNotNull { line ->
            val nomenclatureId = line.nomenclatureId ?: return@mapNotNull null
            if (line.quantity.isBlank()) return@mapNotNull null
            IssueLineInput(
                lineNo = line.lineNo,
                nomenclatureId = nomenclatureId,
                requestedQuantity = line.quantity.trim(),
                reservationId = line.reservationId.toLongOrNull(),
                note = line.note.takeIf { it.isNotBlank() }?.trim()
            )
        }
        if (warehouseId == null || lines.isEmpty()) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError(
                    "VALIDATION_ERROR",
                    "Выберите склад и добавьте хотя бы одну строку с количеством"
                )
            )
            return
        }
        if (form.reasonType == org.example.project.dto.ReservationReasonType.PROJECT &&
            form.projectId.isBlank() && form.taskId.isBlank()
        ) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Для основания «Проект» укажите проект или задачу")
            )
            return
        }
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.createIssue(
                CreateIssueOrderRequest(
                    warehouseId = warehouseId,
                    reasonType = form.reasonType,
                    projectId = form.projectId.toLongOrNull(),
                    taskId = form.taskId.toLongOrNull(),
                    reasonNote = form.reasonNote.takeIf { it.isNotBlank() }?.trim(),
                    recipientId = form.recipientId.toLongOrNull() ?: currentUserId,
                    note = form.note.takeIf { it.isNotBlank() }?.trim(),
                    lines = lines,
                    idempotencyKey = newIdempotencyKey()
                )
            )) {
                is ApiResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        createIssueForm = CreateIssueForm(),
                        activeDialog = null,
                        isLoading = false
                    )
                    loadIssues()
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    fun updateIssuePickForm(lineId: Long, form: IssuePickForm) {
        val forms = _uiState.value.issuePickForms.toMutableMap()
        forms[lineId] = form
        _uiState.value = _uiState.value.copy(issuePickForms = forms)
    }

    fun pickIssueLine(lineId: Long) {
        val issue = _uiState.value.selectedIssue ?: return
        val form = _uiState.value.issuePickForms[lineId] ?: IssuePickForm()
        val locationId = form.locationId
        if (locationId == null || form.quantity.isBlank()) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Для отбора укажите ячейку и количество")
            )
            return
        }
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.pickIssue(
                issue.id,
                PickIssueRequest(
                    version = issue.version,
                    picks = listOf(
                        IssuePickInput(
                            lineId = lineId,
                            locationId = locationId,
                            lotId = form.lotId.toLongOrNull(),
                            serialId = form.serialId.toLongOrNull(),
                            quantity = form.quantity.trim()
                        )
                    ),
                    idempotencyKey = newIdempotencyKey()
                )
            )) {
                is ApiResult.Success -> {
                    val picks = _uiState.value.issuePickForms.toMutableMap()
                    picks.remove(lineId)
                    _uiState.value = _uiState.value.copy(
                        selectedIssue = result.data,
                        issuePickForms = picks,
                        isLoading = false
                    )
                    loadIssues()
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    fun issueSelectedOrder() {
        val issue = _uiState.value.selectedIssue ?: return
        if (documentCommandInFlight) return
        val pickForms = _uiState.value.issuePickForms
        val pendingPicks = issue.lines.mapNotNull { line ->
            val remaining = (line.requestedQuantity.toDoubleOrNull() ?: 0.0) -
                line.picks.sumOf { it.quantity.toDoubleOrNull() ?: 0.0 }
            if (remaining <= 0.0) return@mapNotNull null
            val form = pickForms[line.id] ?: return@mapNotNull null
            val locationId = form.locationId ?: return@mapNotNull null
            val qty = form.quantity.trim().ifBlank {
                if (remaining % 1.0 == 0.0) remaining.toLong().toString() else remaining.toString()
            }
            IssuePickInput(
                lineId = line.id,
                locationId = locationId,
                lotId = form.lotId.toLongOrNull(),
                serialId = form.serialId.toLongOrNull(),
                quantity = qty
            )
        }
        documentCommandInFlight = true
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            try {
                var currentIssue = issue
                if (pendingPicks.isNotEmpty()) {
                    when (val pickRes = repository.pickIssue(
                        issue.id,
                        PickIssueRequest(
                            version = issue.version,
                            picks = pendingPicks,
                            idempotencyKey = newIdempotencyKey()
                        )
                    )) {
                        is ApiResult.Success -> currentIssue = pickRes.data
                        is ApiResult.Error -> {
                            _uiState.value = _uiState.value.copy(isLoading = false, operationError = pickRes.error)
                            return@launch
                        }
                    }
                }
                when (val result = repository.issueOrder(
                    currentIssue.id,
                    IssueActionRequest(currentIssue.version, newIdempotencyKey())
                )) {
                    is ApiResult.Success -> {
                        _uiState.value = _uiState.value.copy(
                            selectedIssue = result.data,
                            issuePickForms = emptyMap(),
                            isLoading = false
                        )
                        loadIssues()
                        loadStock()
                    }
                    is ApiResult.Error -> {
                        _uiState.value = _uiState.value.copy(
                            selectedIssue = currentIssue,
                            isLoading = false,
                            operationError = result.error
                        )
                        loadIssues()
                    }
                }
            } finally {
                documentCommandInFlight = false
            }
        }
    }

    fun confirmSelectedIssue() = issueCommand { id, version ->
        repository.confirmIssue(id, IssueActionRequest(version, newIdempotencyKey()))
    }

    fun cancelSelectedIssue() = issueCommand { id, version ->
        repository.cancelIssue(id, IssueActionRequest(version, newIdempotencyKey()))
    }

    fun updateIssueRefusalReason(value: String) {
        _uiState.value = _uiState.value.copy(issueRefusalReason = value)
    }

    fun refuseSelectedIssue() {
        val issue = _uiState.value.selectedIssue ?: return
        val reason = _uiState.value.issueRefusalReason.trim()
        if (reason.isBlank()) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Укажите причину отказа")
            )
            return
        }
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.refuseIssue(
                issue.id,
                RefuseIssueRequest(issue.version, reason, newIdempotencyKey())
            )) {
                is ApiResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        selectedIssue = result.data,
                        issueRefusalReason = "",
                        isLoading = false
                    )
                    loadIssues()
                    loadStock()
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    private fun issueCommand(
        action: suspend (Long, Long) -> ApiResult<IssueOrderDto>
    ) {
        val issue = _uiState.value.selectedIssue ?: return
        // Двойной клик не должен отправить команду дважды: второй запрос со старой версией даёт ложную ошибку.
        if (documentCommandInFlight) return
        documentCommandInFlight = true
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            try {
                when (val result = action(issue.id, issue.version)) {
                    is ApiResult.Success -> {
                        _uiState.value = _uiState.value.copy(selectedIssue = result.data, isLoading = false)
                        loadIssues()
                        loadStock()
                    }
                    is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        operationError = result.error
                    )
                }
            } finally {
                documentCommandInFlight = false
            }
        }
    }

    // ---------------- Возвраты (§8.9) ----------------

    fun loadReturns() {
        val status = _uiState.value.returnStatusFilter
        _uiState.value = _uiState.value.copy(returnsLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.listReturns(null, status)) {
                is ApiResult.Success -> _uiState.value = _uiState.value.copy(
                    returns = result.data,
                    returnsLoading = false,
                    operationError = null
                )
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    returnsLoading = false,
                    operationError = result.error
                )
            }
        }
    }

    fun updateReturnStatusFilter(status: ReturnStatus?) {
        _uiState.value = _uiState.value.copy(returnStatusFilter = status)
        loadReturns()
    }

    fun selectReturn(order: ReturnOrderDto?) {
        _uiState.value = _uiState.value.copy(
            selectedReturn = order,
            returnInspectForms = emptyMap(),
            operationError = null
        )
        // Ячейки нужны для размещения годной продукции при проверке.
        order?.let { ret ->
            viewModelScope.launch {
                when (val result = repository.listLocations(ret.warehouseId)) {
                    is ApiResult.Success -> _uiState.value = _uiState.value.copy(returnLocations = result.data)
                    is ApiResult.Error -> { }
                }
            }
            // Список возвратов приходит без строк: карточке нужен полный документ.
            viewModelScope.launch {
                when (val result = repository.getReturn(ret.id)) {
                    is ApiResult.Success -> if (_uiState.value.selectedReturn?.id == ret.id) {
                        _uiState.value = _uiState.value.copy(selectedReturn = result.data)
                    }
                    is ApiResult.Error -> _uiState.value = _uiState.value.copy(operationError = result.error)
                }
            }
        }
    }

    fun updateCreateReturnForm(form: CreateReturnForm) {
        _uiState.value = _uiState.value.copy(createReturnForm = form)
    }

    fun onReturnWarehouseChanged(warehouseId: Long?) {
        _uiState.value = _uiState.value.copy(
            createReturnForm = _uiState.value.createReturnForm.copy(
                warehouseId = warehouseId,
                quarantineLocationId = null
            ),
            returnLocations = emptyList()
        )
        warehouseId?.let { id ->
            viewModelScope.launch {
                when (val result = repository.listLocations(id)) {
                    is ApiResult.Success -> _uiState.value = _uiState.value.copy(returnLocations = result.data)
                    is ApiResult.Error -> { }
                }
            }
        }
    }

    fun addReturnLine() {
        _uiState.value = _uiState.value.copy(
            createReturnForm = _uiState.value.createReturnForm.copy(
                lines = _uiState.value.createReturnForm.lines + CreateReturnLineForm()
            )
        )
    }

    fun updateReturnLine(index: Int, line: CreateReturnLineForm) {
        val form = _uiState.value.createReturnForm
        if (index !in form.lines.indices) return
        val lines = form.lines.toMutableList()
        lines[index] = line
        _uiState.value = _uiState.value.copy(createReturnForm = form.copy(lines = lines))
    }

    fun removeReturnLine(index: Int) {
        val form = _uiState.value.createReturnForm
        if (index !in form.lines.indices) return
        val lines = form.lines.toMutableList()
        lines.removeAt(index)
        _uiState.value = _uiState.value.copy(createReturnForm = form.copy(lines = lines))
    }

    fun createReturn() {
        val form = _uiState.value.createReturnForm
        val warehouseId = form.warehouseId
        val quarantineLocationId = form.quarantineLocationId
        val issueOrderId = form.issueOrderId.toLongOrNull()
        val lines = form.lines.mapNotNull { line ->
            val issueLineId = line.issueLineId.toLongOrNull() ?: return@mapNotNull null
            if (line.quantity.isBlank()) return@mapNotNull null
            ReturnLineInput(
                issueLineId = issueLineId,
                quantity = line.quantity.trim(),
                lotId = line.lotId.toLongOrNull(),
                serialId = line.serialId.toLongOrNull()
            )
        }
        if (warehouseId == null || quarantineLocationId == null || issueOrderId == null ||
            form.reason.isBlank() || lines.isEmpty()
        ) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError(
                    "VALIDATION_ERROR",
                    "Заполните заказ выдачи, карантинную ячейку, причину и строки возврата"
                )
            )
            return
        }
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.createReturn(
                CreateReturnOrderRequest(
                    issueOrderId = issueOrderId,
                    quarantineLocationId = quarantineLocationId,
                    returnedById = currentUserId,
                    reason = form.reason.trim(),
                    lines = lines,
                    idempotencyKey = newIdempotencyKey()
                )
            )) {
                is ApiResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        createReturnForm = CreateReturnForm(),
                        activeDialog = null,
                        isLoading = false
                    )
                    loadReturns()
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    fun receiveSelectedReturn() {
        val order = _uiState.value.selectedReturn ?: return
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.receiveReturn(
                order.id,
                ReturnActionRequest(order.version, newIdempotencyKey())
            )) {
                is ApiResult.Success -> {
                    _uiState.value = _uiState.value.copy(selectedReturn = result.data, isLoading = false)
                    loadReturns()
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    fun updateReturnInspectForm(lineId: Long, form: ReturnInspectForm) {
        val forms = _uiState.value.returnInspectForms.toMutableMap()
        forms[lineId] = form
        _uiState.value = _uiState.value.copy(returnInspectForms = forms)
    }

    fun inspectReturnLine(lineId: Long) {
        val order = _uiState.value.selectedReturn ?: return
        val form = _uiState.value.returnInspectForms[lineId] ?: ReturnInspectForm()
        if (form.decision == ReturnInspectionDecision.GOOD && form.targetLocationId == null) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Для годной продукции укажите ячейку размещения")
            )
            return
        }
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.inspectReturnLine(
                order.id,
                lineId,
                InspectReturnLineRequest(
                    version = order.version,
                    decision = form.decision,
                    targetLocationId = form.targetLocationId,
                    note = form.note.takeIf { it.isNotBlank() }?.trim(),
                    idempotencyKey = newIdempotencyKey()
                )
            )) {
                is ApiResult.Success -> {
                    val forms = _uiState.value.returnInspectForms.toMutableMap()
                    forms.remove(lineId)
                    _uiState.value = _uiState.value.copy(
                        selectedReturn = result.data,
                        returnInspectForms = forms,
                        isLoading = false
                    )
                    loadReturns()
                    loadStock()
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    private fun newIdempotencyKey(): String =
        "ui-${Random.nextLong().toString(16)}-${Random.nextLong().toString(16)}"

    // ---------------- Списание (§8.10) ----------------

    fun loadWriteOffs() {
        val status = _uiState.value.writeOffStatusFilter
        _uiState.value = _uiState.value.copy(writeOffsLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.listWriteOffs(null, status)) {
                is ApiResult.Success -> _uiState.value = _uiState.value.copy(
                    writeOffs = result.data,
                    writeOffsLoading = false,
                    operationError = null
                )
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    writeOffsLoading = false,
                    operationError = result.error
                )
            }
        }
    }

    fun updateWriteOffStatusFilter(status: WriteOffStatus?) {
        _uiState.value = _uiState.value.copy(writeOffStatusFilter = status)
        loadWriteOffs()
    }

    fun selectWriteOff(writeOff: WriteOffDto?) {
        _uiState.value = _uiState.value.copy(
            selectedWriteOff = writeOff,
            writeOffCancelReason = "",
            operationError = null
        )
        writeOff?.let { order ->
            viewModelScope.launch {
                when (val result = repository.listLocations(order.warehouseId)) {
                    is ApiResult.Success -> _uiState.value = _uiState.value.copy(writeOffLocations = result.data)
                    is ApiResult.Error -> { }
                }
            }
        }
    }

    fun updateCreateWriteOffForm(form: CreateWriteOffForm) {
        _uiState.value = _uiState.value.copy(createWriteOffForm = form)
    }

    fun onWriteOffWarehouseChanged(warehouseId: Long?) {
        _uiState.value = _uiState.value.copy(
            createWriteOffForm = _uiState.value.createWriteOffForm.copy(
                warehouseId = warehouseId,
                lines = listOf(CreateWriteOffLineForm())
            ),
            writeOffLocations = emptyList(),
            writeOffLimit = "",
            operationError = null
        )
        warehouseId ?: return
        viewModelScope.launch {
            when (val locations = repository.listLocations(warehouseId)) {
                is ApiResult.Success -> _uiState.value = _uiState.value.copy(writeOffLocations = locations.data)
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(operationError = locations.error)
            }
            when (val limit = repository.getWriteOffLimit(warehouseId)) {
                is ApiResult.Success -> _uiState.value = _uiState.value.copy(
                    writeOffLimit = limit.data.limitQuantity,
                    writeOffLimitWarehouseId = warehouseId
                )
                is ApiResult.Error -> { }
            }
        }
    }

    fun updateWriteOffLimit(value: String) {
        _uiState.value = _uiState.value.copy(writeOffLimit = value)
    }

    fun saveWriteOffLimit() {
        val warehouseId = _uiState.value.writeOffLimitWarehouseId ?: _uiState.value.createWriteOffForm.warehouseId ?: return
        val limit = _uiState.value.writeOffLimit.trim()
        if (limit.isBlank()) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Укажите лимит списания без согласования")
            )
            return
        }
        viewModelScope.launch {
            when (val result = repository.setWriteOffLimit(warehouseId, SetWriteOffLimitRequest(limit))) {
                is ApiResult.Success -> _uiState.value = _uiState.value.copy(
                    writeOffLimit = result.data.limitQuantity,
                    operationError = null
                )
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(operationError = result.error)
            }
        }
    }

    fun addWriteOffLine() {
        val form = _uiState.value.createWriteOffForm
        val nextLineNo = (form.lines.maxOfOrNull { it.lineNo } ?: 0) + 1
        _uiState.value = _uiState.value.copy(
            createWriteOffForm = form.copy(lines = form.lines + CreateWriteOffLineForm(lineNo = nextLineNo))
        )
    }

    fun updateWriteOffLine(index: Int, line: CreateWriteOffLineForm) {
        val form = _uiState.value.createWriteOffForm
        if (index !in form.lines.indices) return
        val lines = form.lines.toMutableList()
        lines[index] = line
        _uiState.value = _uiState.value.copy(createWriteOffForm = form.copy(lines = lines))
    }

    fun removeWriteOffLine(index: Int) {
        val form = _uiState.value.createWriteOffForm
        if (index !in form.lines.indices) return
        val lines = form.lines.toMutableList()
        lines.removeAt(index)
        _uiState.value = _uiState.value.copy(createWriteOffForm = form.copy(lines = lines))
    }

    fun createWriteOff() {
        val form = _uiState.value.createWriteOffForm
        val warehouseId = form.warehouseId
        if (warehouseId == null) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Выберите склад")
            )
            return
        }
        if (form.reasonNote.isBlank()) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Укажите основание списания")
            )
            return
        }
        if (form.reasonType == WriteOffReasonType.OTHER && form.reasonNote.trim().length < 10) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError(
                    "VALIDATION_ERROR",
                    "Для прочей причины основание должно быть не короче 10 символов"
                )
            )
            return
        }
        val lines = form.lines.mapNotNull { line ->
            val nomenclatureId = line.nomenclatureId ?: return@mapNotNull null
            val locationId = line.locationId ?: return@mapNotNull null
            if (line.quantity.isBlank()) return@mapNotNull null
            WriteOffLineInput(
                lineNo = line.lineNo,
                nomenclatureId = nomenclatureId,
                locationId = locationId,
                quantity = line.quantity.trim(),
                lotId = line.lotId.toLongOrNull(),
                serialId = line.serialId.toLongOrNull(),
                note = line.note.takeIf { it.isNotBlank() }?.trim()
            )
        }
        if (lines.isEmpty()) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError(
                    "VALIDATION_ERROR",
                    "Добавьте хотя бы одну строку: номенклатуру, ячейку и количество"
                )
            )
            return
        }
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.createWriteOff(
                CreateWriteOffRequest(
                    warehouseId = warehouseId,
                    reasonType = form.reasonType,
                    reasonNote = form.reasonNote.trim(),
                    note = form.note.takeIf { it.isNotBlank() }?.trim(),
                    lines = lines,
                    idempotencyKey = newIdempotencyKey()
                )
            )) {
                is ApiResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        createWriteOffForm = CreateWriteOffForm(),
                        activeDialog = null,
                        isLoading = false
                    )
                    loadWriteOffs()
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    fun postSelectedWriteOff() {
        val writeOff = _uiState.value.selectedWriteOff ?: return
        if (documentCommandInFlight) return
        documentCommandInFlight = true
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            try {
                when (val result = repository.postWriteOff(
                    writeOff.id,
                    WriteOffActionRequest(writeOff.version, newIdempotencyKey())
                )) {
                    is ApiResult.Success -> {
                        _uiState.value = _uiState.value.copy(selectedWriteOff = result.data, isLoading = false)
                        loadWriteOffs()
                        loadStock()
                    }
                    is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        operationError = result.error
                    )
                }
            } finally {
                documentCommandInFlight = false
            }
        }
    }

    fun updateWriteOffCancelReason(value: String) {
        _uiState.value = _uiState.value.copy(writeOffCancelReason = value)
    }

    fun cancelSelectedWriteOff() {
        val writeOff = _uiState.value.selectedWriteOff ?: return
        val reason = _uiState.value.writeOffCancelReason.trim()
        if (reason.isBlank()) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Укажите причину отмены")
            )
            return
        }
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.cancelWriteOff(
                writeOff.id,
                CancelWriteOffRequest(writeOff.version, reason, newIdempotencyKey())
            )) {
                is ApiResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        selectedWriteOff = result.data,
                        writeOffCancelReason = "",
                        isLoading = false
                    )
                    loadWriteOffs()
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    // ---------------- Инвентаризация (§8.11) ----------------

    fun loadInventories() {
        val status = _uiState.value.inventoryStatusFilter
        _uiState.value = _uiState.value.copy(inventoriesLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.listInventories(null, status)) {
                is ApiResult.Success -> _uiState.value = _uiState.value.copy(
                    inventories = result.data,
                    inventoriesLoading = false,
                    operationError = null
                )
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    inventoriesLoading = false,
                    operationError = result.error
                )
            }
        }
    }

    fun updateInventoryStatusFilter(status: InventoryStatus?) {
        _uiState.value = _uiState.value.copy(inventoryStatusFilter = status)
        loadInventories()
    }

    fun selectInventory(inventory: InventoryDto?) {
        // Строки подсчёта инициализируются значением среза, чтобы комиссии
        // было достаточно поправить расхождения.
        val inputs = inventory?.snapshot?.associate { line ->
            line.id to plainQuantity(line.countedQuantity ?: line.bookQuantity)
        }.orEmpty()
        _uiState.value = _uiState.value.copy(
            selectedInventory = inventory,
            inventoryCountInputs = inputs,
            inventoryCancelReason = "",
            operationError = null
        )
        // Список инвентаризаций приходит без среза и подсчёта: карточке нужен полный документ.
        inventory?.let { selected ->
            viewModelScope.launch {
                when (val result = repository.getInventory(selected.id)) {
                    is ApiResult.Success -> if (_uiState.value.selectedInventory?.id == selected.id) {
                        val full = result.data
                        _uiState.value = _uiState.value.copy(
                            selectedInventory = full,
                            inventoryCountInputs = full.snapshot.associate { line ->
                                line.id to plainQuantity(line.countedQuantity ?: line.bookQuantity)
                            }
                        )
                    }
                    is ApiResult.Error -> _uiState.value = _uiState.value.copy(operationError = result.error)
                }
            }
        }
    }

    fun updateInventoryCountInput(snapshotId: Long, value: String) {
        val inputs = _uiState.value.inventoryCountInputs.toMutableMap()
        inputs[snapshotId] = value
        _uiState.value = _uiState.value.copy(inventoryCountInputs = inputs)
    }

    fun updateInventoryCancelReason(value: String) {
        _uiState.value = _uiState.value.copy(inventoryCancelReason = value)
    }

    fun updateCreateInventoryForm(form: CreateInventoryForm) {
        _uiState.value = _uiState.value.copy(createInventoryForm = form)
    }

    fun onInventoryWarehouseChanged(warehouseId: Long?) {
        _uiState.value = _uiState.value.copy(
            createInventoryForm = _uiState.value.createInventoryForm.copy(
                warehouseId = warehouseId,
                scopeLocationId = null
            ),
            inventoryLocations = emptyList()
        )
        warehouseId ?: return
        viewModelScope.launch {
            when (val result = repository.listLocations(warehouseId)) {
                is ApiResult.Success -> _uiState.value = _uiState.value.copy(inventoryLocations = result.data)
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(operationError = result.error)
            }
        }
    }

    fun createInventory() {
        val form = _uiState.value.createInventoryForm
        val warehouseId = form.warehouseId
        if (warehouseId == null) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Выберите склад")
            )
            return
        }
        if ((form.scopeType == InventoryScopeType.ZONE || form.scopeType == InventoryScopeType.CELL) &&
            form.scopeLocationId == null
        ) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Выберите зону или ячейку")
            )
            return
        }
        if (form.scopeType == InventoryScopeType.NOMENCLATURE && form.scopeNomenclatureId == null) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Выберите номенклатуру")
            )
            return
        }
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.createInventory(
                CreateInventoryRequest(
                    warehouseId = warehouseId,
                    scopeType = form.scopeType,
                    scopeLocationId = if (form.scopeType == InventoryScopeType.WAREHOUSE ||
                        form.scopeType == InventoryScopeType.NOMENCLATURE
                    ) null else form.scopeLocationId,
                    scopeNomenclatureId = if (form.scopeType == InventoryScopeType.NOMENCLATURE) {
                        form.scopeNomenclatureId
                    } else {
                        null
                    },
                    note = form.note.takeIf { it.isNotBlank() }?.trim(),
                    idempotencyKey = newIdempotencyKey()
                )
            )) {
                is ApiResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        createInventoryForm = CreateInventoryForm(),
                        activeDialog = null,
                        isLoading = false
                    )
                    loadInventories()
                    selectInventory(result.data)
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    fun bookSelectedInventory() = inventoryCommand { id, version ->
        repository.bookInventory(id, InventoryActionRequest(version, newIdempotencyKey()))
    }

    fun approveSelectedInventory() = inventoryCommand { id, version ->
        repository.approveInventory(id, InventoryActionRequest(version, newIdempotencyKey()))
    }

    fun postSelectedInventory() = inventoryCommand { id, version ->
        repository.postInventory(id, InventoryActionRequest(version, newIdempotencyKey()))
    }

    fun pauseSelectedInventory() = inventoryCommand { id, version ->
        repository.pauseInventory(id, InventoryActionRequest(version, newIdempotencyKey()))
    }

    fun resumeSelectedInventory() = inventoryCommand { id, version ->
        repository.resumeInventory(id, InventoryActionRequest(version, newIdempotencyKey()))
    }

    suspend fun suggestLocation(warehouseId: Long, nomenclatureId: Long): SuggestLocationDto? =
        when (val result = repository.suggestLocation(warehouseId, nomenclatureId)) {
            is ApiResult.Success -> result.data
            is ApiResult.Error -> null
        }

    fun updateSerialCalibration(
        serialId: Long,
        calibrationDate: String?,
        calibrationExpiryDate: String?,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
            when (
                val result = repository.updateSerialCalibration(
                    serialId,
                    UpdateSerialCalibrationRequest(calibrationDate, calibrationExpiryDate)
                )
            ) {
                is ApiResult.Success -> {
                    _uiState.value = _uiState.value.copy(isLoading = false)
                    onDone()
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }

    fun submitSelectedInventoryCounts() {
        val inventory = _uiState.value.selectedInventory ?: return
        if (inventory.snapshot.isEmpty()) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Сначала зафиксируйте учётный срез")
            )
            return
        }
        val counts = inventory.snapshot.mapNotNull { line ->
            val value = _uiState.value.inventoryCountInputs[line.id]?.trim() ?: return@mapNotNull null
            if (value.isBlank()) return@mapNotNull null
            InventoryCountInput(
                snapshotId = line.id,
                countedQuantity = value,
                recount = line.countedQuantity != null
            )
        }
        if (counts.isEmpty()) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Укажите фактическое количество")
            )
            return
        }
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.submitInventoryCounts(
                inventory.id,
                SubmitInventoryCountsRequest(
                    version = inventory.version,
                    counts = counts,
                    idempotencyKey = newIdempotencyKey()
                )
            )) {
                is ApiResult.Success -> {
                    _uiState.value = _uiState.value.copy(isLoading = false)
                    selectInventory(result.data)
                    loadInventories()
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    fun cancelSelectedInventory() {
        val inventory = _uiState.value.selectedInventory ?: return
        val reason = _uiState.value.inventoryCancelReason.trim()
        if (reason.isBlank()) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Укажите причину отмены")
            )
            return
        }
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = repository.cancelInventory(
                inventory.id,
                CancelInventoryRequest(inventory.version, reason, newIdempotencyKey())
            )) {
                is ApiResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        selectedInventory = result.data,
                        inventoryCancelReason = "",
                        isLoading = false
                    )
                    loadInventories()
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    private fun inventoryCommand(
        action: suspend (Long, Long) -> ApiResult<InventoryDto>
    ) {
        val inventory = _uiState.value.selectedInventory ?: return
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null)
        viewModelScope.launch {
            when (val result = action(inventory.id, inventory.version)) {
                is ApiResult.Success -> {
                    _uiState.value = _uiState.value.copy(isLoading = false)
                    selectInventory(result.data)
                    loadInventories()
                    loadStock()
                }
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = result.error
                )
            }
        }
    }


    fun updateCreateWarehouseForm(form: CreateWarehouseForm) {
        _uiState.value = _uiState.value.copy(createWarehouseForm = form)
    }

    fun updateCreateLocationForm(form: CreateLocationForm) {
        _uiState.value = _uiState.value.copy(createLocationForm = form)
    }

    /** Смена склада в диалоге новой ячейки: родитель сбрасывается, ячейки нового склада подгружаются. */
    fun onCreateLocationWarehouseChanged(warehouseId: Long) {
        _uiState.value = _uiState.value.copy(
            createLocationForm = _uiState.value.createLocationForm.copy(warehouseId = warehouseId, parentId = "")
        )
        updateLocationFilterWarehouse(warehouseId)
    }

    fun updateCreateNomenclatureForm(form: CreateNomenclatureForm) {
        _uiState.value = _uiState.value.copy(createNomenclatureForm = form)
    }

    fun updateCreateReceiptForm(form: CreateReceiptForm) {
        _uiState.value = _uiState.value.copy(createReceiptForm = form)
    }

    fun onReceiptWarehouseChanged(warehouseId: Long?) {
        _uiState.value = _uiState.value.copy(
            createReceiptForm = _uiState.value.createReceiptForm.copy(
                warehouseId = warehouseId,
                lines = emptyList()
            ),
            receiptLocations = emptyList()
        )
        warehouseId?.let { loadReceiptLocations(it) }
    }

    private fun loadReceiptLocations(warehouseId: Long) {
        viewModelScope.launch {
            when (val result = repository.listLocations(warehouseId)) {
                is ApiResult.Success -> {
                    val updatedMap = _uiState.value.locationsByWarehouse.toMutableMap()
                    updatedMap[warehouseId] = result.data
                    val form = _uiState.value.createReceiptForm
                    val defaultLocId = defaultQuickReceiveLocationId(result.data)
                    val updatedForm = if (form.warehouseId == warehouseId && defaultLocId != null && form.lines.any { it.locationId == null }) {
                        form.copy(lines = form.lines.map { if (it.locationId == null) it.copy(locationId = defaultLocId) else it })
                    } else {
                        form
                    }
                    _uiState.value = _uiState.value.copy(
                        receiptLocations = result.data,
                        locationsByWarehouse = updatedMap,
                        createReceiptForm = updatedForm
                    )
                }
                is ApiResult.Error -> { }
            }
        }
    }

    fun addReceiptLine() {
        val form = _uiState.value.createReceiptForm
        val nextLineNo = (form.lines.maxOfOrNull { it.lineNo } ?: 0) + 1
        _uiState.value = _uiState.value.copy(
            createReceiptForm = form.copy(lines = form.lines + CreateReceiptLineForm(lineNo = nextLineNo))
        )
    }

    fun updateReceiptLine(index: Int, line: CreateReceiptLineForm) {
        val form = _uiState.value.createReceiptForm
        val lines = form.lines.toMutableList()
        if (index in lines.indices) {
            lines[index] = line
            _uiState.value = _uiState.value.copy(createReceiptForm = form.copy(lines = lines))
        }
    }

    fun removeReceiptLine(index: Int) {
        val form = _uiState.value.createReceiptForm
        val lines = form.lines.toMutableList()
        if (index in lines.indices) {
            lines.removeAt(index)
            _uiState.value = _uiState.value.copy(createReceiptForm = form.copy(lines = lines))
        }
    }

    fun addBarcode() {
        val form = _uiState.value.createNomenclatureForm
        _uiState.value = _uiState.value.copy(
            createNomenclatureForm = form.copy(barcodes = form.barcodes + CreateNomenclatureBarcodeRequest(barcode = ""))
        )
    }

    fun updateBarcode(index: Int, barcode: CreateNomenclatureBarcodeRequest) {
        val form = _uiState.value.createNomenclatureForm
        val barcodes = form.barcodes.toMutableList()
        if (index in barcodes.indices) {
            barcodes[index] = barcode
            _uiState.value = _uiState.value.copy(createNomenclatureForm = form.copy(barcodes = barcodes))
        }
    }

    fun removeBarcode(index: Int) {
        val form = _uiState.value.createNomenclatureForm
        val barcodes = form.barcodes.toMutableList()
        if (index in barcodes.indices) {
            barcodes.removeAt(index)
            _uiState.value = _uiState.value.copy(createNomenclatureForm = form.copy(barcodes = barcodes))
        }
    }

    fun updateCreateReservationForm(form: CreateReservationForm) {
        _uiState.value = _uiState.value.copy(createReservationForm = form)
    }

    fun onReservationWarehouseChanged(warehouseId: Long?) {
        _uiState.value = _uiState.value.copy(
            createReservationForm = _uiState.value.createReservationForm.copy(
                warehouseId = warehouseId,
                locationId = null
            ),
            reservationLocations = emptyList()
        )
        warehouseId?.let { loadReservationLocations(it) }
    }

    private fun loadReservationLocations(warehouseId: Long) {
        viewModelScope.launch {
            when (val result = repository.listLocations(warehouseId)) {
                is ApiResult.Success -> _uiState.value = _uiState.value.copy(reservationLocations = result.data)
                is ApiResult.Error -> { }
            }
        }
    }

    fun updateStockFilters(filters: StockFilters) {
        _uiState.value = _uiState.value.copy(stockFilters = filters)
    }

    fun updateReservationFilters(filters: ReservationFilters) {
        _uiState.value = _uiState.value.copy(reservationFilters = filters)
        loadReservations()
    }

    fun updateLocationFilterWarehouse(warehouseId: Long?) {
        _uiState.value = _uiState.value.copy(locationFilterWarehouseId = warehouseId)
        warehouseId?.let { loadLocations(it) }
    }

    fun updateReleaseReason(value: String) {
        _uiState.value = _uiState.value.copy(releaseReason = value)
    }

    fun loadMovementsAndLowStock() {
        _uiState.value = _uiState.value.copy(movementsLoading = true, operationError = null)
        viewModelScope.launch {
            val movRes = repository.listMovements(limit = 100)
            val lowRes = repository.listLowStock()
            _uiState.value = _uiState.value.copy(
                movements = if (movRes is ApiResult.Success<*>) (movRes as ApiResult.Success<List<org.example.project.dto.StockMovementDto>>).data else _uiState.value.movements,
                lowStock = if (lowRes is ApiResult.Success<*>) (lowRes as ApiResult.Success<List<org.example.project.dto.LowStockItemDto>>).data else _uiState.value.lowStock,
                movementsLoading = false,
                operationError = (movRes as? ApiResult.Error)?.error ?: (lowRes as? ApiResult.Error)?.error
            )
        }
    }

    fun updateBarcodeQuery(value: String) {
        _uiState.value = _uiState.value.copy(barcodeQuery = value)
    }

    fun lookupBarcode() {
        val code = _uiState.value.barcodeQuery.trim()
        if (code.isEmpty()) return
        _uiState.value = _uiState.value.copy(operationError = null, barcodeResult = null)
        val localMatch = _uiState.value.nomenclature.firstOrNull { item ->
            item.code.equals(code, ignoreCase = true) ||
                item.barcodes.any { it.barcode.equals(code, ignoreCase = true) }
        }
        if (localMatch != null) {
            _uiState.value = _uiState.value.copy(barcodeResult = localMatch)
            return
        }
        viewModelScope.launch {
            when (val res = repository.findByBarcode(code)) {
                is ApiResult.Success<*> -> _uiState.value = _uiState.value.copy(
                    barcodeResult = (res as ApiResult.Success<org.example.project.dto.NomenclatureDto>).data
                )
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    operationError = if (res.error.code == "NOT_FOUND") {
                        ApiError("NOT_FOUND", "Номенклатура со штрихкодом или артикулом «$code» не найдена.")
                    } else {
                        res.error
                    }
                )
            }
        }
    }

    fun canCreateDemand(): Boolean = demandRepository != null

    /** Создаёт заявку на пополнение задела по всем позициям ниже минимума. */
    fun createDemandFromLowStock() {
        val repo = demandRepository ?: return
        val deficitItems = _uiState.value.lowStock.filter {
            (it.deficitQty.toDoubleOrNull() ?: 0.0) > 0.0001
        }
        if (deficitItems.isEmpty()) {
            _uiState.value = _uiState.value.copy(
                operationError = ApiError("VALIDATION_ERROR", "Нет позиций с дефицитом для заказа")
            )
            return
        }
        _uiState.value = _uiState.value.copy(isLoading = true, operationError = null, successMessage = null)
        viewModelScope.launch {
            val lines = deficitItems.mapIndexed { idx, item ->
                val raw = item.deficitQty.replace(',', '.').toDoubleOrNull() ?: 1.0
                val rounded = kotlin.math.round(raw * 1000.0) / 1000.0
                val qtyText = if (rounded % 1.0 == 0.0) rounded.toLong().toString() else rounded.toString()
                DemandLineInput(
                    lineNo = idx + 1,
                    nomenclatureId = item.nomenclatureId,
                    quantity = qtyText,
                    unit = item.unit
                )
            }
            when (val res = repo.createDemand(
                CreateDemandRequest(
                    sourceType = DemandSourceType.STOCKPILE,
                    projectId = null,
                    stockpileNote = "Пополнение неснижаемого остатка (ниже минимума, ${lines.size} поз.)",
                    priority = DemandPriority.HIGH,
                    idempotencyKey = "wms-lowstock-$currentUserId-${kotlin.random.Random.nextInt(100000, 999999)}",
                    lines = lines
                )
            )) {
                is ApiResult.Success -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    successMessage = "Создана заявка ${res.data.header.number} на пополнение остатков (${lines.size} поз.)"
                )
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    operationError = res.error
                )
            }
        }
    }

    /** Открывает диалог быстрого резерва с предзаполненными номенклатурой и складом. */
    fun openQuickReservation(nomenclatureId: Long, warehouseId: Long? = null) {
        _uiState.value = _uiState.value.copy(
            selectedTab = WmsTab.RESERVATIONS,
            activeDialog = WmsDialog.CreateReservation,
            selectedNomenclature = null,
            createReservationForm = CreateReservationForm(
                nomenclatureId = nomenclatureId,
                warehouseId = warehouseId ?: _uiState.value.warehouses.firstOrNull { it.active }?.id
            ),
            operationError = null
        )
        loadReservations()
    }
}

data class WmsUiState(
    val warehouses: List<org.example.project.dto.WarehouseDto> = emptyList(),
    val locations: List<org.example.project.dto.StorageLocationDto> = emptyList(),
    val nomenclature: List<org.example.project.dto.NomenclatureDto> = emptyList(),
    val stock: List<org.example.project.dto.StockBalanceDto> = emptyList(),
    val reservations: List<org.example.project.dto.ReservationDto> = emptyList(),
    val currentReceipt: org.example.project.dto.ReceiptDto? = null,
    val receipts: List<org.example.project.dto.ReceiptDto> = emptyList(),
    val loadReceiptId: String = "",
    val receiptFilters: ReceiptFilters = ReceiptFilters(),
    val expectedReceipts: List<org.example.project.dto.ExpectedReceiptLineDto> = emptyList(),
    val expectedReceiptsLoaded: Boolean = false,
    val expectedReceiptsLoading: Boolean = false,
    val quickReceivingOrderId: Long? = null,
    val locationsByWarehouse: Map<Long, List<StorageLocationDto>> = emptyMap(),
    val receiptLinkOrderId: String = "",
    val receiptLinkDocumentNo: String = "",
    val receiptLinkReason: String = "",
    val successMessage: String? = null,
    val currentReservation: org.example.project.dto.ReservationDto? = null,
    val selectedNomenclature: org.example.project.dto.NomenclatureDto? = null,
    val nomenclatureDetails: org.example.project.dto.NomenclatureDetailsDto? = null,
    val nomenclatureDetailsLoading: Boolean = false,
    val nomenclatureSearch: String = "",
    val selectedTab: WmsTab = WmsTab.STOCK,
    val isLoading: Boolean = false,
    val operationError: ApiError? = null,
    val createWarehouseForm: CreateWarehouseForm = CreateWarehouseForm(),
    val createLocationForm: CreateLocationForm = CreateLocationForm(),
    val createNomenclatureForm: CreateNomenclatureForm = CreateNomenclatureForm(),
    val createReceiptForm: CreateReceiptForm = CreateReceiptForm(),
    val createReservationForm: CreateReservationForm = CreateReservationForm(),
    val locationFilterWarehouseId: Long? = null,
    val stockFilters: StockFilters = StockFilters(),
    val reservationFilters: ReservationFilters = ReservationFilters(),
    val activeDialog: WmsDialog? = null,
    val releaseReason: String = "",
    val receiptLocations: List<org.example.project.dto.StorageLocationDto> = emptyList(),
    val reservationLocations: List<org.example.project.dto.StorageLocationDto> = emptyList(),

    // Перемещения (§8.6)
    val transfers: List<org.example.project.dto.TransferDto> = emptyList(),
    val transfersLoading: Boolean = false,
    val transferStatusFilter: org.example.project.dto.TransferStatus? = null,
    val createTransferForm: CreateTransferForm = CreateTransferForm(),
    val transferLocationsFrom: List<org.example.project.dto.StorageLocationDto> = emptyList(),
    val transferLocationsTo: List<org.example.project.dto.StorageLocationDto> = emptyList(),
    val transferReceiveQuantity: String = "",

    // Выдача (§8.8)
    val issues: List<org.example.project.dto.IssueOrderDto> = emptyList(),
    val issuesLoading: Boolean = false,
    val issueStatusFilter: org.example.project.dto.IssueStatus? = null,
    val createIssueForm: CreateIssueForm = CreateIssueForm(),
    val issueLocations: List<org.example.project.dto.StorageLocationDto> = emptyList(),

    // Возвраты (§8.9)
    val returns: List<org.example.project.dto.ReturnOrderDto> = emptyList(),
    val returnsLoading: Boolean = false,
    val returnStatusFilter: org.example.project.dto.ReturnStatus? = null,

    val selectedTransfer: TransferDto? = null,
    val transferCancelReason: String = "",
    val selectedIssue: IssueOrderDto? = null,
    val issueRefusalReason: String = "",
    val issuePickForms: Map<Long, IssuePickForm> = emptyMap(),
    val selectedReturn: ReturnOrderDto? = null,
    val createReturnForm: CreateReturnForm = CreateReturnForm(),
    val returnLocations: List<org.example.project.dto.StorageLocationDto> = emptyList(),
    val returnInspectForms: Map<Long, ReturnInspectForm> = emptyMap(),

    // Списание (§8.10)
    val writeOffs: List<WriteOffDto> = emptyList(),
    val writeOffsLoading: Boolean = false,
    val writeOffStatusFilter: WriteOffStatus? = null,
    val createWriteOffForm: CreateWriteOffForm = CreateWriteOffForm(),
    val writeOffLocations: List<org.example.project.dto.StorageLocationDto> = emptyList(),
    val selectedWriteOff: WriteOffDto? = null,
    val writeOffCancelReason: String = "",
    val writeOffLimit: String = "",
    val writeOffLimitWarehouseId: Long? = null,

    // Инвентаризация (§8.11)
    val inventories: List<InventoryDto> = emptyList(),
    val inventoriesLoading: Boolean = false,
    val inventoryStatusFilter: InventoryStatus? = null,
    val createInventoryForm: CreateInventoryForm = CreateInventoryForm(),
    val inventoryLocations: List<org.example.project.dto.StorageLocationDto> = emptyList(),
    val selectedInventory: InventoryDto? = null,
    val inventoryCountInputs: Map<Long, String> = emptyMap(),
    val inventoryCancelReason: String = "",

    // Движения, дефицит и поиск по штрихкоду
    val movements: List<org.example.project.dto.StockMovementDto> = emptyList(),
    val lowStock: List<org.example.project.dto.LowStockItemDto> = emptyList(),
    val movementsLoading: Boolean = false,
    val barcodeQuery: String = "",
    val barcodeResult: org.example.project.dto.NomenclatureDto? = null
)

enum class WmsTab(val title: String) {
    WAREHOUSES("Склады"),
    LOCATIONS("Ячейки"),
    NOMENCLATURE("Номенклатура"),
    STOCK("Остатки"),
    RECEIPTS("Приёмка"),
    RESERVATIONS("Резервы"),
    TRANSFERS("Перемещения"),
    ISSUES("Выдача"),
    RETURNS("Возвраты"),
    WRITE_OFFS("Списания"),
    INVENTORIES("Инвентаризация"),
    MOVEMENTS("Движения")
}

sealed class WmsDialog {
    data object CreateWarehouse : WmsDialog()
    data object CreateLocation : WmsDialog()
    data object CreateNomenclature : WmsDialog()
    data object CreateReceipt : WmsDialog()
    data object CreateReservation : WmsDialog()
    data object CreateTransfer : WmsDialog()
    data object CreateIssue : WmsDialog()
    data object CreateReturn : WmsDialog()
    data object CreateWriteOff : WmsDialog()
    data object CreateInventory : WmsDialog()
}

data class CreateWarehouseForm(
    val code: String = "",
    val name: String = "",
    val address: String = ""
)

data class CreateLocationForm(
    val warehouseId: Long? = null,
    val parentId: String = "",
    val code: String = "",
    val name: String = "",
    val kind: StorageLocationKind = StorageLocationKind.CELL,
    val purpose: StorageLocationPurpose = StorageLocationPurpose.STORAGE,
    val capacity: String = ""
)

data class CreateNomenclatureForm(
    val code: String = "",
    val name: String = "",
    val description: String = "",
    val type: org.example.project.dto.NomenclatureType = org.example.project.dto.NomenclatureType.MATERIAL,
    val unit: String = "",
    val lotTracked: Boolean = false,
    val serialTracked: Boolean = false,
    val barcodes: List<CreateNomenclatureBarcodeRequest> = listOf(CreateNomenclatureBarcodeRequest(barcode = ""))
)

/**
 * Форма приёмки: основание обязательно, документ-основание заполняется для
 * заказа, счёта, накладной, возврата и перемещения (ТЗ §8.4).
 */
data class CreateReceiptForm(
    val sourceType: org.example.project.dto.ReceiptSourceType = org.example.project.dto.ReceiptSourceType.PURCHASE_ORDER,
    val sourceRef: String = "",
    val sourceDocumentNo: String = "",
    val sourceDocumentDate: String = "",
    val purchaseOrderId: Long? = null,
    val purchaseDeliveryId: Long? = null,
    val warehouseId: Long? = null,
    val expectedAt: String = "",
    val note: String = "",
    val lines: List<CreateReceiptLineForm> = emptyList()
)

data class CreateReceiptLineForm(
    val lineNo: Int = 1,
    val nomenclatureId: Long? = null,
    val expectedQuantity: String = "",
    /** Фактически принято; пусто — равно ожидаемому. */
    val receivedQuantity: String = "",
    val locationId: Long? = null,
    val lotNumber: String = "",
    val note: String = "",
    /** Позиция заказа поставщику, которую закрывает строка. */
    val purchaseOrderLineId: Long? = null,
    /** Обоснование расхождения — обязательно, если принято не столько, сколько ожидалось. */
    val discrepancyReason: String = ""
)

data class ReceiptFilters(
    val warehouseId: Long? = null,
    val status: ReceiptStatus? = null
)

data class CreateReservationForm(
    val reasonType: org.example.project.dto.ReservationReasonType = org.example.project.dto.ReservationReasonType.PROJECT,
    val projectId: String = "",
    val taskId: String = "",
    val reasonNote: String = "",
    val nomenclatureId: Long? = null,
    val warehouseId: Long? = null,
    val locationId: Long? = null,
    val lotId: String = "",
    val serialId: String = "",
    val quantity: String = "",
    val expiresAt: String = ""
)

data class StockFilters(
    val warehouseId: Long? = null,
    val nomenclatureId: Long? = null
)

data class ReservationFilters(
    val warehouseId: Long? = null,
    val nomenclatureId: Long? = null,
    val status: ReservationStatus? = null
)

data class CreateTransferForm(
    val fromWarehouseId: Long? = null,
    val fromLocationId: Long? = null,
    val toWarehouseId: Long? = null,
    val toLocationId: Long? = null,
    val nomenclatureId: Long? = null,
    val lotId: String = "",
    val serialId: String = "",
    val quantity: String = "",
    val note: String = ""
)

data class CreateIssueForm(
    val warehouseId: Long? = null,
    val reasonType: org.example.project.dto.ReservationReasonType = org.example.project.dto.ReservationReasonType.PROJECT,
    val projectId: String = "",
    val taskId: String = "",
    val reasonNote: String = "",
    val recipientId: String = "",
    val note: String = "",
    val lines: List<CreateIssueLineForm> = listOf(CreateIssueLineForm())
)

data class CreateIssueLineForm(
    val lineNo: Int = 1,
    val nomenclatureId: Long? = null,
    val quantity: String = "",
    val reservationId: String = "",
    val note: String = ""
)

data class IssuePickForm(
    val locationId: Long? = null,
    val lotId: String = "",
    val serialId: String = "",
    val quantity: String = ""
)

data class CreateReturnForm(
    val warehouseId: Long? = null,
    val issueOrderId: String = "",
    val quarantineLocationId: Long? = null,
    val reason: String = "",
    val lines: List<CreateReturnLineForm> = listOf(CreateReturnLineForm())
)

data class CreateReturnLineForm(
    val issueLineId: String = "",
    val quantity: String = "",
    val lotId: String = "",
    val serialId: String = ""
)

data class ReturnInspectForm(
    val decision: ReturnInspectionDecision = ReturnInspectionDecision.GOOD,
    val targetLocationId: Long? = null,
    val note: String = ""
)

data class CreateWriteOffForm(
    val warehouseId: Long? = null,
    val reasonType: WriteOffReasonType = WriteOffReasonType.DAMAGE,
    val reasonNote: String = "",
    val note: String = "",
    val lines: List<CreateWriteOffLineForm> = listOf(CreateWriteOffLineForm())
)

data class CreateWriteOffLineForm(
    val lineNo: Int = 1,
    val nomenclatureId: Long? = null,
    val locationId: Long? = null,
    val quantity: String = "",
    val lotId: String = "",
    val serialId: String = "",
    val note: String = ""
)

data class CreateInventoryForm(
    val warehouseId: Long? = null,
    val scopeType: InventoryScopeType = InventoryScopeType.WAREHOUSE,
    val scopeLocationId: Long? = null,
    val scopeNomenclatureId: Long? = null,
    val note: String = ""
)

/** «6.0000» → «6»: количество для поля ввода без лишних нулей. */
private fun plainQuantity(raw: String): String =
    if (raw.contains('.')) raw.trimEnd('0').trimEnd('.') else raw

/** Первая обычная активная ячейка склада для быстрой приёмки без лишних кликов. */
internal fun defaultQuickReceiveLocationId(locations: List<StorageLocationDto>): Long? {
    val active = locations.filter { it.active && it.code != TRANSIT_LOCATION_CODE }
    val nonQuarantine = active.filter {
        it.purpose !in setOf(StorageLocationPurpose.QUARANTINE, StorageLocationPurpose.DEFECT)
    }
    return nonQuarantine.firstOrNull {
        it.kind == StorageLocationKind.CELL && it.purpose == StorageLocationPurpose.STORAGE
    }?.id
        ?: nonQuarantine.firstOrNull { it.kind == StorageLocationKind.CELL }?.id
        ?: nonQuarantine.firstOrNull()?.id
}
