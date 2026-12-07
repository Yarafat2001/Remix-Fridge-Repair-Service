package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.HomeRepairService
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.HomeRepairService
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ai.configureAppCheck
import com.example.auth.authStateFlow
import com.example.data.model.BookingStatus
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.UserRole
import com.example.data.repository.AppPreferencesRepository
import com.example.data.repository.ApprovedTechnicianRepository
import com.example.data.repository.BookingRepository
import com.example.data.repository.UserProfileRepository
import com.example.location.BangladeshGpsResult
import com.example.location.BangladeshLocationHelper
import com.example.location.TechnicianLocationServiceState
import com.example.location.TechnicianLocationTrackingService
import com.example.notifications.IncomingBookingAlertManager
import com.example.ui.components.IncomingBookingAlertBanner
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BookingFlowScreen
import com.example.ui.screens.BookingTrackingScreen
import com.example.ui.screens.BookingsScreen
import com.example.ui.screens.HomeServicesScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.TechnicianDashboardScreen
import com.example.ui.screens.TechnicianOrderDetailScreen
import com.example.ui.screens.TechnicianProfileScreen
import com.example.ui.screens.WelcomeIntroScreen
import com.example.ui.theme.ParvezFridgeTheme
import com.example.ui.viewmodel.BookingFlowViewModel
import com.example.ui.viewmodel.BookingsViewModel
import com.example.ui.viewmodel.LanguageViewModel
import com.example.ui.viewmodel.TechnicianViewModel
import com.example.ui.viewmodel.UiState
import com.google.android.gms.location.LocationServices
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

const val ROUTE_HOME = "home_services"
const val ROUTE_BOOK = "booking_flow"
const val ROUTE_BOOKINGS = "bookings_list"
const val ROUTE_PROFILE = "profile_settings"
const val ROUTE_TRACKING = "booking_tracking/{bookingId}?showInvoice={showInvoice}"
const val ROUTE_TECH_DASHBOARD = "tech_dashboard"
const val ROUTE_TECH_PROFILE = "tech_profile"
const val ROUTE_TECH_DETAIL = "tech_order_detail/{ownerUserId}/{bookingId}"

private fun safeAuthStateFlow(context: android.content.Context): Pair<Flow<FirebaseUser?>, FirebaseUser?> =
  runCatching {
    if (FirebaseApp.getApps(context).isEmpty()) {
      FirebaseApp.initializeApp(context)
    }
    Firebase.auth.authStateFlow() to Firebase.auth.currentUser
  }.getOrElse {
    flowOf(null) to null
  }

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()
    setContent {
      ParvezFridgeTheme {
        ParvezFridgeApp()
      }
    }
  }
}

@Composable
fun ParvezFridgeApp() {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val prefsRepo = remember(context) { AppPreferencesRepository(context.applicationContext) }

  val languageViewModel: LanguageViewModel = viewModel(
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY])
        LanguageViewModel(AppPreferencesRepository(app.applicationContext))
      }
    }
  )
  val language by languageViewModel.language.collectAsStateWithLifecycle()
  val strings = remember(language) { stringsFor(language) }

  val (authFlow, initialAuthUser) = remember(context) { safeAuthStateFlow(context.applicationContext) }
  val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = initialAuthUser)
  val otpSessionActive by prefsRepo.otpSessionActiveFlow.collectAsStateWithLifecycle(initialValue = false)
  val otpUserId by prefsRepo.otpSessionUserIdFlow.collectAsStateWithLifecycle(initialValue = "")
  val otpName by prefsRepo.otpSessionNameFlow.collectAsStateWithLifecycle(initialValue = "")
  val otpContact by prefsRepo.otpSessionContactFlow.collectAsStateWithLifecycle(initialValue = "")
  val otpPhone by prefsRepo.otpSessionPhoneFlow.collectAsStateWithLifecycle(initialValue = "")
  val otpRole by prefsRepo.otpSessionRoleFlow.collectAsStateWithLifecycle(initialValue = UserRole.CUSTOMER)
  val googleProviderMode by prefsRepo.googleProviderModeFlow.collectAsStateWithLifecycle(initialValue = false)

  val user = currentUser
  val approvedTechnicians by prefsRepo.approvedTechniciansFlow.collectAsStateWithLifecycle(initialValue = emptyList())
  var cloudGoogleTechAuthorized by remember(user?.email) { mutableStateOf(false) }

  LaunchedEffect(user?.email, googleProviderMode, otpSessionActive, otpRole, otpContact, otpPhone, approvedTechnicians) {
    if (user != null) {
      if (googleProviderMode) {
        if (ParvezServiceCatalog.isPrimaryProviderEmail(user.email)) {
          cloudGoogleTechAuthorized = true
        } else {
          val db = runCatching {
            FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))
          }.getOrNull()
          val approved = ApprovedTechnicianRepository(db = db, preferencesRepository = prefsRepo)
            .isGoogleEmailAuthorizedInCloudOrLocal(
              rawEmail = user.email,
              fallbackPhotoUrl = user.photoUrl?.toString().orEmpty(),
            )
          cloudGoogleTechAuthorized = approved
          if (!approved) {
            prefsRepo.setGoogleProviderMode(false)
          }
        }
      } else {
        cloudGoogleTechAuthorized = false
      }
    } else if (otpSessionActive && otpRole == UserRole.SERVICE_PROVIDER) {
      val identity = otpContact.ifBlank { otpPhone }
      val stillAuthorized =
        ParvezServiceCatalog.isPrimaryProviderContact(identity) ||
          ParvezServiceCatalog.isPrimaryProviderContact(otpPhone) ||
          prefsRepo.isTechnicianAuthorized(identity) ||
          (otpPhone.isNotBlank() && prefsRepo.isTechnicianAuthorized(otpPhone))
      if (!stillAuthorized) {
        prefsRepo.clearOtpSession()
      }
    }
  }

  val isAuthenticated = user != null || (otpSessionActive && otpUserId.isNotBlank())
  var showWelcomeIntro by rememberSaveable { mutableStateOf(true) }

  val effectiveRole =
    if (!isAuthenticated) {
      null
    } else if (user != null) {
      if (googleProviderMode && (ParvezServiceCatalog.isPrimaryProviderEmail(user.email) || cloudGoogleTechAuthorized)) {
        UserRole.SERVICE_PROVIDER
      } else {
        UserRole.CUSTOMER
      }
    } else {
      otpRole
    }

  LaunchedEffect(isAuthenticated, effectiveRole) {
    if (!isAuthenticated || effectiveRole != UserRole.SERVICE_PROVIDER) {
      TechnicianLocationTrackingService.stop(context.applicationContext)
    }
  }

  if (showWelcomeIntro) {
    WelcomeIntroScreen(
      language = language,
      strings = strings,
      onToggleLanguage = languageViewModel::toggleLanguage,
      onProceed = { showWelcomeIntro = false },
    )
  } else if (!isAuthenticated) {
    AuthScreen(
      language = language,
      strings = strings,
      onToggleLanguage = languageViewModel::toggleLanguage,
      onAuthSuccess = {},
    )
  } else {
    val activeUserId = user?.uid ?: otpUserId
    val activeDisplayName = user?.displayName?.ifBlank { otpName } ?: otpName
    val activeEmail = user?.email.orEmpty().ifBlank { if ("@" in otpContact) otpContact else "" }
    val activePhone = user?.phoneNumber.orEmpty().ifBlank { otpPhone }
    val activeRole = effectiveRole ?: UserRole.CUSTOMER

    key(activeUserId, activeRole) {
      if (activeRole == UserRole.SERVICE_PROVIDER) {
        val providerIdentity = activeEmail.ifBlank { otpContact.ifBlank { activePhone } }
        val isPrimaryTechnician =
          ParvezServiceCatalog.isPrimaryProviderContact(providerIdentity) ||
            ParvezServiceCatalog.isPrimaryProviderContact(activePhone)
        TechnicianAppShell(
          currentUserId = activeUserId,
          isLocalPinSession = (user == null),
          isPrimaryTechnician = isPrimaryTechnician,
          providerDisplayName = activeDisplayName,
          providerEmailOrPhone = providerIdentity,
          language = language,
          strings = strings,
          onToggleLanguage = languageViewModel::toggleLanguage,
          onSignOutCompleted = {
            TechnicianLocationTrackingService.stop(context.applicationContext)
            scope.launch { prefsRepo.clearOtpSession() }
          },
        )
      } else {
        AuthenticatedAppShell(
          currentUserId = activeUserId,
          isLocalOtpSession = (user == null),
          userDisplayName = activeDisplayName,
          userEmail = activeEmail,
          userPhone = activePhone,
          language = language,
          strings = strings,
          onToggleLanguage = languageViewModel::toggleLanguage,
          onSignOutCompleted = {
            scope.launch { prefsRepo.clearOtpSession() }
          },
        )
      }
    }
  }
}

@Composable
private fun AuthenticatedAppShell(
  currentUserId: String,
  isLocalOtpSession: Boolean,
  userDisplayName: String,
  userEmail: String,
  userPhone: String,
  language: AppLanguage,
  strings: com.example.ui.i18n.AppStrings,
  onToggleLanguage: () -> Unit,
  onSignOutCompleted: () -> Unit,
) {
  val localId = if (isLocalOtpSession) currentUserId else null

  val bookingsViewModel: BookingsViewModel = viewModel(
    key = "bookings_$currentUserId",
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY])
        val appPrefs = AppPreferencesRepository(app.applicationContext)
        val dbId = app.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(dbId)
        BookingsViewModel(
          bookingRepository = BookingRepository(
            db = db,
            preferencesRepository = appPrefs,
            localUserId = localId,
          ),
          userProfileRepository = UserProfileRepository(
            db = db,
            preferencesRepository = appPrefs,
            localUserId = localId,
          ),
          currentUserId = currentUserId,
          approvedTechnicianRepository = ApprovedTechnicianRepository(
            db = db,
            preferencesRepository = appPrefs,
          ),
        )
      }
    },
  )

  val bookingFlowViewModel: BookingFlowViewModel = viewModel(
    key = "flow_$currentUserId",
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY])
        val appPrefs = AppPreferencesRepository(app.applicationContext)
        val dbId = app.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(dbId)
        BookingFlowViewModel(
          bookingRepository = BookingRepository(
            db = db,
            preferencesRepository = appPrefs,
            localUserId = localId,
          ),
          preferencesRepository = appPrefs,
        )
      }
    },
  )

  val context = LocalContext.current
  val prefsRepo = remember(context) { AppPreferencesRepository(context.applicationContext) }

  LaunchedEffect(currentUserId) {
    bookingsViewModel.clearActionMessage()
    val pendingName = prefsRepo.pendingAuthNameFlow.first()
    val pendingPhone = prefsRepo.pendingAuthPhoneFlow.first()
    val effectiveName = pendingName.ifBlank { userDisplayName }
    val effectivePhone = pendingPhone.ifBlank { userPhone }
    bookingsViewModel.ensureUserProfile(effectiveName, userEmail, effectivePhone)
    if (pendingName.isNotBlank() || pendingPhone.isNotBlank()) {
      prefsRepo.clearPendingAuthContact()
    }
  }

  val bookingsState by bookingsViewModel.bookingsState.collectAsStateWithLifecycle()
  val profileState by bookingsViewModel.profileState.collectAsStateWithLifecycle()
  val approvedTechnicians by bookingsViewModel.approvedTechnicians.collectAsStateWithLifecycle()

  LaunchedEffect(profileState) {
    val profile = (profileState as? UiState.Success)?.data
    if (profile != null) {
      bookingFlowViewModel.prefillFromProfile(profile, userDisplayName)
    }
  }

  val activeBooking = remember(bookingsState) {
    val list = (bookingsState as? UiState.Success)?.data.orEmpty()
    list.firstOrNull {
      it.status != BookingStatus.COMPLETED.name && it.status != BookingStatus.CANCELLED.name
    }
  }

  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route

  val isWideScreen = LocalConfiguration.current.screenWidthDp >= 600
  val showNavChrome = currentRoute in setOf(ROUTE_HOME, ROUTE_BOOK, ROUTE_BOOKINGS, ROUTE_PROFILE)

  val navItems = listOf(
    Triple(ROUTE_HOME, strings.navHome, Pair(Icons.Filled.HomeRepairService, Icons.Outlined.HomeRepairService)),
    Triple(ROUTE_BOOK, strings.navBook, Pair(Icons.Filled.Build, Icons.Outlined.Build)),
    Triple(ROUTE_BOOKINGS, strings.navBookings, Pair(Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth)),
    Triple(ROUTE_PROFILE, strings.navProfile, Pair(Icons.Filled.Person, Icons.Outlined.Person)),
  )

  fun navigateTab(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) {
        saveState = true
      }
      launchSingleTop = true
      restoreState = true
    }
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    bottomBar = {
      if (showNavChrome && !isWideScreen) {
        NavigationBar {
          navItems.forEach { (route, label, icons) ->
            val selected = currentRoute == route
            NavigationBarItem(
              selected = selected,
              onClick = { navigateTab(route) },
              icon = {
                Icon(
                  imageVector = if (selected) icons.first else icons.second,
                  contentDescription = label,
                )
              },
              label = { Text(label) },
              modifier = Modifier.testTag("nav_tab_$route"),
            )
          }
        }
      }
    },
  ) { innerPadding ->
    Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      if (showNavChrome && isWideScreen) {
        NavigationRail {
          navItems.forEach { (route, label, icons) ->
            val selected = currentRoute == route
            NavigationRailItem(
              selected = selected,
              onClick = { navigateTab(route) },
              icon = {
                Icon(
                  imageVector = if (selected) icons.first else icons.second,
                  contentDescription = label,
                )
              },
              label = { Text(label) },
            )
          }
        }
      }

      Box(modifier = Modifier.weight(1f).fillMaxSize()) {
        NavHost(
          navController = navController,
          startDestination = ROUTE_HOME,
        ) {
          composable(ROUTE_HOME) {
            HomeServicesScreen(
              userDisplayName = userDisplayName,
              language = language,
              strings = strings,
              activeBooking = activeBooking,
              approvedTechnicians = approvedTechnicians,
              onToggleLanguage = onToggleLanguage,
              onStartBooking = { selectedIds ->
                bookingFlowViewModel.applySelectedServices(selectedIds)
                navigateTab(ROUTE_BOOK)
              },
              onTrackBooking = { bookingId ->
                navController.navigate("booking_tracking/$bookingId")
              },
            )
          }
          composable(ROUTE_BOOK) {
            BookingFlowScreen(
              viewModel = bookingFlowViewModel,
              language = language,
              strings = strings,
              onBookingCreated = { newId ->
                navController.navigate("booking_tracking/$newId?showInvoice=true") {
                  popUpTo(ROUTE_HOME)
                }
              },
              onNavigateBack = { navigateTab(ROUTE_HOME) },
            )
          }
          composable(ROUTE_BOOKINGS) {
            BookingsScreen(
              bookingsState = bookingsState,
              language = language,
              strings = strings,
              onSelectBooking = { bookingId ->
                navController.navigate("booking_tracking/$bookingId")
              },
              onStartNewBooking = { navigateTab(ROUTE_BOOK) },
            )
          }
          composable(ROUTE_PROFILE) {
            ProfileScreen(
              viewModel = bookingsViewModel,
              userEmail = userEmail.ifBlank { userPhone },
              userDisplayName = userDisplayName,
              language = language,
              strings = strings,
              onToggleLanguage = onToggleLanguage,
              onSignedOut = onSignOutCompleted,
              onNavigateBack = { navigateTab(ROUTE_HOME) },
            )
          }
          composable(
            route = ROUTE_TRACKING,
            arguments = listOf(
              navArgument("bookingId") { type = NavType.StringType },
              navArgument("showInvoice") {
                type = NavType.BoolType
                defaultValue = false
              },
            ),
          ) { entry ->
            val bookingId = entry.arguments?.getString("bookingId").orEmpty()
            val showInvoice = entry.arguments?.getBoolean("showInvoice") ?: false
            BookingTrackingScreen(
              bookingId = bookingId,
              viewModel = bookingsViewModel,
              language = language,
              strings = strings,
              showInvoiceOnLaunch = showInvoice,
              onNavigateBack = { navController.popBackStack() },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun TechnicianAppShell(
  currentUserId: String,
  isLocalPinSession: Boolean,
  isPrimaryTechnician: Boolean,
  providerDisplayName: String,
  providerEmailOrPhone: String,
  language: AppLanguage,
  strings: com.example.ui.i18n.AppStrings,
  onToggleLanguage: () -> Unit,
  onSignOutCompleted: () -> Unit,
) {
  val context = LocalContext.current
  val alertManager = remember(context) { IncomingBookingAlertManager(context.applicationContext) }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

  LaunchedEffect(currentUserId) {
    if (
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      !IncomingBookingAlertManager.canPostNotifications(context)
    ) {
      runCatching {
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    }
  }

  DisposableEffect(alertManager) {
    onDispose {
      alertManager.release()
    }
  }

  val techViewModel: TechnicianViewModel = viewModel(
    key = "tech_${currentUserId}_${if (isLocalPinSession) "pin" else "google"}",
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY])
        val appPrefs = AppPreferencesRepository(app.applicationContext)
        val dbId = app.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(dbId)
        TechnicianViewModel(
          bookingRepository = BookingRepository(
            db = db,
            preferencesRepository = appPrefs,
            localUserId = if (isLocalPinSession) currentUserId else null,
          ),
          preferencesRepository = appPrefs,
          approvedTechnicianRepository = ApprovedTechnicianRepository(
            db = db,
            preferencesRepository = appPrefs,
          ),
          isPrimaryTechnician = isPrimaryTechnician,
          providerDisplayName = providerDisplayName,
          providerContact = providerEmailOrPhone,
          alertSink = alertManager,
        )
      }
    },
  )

  LaunchedEffect(language) {
    techViewModel.setLanguage(language)
  }

  val ordersState by techViewModel.ordersState.collectAsStateWithLifecycle()
  val isActionBusy by techViewModel.isActionBusy.collectAsStateWithLifecycle()
  val actionMessage by techViewModel.actionMessage.collectAsStateWithLifecycle()
  val activeIncomingAlert by techViewModel.activeIncomingAlert.collectAsStateWithLifecycle()
  val isAlertRinging by techViewModel.isAlertRinging.collectAsStateWithLifecycle()
  val techApprovedList by techViewModel.approvedTechnicians.collectAsStateWithLifecycle()
  val activeTrackableTargets by techViewModel.activeTrackableTargetsState.collectAsStateWithLifecycle()
  val isBgServiceTracking by TechnicianLocationServiceState.isServiceTracking.collectAsStateWithLifecycle()
  val bgSyncedCoords by TechnicianLocationServiceState.lastSyncedCoords.collectAsStateWithLifecycle()

  val fusedClient = remember(context) { LocationServices.getFusedLocationProviderClient(context.applicationContext) }
  var hasLocationPerm by remember {
    mutableStateOf(BangladeshLocationHelper.hasLocationPermission(context))
  }
  var isDeviceGpsOn by remember {
    mutableStateOf(BangladeshLocationHelper.isDeviceLocationEnabled(context))
  }
  var promptedLocationInShell by rememberSaveable(currentUserId) { mutableStateOf(false) }

  val techShellLocationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
      val granted =
        grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
          grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
      hasLocationPerm = granted
      isDeviceGpsOn = BangladeshLocationHelper.isDeviceLocationEnabled(context)
    }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner, context) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        hasLocationPerm = BangladeshLocationHelper.hasLocationPermission(context)
        isDeviceGpsOn = BangladeshLocationHelper.isDeviceLocationEnabled(context)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  LaunchedEffect(activeTrackableTargets.size, hasLocationPerm) {
    if (activeTrackableTargets.isNotEmpty() && !hasLocationPerm && !promptedLocationInShell) {
      promptedLocationInShell = true
      runCatching {
        techShellLocationPermissionLauncher.launch(
          arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
          )
        )
      }
    }
  }

  LaunchedEffect(activeTrackableTargets, hasLocationPerm, isDeviceGpsOn, language, isLocalPinSession, currentUserId) {
    if (activeTrackableTargets.isNotEmpty() && hasLocationPerm && isDeviceGpsOn) {
      TechnicianLocationTrackingService.startOrUpdate(
        context = context.applicationContext,
        localUserId = if (isLocalPinSession) currentUserId else null,
        isBengali = (language == AppLanguage.BN),
        targets = activeTrackableTargets,
      )
    } else {
      TechnicianLocationTrackingService.stop(context.applicationContext)
    }
  }

  // Fallback foreground collector across Dashboard / Profile / Detail if OS defers foreground service
  LaunchedEffect(activeTrackableTargets, hasLocationPerm, isDeviceGpsOn, isBgServiceTracking) {
    if (activeTrackableTargets.isNotEmpty() && hasLocationPerm && isDeviceGpsOn && !isBgServiceTracking) {
      BangladeshLocationHelper.observeDeviceLocationUpdates(
        context = context.applicationContext,
        fusedClient = fusedClient,
        intervalMs = 5_000L,
        minDistanceMeters = 10f,
      ).collect { result ->
        when (result) {
          is BangladeshGpsResult.InsideBangladesh -> {
            techViewModel.syncActiveTrackableBookingsLocation(result.lat, result.lng)
          }
          is BangladeshGpsResult.OutsideBangladesh -> {
            techViewModel.reportOutsideBangladeshGps()
          }
          BangladeshGpsResult.Unavailable -> Unit
        }
      }
    }
  }

  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route

  val isWideScreen = LocalConfiguration.current.screenWidthDp >= 600
  val showNavChrome = currentRoute in setOf(ROUTE_TECH_DASHBOARD, ROUTE_TECH_PROFILE)

  val navItems = listOf(
    Triple(ROUTE_TECH_DASHBOARD, strings.techNavDashboard, Pair(Icons.Filled.Build, Icons.Outlined.Build)),
    Triple(ROUTE_TECH_PROFILE, strings.techNavProfile, Pair(Icons.Filled.Person, Icons.Outlined.Person)),
  )

  fun navigateTab(route: String) {
    techViewModel.clearActionMessage()
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) {
        saveState = true
      }
      launchSingleTop = true
      restoreState = true
    }
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    bottomBar = {
      if (showNavChrome && !isWideScreen) {
        NavigationBar {
          navItems.forEach { (route, label, icons) ->
            val selected = currentRoute == route
            NavigationBarItem(
              selected = selected,
              onClick = { navigateTab(route) },
              icon = {
                Icon(
                  imageVector = if (selected) icons.first else icons.second,
                  contentDescription = label,
                )
              },
              label = { Text(label) },
              modifier = Modifier.testTag("nav_tab_$route"),
            )
          }
        }
      }
    },
  ) { innerPadding ->
    Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      if (showNavChrome && isWideScreen) {
        NavigationRail {
          navItems.forEach { (route, label, icons) ->
            val selected = currentRoute == route
            NavigationRailItem(
              selected = selected,
              onClick = { navigateTab(route) },
              icon = {
                Icon(
                  imageVector = if (selected) icons.first else icons.second,
                  contentDescription = label,
                )
              },
              label = { Text(label) },
            )
          }
        }
      }

      Column(modifier = Modifier.weight(1f).fillMaxSize()) {
        IncomingBookingAlertBanner(
          booking = activeIncomingAlert,
          isRinging = isAlertRinging,
          isActionBusy = isActionBusy,
          language = language,
          strings = strings,
          onReceiveOrder = { booking ->
            techViewModel.receiveIncomingBookingAlert(
              booking = booking,
              receivedMessage = strings.techIncomingAlertReceivedMsg,
              alreadyClaimedMessage = strings.techOrderAlreadyClaimedMsg,
            ) {
              val encodedOwner = Uri.encode(booking.userId.ifBlank { "otp_local" })
              val encodedBookingId = Uri.encode(booking.bookingId)
              navController.navigate("tech_order_detail/$encodedOwner/$encodedBookingId") {
                launchSingleTop = true
              }
            }
          },
          onStopSound = { booking ->
            techViewModel.dismissIncomingBookingAlert(
              bookingId = booking.bookingId,
              mutedMessage = strings.techIncomingAlertMutedMsg,
            )
          },
          onViewDetails = { booking ->
            techViewModel.dismissIncomingBookingAlert(booking.bookingId)
            val encodedOwner = Uri.encode(booking.userId.ifBlank { "otp_local" })
            val encodedBookingId = Uri.encode(booking.bookingId)
            navController.navigate("tech_order_detail/$encodedOwner/$encodedBookingId") {
              launchSingleTop = true
            }
          },
        )

        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
          NavHost(
            navController = navController,
            startDestination = ROUTE_TECH_DASHBOARD,
          ) {
            composable(ROUTE_TECH_DASHBOARD) {
              TechnicianDashboardScreen(
                ordersState = ordersState,
                isActionBusy = isActionBusy,
                actionMessage = actionMessage,
                language = language,
                strings = strings,
                onToggleLanguage = onToggleLanguage,
                onSelectOrder = { booking ->
                  techViewModel.clearActionMessage()
                  if (booking.bookingId.isNotBlank()) {
                    techViewModel.dismissIncomingBookingAlert(booking.bookingId)
                  }
                  val encodedOwner = Uri.encode(booking.userId.ifBlank { "otp_local" })
                  val encodedBookingId = Uri.encode(booking.bookingId)
                  navController.navigate("tech_order_detail/$encodedOwner/$encodedBookingId")
                },
                onUpdateStatus = { booking, nextStatus ->
                  techViewModel.updateOrderStatus(
                    booking = booking,
                    nextStatus = nextStatus,
                    successMessage = strings.techStatusUpdatedMsg,
                    alreadyClaimedMessage = strings.techOrderAlreadyClaimedMsg,
                    onSuccess = {
                      if (nextStatus == BookingStatus.CONFIRMED && booking.bookingId.isNotBlank()) {
                        val encodedOwner = Uri.encode(booking.userId.ifBlank { "otp_local" })
                        val encodedBookingId = Uri.encode(booking.bookingId)
                        navController.navigate("tech_order_detail/$encodedOwner/$encodedBookingId") {
                          launchSingleTop = true
                        }
                      }
                    },
                  )
                },
                isPrimaryTechnician = isPrimaryTechnician,
                approvedTechnicians = techApprovedList,
                activeTrackableCount = activeTrackableTargets.size,
                isLiveBackgroundTracking = isBgServiceTracking,
                hasLocationPermission = hasLocationPerm,
                isDeviceGpsOn = isDeviceGpsOn,
                liveSyncedCoords = bgSyncedCoords,
                onRequestLocationPermission = {
                  runCatching {
                    techShellLocationPermissionLauncher.launch(
                      arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                      )
                    )
                  }
                },
                onOpenLocationSettings = {
                  runCatching {
                    context.startActivity(
                      Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                  }
                },
              )
            }
          composable(ROUTE_TECH_PROFILE) {
            TechnicianProfileScreen(
              viewModel = techViewModel,
              isLocalPinSession = isLocalPinSession,
              isPrimaryTechnician = isPrimaryTechnician,
              providerDisplayName = providerDisplayName,
              providerEmailOrPhone = providerEmailOrPhone,
              language = language,
              strings = strings,
              onToggleLanguage = onToggleLanguage,
              onSignedOut = onSignOutCompleted,
              onNavigateBack = { navigateTab(ROUTE_TECH_DASHBOARD) },
            )
          }
          composable(
            route = ROUTE_TECH_DETAIL,
            arguments = listOf(
              navArgument("ownerUserId") { type = NavType.StringType },
              navArgument("bookingId") { type = NavType.StringType },
            ),
          ) { entry ->
            val ownerUserId = Uri.decode(entry.arguments?.getString("ownerUserId").orEmpty())
            val bookingId = Uri.decode(entry.arguments?.getString("bookingId").orEmpty())
            TechnicianOrderDetailScreen(
              ownerUserId = ownerUserId,
              bookingId = bookingId,
              viewModel = techViewModel,
              language = language,
              strings = strings,
              onNavigateBack = { navController.popBackStack() },
              isPrimaryTechnician = isPrimaryTechnician,
            )
          }
        }
      }
      }
    }
  }
}
