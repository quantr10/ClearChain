package com.clearchain.app.presentation.navigation

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDeepLink
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.domain.usecase.auth.GetCurrentUserUseCase
import com.clearchain.app.presentation.admin.analytics.AdminAnalyticsScreen
import com.clearchain.app.presentation.admin.dashboard.AdminDashboardScreen
import com.clearchain.app.presentation.admin.transactions.TransactionsScreen
import com.clearchain.app.presentation.admin.verification.VerificationQueueScreen
import com.clearchain.app.presentation.admin.verification.VerificationReviewScreen
import com.clearchain.app.presentation.analytics.AnalyticsScreen
import com.clearchain.app.presentation.auth.forgot.ForgotPasswordScreen
import com.clearchain.app.presentation.auth.login.LoginScreen
import com.clearchain.app.presentation.auth.register.RegisterScreen
import com.clearchain.app.presentation.auth.verify.EmailVerificationScreen
import com.clearchain.app.presentation.components.LocalDestinationTransition
import com.clearchain.app.presentation.grocery.GroceryDashboardScreen
import com.clearchain.app.presentation.grocery.createlisting.CreateListingScreen
import com.clearchain.app.presentation.grocery.editlisting.EditListingScreen
import com.clearchain.app.presentation.grocery.managerequests.ManageRequestsScreen
import com.clearchain.app.presentation.grocery.mylistings.MyListingsScreen
import com.clearchain.app.presentation.grocery.mylistings.SHOW_NEW_LISTING_KEY
import com.clearchain.app.presentation.help.HelpScreen
import com.clearchain.app.presentation.ngo.NgoDashboardScreen
import com.clearchain.app.presentation.ngo.browselistings.BrowseListingsScreen
import com.clearchain.app.presentation.ngo.cart.CartPickupScreen
import com.clearchain.app.presentation.ngo.cart.CartScreen
import com.clearchain.app.presentation.ngo.inventory.InventoryScreen
import com.clearchain.app.presentation.ngo.inventorydetail.InventoryDetailScreen
import com.clearchain.app.presentation.ngo.listingdetail.ListingDetailScreen
import com.clearchain.app.presentation.ngo.locationpicker.LocationPickerScreen
import com.clearchain.app.presentation.ngo.myrequests.MyRequestsScreen
import com.clearchain.app.presentation.notifications.NotificationInboxScreen
import com.clearchain.app.presentation.onboarding.OnboardingScreen
import com.clearchain.app.presentation.pendingreview.PendingReviewScreen
import com.clearchain.app.presentation.profile.AccountDetailScreen
import com.clearchain.app.presentation.profile.ChangePasswordScreen
import com.clearchain.app.presentation.profile.ProfileScreen
import com.clearchain.app.presentation.publicprofile.PublicProfileScreen
import com.clearchain.app.presentation.settings.SettingsScreen
import com.clearchain.app.presentation.shared.requestdetail.RequestDetailScreen
import com.clearchain.app.presentation.splash.SplashScreen
import com.clearchain.app.util.InventoryLabelLink
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/**
 * Defense-in-depth: Splash/Login already keep a pending/rejected org off the dashboard,
 * but if the cached user is somehow stale (killed mid-transition, etc.) this bounces them
 * back to PendingReview instead of leaving a gated org on a fully-functional dashboard.
 */
@Composable
private fun VerificationGate(navController: NavHostController) {
    val getCurrentUserUseCase = hiltViewModel<VerificationGateViewModel>().getCurrentUserUseCase
    LaunchedEffect(Unit) {
        val user = getCurrentUserUseCase().first()
        if (user != null && user.requiresVerificationGate()) {
            navController.navigate(Screen.PendingReview.route) {
                popUpTo(0) { inclusive = true }
            }
        }
    }
}

/** Which system bars a destination pads for; it draws behind the others. */
private enum class SystemBarInsets {
    /** Draws behind both bars: the sign-in and first-run screens. */
    None,

    /** Pads for the navigation bar and runs its gradient behind the status bar: the dashboards and Profile. */
    NavigationBar,

    /** Pads for the status bar; the screen's bottom action bar runs behind the navigation bar. */
    StatusBar,

    /** Sits between the status bar and the navigation bar: every other screen. */
    Both
}

/**
 * Registers a destination, padded for the system bars [insets] names. The outer scaffold leaves
 * those insets to each destination. It also provides the destination's enter/exit transition as
 * [LocalDestinationTransition], so a brand screen switches the status-bar icons mid-crossfade.
 */
private fun NavGraphBuilder.destination(
    route: String,
    insets: SystemBarInsets,
    arguments: List<NamedNavArgument> = emptyList(),
    deepLinks: List<NavDeepLink> = emptyList(),
    content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit
) {
    composable(route = route, arguments = arguments, deepLinks = deepLinks) { entry ->
        val scope = this
        val barPadding = when (insets) {
            SystemBarInsets.None -> Modifier
            SystemBarInsets.NavigationBar -> Modifier.navigationBarsPadding()
            SystemBarInsets.StatusBar -> Modifier.statusBarsPadding()
            SystemBarInsets.Both -> Modifier.statusBarsPadding().navigationBarsPadding()
        }
        CompositionLocalProvider(LocalDestinationTransition provides transition) {
            Box(Modifier.fillMaxSize().then(barPadding)) {
                scope.content(entry)
            }
        }
    }
}

@Composable
fun NavGraph(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    startDestination: String = Screen.Splash.route,
    onShowBottomBar: (Boolean, OrganizationType?) -> Unit = { _, _ -> }
) {
    // A phone alert tapped while the app runs opens at once, or as soon as the user is past the sign-in and
    // verification screens. On a cold start Splash opens it after its gates; whichever takes it first opens it.
    LaunchedEffect(navController) {
        combine(PendingAlertRoute.route, navController.currentBackStackEntryFlow) { pending, entry ->
            pending to entry.destination.route
        }.collect { (pending, route) ->
            if (pending != null && route !in AlertGateRoutes) {
                PendingAlertRoute.take()?.let { navController.openNotificationDestination(it) }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        // ── Auth ─────────────────────────────────────────────────────────────
        destination(Screen.Splash.route, SystemBarInsets.None) {
            LaunchedEffect(Unit) { onShowBottomBar(false, null) }
            SplashScreen(navController = navController)
        }

        destination(Screen.Login.route, SystemBarInsets.None) { entry ->
            LaunchedEffect(Unit) { onShowBottomBar(false, null) }
            LoginScreen(navController = navController, resultHandle = entry.savedStateHandle)
        }

        destination(Screen.Register.route, SystemBarInsets.None) {
            LaunchedEffect(Unit) { onShowBottomBar(false, null) }
            RegisterScreen(navController = navController)
        }

        destination(
            route = Screen.EmailVerification.route,
            insets = SystemBarInsets.None,
            arguments = listOf(navArgument("email") { type = NavType.StringType })
        ) {
            LaunchedEffect(Unit) { onShowBottomBar(false, null) }
            EmailVerificationScreen(navController = navController)
        }

        destination(
            route = Screen.ForgotPassword.route,
            insets = SystemBarInsets.None,
            arguments = listOf(
                navArgument("email") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) {
            LaunchedEffect(Unit) { onShowBottomBar(false, null) }
            ForgotPasswordScreen(navController = navController)
        }

        destination(Screen.Onboarding.route, SystemBarInsets.None) {
            LaunchedEffect(Unit) { onShowBottomBar(false, null) }
            OnboardingScreen(
                onFinished = {
                    navController.navigate(Screen.Splash.route) {
                        popUpTo(Screen.Onboarding.route) { inclusive = true }
                    }
                }
            )
        }

        destination(Screen.PendingReview.route, SystemBarInsets.None) {
            LaunchedEffect(Unit) { onShowBottomBar(false, null) }
            PendingReviewScreen(
                onNavigateRoute = { route ->
                    navController.navigate(route) { popUpTo(0) { inclusive = true } }
                },
                onEditProfile = { navController.navigate(Screen.Onboarding.route) },
                onOpenHelp = { navController.navigate(Screen.Help.route) },
                onLoggedOut = {
                    navController.navigate(Screen.Login.route) { popUpTo(0) { inclusive = true } }
                }
            )
        }

        // ── Grocery ──────────────────────────────────────────────────────────
        destination(Screen.GroceryDashboard.route, SystemBarInsets.NavigationBar) {
            LaunchedEffect(Unit) { onShowBottomBar(true, OrganizationType.GROCERY) }
            VerificationGate(navController)
            GroceryDashboardScreen(navController = navController)
        }

        destination(Screen.CreateListing.route, SystemBarInsets.Both) {
            LaunchedEffect(Unit) { onShowBottomBar(true, OrganizationType.GROCERY) }
            CreateListingScreen(
                navController = navController,
                // The form leaves the back stack, and My listings shows everything so the new listing is in view.
                onPosted = {
                    navController.popBackStack()
                    navController.navigateToTab(Screen.MyListings.route)
                    navController.getBackStackEntry(Screen.MyListings.route)
                        .savedStateHandle[SHOW_NEW_LISTING_KEY] = true
                }
            )
        }

        destination(
            route = Screen.EditListing.route,
            insets = SystemBarInsets.StatusBar,
            arguments = listOf(navArgument("listingId") { type = NavType.StringType })
        ) { backStackEntry ->
            LaunchedEffect(Unit) { onShowBottomBar(false, OrganizationType.GROCERY) }
            val listingId = backStackEntry.arguments?.getString("listingId") ?: ""
            EditListingScreen(listingId = listingId, navController = navController)
        }

        destination(Screen.MyListings.route, SystemBarInsets.Both) { entry ->
            LaunchedEffect(Unit) { onShowBottomBar(true, OrganizationType.GROCERY) }
            MyListingsScreen(navController = navController, resultHandle = entry.savedStateHandle)
        }

        destination(Screen.PickupRequests.route, SystemBarInsets.Both) {
            LaunchedEffect(Unit) { onShowBottomBar(true, OrganizationType.GROCERY) }
            ManageRequestsScreen(
                onNavigateToRequestDetail = { requestId ->
                    navController.navigate(Screen.RequestDetail.createRoute(requestId))
                }
            )
        }

        // ── NGO ──────────────────────────────────────────────────────────────
        destination(Screen.NgoDashboard.route, SystemBarInsets.NavigationBar) {
            LaunchedEffect(Unit) { onShowBottomBar(true, OrganizationType.NGO) }
            VerificationGate(navController)
            NgoDashboardScreen(navController = navController)
        }

        destination(
            route = Screen.BrowseListings.route,
            insets = SystemBarInsets.Both,
            deepLinks = listOf(navDeepLink { uriPattern = "clearchain://browse" })
        ) {
            LaunchedEffect(Unit) { onShowBottomBar(true, OrganizationType.NGO) }
            BrowseListingsScreen(navController = navController)
        }

        destination(Screen.Cart.route, SystemBarInsets.Both) {
            // Opened from Browse, so it hides the bar like the other screens opened from a tab.
            LaunchedEffect(Unit) { onShowBottomBar(false, OrganizationType.NGO) }
            CartScreen(
                onNavigate = { route -> navController.navigate(route) },
                onNavigateBack = { navController.navigateUp() }
            )
        }

        destination(
            route = Screen.CartPickup.route,
            insets = SystemBarInsets.StatusBar,
            arguments = listOf(navArgument("groceryId") { type = NavType.StringType })
        ) { backStackEntry ->
            LaunchedEffect(Unit) { onShowBottomBar(false, OrganizationType.NGO) }
            val groceryId = backStackEntry.arguments?.getString("groceryId") ?: ""
            CartPickupScreen(
                groceryId = groceryId,
                // The form is done once its request opens, so Back goes to the cart.
                onNavigate = { route ->
                    navController.navigate(route) {
                        popUpTo(Screen.CartPickup.route) { inclusive = true }
                    }
                },
                onNavigateBack = { navController.navigateUp() }
            )
        }

        destination(
            route = Screen.MyRequests.route,
            insets = SystemBarInsets.Both,
            deepLinks = listOf(navDeepLink { uriPattern = "clearchain://ngo/requests" })
        ) {
            LaunchedEffect(Unit) { onShowBottomBar(true, OrganizationType.NGO) }
            MyRequestsScreen(
                onNavigateToRequestDetail = { requestId ->
                    navController.navigate(Screen.RequestDetail.createRoute(requestId))
                },
                onNavigateToRoute = { route -> navController.navigate(route) },
                onBrowseFood = { navController.navigateToTab(Screen.BrowseListings.route) }
            )
        }

        destination(
            route = Screen.Inventory.route,
            insets = SystemBarInsets.Both,
            deepLinks = listOf(navDeepLink { uriPattern = "clearchain://ngo/inventory" })
        ) {
            LaunchedEffect(Unit) { onShowBottomBar(true, OrganizationType.NGO) }
            InventoryScreen(
                onNavigateToItemDetail = { itemId ->
                    navController.navigate(Screen.InventoryDetail.createRoute(itemId))
                },
                onBrowseFood = { navController.navigateToTab(Screen.BrowseListings.route) }
            )
        }

        destination(Screen.LocationPicker.route, SystemBarInsets.StatusBar) {
            LaunchedEffect(Unit) { onShowBottomBar(false, OrganizationType.NGO) }
            LocationPickerScreen(
                onLocationSelected = { navController.navigateUp() },
                onNavigateBack = { navController.navigateUp() }
            )
        }

        // ── Detail screens ───────────────────────────────────────────────────
        destination(
            route = Screen.ListingDetail.route,
            insets = SystemBarInsets.StatusBar,
            arguments = listOf(navArgument("listingId") { type = NavType.StringType }),
            deepLinks = listOf(navDeepLink { uriPattern = "clearchain://listing/{listingId}" })
        ) { backStackEntry ->
            LaunchedEffect(Unit) { onShowBottomBar(false, null) }
            val listingId = backStackEntry.arguments?.getString("listingId") ?: ""
            ListingDetailScreen(
                listingId = listingId,
                onNavigateBack = { navController.navigateUp() },
                onNavigateToListingDetail = { id ->
                    navController.navigate(Screen.ListingDetail.createRoute(id))
                },
                onNavigateToStoreProfile = { orgId ->
                    navController.navigate(Screen.PublicProfile.createRoute(orgId))
                },
                onNavigateToEdit = { id ->
                    navController.navigate(Screen.EditListing.createRoute(id))
                },
                onOpenCart = {
                    // Goes back to a cart already below, so carts don't stack up.
                    if (!navController.popBackStack(Screen.Cart.route, inclusive = false)) {
                        navController.navigate(Screen.Cart.route)
                    }
                },
                onViewRequests = { navController.navigateToTab(Screen.PickupRequests.route) }
            )
        }

        destination(
            route = Screen.RequestDetail.route,
            insets = SystemBarInsets.StatusBar,
            arguments = listOf(navArgument("requestId") { type = NavType.StringType }),
            deepLinks = listOf(navDeepLink { uriPattern = "clearchain://request/{requestId}" })
        ) { backStackEntry ->
            LaunchedEffect(Unit) { onShowBottomBar(false, null) }
            val requestId = backStackEntry.arguments?.getString("requestId") ?: ""
            RequestDetailScreen(
                requestId = requestId,
                onNavigateBack = { navController.navigateUp() },
                onNavigateToPublicProfile = { orgId -> navController.navigate(Screen.PublicProfile.createRoute(orgId)) }
            )
        }

        destination(
            route = Screen.InventoryDetail.route,
            insets = SystemBarInsets.StatusBar,
            arguments = listOf(navArgument("itemId") { type = NavType.StringType }),
            deepLinks = listOf(navDeepLink { uriPattern = InventoryLabelLink.PATTERN })
        ) { backStackEntry ->
            LaunchedEffect(Unit) { onShowBottomBar(false, null) }
            val itemId = backStackEntry.arguments?.getString("itemId") ?: ""
            InventoryDetailScreen(
                itemId = itemId,
                onNavigateBack = { navController.navigateUp() },
                onNavigateToRequestDetail = { requestId ->
                    navController.navigate(Screen.RequestDetail.createRoute(requestId))
                },
                onNavigateToPublicProfile = { orgId ->
                    navController.navigate(Screen.PublicProfile.createRoute(orgId))
                },
                onNavigateToListingDetail = { listingId ->
                    navController.navigate(Screen.ListingDetail.createRoute(listingId))
                }
            )
        }

        // ── Admin ────────────────────────────────────────────────────────────
        destination(
            route = Screen.AdminDashboard.route,
            insets = SystemBarInsets.NavigationBar,
            deepLinks = listOf(navDeepLink { uriPattern = "clearchain://admin" })
        ) {
            LaunchedEffect(Unit) { onShowBottomBar(true, OrganizationType.ADMIN) }
            AdminDashboardScreen(navController = navController)
        }

        destination(
            route = Screen.Verification.route,
            insets = SystemBarInsets.Both,
            deepLinks = listOf(navDeepLink { uriPattern = "clearchain://admin/verification" })
        ) {
            LaunchedEffect(Unit) { onShowBottomBar(true, OrganizationType.ADMIN) }
            VerificationQueueScreen(
                onNavigateToPublicProfile = { orgId ->
                    navController.navigate(Screen.PublicProfile.createRoute(orgId))
                }
            )
        }

        destination(
            route = Screen.VerificationReview.route,
            insets = SystemBarInsets.StatusBar,
            arguments = listOf(navArgument("orgId") { type = NavType.StringType })
        ) { entry ->
            LaunchedEffect(Unit) { onShowBottomBar(false, null) }
            // The review reads and decides through the Verify tab's ViewModel, which sits below it.
            val verifyEntry = remember(entry) { navController.getBackStackEntry(Screen.Verification.route) }
            VerificationReviewScreen(
                orgId = entry.arguments?.getString("orgId").orEmpty(),
                viewModel = hiltViewModel(verifyEntry),
                onNavigateBack = { navController.navigateUp() }
            )
        }

        destination(
            route = Screen.Transactions.route,
            insets = SystemBarInsets.Both,
            deepLinks = listOf(navDeepLink { uriPattern = "clearchain://admin/transactions" })
        ) {
            LaunchedEffect(Unit) { onShowBottomBar(true, OrganizationType.ADMIN) }
            TransactionsScreen(
                onNavigateToRequestDetail = { requestId ->
                    navController.navigate(Screen.RequestDetail.createRoute(requestId))
                }
            )
        }

        destination(
            route = Screen.AdminStatistics.route,
            insets = SystemBarInsets.Both,
            arguments = listOf(
                navArgument("section") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) {
            LaunchedEffect(Unit) { onShowBottomBar(true, OrganizationType.ADMIN) }
            AdminAnalyticsScreen(
                onOpenOrganization = { orgId -> navController.navigate(Screen.PublicProfile.createRoute(orgId)) }
            )
        }

        // ── Shared ───────────────────────────────────────────────────────────
        destination(Screen.Analytics.route, SystemBarInsets.Both) {
            LaunchedEffect(Unit) { onShowBottomBar(false, null) }
            AnalyticsScreen(onNavigateBack = { navController.navigateUp() })
        }

        destination(Screen.AccountDetail.route, SystemBarInsets.StatusBar) {
            LaunchedEffect(Unit) { onShowBottomBar(false, null) }
            AccountDetailScreen(onNavigateBack = { navController.navigateUp() })
        }

        destination(Screen.ChangePassword.route, SystemBarInsets.StatusBar) {
            LaunchedEffect(Unit) { onShowBottomBar(false, null) }
            ChangePasswordScreen(onNavigateBack = { navController.navigateUp() })
        }

        destination(Screen.Help.route, SystemBarInsets.Both) {
            LaunchedEffect(Unit) { onShowBottomBar(false, null) }
            HelpScreen(onNavigateBack = { navController.navigateUp() })
        }

        destination(
            route = Screen.PublicProfile.route,
            insets = SystemBarInsets.Both,
            arguments = listOf(navArgument("orgId") { type = NavType.StringType })
        ) {
            LaunchedEffect(Unit) { onShowBottomBar(false, null) }
            PublicProfileScreen(
                onNavigateBack = { navController.navigateUp() },
                onNavigateToListingDetail = { listingId ->
                    navController.navigate(Screen.ListingDetail.createRoute(listingId))
                }
            )
        }

        destination(Screen.Settings.route, SystemBarInsets.Both) {
            LaunchedEffect(Unit) { onShowBottomBar(false, null) }
            SettingsScreen(onNavigateBack = { navController.navigateUp() })
        }

        destination(
            route = Screen.NotificationInbox.route,
            insets = SystemBarInsets.Both,
            deepLinks = listOf(navDeepLink { uriPattern = "clearchain://notifications" })
        ) {
            LaunchedEffect(Unit) { onShowBottomBar(false, null) }
            NotificationInboxScreen(
                onNavigateBack = { navController.navigateUp() },
                onOpen = { navController.openNotificationDestination(it) }
            )
        }

        destination(
            route = Screen.Profile.route,
            insets = SystemBarInsets.NavigationBar,
            deepLinks = listOf(navDeepLink { uriPattern = "clearchain://profile" })
        ) {
            val getCurrentUserUseCase: GetCurrentUserUseCase =
                hiltViewModel<com.clearchain.app.presentation.profile.ProfileViewModel>().getCurrentUserUseCase
            LaunchedEffect(Unit) {
                val user = getCurrentUserUseCase().first()
                onShowBottomBar(true, user?.type)
            }
            ProfileScreen(
                onLogout = {
                    onShowBottomBar(false, null)
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onNavigateToAnalytics = { navController.navigate(Screen.Analytics.route) },
                onNavigateToHelp = { navController.navigate(Screen.Help.route) },
                onNavigateToAccountDetail = { navController.navigate(Screen.AccountDetail.route) },
                onNavigateToChangePassword = { navController.navigate(Screen.ChangePassword.route) },
                onNavigateToSettings = { navController.navigate(Screen.Settings.route) }
            )
        }
    }
}

/** Screens a tapped alert waits behind: signing in, first run and verification. */
private val AlertGateRoutes = setOf(
    Screen.Splash.route,
    Screen.Login.route,
    Screen.Register.route,
    Screen.ForgotPassword.route,
    Screen.EmailVerification.route,
    Screen.Onboarding.route,
    Screen.PendingReview.route
)
