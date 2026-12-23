package org.example.project.ui.main

import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import androidx.compose.ui.focus.FocusRequester
import org.example.project.dto.hasPermission
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import org.example.project.ui.theme.ErpIconButton
import org.example.project.ui.theme.erpInteractive
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import org.example.project.ui.theme.SelectableText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import org.example.project.dto.PresenceSnapshotDto
import androidx.compose.ui.unit.dp
import org.example.project.data.AdminRepository
import org.example.project.data.AttachmentRepository
import org.example.project.data.BomRepository
import org.example.project.data.ChatRepository
import org.example.project.data.ConversationRepository
import org.example.project.data.DemandRepository
import org.example.project.data.DocumentRepository
import org.example.project.data.NotificationRepository
import org.example.project.data.ProductionRepository
import org.example.project.data.ProjectRepository
import org.example.project.data.PurchaseOrderRepository
import org.example.project.data.SupplierRepository
import org.example.project.data.AssistantRepository
import org.example.project.data.ErpEventsClient
import org.example.project.data.SearchRepository
import org.example.project.dto.ErpEventDomain
import org.example.project.data.TaskRepository
import org.example.project.data.UserRepository
import org.example.project.data.WmsRepository
import org.example.project.dto.ApiError
import org.example.project.dto.UserDto
import org.example.project.ui.admin.AdminScreen
import org.example.project.ui.admin.AdminViewModel
import org.example.project.ui.bom.BomScreen
import org.example.project.ui.bom.BomViewModel
import org.example.project.ui.conversations.ConversationViewModel
import org.example.project.ui.conversations.ConversationsScreen
import org.example.project.ui.demand.DemandScreen
import org.example.project.ui.demand.DemandViewModel
import org.example.project.ui.documents.DocumentViewModel
import org.example.project.ui.documents.DocumentsScreen
import org.example.project.ui.home.HomeScreen
import org.example.project.ui.home.HomeViewModel
import org.example.project.ui.notifications.NotificationScreen
import org.example.project.ui.notifications.NotificationViewModel
import org.example.project.ui.projects.ProjectViewModel
import org.example.project.ui.projects.ProjectTab
import org.example.project.ui.projects.ProjectsScreen
import org.example.project.ui.search.GlobalSearchBox
import org.example.project.ui.search.SearchViewModel
import org.example.project.ui.tasks.TaskViewModel
import org.example.project.ui.tasks.TasksScreen
import org.example.project.ui.theme.Avatar
import org.example.project.ui.theme.Brand
import org.example.project.ui.theme.ErpIcon
import org.example.project.ui.theme.ErpIconGlyph
import org.example.project.ui.theme.LocalBrandPalette
import org.example.project.ui.theme.LocalThemeController
import org.example.project.ui.production.ProductionScreen
import org.example.project.ui.production.ProductionViewModel
import org.example.project.ui.supplier.PurchaseOrderScreen
import org.example.project.ui.supplier.PurchaseOrderViewModel
import org.example.project.ui.supplier.SupplierScreen
import org.example.project.ui.supplier.SupplierViewModel
import org.example.project.ui.wms.WmsScreen
import org.example.project.ui.wms.WmsViewModel
import org.koin.compose.koinInject

@Composable
fun MainScaffold(
    user: UserDto,
    onLogout: () -> Unit,
    passwordChangeLoading: Boolean = false,
    passwordChangeError: ApiError? = null,
    onChangePassword: (String, String, String) -> Unit = { _, _, _ -> },
    onClearPasswordError: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // При выходе экран входа не должен подставлять логин прошлого пользователя.
    val signOut = onLogout
    val onLogout: () -> Unit = {
        org.example.project.ui.auth.clearLoginDraft()
        signOut()
    }
    val destinations = NavigationDestination.entries.filter { it.isVisibleTo(user) }
    // Раздел берётся из адреса (#/wms), чтобы перезагрузка открывала тот же раздел (N-07).
    var selected by remember {
        val preferredDest = runCatching {
            NavigationDestination.valueOf(UserPreferencesStore.state.value.startDestination)
        }.getOrNull()?.takeIf { it in destinations }
        mutableStateOf(
            parseAppRoute(BrowserHash.read())?.destination?.takeIf { it in destinations }
                ?: preferredDest
                ?: NavigationDestination.HOME
        )
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val appScope = androidx.compose.runtime.rememberCoroutineScope()

    val projectRepository: ProjectRepository = koinInject<ProjectRepository>().let { raw -> remember(raw) { DedupedProjectRepository(raw) } }
    val userRepository: UserRepository = koinInject<UserRepository>().let { raw -> remember(raw) { DedupedUserRepository(raw) } }
    val taskRepository: TaskRepository = koinInject()
    val chatRepository: ChatRepository = koinInject()
    val wmsRepository: WmsRepository = koinInject<WmsRepository>().let { raw -> remember(raw) { DedupedWmsRepository(raw) } }
    val bomRepository: BomRepository = koinInject()
    val productionRepository: ProductionRepository = koinInject()
    val supplierRepository: SupplierRepository = koinInject()
    val purchaseOrderRepository: PurchaseOrderRepository = koinInject()
    val demandRepository: DemandRepository = koinInject()
    val documentRepository: DocumentRepository = koinInject()
    val notificationRepository: NotificationRepository = koinInject()
    val conversationRepository: ConversationRepository = koinInject()
    val attachmentRepository: AttachmentRepository = koinInject()
    val adminRepository: AdminRepository = koinInject()
    val searchRepository: SearchRepository = koinInject()
    val assistantRepository: AssistantRepository = koinInject()
    val erpEventsClient: ErpEventsClient = koinInject()

    val projectViewModel = remember(user.id) {
        ProjectViewModel(projectRepository, userRepository, taskRepository)
    }
    val taskViewModel = remember(user.id) {
        TaskViewModel(
            taskRepository, chatRepository, userRepository, projectRepository,
            attachmentRepository, documentRepository, user.id,
            conversationRepository = conversationRepository
        )
    }
    val homeViewModel = remember(user.id) {
        HomeViewModel(
            taskRepository,
            notificationRepository,
            conversationRepository,
            user,
            assistantRepository,
            demandRepository,
            purchaseOrderRepository,
            wmsRepository
        )
    }
    val searchViewModel = remember(user.id) { SearchViewModel(searchRepository) }
    val notificationViewModel = remember(user.id) {
        NotificationViewModel(notificationRepository, taskRepository, conversationRepository, user)
    }
    val conversationViewModel = remember(user.id) {
        ConversationViewModel(
            conversationRepository, taskRepository, projectRepository,
            attachmentRepository, userRepository, user
        )
    }
    val projectUiState by projectViewModel.uiState.collectAsState()
    val projectConversationViewModel = remember(
        user.id,
        projectUiState.selectedProject?.id,
        selected == NavigationDestination.PROJECTS
    ) {
        ConversationViewModel(
            conversationRepository, taskRepository, projectRepository,
            attachmentRepository, userRepository, user
        )
    }
    DisposableEffect(conversationViewModel) {
        onDispose { conversationViewModel.close() }
    }
    DisposableEffect(projectConversationViewModel) {
        onDispose { projectConversationViewModel.close() }
    }
    DisposableEffect(notificationViewModel) {
        onDispose { notificationViewModel.close() }
    }
    androidx.compose.runtime.LaunchedEffect(notificationViewModel) {
        notificationViewModel.uiState.collect { state ->
            if (!state.isLoading) {
                homeViewModel.onNotificationsUpdated(state.notifications)
                taskViewModel.onNotificationsUpdated(state.notifications)
            }
        }
    }
    val wmsViewModel = if (NavigationDestination.WMS in destinations) {
        remember(user.id) { WmsViewModel(wmsRepository, user.id, purchaseOrderRepository, supplierRepository, demandRepository) }
    } else {
        null
    }
    val bomViewModel = if (NavigationDestination.BOM in destinations) {
        remember(user) { BomViewModel(bomRepository, wmsRepository, userRepository, user) }
    } else {
        null
    }
    val productionViewModel = if (NavigationDestination.PRODUCTION in destinations) {
        remember(user) {
            ProductionViewModel(
                productionRepository,
                projectRepository,
                bomRepository,
                userRepository,
                user,
                demandRepository
            )
        }
    } else {
        null
    }
    val canReadSuppliers = user.hasPermission("suppliers", "read")
    val supplierViewModel = if (NavigationDestination.DEMANDS in destinations && canReadSuppliers) {
        remember(user) {
            SupplierViewModel(
                supplierRepository,
                demandRepository,
                wmsRepository,
                userRepository,
                documentRepository,
                user
            )
        }
    } else {
        null
    }
    val purchaseOrderViewModel = if (NavigationDestination.DEMANDS in destinations && canReadSuppliers) {
        remember(user) {
            PurchaseOrderViewModel(
                purchaseOrderRepository,
                supplierRepository,
                userRepository,
                user
            )
        }
    } else {
        null
    }
    val supplierInvoiceRepository: org.example.project.data.SupplierInvoiceRepository = koinInject()
    val supplierInvoiceViewModel = if (NavigationDestination.DEMANDS in destinations &&
        (canReadSuppliers || user.hasPermission("invoices", "read") || user.hasPermission("invoices", "manage"))
    ) {
        remember(user) {
            org.example.project.ui.supplier.SupplierInvoiceViewModel(
                supplierInvoiceRepository,
                documentRepository,
                wmsRepository,
                user
            )
        }
    } else {
        null
    }
    val demandViewModel = if (NavigationDestination.DEMANDS in destinations &&
        listOf("demands:create", "demands:read_any", "suppliers:read", "suppliers:offer", "suppliers:order")
            .any { user.hasPermission(it.substringBefore(':'), it.substringAfter(':')) }
    ) {
        remember(user) {
            DemandViewModel(
                demandRepository,
                wmsRepository,
                projectRepository,
                bomRepository,
                supplierRepository,
                documentRepository,
                user
            )
        }
    } else {
        null
    }
    var presence by remember(user.id) { mutableStateOf<PresenceSnapshotDto?>(null) }
    val presenceRefresh = remember(user.id) { Channel<Unit>(Channel.CONFLATED) }
    androidx.compose.runtime.LaunchedEffect(user.id, erpEventsClient) {
        // Serialize requests, coalesce bursts and recover from missed socket events.
        while (true) {
            val snapshot = erpEventsClient.fetchOnlineSnapshot()
            if (snapshot != null) presence = snapshot
            withTimeoutOrNull(if (snapshot == null) 5_000L else 60_000L) { presenceRefresh.receive() }
            delay(200L)
            presenceRefresh.tryReceive()
        }
    }
    val documentViewModel = remember(user) {
        DocumentViewModel(documentRepository, projectRepository, userRepository, user)
    }
    val adminViewModel = if (NavigationDestination.ADMIN in destinations) {
        remember(user.id) { AdminViewModel(adminRepository, user) }
    } else {
        null
    }
    androidx.compose.runtime.LaunchedEffect(
        user.id,
        wmsViewModel,
        bomViewModel,
        demandViewModel,
        supplierViewModel,
        purchaseOrderViewModel,
        supplierInvoiceViewModel,
        productionViewModel,
        documentViewModel,
        adminViewModel
    ) {
        erpEventsClient.observeEvents().collect { event ->
            when (event.domain) {
                ErpEventDomain.TASK -> {
                    homeViewModel.loadTasks()
                    taskViewModel.loadTasks()
                    taskViewModel.uiState.value.selectedTask?.id?.let { taskViewModel.refreshSelectedTask(it) }
                    homeViewModel.loadActionQueue()
                }
                ErpEventDomain.PROJECT -> {
                    projectViewModel.loadProjects()
                    homeViewModel.loadActionQueue()
                }
                ErpEventDomain.WMS -> {
                    wmsViewModel?.loadWarehouses()
                    wmsViewModel?.loadNomenclature()
                    wmsViewModel?.loadStock()
                    wmsViewModel?.loadReservations()
                    wmsViewModel?.loadReceipts()
                    wmsViewModel?.loadExpectedReceipts()
                    wmsViewModel?.loadMovementsAndLowStock()
                    demandViewModel?.loadDemands()
                    demandViewModel?.refreshSelectedDemandIfOpen()
                    purchaseOrderViewModel?.refreshOnOpen()
                    homeViewModel.loadActionQueue()
                }
                ErpEventDomain.DEMAND -> {
                    demandViewModel?.loadDemands()
                    demandViewModel?.refreshSelectedDemandIfOpen()
                    purchaseOrderViewModel?.refreshOnOpen()
                    projectViewModel.loadProjects()
                    homeViewModel.loadActionQueue()
                }
                ErpEventDomain.SUPPLIER -> {
                    supplierViewModel?.loadSuppliers()
                    supplierViewModel?.loadOffers()
                    supplierViewModel?.loadClaims()
                    supplierViewModel?.refreshComparison()
                    demandViewModel?.loadDemands()
                    demandViewModel?.refreshSelectedDemandIfOpen()
                    purchaseOrderViewModel?.refreshOnOpen()
                    wmsViewModel?.loadExpectedReceipts()
                    wmsViewModel?.loadReceipts()
                    if (supplierInvoiceViewModel?.canRead() == true) {
                        supplierInvoiceViewModel.load()
                    }
                    homeViewModel.loadActionQueue()
                }
                ErpEventDomain.PRODUCTION -> {
                    productionViewModel?.loadOrders()
                    productionViewModel?.refreshSelectedOrder()
                    wmsViewModel?.loadStock()
                    homeViewModel.loadActionQueue()
                }
                ErpEventDomain.BOM -> {
                    bomViewModel?.loadModels()
                    bomViewModel?.refreshCurrentRevision()
                }
                ErpEventDomain.DOCUMENT -> {
                    documentViewModel.loadDocuments()
                    documentViewModel.refreshSelectedDocument()
                }
                ErpEventDomain.APPROVAL -> {
                    documentViewModel.loadDocuments()
                    documentViewModel.refreshSelectedDocument()
                    purchaseOrderViewModel?.refreshOnOpen()
                    demandViewModel?.loadDemands()
                    demandViewModel?.refreshSelectedDemandIfOpen()
                    homeViewModel.loadActionQueue()
                }
                ErpEventDomain.ADMIN -> {
                    adminViewModel?.loadAll()
                }
                ErpEventDomain.PRESENCE -> presenceRefresh.trySend(Unit)
            }
        }
    }

    val onOpenTask: (Long) -> Unit = { taskId ->
        val cached = taskViewModel.uiState.value.tasks.find { it.id == taskId }
        if (cached != null) {
            taskViewModel.selectTask(cached)
        } else {
            taskViewModel.openTaskById(taskId)
        }
        selected = NavigationDestination.TASKS
    }
    val onOpenProject: (Long) -> Unit = { projectId ->
        projectViewModel.openProjectById(projectId)
        selected = NavigationDestination.PROJECTS
    }
    val onOpenConversation: (Long) -> Unit = { conversationId ->
        conversationViewModel.openConversationById(conversationId)
        selected = NavigationDestination.CHAT
    }
    val onOpenContract: (Long) -> Unit = { projectId ->
        projectViewModel.requestContract(projectId)
        selected = NavigationDestination.PROJECTS
    }
    val onOpenProjectChat: (Long) -> Unit = { projectId ->
        projectViewModel.openProjectById(projectId)
        projectViewModel.selectDetailTab(ProjectTab.DISCUSSION)
        selected = NavigationDestination.PROJECTS
    }
    val onOpenDocument: (Long) -> Unit = { documentId ->
        documentViewModel.selectDocument(documentId)
        selected = NavigationDestination.DOCUMENTS
    }
    var supplyTab by remember(user.id) { mutableStateOf(org.example.project.ui.supplier.SupplyTab.DEMANDS) }
    val onOpenDemand: (Long) -> Unit = { demandId ->
        if (NavigationDestination.DEMANDS in destinations) {
            supplyTab = org.example.project.ui.supplier.SupplyTab.DEMANDS
            demandViewModel?.selectDemand(demandId)
            selected = NavigationDestination.DEMANDS
        }
    }
    val onOpenPurchaseOrder: (Long, String) -> Unit = { orderId, notificationType ->
        if (notificationType.equals("PURCHASE_ORDER_PAID", ignoreCase = true) && NavigationDestination.WMS in destinations) {
            wmsViewModel?.selectTab(org.example.project.ui.wms.WmsTab.RECEIPTS)
            wmsViewModel?.loadExpectedReceipts()
            selected = NavigationDestination.WMS
        } else if (NavigationDestination.DEMANDS in destinations && purchaseOrderViewModel != null) {
            supplyTab = org.example.project.ui.supplier.SupplyTab.ORDERS
            purchaseOrderViewModel.selectTab(org.example.project.ui.supplier.PurchaseOrderTab.ORDERS)
            purchaseOrderViewModel.selectOrder(orderId)
            selected = NavigationDestination.DEMANDS
        } else if (NavigationDestination.WMS in destinations) {
            wmsViewModel?.selectTab(org.example.project.ui.wms.WmsTab.RECEIPTS)
            wmsViewModel?.loadExpectedReceipts()
            selected = NavigationDestination.WMS
        }
    }
    val onOpenNomenclature: (Long) -> Unit = { nomenclatureId ->
        if (NavigationDestination.WMS in destinations) {
            // Найденная позиция открывается карточкой, а не просто разделом.
            wmsViewModel?.openNomenclature(nomenclatureId)
            selected = NavigationDestination.WMS
        } else if (NavigationDestination.BOM in destinations) {
            selected = NavigationDestination.BOM
        }
    }
    val onOpenUser: (Long) -> Unit = { userId ->
        if (NavigationDestination.ADMIN in destinations) {
            adminViewModel?.selectUser(userId)
            selected = NavigationDestination.ADMIN
        }
    }
    val onOpenSupplier: (Long) -> Unit = { supplierId ->
        if (NavigationDestination.DEMANDS in destinations && supplierViewModel != null) {
            supplyTab = org.example.project.ui.supplier.SupplyTab.SUPPLIERS
            supplierViewModel.selectSupplier(supplierId)
            selected = NavigationDestination.DEMANDS
        }
    }
    val onOpenReceipt: (Long) -> Unit = { receiptId ->
        if (NavigationDestination.WMS in destinations) {
            wmsViewModel?.selectTab(org.example.project.ui.wms.WmsTab.RECEIPTS)
            wmsViewModel?.openReceipt(receiptId)
            selected = NavigationDestination.WMS
        }
    }
    val onOpenProductionOrder: (Long) -> Unit = { orderId ->
        if (NavigationDestination.PRODUCTION in destinations) {
            productionViewModel?.openOrder(orderId)
            selected = NavigationDestination.PRODUCTION
        }
    }

    // Реактивные звуковые и всплывающие уведомления с прямым переходом к сущности.
    androidx.compose.runtime.LaunchedEffect(notificationViewModel) {
        var seenNotificationId = -1L
        notificationViewModel.uiState.collect { state ->
            if (state.isLoading) return@collect
            val maxId = state.notifications.maxOfOrNull { it.id } ?: 0L
            if (seenNotificationId == -1L) {
                seenNotificationId = maxId
                return@collect
            }
            val fresh = state.notifications.filter { !it.isRead && it.id > seenNotificationId }
            if (fresh.isEmpty()) return@collect
            seenNotificationId = maxId
            val latest = fresh.maxByOrNull { it.id } ?: return@collect
            val prefs = UserPreferencesStore.state.value
            val isMention = latest.type.contains("MENTION", ignoreCase = true) || latest.title.contains("@")
            if (prefs.mentionOnlyNotifications && !isMention) return@collect

            if (prefs.soundNotifications) {
                org.example.project.ui.home.BrowserNotifications.playSound()
            }
            val prefix = when {
                latest.entityType.equals("CONVERSATION", ignoreCase = true) -> "Сообщение"
                latest.entityType.equals("TASK", ignoreCase = true) -> "Задача"
                latest.entityType.equals("PROJECT", ignoreCase = true) && latest.type.startsWith("CONTRACT_") -> "Договор"
                latest.entityType.equals("PROJECT", ignoreCase = true) -> "Проект"
                latest.entityType.equals("DEMAND", ignoreCase = true) -> "Заявка"
                latest.entityType.equals("PURCHASE_ORDER", ignoreCase = true) -> "Заказ"
                latest.entityType.equals("DOCUMENT", ignoreCase = true) -> "Документ"
                else -> "Событие"
            }
            val messageText = "$prefix: ${latest.title.ifBlank { "Новое уведомление" }}"
            if (org.example.project.ui.home.BrowserNotifications.isGranted()) {
                org.example.project.ui.home.BrowserNotifications.show(messageText, "ERP «Авиаагрегат-Н»")
            }
            appScope.launch {
                val res = snackbarHostState.showSnackbar(
                    message = messageText,
                    actionLabel = "Открыть",
                    duration = androidx.compose.material3.SnackbarDuration.Long
                )
                if (res == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                    notificationViewModel.markRead(latest)
                    notificationViewModel.openNotification(
                        notification = latest,
                        onOpenTask = onOpenTask,
                        onOpenConversation = onOpenConversation,
                        onOpenProjectChat = onOpenProjectChat,
                        onOpenDemand = onOpenDemand,
                        onOpenPurchaseOrder = onOpenPurchaseOrder,
                        onOpenContract = onOpenContract,
                        onOpenProject = onOpenProject,
                        onOpenDocument = onOpenDocument
                    )
                }
            }
        }
    }

    // Адресная строка: состояние -> адрес (N-07).
    val wmsState = wmsViewModel?.uiState?.collectAsState()
    val openedNomenclatureId = wmsState?.value?.selectedNomenclature?.id
    // Карточка из адреса открывается асинхронно: пока она не открылась, адрес не перезаписывается.
    var pendingNomenclatureId by remember {
        mutableStateOf(
            parseAppRoute(BrowserHash.read())
                ?.takeIf { it.destination == NavigationDestination.WMS && NavigationDestination.WMS in destinations }
                ?.nomenclatureId
        )
    }
    val applyRoute: (AppRoute) -> Unit = { route ->
        if (route.destination in destinations) {
            selected = route.destination
            if (route.destination == NavigationDestination.WMS) {
                val current = wmsViewModel?.uiState?.value?.selectedNomenclature?.id
                if (route.nomenclatureId != null && route.nomenclatureId != current) {
                    pendingNomenclatureId = route.nomenclatureId
                    wmsViewModel?.openNomenclature(route.nomenclatureId)
                } else if (route.nomenclatureId == null && current != null) {
                    pendingNomenclatureId = null
                    wmsViewModel?.selectNomenclature(null)
                    wmsViewModel?.loadNomenclature()
                }
            }
        }
    }
    val currentApplyRoute by androidx.compose.runtime.rememberUpdatedState(applyRoute)
    androidx.compose.runtime.LaunchedEffect(Unit) {
        // Перезагрузка страницы с адресом карточки номенклатуры.
        val route = parseAppRoute(BrowserHash.read())
        if (route != null) currentApplyRoute(route)
    }
    DisposableEffect(Unit) {
        // «Назад/Вперёд» и ручная правка адреса: адрес -> состояние.
        val unsubscribe = BrowserHash.subscribe {
            parseAppRoute(BrowserHash.read())?.let(currentApplyRoute)
        }
        onDispose(unsubscribe)
    }
    androidx.compose.runtime.LaunchedEffect(pendingNomenclatureId) {
        if (pendingNomenclatureId != null) {
            kotlinx.coroutines.delay(5000)
            pendingNomenclatureId = null
        }
    }
    val routeInitial = remember { booleanArrayOf(true) }
    val currentRoute = AppRoute(
        selected,
        openedNomenclatureId.takeIf { selected == NavigationDestination.WMS }
    )
    androidx.compose.runtime.LaunchedEffect(currentRoute, pendingNomenclatureId) {
        val pending = pendingNomenclatureId
        if (pending != null && selected == NavigationDestination.WMS) {
            if (openedNomenclatureId == pending) pendingNomenclatureId = null
            if (openedNomenclatureId != pending) return@LaunchedEffect
        }
        val hash = currentRoute.toHash()
        if (BrowserHash.read() != hash) {
            // Первая запись заменяет пустой адрес, дальше каждый переход добавляет запись в историю.
            if (routeInitial[0]) BrowserHash.replace(hash) else BrowserHash.push(hash)
        }
        routeInitial[0] = false
    }

    var quickCreate by remember { mutableStateOf<QuickCreate?>(null) }
    val taskUiState by taskViewModel.uiState.collectAsState()
    val notificationUiState by notificationViewModel.uiState.collectAsState()
    val unreadNotifications = notificationUiState.notifications.count { !it.isRead }
    androidx.compose.runtime.LaunchedEffect(taskUiState.selectedTask, projectUiState.selectedProject) {
        // Созданная сущность открывается, диалог закрывается (как в разделах задач и проектов).
        if (quickCreate == QuickCreate.PROJECT && projectUiState.selectedProject != null) quickCreate = null
    }

    var sidebarCollapsed by remember { mutableStateOf(false) }
    var favoriteDestinations by remember { mutableStateOf(setOf(NavigationDestination.TASKS, NavigationDestination.PROJECTS)) }
    val onToggleFavorite: (NavigationDestination) -> Unit = { dest ->
        favoriteDestinations = if (dest in favoriteDestinations) {
            favoriteDestinations - dest
        } else {
            favoriteDestinations + dest
        }
    }
    val onOpenNotifications: () -> Unit = {
        selected = NavigationDestination.NOTIFICATIONS
    }
    val onBackFromNotifications: () -> Unit = {
        selected = NavigationDestination.HOME
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 900.dp
        val isCompact = maxWidth < 640.dp

        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopBar(
                    destination = selected,
                    user = user,
                    destinations = destinations,
                    showMenu = !isWide,
                    onSelect = { selected = it },
                    onLogout = onLogout,
                    onOpenNotifications = onOpenNotifications,
                    onOpenProfile = { selected = NavigationDestination.PROFILE },
                    searchViewModel = searchViewModel,
                    layout = HeaderLayout.forWidth(maxWidth.value.toInt()),
                    onOpenTask = onOpenTask,
                    onOpenProject = onOpenProject,
                    onOpenDocument = onOpenDocument,
                    onOpenNomenclature = onOpenNomenclature,
                    onOpenPurchaseOrder = { orderId -> onOpenPurchaseOrder(orderId, "") }
                        .takeIf { NavigationDestination.DEMANDS in destinations || NavigationDestination.WMS in destinations },
                    onOpenDemand = onOpenDemand.takeIf { NavigationDestination.DEMANDS in destinations },
                    onOpenUser = onOpenUser.takeIf { NavigationDestination.ADMIN in destinations },
                    onOpenSupplier = onOpenSupplier.takeIf {
                        NavigationDestination.DEMANDS in destinations && supplierViewModel != null
                    },
                    onOpenReceipt = onOpenReceipt.takeIf { NavigationDestination.WMS in destinations },
                    onOpenProductionOrder = onOpenProductionOrder.takeIf { NavigationDestination.PRODUCTION in destinations },
                    isFavorite = selected in favoriteDestinations,
                    onToggleFavorite = { onToggleFavorite(selected) },
                    unreadNotifications = unreadNotifications,
                    onlineUsersCount = presence?.onlineUserIds?.size ?: 0,
                    onlineUsers = presence?.onlineUsers.orEmpty(),
                    onRefreshOnlineUsers = { presenceRefresh.trySend(Unit) },
                    onCreateTask = {
                        selected = NavigationDestination.TASKS
                        quickCreate = QuickCreate.TASK
                    },
                    onCreateProject = {
                        selected = NavigationDestination.PROJECTS
                        if (projectUiState.createForm.ownerId == null) {
                            projectViewModel.updateCreateForm(projectUiState.createForm.copy(ownerId = user.id))
                        }
                        quickCreate = QuickCreate.PROJECT
                    }
                )
            },
            bottomBar = {
                if (isCompact) {
                    BottomNavigationBar(
                        destinations = destinations,
                        selected = selected,
                        onSelect = { selected = it }
                    )
                }
            },
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.inverseSurface,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = data.visuals.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.inverseOnSurface,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            val actionLabel = data.visuals.actionLabel
                            if (!actionLabel.isNullOrBlank()) {
                                Text(
                                    text = actionLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.inversePrimary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { data.performAction() }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        ) { padding ->
            Row(
                modifier = Modifier
                    .padding(padding)
                    .padding(top = 12.dp)
                    .fillMaxSize()
            ) {
                if (isWide) {
                    Sidebar(
                        destinations = destinations,
                        selected = selected,
                        onSelect = { selected = it },
                        collapsed = sidebarCollapsed,
                        onToggleCollapse = { sidebarCollapsed = !sidebarCollapsed },
                        favorites = favoriteDestinations.filter { it in destinations }
                    )
                }
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    MainContent(
                        destination = selected,
                        user = user,
                        onLogout = onLogout,
                        passwordChangeLoading = passwordChangeLoading,
                        passwordChangeError = passwordChangeError,
                        onChangePassword = onChangePassword,
                        onClearPasswordError = onClearPasswordError,
                        homeViewModel = homeViewModel,
                        projectViewModel = projectViewModel,
                        taskViewModel = taskViewModel,
                        notificationViewModel = notificationViewModel,
                        conversationViewModel = conversationViewModel,
                        projectConversationViewModel = projectConversationViewModel,
                        wmsViewModel = wmsViewModel,
                        bomViewModel = bomViewModel,
                        productionViewModel = productionViewModel,
                        demandViewModel = demandViewModel,
                        supplierViewModel = supplierViewModel,
                        purchaseOrderViewModel = purchaseOrderViewModel,
                        supplierInvoiceViewModel = supplierInvoiceViewModel,
                        supplyTab = supplyTab,
                        onSelectSupplyTab = { supplyTab = it },
                        documentViewModel = documentViewModel,
                        adminViewModel = adminViewModel,
                        onOpenTask = onOpenTask,
                        onOpenConversation = onOpenConversation,
                        onOpenProjectChat = onOpenProjectChat,
                        onOpenProject = onOpenProject,
                        onOpenDocument = onOpenDocument,
                        onOpenContract = onOpenContract,
                        onOpenDemand = onOpenDemand,
                        onOpenPurchaseOrder = onOpenPurchaseOrder,
                        onOpenNotifications = onOpenNotifications,
                        onBackFromNotifications = onBackFromNotifications,
                        onNavigateDestination = { target ->
                            when (target) {
                                "PURCHASE_ORDERS" -> if (NavigationDestination.DEMANDS in destinations) {
                                    supplyTab = org.example.project.ui.supplier.SupplyTab.ORDERS
                                    purchaseOrderViewModel?.selectTab(org.example.project.ui.supplier.PurchaseOrderTab.ORDERS)
                                    selected = NavigationDestination.DEMANDS
                                }
                                "SUPPLIERS" -> if (NavigationDestination.DEMANDS in destinations) {
                                    supplyTab = org.example.project.ui.supplier.SupplyTab.SUPPLIERS
                                    selected = NavigationDestination.DEMANDS
                                }
                                "DEMANDS" -> if (NavigationDestination.DEMANDS in destinations) {
                                    supplyTab = org.example.project.ui.supplier.SupplyTab.DEMANDS
                                    selected = NavigationDestination.DEMANDS
                                }
                                else -> runCatching { NavigationDestination.valueOf(target) }
                                    .getOrNull()
                                    ?.takeIf { it in destinations }
                                    ?.let { selected = it }
                            }
                        }
                    )
                }
            }
        }
        when (quickCreate) {
            QuickCreate.TASK -> org.example.project.ui.tasks.TaskCreateDialog(
                form = taskUiState.createForm,
                users = taskUiState.users,
                projects = taskUiState.projects,
                currentUser = user,
                error = taskUiState.createError,
                onFormChange = taskViewModel::updateCreateForm,
                onCreate = { taskViewModel.createTask(user.id) },
                onDismiss = { quickCreate = null }
            )
            QuickCreate.PROJECT -> org.example.project.ui.projects.ProjectCreateDialog(
                form = projectUiState.createForm,
                users = projectUiState.users,
                currentUser = user,
                error = projectUiState.createError,
                onFormChange = projectViewModel::updateCreateForm,
                onCreate = projectViewModel::createProject,
                onDismiss = { quickCreate = null }
            )
            null -> Unit
        }
    }
}

/** Быстрое создание из верхней панели: используются те же диалоги, что и в разделах. */
private enum class QuickCreate { TASK, PROJECT }

/* ------------------------------- Верхняя панель ------------------------------ */

internal fun headerName(fullName: String): String {
    val words = fullName.trim().split(' ').filter(String::isNotEmpty)
    return if (words.size < 3) fullName.trim() else words.first() + " " +
        words.drop(1).joinToString(" ") { it.take(1) + "." }
}

internal enum class HeaderLayout(val showTitle: Boolean, val showName: Boolean) {
    COMPACT(false, false), TABLET(false, false), DESKTOP(true, false), WIDE(true, true);

    companion object {
        fun forWidth(widthDp: Int): HeaderLayout = when {
            widthDp < 640 -> COMPACT
            widthDp < 900 -> TABLET
            widthDp < 1200 -> DESKTOP
            else -> WIDE
        }
    }
}

@Composable
private fun TopBar(
    destination: NavigationDestination,
    user: UserDto,
    destinations: List<NavigationDestination>,
    showMenu: Boolean,
    onSelect: (NavigationDestination) -> Unit,
    onLogout: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenProfile: () -> Unit,
    searchViewModel: SearchViewModel,
    layout: HeaderLayout,
    onOpenTask: (Long) -> Unit,
    onOpenProject: (Long) -> Unit,
    onOpenDocument: (Long) -> Unit,
    onOpenNomenclature: (Long) -> Unit,
    onOpenPurchaseOrder: ((Long) -> Unit)?,
    onOpenDemand: ((Long) -> Unit)?,
    onOpenUser: ((Long) -> Unit)?,
    onOpenSupplier: ((Long) -> Unit)?,
    onOpenReceipt: ((Long) -> Unit)?,
    onOpenProductionOrder: ((Long) -> Unit)?,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    unreadNotifications: Int,
    onlineUsersCount: Int = 0,
    onlineUsers: List<org.example.project.dto.OnlineUserDto> = emptyList(),
    onRefreshOnlineUsers: () -> Unit = {},
    onCreateTask: () -> Unit,
    onCreateProject: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val compact = layout == HeaderLayout.COMPACT
    val searchFocus = remember { FocusRequester() }
    var mobileSearch by remember(compact) { mutableStateOf(false) }
    val theme = LocalThemeController.current
    var menuExpanded by remember { mutableStateOf(false) }
    var userMenuExpanded by remember { mutableStateOf(false) }
    var onlineMenuExpanded by remember { mutableStateOf(false) }
    var quickActionsExpanded by remember { mutableStateOf(false) }

    @Composable
    fun SearchField(modifier: Modifier) {
        GlobalSearchBox(
            viewModel = searchViewModel,
            onOpenTask = onOpenTask,
            onOpenProject = onOpenProject,
            onOpenDocument = onOpenDocument,
            onOpenNomenclature = onOpenNomenclature,
            onOpenPurchaseOrder = onOpenPurchaseOrder,
            onOpenDemand = onOpenDemand,
            onOpenUser = onOpenUser,
            onOpenSupplier = onOpenSupplier,
            onOpenReceipt = onOpenReceipt,
            onOpenProductionOrder = onOpenProductionOrder,
            focusRequester = searchFocus,
            onClose = { mobileSearch = false },
            modifier = modifier
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(scheme.surface)
            .padding(horizontal = if (compact) 8.dp else 16.dp, vertical = if (compact) 6.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (mobileSearch) {
            SearchField(Modifier.weight(1f))
            LaunchedEffect(Unit) { searchFocus.requestFocus() }
            RoundIconButton(ErpIconGlyph.Close, "Закрыть поиск") {
                searchViewModel.clear()
                mobileSearch = false
            }
            return@Row
        }
        if (showMenu) {
            Box {
                RoundIconButton(glyph = ErpIconGlyph.Menu, contentDescription = "Меню разделов") { menuExpanded = true }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    destinations.forEach { dest ->
                        DropdownMenuItem(
                            text = { Text(dest.label) },
                            onClick = {
                                menuExpanded = false
                                onSelect(dest)
                            }
                        )
                    }
                }
            }
        }

        if (layout.showTitle) {
            Row(
                Modifier.width(if (destination.label.length > 14) 308.dp else 248.dp).padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RoundIconButton(ErpIconGlyph.Home, "На главную", tint = scheme.primary) {
                    onSelect(NavigationDestination.HOME)
                }
                ErpIcon(ErpIconGlyph.ChevronRight, tint = scheme.outline, modifier = Modifier.size(14.dp))
                Text(
                    text = destination.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp).weight(1f, fill = false)
                )
                FavoriteAction(isFavorite, onToggleFavorite)
            }
        } else {
            FavoriteAction(isFavorite, onToggleFavorite)
        }
        if (compact) {
            Spacer(Modifier.weight(1f))
            RoundIconButton(ErpIconGlyph.Search, "Поиск по системе") { mobileSearch = true }
        } else {
            Box(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                SearchField(Modifier.widthIn(max = 640.dp).fillMaxWidth())
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (NavigationDestination.TASKS in destinations || NavigationDestination.PROJECTS in destinations) {
                Box {
                    RoundIconButton(
                        glyph = ErpIconGlyph.Plus,
                        contentDescription = "Создать",
                        label = if (layout.showTitle) "Создать" else null,
                        onClick = { quickActionsExpanded = true }
                    )
                    // Только действия, которые создают запись; переходы по разделам — в меню навигации.
                    DropdownMenu(
                        expanded = quickActionsExpanded,
                        onDismissRequest = { quickActionsExpanded = false },
                        containerColor = scheme.surface,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.widthIn(min = 200.dp)
                    ) {
                        if (NavigationDestination.TASKS in destinations) {
                            DropdownMenuItem(
                                leadingIcon = { ErpIcon(ErpIconGlyph.Tasks, scheme.onSurfaceVariant, Modifier.size(18.dp)) },
                                text = { Text("Новая задача") },
                                onClick = {
                                    quickActionsExpanded = false
                                    onCreateTask()
                                }
                            )
                        }
                        if (NavigationDestination.PROJECTS in destinations) {
                            DropdownMenuItem(
                                leadingIcon = { ErpIcon(ErpIconGlyph.Projects, scheme.onSurfaceVariant, Modifier.size(18.dp)) },
                                text = { Text("Новый проект") },
                                onClick = {
                                    quickActionsExpanded = false
                                    onCreateProject()
                                }
                            )
                        }
                    }
                }
            }
            if (layout.showName) {
                Box(Modifier.padding(start = 12.dp)) {
                    val onlineInteraction = remember { MutableInteractionSource() }
                    val onlineShape = RoundedCornerShape(8.dp)
                    Row(
                        modifier = Modifier
                            .clip(onlineShape)
                            .background(if (onlineMenuExpanded) scheme.surfaceContainer else Color.Transparent)
                            .erpInteractive(onlineInteraction, onlineShape)
                            .clickable(interactionSource = onlineInteraction, indication = null) {
                                onlineMenuExpanded = true
                                onRefreshOnlineUsers()
                            }
                            .semantics {
                                role = Role.Button
                                contentDescription = "Пользователи в сети: $onlineUsersCount"
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.padding(end = 6.dp).size(7.dp)
                            .clip(RoundedCornerShape(50)).background(scheme.tertiary))
                        Text("В сети · ${onlineUsersCount.takeIf { it > 0 } ?: "—"}", modifier = Modifier.widthIn(min = 88.dp), style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant)
                    }
                    DropdownMenu(
                        expanded = onlineMenuExpanded,
                        onDismissRequest = { onlineMenuExpanded = false },
                        containerColor = scheme.surface,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.widthIn(min = 240.dp, max = 320.dp)
                    ) {
                        Text(
                            text = "Сейчас в сети ($onlineUsersCount)",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                        HorizontalDivider(color = scheme.outlineVariant)
                        if (onlineUsers.isEmpty()) {
                            Text(
                                text = "Загрузка списка...",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        } else {
                            onlineUsers.forEach { ou ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box {
                                        Avatar(name = ou.fullName, size = 28.dp)
                                        Box(
                                            Modifier
                                                .align(Alignment.BottomEnd)
                                                .size(8.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(scheme.tertiary)
                                                .border(1.dp, scheme.surface, RoundedCornerShape(50))
                                        )
                                    }
                                    Column(Modifier.weight(1f)) {
                                        val suffix = if (ou.id == user.id) " (вы)" else ""
                                        Text(
                                            text = ou.fullName + suffix,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = scheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "@${ou.login}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.width(if (compact) 0.dp else 8.dp))
            RoundIconButton(
                glyph = ErpIconGlyph.Bell,
                contentDescription = if (unreadNotifications > 0) "Уведомления, непрочитанных: $unreadNotifications" else "Уведомления",
                badge = unreadNotifications,
                onClick = onOpenNotifications
            )
            RoundIconButton(
                glyph = if (theme.isDark) ErpIconGlyph.Sun else ErpIconGlyph.Moon,
                contentDescription = if (theme.isDark) "Светлая тема" else "Тёмная тема",
                onClick = { theme.toggle() }
            )
            if (!compact) {
                Box(Modifier.padding(horizontal = 10.dp).width(1.dp).height(24.dp).background(scheme.outlineVariant))
            }
            Box {
                val userMenuInteraction = remember { MutableInteractionSource() }
                val userMenuShape = RoundedCornerShape(8.dp)
                Row(
                    modifier = Modifier
                        .clip(userMenuShape)
                        .background(if (userMenuExpanded) scheme.surfaceContainer else Color.Transparent)
                        .erpInteractive(userMenuInteraction, userMenuShape)
                        .clickable(interactionSource = userMenuInteraction, indication = null) {
                            userMenuExpanded = true
                        }
                        .semantics {
                            role = Role.Button
                            contentDescription = "Меню пользователя ${user.fullName}"
                        }
                        .padding(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Avatar(name = user.fullName, size = 32.dp)
                    if (layout.showName) {
                        Spacer(Modifier.width(9.dp))
                        Text(
                            text = headerName(user.fullName),
                            modifier = Modifier.widthIn(max = 164.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(" ▾", color = scheme.onSurfaceVariant)
                    }
                }
                DropdownMenu(
                    expanded = userMenuExpanded,
                    onDismissRequest = { userMenuExpanded = false },
                    containerColor = scheme.surface,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.widthIn(min = 216.dp, max = 288.dp)
                ) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Text(user.fullName, style = MaterialTheme.typography.titleSmall)
                        Text("@" + user.login, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        if (!layout.showName && onlineUsersCount > 0) {
                            Spacer(Modifier.height(6.dp))
                            Text("В сети · $onlineUsersCount", style = MaterialTheme.typography.labelMedium, color = scheme.tertiary)
                            onlineUsers.forEach { ou ->
                                val suffix = if (ou.id == user.id) " (вы)" else ""
                                Text(
                                    text = "• ${ou.fullName}$suffix",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = scheme.outlineVariant)
                    DropdownMenuItem(
                        leadingIcon = { ErpIcon(ErpIconGlyph.User, scheme.onSurfaceVariant, Modifier.size(18.dp)) },
                        text = { Text("Профиль") },
                        onClick = {
                            userMenuExpanded = false
                            onOpenProfile()
                        }
                    )
                    DropdownMenuItem(
                        leadingIcon = { ErpIcon(ErpIconGlyph.Logout, scheme.onSurfaceVariant, Modifier.size(18.dp)) },
                        text = { Text("Выйти") },
                        onClick = {
                            userMenuExpanded = false
                            onLogout()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun FavoriteAction(isFavorite: Boolean, onToggle: () -> Unit) {
    RoundIconButton(
        glyph = ErpIconGlyph.Star,
        contentDescription = favoriteContentDescription(isFavorite),
        tint = if (isFavorite) Brand.Amber else MaterialTheme.colorScheme.onSurfaceVariant,
        onClick = onToggle
    )
}

/**
 * Кнопка-иконка верхней панели с доступным именем и рамкой фокуса.
 * [label] добавляет подпись справа от значка, [badge] — счётчик в углу (0 — без счётчика).
 */
@Composable
private fun RoundIconButton(
    glyph: ErpIconGlyph,
    contentDescription: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    badge: Int = 0,
    tint: Color? = null,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(8.dp)
    val accent = tint ?: scheme.primary
    Box(contentAlignment = Alignment.TopEnd) {
        Row(
            modifier = modifier
                .height(40.dp)
                .then(if (label == null) Modifier.width(40.dp) else Modifier)
                .clip(shape)
                .background(
                    when {
                        pressed -> accent.copy(alpha = 0.24f)
                        hovered -> accent.copy(alpha = 0.17f)
                        label != null || glyph == ErpIconGlyph.Plus -> accent.copy(alpha = 0.10f)
                        else -> Color.Transparent
                    }
                )
                .erpInteractive(interaction, shape)
                .clickable(interactionSource = interaction, indication = null, onClick = onClick)
                .padding(horizontal = if (label == null) 0.dp else 12.dp)
                .semantics {
                    this.contentDescription = contentDescription
                    role = Role.Button
                },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ErpIcon(
                glyph = glyph,
                tint = tint ?: if (glyph == ErpIconGlyph.Plus) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            if (label != null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
        if (badge > 0) {
            Text(
                text = if (badge > 99) "99+" else badge.toString(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = scheme.onError,
                maxLines = 1,
                modifier = Modifier
                    .padding(top = 1.dp, end = 1.dp)
                    .heightIn(min = 16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(scheme.error)
                    .padding(horizontal = 5.dp)
            )
        }
    }
}

/* --------------------------------- Сайдбар ---------------------------------- */

@Composable
private fun Sidebar(
    destinations: List<NavigationDestination>,
    selected: NavigationDestination,
    onSelect: (NavigationDestination) -> Unit,
    collapsed: Boolean,
    onToggleCollapse: () -> Unit,
    favorites: List<NavigationDestination>
) {
    val palette = LocalBrandPalette.current
    Column(
        modifier = Modifier
            .width(if (collapsed) 76.dp else 256.dp)
            .fillMaxHeight()
            .padding(start = 12.dp, bottom = 12.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(palette.sidebarGradient.first())
    ) {
        // Название предприятия текстом (логотип не утверждён) и кнопка сворачивания.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = if (collapsed) 0.dp else 18.dp, end = if (collapsed) 0.dp else 8.dp, top = 16.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (collapsed) Arrangement.Center else Arrangement.SpaceBetween
        ) {
            if (!collapsed) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Авиаагрегат-Н",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1
                    )
                    Text(
                        text = "ERP · WMS · MES",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.62f)
                    )
                }
            }
            ErpIconButton(
                glyph = if (collapsed) ErpIconGlyph.Menu else ErpIconGlyph.ChevronLeft,
                contentDescription = if (collapsed) "Развернуть меню" else "Свернуть меню",
                onClick = onToggleCollapse,
                tint = Color.White.copy(alpha = 0.8f)
            )
        }

        val sidebarScroll = rememberScrollState()
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(sidebarScroll)
                    .padding(horizontal = 12.dp)
            ) {
                if (favorites.isNotEmpty()) {
                    if (!collapsed) {
                        Text(
                            text = "Избранное",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.62f),
                            modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp)
                        )
                    }
                    favorites.forEach { dest ->
                        SidebarItem(
                            destination = dest,
                            selected = dest == selected,
                            collapsed = collapsed,
                            onClick = { onSelect(dest) }
                        )
                        Spacer(Modifier.height(2.dp))
                    }
                }
                NavGroup.entries.forEach { group ->
                    val items = destinations.filter { it.group == group && it !in favorites }
                    if (items.isNotEmpty()) {
                        if (!collapsed) {
                            Text(
                                text = group.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.62f),
                                modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 3.dp)
                            )
                        } else {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                color = Color.White.copy(alpha = 0.10f)
                            )
                        }
                        items.forEach { dest ->
                            SidebarItem(
                                destination = dest,
                                selected = dest == selected,
                                collapsed = collapsed,
                                onClick = { onSelect(dest) }
                            )
                            Spacer(Modifier.height(2.dp))
                        }
                    }
                }
            }
        }
        if (sidebarScroll.canScrollForward && !collapsed) {
            Text(
                text = "↓ Прокрутите меню",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.72f),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.sidebarGradient.first())
                    .padding(vertical = 4.dp, horizontal = 16.dp)
            )
        }


    }
}

@Composable
private fun SidebarItem(
    destination: NavigationDestination,
    selected: Boolean,
    collapsed: Boolean = false,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(6.dp)
    // Текущий раздел: светлая подложка, полужирная подпись и янтарная метка слева.
    // Метка остаётся и в свёрнутом меню, поэтому текущее место видно не только по цвету.
    val background = when {
        selected -> Color.White.copy(alpha = 0.12f)
        pressed -> Color.White.copy(alpha = 0.10f)
        hovered -> Color.White.copy(alpha = 0.06f)
        else -> Color.Transparent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 32.dp)
            .clip(shape)
            .background(background)
            .erpInteractive(interaction, shape, focusColor = Brand.Signal)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .semantics {
                role = Role.Button
                this.selected = selected
                if (collapsed) contentDescription = destination.label
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(20.dp)
                .background(if (selected) Brand.Signal else Color.Transparent)
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(start = if (collapsed) 0.dp else 9.dp, end = if (collapsed) 3.dp else 10.dp),
            horizontalArrangement = if (collapsed) Arrangement.Center else Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ErpIcon(
                glyph = destination.glyph,
                tint = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(17.dp)
            )
            if (!collapsed) {
                Spacer(Modifier.width(11.dp))
                Text(
                    text = destination.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) Color.White else Color.White.copy(alpha = 0.80f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/* ---------------------------- Мобильная навигация ---------------------------- */

@Composable
private fun BottomNavigationBar(
    destinations: List<NavigationDestination>,
    selected: NavigationDestination,
    onSelect: (NavigationDestination) -> Unit
) {
    val palette = LocalBrandPalette.current
    val primary = remember(destinations) {
        listOf(
            NavigationDestination.HOME,
            NavigationDestination.TASKS,
            NavigationDestination.PROJECTS,
            NavigationDestination.NOTIFICATIONS
        ).filter { it in destinations }
    }
    val overflow = remember(destinations) { destinations - primary.toSet() }
    var menuExpanded by remember { mutableStateOf(false) }
    val overflowSelected = selected in overflow

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(palette.glassOverlay)
            .border(1.dp, palette.glassBorder.first(), RoundedCornerShape(10.dp))
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        primary.forEach { destination ->
            BottomItem(
                destination = destination,
                selected = destination == selected,
                onClick = { onSelect(destination) },
                modifier = Modifier.weight(1f)
            )
        }
        if (overflow.isNotEmpty()) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .semantics {
                            role = androidx.compose.ui.semantics.Role.Button
                            contentDescription = "Ещё разделы"
                        }
                        .clickable { menuExpanded = true }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    ErpIcon(
                        glyph = ErpIconGlyph.Grid,
                        tint = if (overflowSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Ещё",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (overflowSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    overflow.forEach { destination ->
                        DropdownMenuItem(
                            text = { Text(destination.label) },
                            onClick = {
                                menuExpanded = false
                                onSelect(destination)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomItem(
    destination: NavigationDestination,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .erpInteractive(interaction, shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .semantics {
                role = Role.Button
                this.selected = selected
            }
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(width = 38.dp, height = 28.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(
                    if (selected) {
                        Brush.linearGradient(destination.gradient)
                    } else {
                        Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            ErpIcon(
                glyph = destination.glyph,
                tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = destination.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/* --------------------------------- Контент ---------------------------------- */

@Composable
private fun MainContent(
    destination: NavigationDestination,
    user: UserDto,
    onLogout: () -> Unit,
    passwordChangeLoading: Boolean,
    passwordChangeError: ApiError?,
    onChangePassword: (String, String, String) -> Unit,
    onClearPasswordError: () -> Unit,
    homeViewModel: HomeViewModel,
    projectViewModel: ProjectViewModel,
    taskViewModel: TaskViewModel,
    notificationViewModel: NotificationViewModel,
    conversationViewModel: ConversationViewModel,
    projectConversationViewModel: ConversationViewModel,
    wmsViewModel: WmsViewModel?,
    bomViewModel: BomViewModel?,
    productionViewModel: ProductionViewModel?,
    demandViewModel: DemandViewModel?,
    supplierViewModel: SupplierViewModel?,
    purchaseOrderViewModel: PurchaseOrderViewModel?,
    supplierInvoiceViewModel: org.example.project.ui.supplier.SupplierInvoiceViewModel? = null,
    supplyTab: org.example.project.ui.supplier.SupplyTab = org.example.project.ui.supplier.SupplyTab.DEMANDS,
    onSelectSupplyTab: (org.example.project.ui.supplier.SupplyTab) -> Unit = {},
    documentViewModel: DocumentViewModel,
    adminViewModel: AdminViewModel?,
    onOpenTask: (Long) -> Unit,
    onOpenConversation: (Long) -> Unit,
    onOpenProjectChat: (Long) -> Unit,
    onOpenProject: (Long) -> Unit = {},
    onOpenDocument: (Long) -> Unit = {},
    onOpenContract: (Long) -> Unit,
    onOpenDemand: (Long) -> Unit,
    onOpenPurchaseOrder: (Long, String) -> Unit,
    onOpenNotifications: () -> Unit,
    onBackFromNotifications: () -> Unit,
    onNavigateDestination: (String) -> Unit
) {
    when (destination) {
        NavigationDestination.HOME -> HomeScreen(
            viewModel = homeViewModel,
            onOpenTask = onOpenTask,
            onOpenConversation = onOpenConversation,
            onOpenProjectChat = onOpenProjectChat,
            onOpenContract = onOpenContract,
            onOpenNotifications = onOpenNotifications,
            onOpenDemand = onOpenDemand,
            onCreateDemand = if (demandViewModel?.canCreate() == true) {
                {
                    onSelectSupplyTab(org.example.project.ui.supplier.SupplyTab.DEMANDS)
                    demandViewModel.navigateTo(org.example.project.ui.demand.DemandPage.LIST)
                    demandViewModel.showDialog(org.example.project.ui.demand.DemandDialog.CreateDemand)
                    onNavigateDestination("DEMANDS")
                }
            } else null,
            onNavigateDestination = onNavigateDestination
        )

        NavigationDestination.TASKS -> TasksScreen(
            currentUser = user,
            viewModel = taskViewModel
        )

        NavigationDestination.PROJECTS -> ProjectsScreen(
            currentUser = user,
            viewModel = projectViewModel,
            // Задача из вкладки «Задачи» проекта открывается в разделе задач.
            onOpenTask = onOpenTask,
            conversationViewModel = projectConversationViewModel
        )

        NavigationDestination.CHAT -> ConversationsScreen(
            viewModel = conversationViewModel,
            taskViewModel = taskViewModel,
            currentUser = user,
            onOpenTask = onOpenTask
        )

        NavigationDestination.ANALYTICS -> org.example.project.ui.analytics.AnalyticsScreen()

        NavigationDestination.WMS -> wmsViewModel?.let {
            WmsScreen(viewModel = it, currentUser = user)
        }

        NavigationDestination.BOM -> bomViewModel?.let {
            BomScreen(viewModel = it)
        }

        NavigationDestination.PRODUCTION -> productionViewModel?.let {
            ProductionScreen(viewModel = it)
        }

        NavigationDestination.DEMANDS -> org.example.project.ui.supplier.SupplyHubScreen(
            activeTab = supplyTab,
            onSelectTab = onSelectSupplyTab,
            currentUser = user,
            demandViewModel = demandViewModel,
            purchaseOrderViewModel = purchaseOrderViewModel,
            supplierInvoiceViewModel = supplierInvoiceViewModel,
            supplierViewModel = supplierViewModel,
            onOpenPurchaseOrder = { orderId -> onOpenPurchaseOrder(orderId, "") }
        )

        NavigationDestination.DOCUMENTS -> DocumentsScreen(viewModel = documentViewModel)

        NavigationDestination.NOTIFICATIONS -> NotificationScreen(
            viewModel = notificationViewModel,
            onOpenTask = onOpenTask,
            onOpenConversation = onOpenConversation,
            onOpenProjectChat = onOpenProjectChat,
            onOpenContract = onOpenContract,
            onBack = onBackFromNotifications,
            onOpenDemand = onOpenDemand,
            onOpenPurchaseOrder = onOpenPurchaseOrder,
            onOpenProject = onOpenProject,
            onOpenDocument = onOpenDocument
        )

        NavigationDestination.ADMIN -> adminViewModel?.let {
            AdminScreen(viewModel = it)
        }

        NavigationDestination.PROFILE -> ProfileScreen(
            user = user,
            onLogout = onLogout,
            passwordChangeLoading = passwordChangeLoading,
            passwordChangeError = passwordChangeError,
            onChangePassword = onChangePassword,
            onClearPasswordError = onClearPasswordError
        )
    }
}
