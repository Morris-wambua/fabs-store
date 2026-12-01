package com.morrislabs.fabs_store

import android.content.Intent
import android.app.Application
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.morrislabs.fabs_store.ui.screens.EmployeesScreen
import com.morrislabs.fabs_store.ui.screens.CreateExpertScreen
import com.morrislabs.fabs_store.ui.screens.EditExpertProfileScreen
import com.morrislabs.fabs_store.ui.screens.ExpertDetailsScreen
import com.morrislabs.fabs_store.ui.screens.HomeScreen
import com.morrislabs.fabs_store.ui.screens.LoginScreen
import com.morrislabs.fabs_store.ui.screens.RegisterScreen
import com.morrislabs.fabs_store.ui.screens.ResetPasswordScreen
import com.morrislabs.fabs_store.ui.screens.ReservationsScreen
import com.morrislabs.fabs_store.ui.screens.PrivacyPolicyScreen
import com.morrislabs.fabs_store.data.model.ReservationFilter
import com.morrislabs.fabs_store.ui.screens.services.AddServiceScreen
import com.morrislabs.fabs_store.ui.screens.services.ServiceDetailsScreen
import com.morrislabs.fabs_store.ui.screens.services.ServicesManagementListScreen
import com.morrislabs.fabs_store.ui.screens.DailyScheduleScreen
import com.morrislabs.fabs_store.ui.screens.SettingsScreen
import com.morrislabs.fabs_store.ui.screens.StoreProfileBusinessHoursScreen
import com.morrislabs.fabs_store.ui.screens.StoreProfileEditorScreen
import com.morrislabs.fabs_store.ui.screens.StoreProfileLocationEditorScreen
import com.morrislabs.fabs_store.ui.screens.SetupChecklistScreen
import com.morrislabs.fabs_store.ui.screens.TermsAndConditionsScreen
import com.morrislabs.fabs_store.ui.screens.chat.ChatScreen
import java.net.URLDecoder
import java.net.URLEncoder
import com.morrislabs.fabs_store.ui.screens.posts.CreatePostScreen
import com.morrislabs.fabs_store.ui.screens.posts.LiveStreamScreen
import com.morrislabs.fabs_store.ui.screens.posts.LiveStreamSummaryScreen
import com.morrislabs.fabs_store.ui.screens.posts.PostDetailScreen
import com.morrislabs.fabs_store.ui.screens.reviews.StoreReviewsScreen
import com.morrislabs.fabs_store.ui.screens.storeonboarding.BusinessHoursStepScreen
import com.morrislabs.fabs_store.ui.screens.storeonboarding.StoreInfoStepScreen
import com.morrislabs.fabs_store.ui.screens.storeonboarding.StoreLocationStepScreen
import com.morrislabs.fabs_store.ui.theme.FabsstoreTheme
import com.morrislabs.fabs_store.ui.viewmodel.ApplicationViewModelFactory
import com.morrislabs.fabs_store.ui.viewmodel.AuthViewModel
import com.morrislabs.fabs_store.ui.viewmodel.ChatViewModel
import com.morrislabs.fabs_store.ui.viewmodel.CreateStoreWizardViewModel
import com.morrislabs.fabs_store.ui.viewmodel.ServicesViewModel
import com.morrislabs.fabs_store.ui.viewmodel.StoreViewModel
import com.morrislabs.fabs_store.ui.viewmodel.PostViewModel
import com.morrislabs.fabs_store.ui.viewmodel.ReviewViewModel
import com.morrislabs.fabs_store.ui.viewmodel.WalletViewModel
import com.morrislabs.fabs_store.ui.screens.wallet.WalletScreen
import com.morrislabs.fabs_store.localization.ExchangeRateManager
import com.morrislabs.fabs_store.util.AuthenticationStateListener
import com.morrislabs.fabs_store.util.ClientConfig
import com.morrislabs.fabs_store.util.NotificationHelper
import com.morrislabs.fabs_store.util.SessionManager
import com.morrislabs.fabs_store.util.TokenManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val pendingDeepLinkRoute = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationHelper.createNotificationChannels(this)
        handleDeepLinkIntent(intent)
        lifecycleScope.launch {
            ExchangeRateManager.initialize(applicationContext)
            ExchangeRateManager.refreshIfStale(applicationContext)
        }
        setContent {
            FabsstoreTheme {
                StoreApp(
                    initialDeepLinkRoute = pendingDeepLinkRoute.value,
                    onDeepLinkConsumed = { pendingDeepLinkRoute.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLinkIntent(intent)
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme != "fabs-store" || uri.host != "reservations") return
        val filter = uri.getQueryParameter("filter")?.takeIf { it.isNotBlank() } ?: ReservationFilter.PENDING_APPROVAL.name
        pendingDeepLinkRoute.value = "reservations?filter=$filter"
    }
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun StoreApp(
    initialDeepLinkRoute: String? = null,
    onDeepLinkConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val viewModelFactory = remember(context) {
        ApplicationViewModelFactory(context.applicationContext as Application)
    }
    val authViewModel: AuthViewModel = viewModel(factory = viewModelFactory)
    val storeViewModel: StoreViewModel = viewModel(factory = viewModelFactory)
    val servicesViewModel: ServicesViewModel = viewModel(factory = viewModelFactory)
    val postViewModel: PostViewModel = viewModel(factory = viewModelFactory)
    val reviewViewModel: ReviewViewModel = viewModel(factory = viewModelFactory)
    val chatViewModel: ChatViewModel = viewModel(factory = viewModelFactory)
    val walletViewModel: WalletViewModel = viewModel(factory = viewModelFactory)
    val uiScope = rememberCoroutineScope()
    val tokenManager = remember(context) { TokenManager.getInstance(context) }
    var isLoggedIn by remember { mutableStateOf(authViewModel.isLoggedIn()) }
    val sessionManager = remember(context) {
        SessionManager(context) {
            uiScope.launch(Dispatchers.Main) {
                authViewModel.logout()
                isLoggedIn = false
                navController.navigate("login") {
                    popUpTo(navController.graph.id) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }
    var sessionMonitorJob by remember { mutableStateOf<Job?>(null) }

    // Request POST_NOTIFICATIONS permission on Android 13+
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val notificationPermissionState = com.google.accompanist.permissions.rememberPermissionState(
            android.Manifest.permission.POST_NOTIFICATIONS
        )
        LaunchedEffect(Unit) {
            if (!notificationPermissionState.status.isGranted) {
                notificationPermissionState.launchPermissionRequest()
            }
        }
    }

    LaunchedEffect(Unit) {
        isLoggedIn = authViewModel.isLoggedIn()
        
        // Register auth state listener for session expiration
        ClientConfig.authStateListener = AuthenticationStateListener {
            // User session has expired - log them out
            // This callback may be invoked from background network thread, must switch to Main dispatcher
            uiScope.launch(Dispatchers.Main) {
                authViewModel.logout()
                isLoggedIn = false
                navController.navigate("login") {
                    popUpTo(navController.graph.id) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }

    LaunchedEffect(isLoggedIn) {
        if (!isLoggedIn) {
            navController.navigate("login") {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(isLoggedIn, initialDeepLinkRoute) {
        if (isLoggedIn && !initialDeepLinkRoute.isNullOrBlank()) {
            navController.navigate(initialDeepLinkRoute) {
                launchSingleTop = true
            }
            onDeepLinkConsumed()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    sessionMonitorJob?.cancel()
                    sessionMonitorJob = uiScope.launch {
                        while (isActive) {
                            val currentlyLoggedIn = tokenManager.isLoggedIn()
                            if (isLoggedIn != currentlyLoggedIn) {
                                isLoggedIn = currentlyLoggedIn
                            }
                            if (currentlyLoggedIn) {
                                sessionManager.enforceSession()
                            }
                            delay(sessionManager.nextCheckDelayMs())
                        }
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    sessionMonitorJob?.cancel()
                    sessionMonitorJob = null
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            sessionMonitorJob?.cancel()
            sessionMonitorJob = null
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    NavHost(
        navController = navController,
        startDestination = if (isLoggedIn) "home" else "login",
        modifier = Modifier.fillMaxSize()
    ) {
        composable("login") {
            LoginScreen(
                onNavigateToRegister = { navController.navigate("register") },
                onNavigateToTerms = { navController.navigate("terms_conditions") },
                onNavigateToPrivacy = { navController.navigate("privacy_policy") },
                onLoginSuccess = { userId ->
                    isLoggedIn = true
                    navController.navigate("home") {
                        popUpTo("login") { inclusive = true }
                    }
                },
                onForgotPassword = {
                    navController.navigate("forgot_password")
                },
                authViewModel = authViewModel
            )
        }

        composable("register") {
            RegisterScreen(
                onNavigateToLogin = { navController.navigate("login") { popUpTo("register") { inclusive = true } } },
                onNavigateToTerms = { navController.navigate("terms_conditions") },
                onNavigateToPrivacy = { navController.navigate("privacy_policy") },
                onRegisterSuccess = { userId ->
                    isLoggedIn = true
                    navController.navigate("home") {
                        popUpTo("register") { inclusive = true }
                    }
                },
                authViewModel = authViewModel
            )
        }

        composable("forgot_password") {
            ResetPasswordScreen(
                onNavigateBack = { navController.popBackStack() },
                authViewModel = authViewModel
            )
        }

        composable("home") {
            HomeScreen(
                onNavigateToReservations = { navController.navigate("reservations") },
                onNavigateToEmployees = { navController.navigate("employees") },
                onNavigateToServices = { navController.navigate("services") },
                onNavigateToSettings = { navController.navigate("settings") },
                onNavigateToStoreProfile = { navController.navigate("store_profile_editor") },
                onNavigateToCreateStore = { navController.navigate("create_store") },
                onNavigateToExpertDetails = { expertId ->
                    navController.navigate("expert_details/$expertId")
                },
                onNavigateToCreateExpert = { storeId ->
                    navController.navigate("create_expert/$storeId")
                },
                onNavigateToDailySchedule = { navController.navigate("daily_schedule") },
                onNavigateToCreatePost = { navController.navigate("create_post") },
                onNavigateToPostDetail = { postId ->
                    navController.navigate("post_detail/$postId")
                },
                onNavigateToReviews = { navController.navigate("store_reviews") },
                onNavigateToChecklist = { navController.navigate("setup_checklist") },
                onNavigateToWallet = { navController.navigate("wallet") },
                onNavigateToChat = { conversationId, customerName ->
                    val encodedName = URLEncoder.encode(customerName, "UTF-8")
                    navController.navigate("chat/$conversationId/$encodedName")
                },
                onLogout = {
                    authViewModel.logout()
                    storeViewModel.resetAllStates()
                    isLoggedIn = false
                    navController.navigate("login") {
                        popUpTo("home") { inclusive = true }
                    }
                },
                storeViewModel = storeViewModel,
                postViewModel = postViewModel,
                reviewViewModel = reviewViewModel,
                chatViewModel = chatViewModel
            )
        }

        composable("store_profile_editor") {
            StoreProfileEditorScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToEditLocation = {
                    navController.navigate("store_profile_editor/location")
                },
                onNavigateToBusinessHours = {
                    navController.navigate("store_profile_editor/hours")
                }
            )
        }

        composable("store_profile_editor/location") {
            StoreProfileLocationEditorScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable("store_profile_editor/hours") {
            StoreProfileBusinessHoursScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        navigation(
            startDestination = "create_store/info",
            route = "create_store"
        ) {
            composable("create_store/info") { backStackEntry ->
                val parentEntry = remember(navController) {
                    navController.getBackStackEntry("create_store")
                }
                val wizardViewModel: CreateStoreWizardViewModel = viewModel(
                    viewModelStoreOwner = parentEntry,
                    factory = viewModelFactory
                )
                StoreInfoStepScreen(
                    wizardViewModel = wizardViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateNext = { navController.navigate("create_store/location") }
                )
            }

            composable("create_store/location") { backStackEntry ->
                val parentEntry = remember(navController) {
                    navController.getBackStackEntry("create_store")
                }
                val wizardViewModel: CreateStoreWizardViewModel = viewModel(
                    viewModelStoreOwner = parentEntry,
                    factory = viewModelFactory
                )
                StoreLocationStepScreen(
                    wizardViewModel = wizardViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateNext = { navController.navigate("create_store/hours") }
                )
            }

            composable("create_store/hours") { backStackEntry ->
                val parentEntry = remember(navController) {
                    navController.getBackStackEntry("create_store")
                }
                val wizardViewModel: CreateStoreWizardViewModel = viewModel(
                    viewModelStoreOwner = parentEntry,
                    factory = viewModelFactory
                )
                BusinessHoursStepScreen(
                    wizardViewModel = wizardViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onStoreCreated = {
                        navController.navigate("setup_checklist") {
                            popUpTo("create_store") { inclusive = true }
                        }
                    }
                )
            }
        }

        composable("setup_checklist") {
            SetupChecklistScreen(
                onNavigateBack = {
                    navController.navigate("home") {
                        popUpTo("setup_checklist") { inclusive = true }
                    }
                },
                onNavigateToServices = { navController.navigate("services") },
                onNavigateToCreateExpert = { storeId ->
                    navController.navigate("create_expert/$storeId")
                },
                onNavigateToCreatePost = {
                    navController.navigate("create_post")
                }
            )
        }

        composable(
            route = "reservations?filter={filter}",
            arguments = listOf(
                navArgument("filter") {
                    type = NavType.StringType
                    defaultValue = ReservationFilter.PENDING_APPROVAL.name
                }
            )
        ) { backStackEntry ->
            val initialFilter = backStackEntry.arguments
                ?.getString("filter")
                ?.let { runCatching { ReservationFilter.valueOf(it) }.getOrNull() }
                ?: ReservationFilter.PENDING_APPROVAL
            ReservationsScreen(
                initialFilter = initialFilter,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable("employees") {
            EmployeesScreen(
                onNavigateBack = { navController.popBackStack() },
                onExpertSelected = { expertId ->
                    navController.navigate("expert_details/$expertId")
                },
                onNavigateToCreateExpert = { storeId ->
                    navController.navigate("create_expert/$storeId")
                },
                storeViewModel = storeViewModel
            )
        }

        composable("expert_details/{expertId}") { backStackEntry ->
            val expertId = backStackEntry.arguments?.getString("expertId") ?: ""
            ExpertDetailsScreen(
                expertId = expertId,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToEditExpert = { id, storeId ->
                    navController.navigate("edit_expert/$id/$storeId")
                }
            )
        }

        composable("edit_expert/{expertId}/{storeId}") { backStackEntry ->
            val expertId = backStackEntry.arguments?.getString("expertId") ?: ""
            val storeId = backStackEntry.arguments?.getString("storeId") ?: ""
            EditExpertProfileScreen(
                expertId = expertId,
                storeId = storeId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable("create_expert/{storeId}") { backStackEntry ->
            val storeId = backStackEntry.arguments?.getString("storeId") ?: ""
            CreateExpertScreen(
                storeId = storeId,
                onNavigateBack = { navController.popBackStack() },
                onExpertCreated = {
                    navController.popBackStack()
                }
            )
        }

        composable("services") {
            ServicesManagementListScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToAddService = { navController.navigate("add_service") },
                onNavigateToServiceDetails = { serviceId ->
                    navController.navigate("service_details/$serviceId")
                },
                storeViewModel = storeViewModel,
                servicesViewModel = servicesViewModel
            )
        }

        composable("add_service") {
            AddServiceScreen(
                onNavigateBack = { navController.popBackStack() },
                onServiceSaved = { navController.popBackStack() },
                storeViewModel = storeViewModel,
                servicesViewModel = servicesViewModel
            )
        }

        composable("service_details/{serviceId}") { backStackEntry ->
            val serviceId = backStackEntry.arguments?.getString("serviceId") ?: ""
            val servicesState by servicesViewModel.servicesState.collectAsState()
            val existingService = (servicesState as? com.morrislabs.fabs_store.ui.viewmodel.ServicesViewModel.ServicesState.Success)
                ?.services?.find { it.id == serviceId }
            if (existingService != null) {
                ServiceDetailsScreen(
                    service = existingService,
                    onNavigateBack = { navController.popBackStack() },
                    onServiceSaved = { navController.popBackStack() },
                    storeViewModel = storeViewModel,
                    servicesViewModel = servicesViewModel
                )
            }
        }

        composable("settings") {
            SettingsScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToStoreProfile = { navController.navigate("store_profile_editor") },
                onNavigateToTerms = { navController.navigate("terms_conditions") },
                onNavigateToPrivacy = { navController.navigate("privacy_policy") },
                onLogout = {
                    authViewModel.logout()
                    isLoggedIn = false
                    navController.navigate("login") {
                        popUpTo("home") { inclusive = true }
                    }
                },
                authViewModel = authViewModel
            )
        }

        composable("terms_conditions") {
            TermsAndConditionsScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable("privacy_policy") {
            PrivacyPolicyScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable("daily_schedule") {
            DailyScheduleScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable("store_reviews") {
            val storeState by storeViewModel.storeState.collectAsState()
            val storeId = (storeState as? com.morrislabs.fabs_store.ui.viewmodel.StoreViewModel.StoreState.Success)?.data?.id.orEmpty()
            StoreReviewsScreen(
                storeId = storeId,
                onNavigateBack = { navController.popBackStack() },
                reviewViewModel = reviewViewModel
            )
        }

        composable("wallet") {
            val storeState by storeViewModel.storeState.collectAsState()
            val storeId = (storeState as? com.morrislabs.fabs_store.ui.viewmodel.StoreViewModel.StoreState.Success)?.data?.id.orEmpty()
            WalletScreen(
                storeId = storeId,
                walletViewModel = walletViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable("create_post") {
            val storeState by storeViewModel.storeState.collectAsState()
            val storeId = (storeState as? com.morrislabs.fabs_store.ui.viewmodel.StoreViewModel.StoreState.Success)?.data?.id.orEmpty()
            CreatePostScreen(
                storeId = storeId,
                postViewModel = postViewModel,
                onNavigateBack = { navController.popBackStack() },
                onPostCreated = { navController.popBackStack() },
                onNavigateToLiveStream = { navController.navigate("live_stream") }
            )
        }

        composable("post_detail/{postId}") { backStackEntry ->
            val postId = backStackEntry.arguments?.getString("postId") ?: ""
            PostDetailScreen(
                postId = postId,
                postViewModel = postViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable("live_stream") {
            LiveStreamScreen(
                onEndLive = {
                    navController.navigate("live_stream_summary") {
                        popUpTo("live_stream") { inclusive = true }
                    }
                },
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable("live_stream_summary") {
            LiveStreamSummaryScreen(
                onNavigateToPost = { navController.popBackStack() },
                onDone = {
                    navController.navigate("home") {
                        popUpTo("live_stream_summary") { inclusive = true }
                    }
                }
            )
        }

        composable("chat/{conversationId}/{customerName}") { backStackEntry ->
            val conversationId = backStackEntry.arguments?.getString("conversationId") ?: ""
            val customerName = URLDecoder.decode(
                backStackEntry.arguments?.getString("customerName") ?: "Customer", "UTF-8"
            )
            val storeState by storeViewModel.storeState.collectAsState()
            val storeId = (storeState as? com.morrislabs.fabs_store.ui.viewmodel.StoreViewModel.StoreState.Success)?.data?.id.orEmpty()
            ChatScreen(
                conversationId = conversationId,
                customerName = customerName,
                storeId = storeId,
                chatViewModel = chatViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
