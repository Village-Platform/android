package com.aghourservices.ui.navigation

import com.aghourservices.ui.home.BannerTarget
import com.aghourservices.ui.support.SupportPromptSheet
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Storefront
import com.aghourservices.ui.food.CartScreen
import com.aghourservices.ui.food.CheckoutScreen
import com.aghourservices.ui.food.FoodOrderScreen
import com.aghourservices.ui.food.FoodOrdersScreen
import com.aghourservices.ui.food.FoodScreen
import com.aghourservices.ui.food.MenuScreen
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.aghourservices.di.ExploreRequest
import com.aghourservices.ui.components.asHeading
import com.aghourservices.ui.theme.AccentTone
import com.aghourservices.ui.theme.accent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.aghourservices.ui.market.FavoritesScreen
import com.aghourservices.ui.market.ListingDetailScreen
import com.aghourservices.ui.market.ListingFormScreen
import com.aghourservices.ui.market.MarketScreen
import com.aghourservices.ui.market.MyListingsScreen
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aghourservices.ui.theme.NotoSansArabic
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavOptionsBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.aghourservices.R
import com.aghourservices.data.analytics.AnalyticsEvent
import com.aghourservices.data.remote.canManageFirms
import com.aghourservices.ui.account.AccountScreen
import com.aghourservices.ui.account.LoginScreen
import com.aghourservices.ui.account.RegisterScreen
import com.aghourservices.ui.admin.ArticleFormScreen
import com.aghourservices.ui.admin.FirmFormScreen
import com.aghourservices.ui.components.Chevron
import com.aghourservices.ui.components.appContainer
import com.aghourservices.data.remote.NotificationClickAction
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.ScreenTitle
import com.aghourservices.ui.explore.ExploreScreen
import com.aghourservices.ui.components.ContentAccess
import com.aghourservices.ui.firms.FirmDetailScreen
import com.aghourservices.ui.home.HomeFoodActions
import com.aghourservices.ui.home.HomeScreen
import com.aghourservices.ui.emergency.EmergencyContactsScreen
import com.aghourservices.ui.news.ArticleScreen
import com.aghourservices.ui.news.NewsScreen
import com.aghourservices.ui.owner.ChangePasswordScreen
import com.aghourservices.ui.owner.EditProfileScreen
import com.aghourservices.ui.owner.DeleteAccountScreen
import com.aghourservices.ui.owner.MyArticlesScreen
import com.aghourservices.ui.owner.MyFirmsScreen
import com.aghourservices.ui.profile.UserProfileScreen
import com.aghourservices.ui.owner.NotificationsScreen
import com.aghourservices.ui.support.SupportScreen
import com.aghourservices.ui.components.openLink
import com.aghourservices.ui.components.openPlayStore
import com.aghourservices.ui.components.openWhatsApp
import androidx.compose.ui.platform.LocalContext
import com.aghourservices.ui.theme.Aghour
import com.aghourservices.ui.welcome.LaunchScreen
import com.aghourservices.ui.welcome.WelcomeScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import androidx.lifecycle.compose.currentStateAsState
import kotlin.time.Duration.Companion.milliseconds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloatAsState

// ---- Type-safe routes ----
@Serializable
data object LoginRoute
@Serializable
data object RegisterRoute

// Bottom-bar tabs
@Serializable
data object HomeRoute
@Serializable
data object ExploreRoute
@Serializable
data object MarketRoute
@Serializable
data class ListingRoute(val listingId: Long)
@Serializable
data object NewListingRoute
@Serializable
data object MyListingsRoute
@Serializable
/** [tab]: the market opens its saved listings; the profile opens the places. */
data class FavoritesRoute(val tab: com.aghourservices.ui.market.FavoritesTab = com.aghourservices.ui.market.FavoritesTab.Firms)
@Serializable
data class EditListingRoute(val listingId: Long)
/** Wanted requests and alerts: [alerts] opens the saved searches, [mine] the user's own requests. */
@Serializable
data class WantedHubRoute(val alerts: Boolean = false, val mine: Boolean = false)
@Serializable
data object NewWantedRoute
@Serializable
data object NewsRoute
/** Food Delivery: DorfSys restaurants (android#73). Opened from the Home card and the Explore tile while app_config turns it on. */
@Serializable
data object FoodRoute
@Serializable
data class FoodMenuRoute(val slug: String)
@Serializable
data object CartRoute
/** Signed-in users only: a guest goes through LoginRoute first (pendingCheckout). */
@Serializable
data object CheckoutRoute
/** One order's live status: opened after checkout, from "طلباتي", or from a push. [restaurantName] titles it until it loads. */
@Serializable
data class FoodOrderRoute(val trackingToken: String, val restaurantName: String? = null)
/** "طلباتي": the user's food orders, newest first. */
@Serializable
data object FoodOrdersRoute
@Serializable
/** [categoryKey]: a section key from the server (e.g. "critical") to scroll to; null = the top. */
data class EmergencyContactsRoute(val categoryKey: String? = null)

// Pushed screens
/** The profile: opened from the avatar on Home and Explore (it used to be a tab). */
@Serializable
data object AccountRoute
@Serializable
data class FirmRoute(val firmId: Long)
@Serializable
/** [comments]: opened from a post's comment button, so it scrolls to the comments. */
data class ArticleRoute(val articleId: Long, val comments: Boolean = false)

/** Someone's public profile (owner of a firm, author of a post). */
@Serializable
data class UserRoute(val userId: Long)
/** Optional support (InstaPay, Vodafone Cash); only reachable while the dashboard sets an account. */
@Serializable
data object SupportRoute
@Serializable
data object NotificationsRoute
@Serializable
data object ChangePasswordRoute

@Serializable
data object EditProfileRoute
@Serializable
data object DeleteAccountRoute
@Serializable
data object MyFirmsRoute
@Serializable
data object MyArticlesRoute

// Submissions by signed-in users: their own firms and articles. Moderation lives in the dashboard.
@Serializable
data object NewFirmRoute
@Serializable
data class EditFirmRoute(val firmId: Long)
/** [kind] preselects news / announcement / article (the add sheet); null = the form's default. */
@Serializable
data class NewArticleRoute(val kind: String? = null)
@Serializable
data class EditArticleRoute(val articleId: Long)

/** Filled icon on the selected tab, outlined on the others; the gold label also marks the selection. */
private data class Tab(
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val icon: ImageVector,
    val matches: (NavDestination) -> Boolean,
)

private val tabs = listOf(
    Tab(
        HomeRoute,
        R.string.tab_home,
        Icons.Filled.Home,
        Icons.Outlined.Home
    ) { it.hasRoute<HomeRoute>() },
    Tab(
        ExploreRoute,
        R.string.tab_explore,
        Icons.Filled.Explore,
        Icons.Outlined.Explore
    ) { it.hasRoute<ExploreRoute>() },
    Tab(
        MarketRoute,
        R.string.tab_market,
        Icons.Filled.ShoppingBag,
        Icons.Outlined.ShoppingBag
    ) { it.hasRoute<MarketRoute>() },
    Tab(
        NewsRoute,
        R.string.tab_news,
        Icons.Filled.Newspaper,
        Icons.Outlined.Newspaper
    ) { it.hasRoute<NewsRoute>() },
)

/** What the add sheet can open. Each needs an account: a guest signs in first, then lands on it. */
private enum class AddTarget(val route: Any) {
    Firm(NewFirmRoute),
    News(NewArticleRoute("news")),
    Deaths(NewArticleRoute("deaths")),
    Sell(NewListingRoute),
}

private enum class Stage { Launch, Welcome, Main }

/** Minimum time the logo stays up after the system splash, so the name can be read. */
private const val LAUNCH_MS = 1200L

@Composable
fun AppNavigation() {
    val container = appContainer()
    val welcomeDone by container.session.welcomeDone.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    // Launch logo once per app start (not again after rotation or returning from the background).
    var launchDone by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!launchDone) {
            delay(LAUNCH_MS.milliseconds)
            launchDone = true
        }
    }

    // Welcome is shown once, on top of the app (not part of the back stack, so Home stays the
    // start destination and the bottom tabs always pop back to it correctly).
    var showWelcome by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var openLoginAfterWelcome by rememberSaveable { mutableStateOf(false) }
    if (showWelcome == null) welcomeDone?.let { showWelcome = !it }

    val stage = when {
        !launchDone || showWelcome == null -> Stage.Launch
        showWelcome == true -> Stage.Welcome
        else -> Stage.Main
    }
    // The welcome artwork is outside the nav graph, so it is not counted by MainNavigation.
    LaunchedEffect(stage) { if (stage == Stage.Welcome) container.analytics.logScreenView("Welcome") }
    // Soft cross-fades: logo -> welcome artwork (first launch) or straight into the app.
    Crossfade(targetState = stage, animationSpec = tween(450), label = "stage") { current ->
        when (current) {
            Stage.Launch -> LaunchScreen()
            Stage.Welcome -> WelcomeScreen(
                onStart = {
                    container.analytics.log(AnalyticsEvent.WelcomeCompleted("start"))
                    scope.launch { container.session.setWelcomeDone() }
                    showWelcome = false
                },
                onLogin = {
                    container.analytics.log(AnalyticsEvent.WelcomeCompleted("login"))
                    scope.launch { container.session.setWelcomeDone() }
                    openLoginAfterWelcome = true
                    showWelcome = false
                },
            )

            Stage.Main -> MainNavigation(
                openLogin = openLoginAfterWelcome,
                onLoginOpened = { openLoginAfterWelcome = false })
        }
    }
}

@Composable
private fun MainNavigation(openLogin: Boolean, onLoginOpened: () -> Unit) {
    val container = appContainer()
    val user by container.auth.currentUser.collectAsStateWithLifecycle()
    // Set in the dashboard (app_config): support accounts and contact links. Hidden until known.
    val appConfig by container.appConfig.config.collectAsStateWithLifecycle()
    val supportOn = appConfig?.support?.available == true
    // The Food Delivery tab (food_browsing or food_ordering, and a DorfSys server), and ordering in it
    // (food_ordering): the cart, checkout and my orders. Null while loading = hidden.
    val foodOn = appConfig?.foodTabOn == true
    val foodOrdering = appConfig?.foodOrderingOn == true
    val contact = appConfig?.contact
    val context = LocalContext.current
    // The app is for end users whatever their role: staff moderate from the dashboard. These only
    // pick which entry points show; the server's policies still decide every request.
    val canManageFirms = user.canManageFirms
    val contentAccess = ContentAccess(userId = user?.id)
    val nav = rememberNavController()
    LaunchedEffect(openLogin) {
        if (openLogin) {
            onLoginOpened()
            nav.navigate(LoginRoute)
        }
    }
    val backStack by nav.currentBackStackEntryAsState()
    val destination = backStack?.destination
    // Every screen in one place: an analytics screen_view, and a breadcrumb so a crash report lists
    // the screens the user went through before it.
    LaunchedEffect(destination?.route) {
        destination?.route?.let { route ->
            val screen = screenName(route)
            container.analytics.logScreenView(screen)
            container.crashReporting.log("screen: $screen")
        }
    }

    val pendingAction by container.pendingNotificationAction.collectAsStateWithLifecycle()
    val isNavReady = backStack?.lifecycle?.currentStateAsState()?.value == Lifecycle.State.RESUMED

    // A food push tapped while signed out: after signing in, that order in place of the auth screen.
    var pendingFoodOrder by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(pendingAction, isNavReady) {
        val action = pendingAction ?: return@LaunchedEffect
        if (!isNavReady) return@LaunchedEffect

        container.pendingNotificationAction.value = null
        when (action) {
            is NotificationClickAction.OpenArticle -> nav.go(ArticleRoute(action.articleId))
            is NotificationClickAction.OpenFirm -> nav.go(FirmRoute(action.firmId))
            is NotificationClickAction.OpenCategory -> {
                container.exploreRequest.value = ExploreRequest(categoryId = action.categoryId)
                nav.navigateToTab(ExploreRoute)
            }

            NotificationClickAction.OpenMyFirms -> nav.go(MyFirmsRoute)
            NotificationClickAction.OpenNews -> nav.navigateToTab(NewsRoute)
            NotificationClickAction.OpenNotifications -> nav.go(NotificationsRoute)
            is NotificationClickAction.OpenListing -> nav.go(ListingRoute(action.listingId))
            NotificationClickAction.OpenMyListings -> nav.go(MyListingsRoute)
            NotificationClickAction.OpenMyWanted -> nav.go(WantedHubRoute(mine = true))
            NotificationClickAction.OpenSavedSearches -> nav.go(WantedHubRoute(alerts = true))
            is NotificationClickAction.OpenFoodOrder -> when {
                appConfig?.foodOrderingOn == false -> nav.go(NotificationsRoute)
                user == null -> {
                    pendingFoodOrder = action.trackingToken
                    nav.go(LoginRoute)
                }
                // Already showing that order: refresh it instead of stacking a second copy.
                destination?.hasRoute<FoodOrderRoute>() == true &&
                    backStack?.toRoute<FoodOrderRoute>()?.trackingToken == action.trackingToken ->
                    container.foodOrderUpdates.tryEmit(action.trackingToken)
                else -> nav.go(FoodOrderRoute(action.trackingToken))
            }
        }
    }
    // Food Delivery turned off in the dashboard while one of its screens is open: back to Home.
    // Ordering alone turned off on a cart, checkout or order screen: back to the restaurants.
    // Only on a known answer: while app_config loads (null) nothing is closed.
    LaunchedEffect(appConfig?.foodTabOn, appConfig?.foodOrderingOn, destination?.route, isNavReady) {
        val d = destination ?: return@LaunchedEffect
        val config = appConfig ?: return@LaunchedEffect
        if (!isNavReady) return@LaunchedEffect
        val ordering = d.hasRoute<CartRoute>() || d.hasRoute<CheckoutRoute>() ||
            d.hasRoute<FoodOrderRoute>() || d.hasRoute<FoodOrdersRoute>()
        val browsing = d.hasRoute<FoodRoute>() || d.hasRoute<FoodMenuRoute>()
        when {
            !config.foodTabOn && (browsing || ordering) -> nav.navigateToTab(HomeRoute)
            // Back to the restaurants, on top of Home (no second copy).
            !config.foodOrderingOn && ordering -> nav.navigate(FoodRoute) {
                popUpTo<HomeRoute>()
                launchSingleTop = true
            }
        }
    }
    // Signed out on checkout (or the session expired: a 401 clears it): back to the cart, which
    // offers to sign in again. Ordering needs an account.
    // The order screens need the DorfSys token too, which is an account's.
    LaunchedEffect(user, destination?.route, isNavReady) {
        val d = destination
        if (user == null && isNavReady && d != null &&
            (d.hasRoute<CheckoutRoute>() || d.hasRoute<FoodOrderRoute>() || d.hasRoute<FoodOrdersRoute>())
        ) nav.back()
    }
    val currentTab = destination?.let { d -> tabs.firstOrNull { it.matches(d) } }
    var showAddSheet by rememberSaveable { mutableStateOf(false) }
    // Opened by the bar's + (tabs) or the profile's «ضيف جديد». A deep link or notification that
    // pushes another screen while it is open closes it, so it does not pop back up later.
    var addSheetRoute by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(destination?.route) { if (destination?.route != addSheetRoute) showAddSheet = false }
    val openAddSheet: () -> Unit = {
        addSheetRoute = destination?.route
        showAddSheet = true
    }

    // An add option chosen by a guest: they sign in (or register) first, then land on it.
    var pendingAdd by rememberSaveable { mutableStateOf<String?>(null) }
    // A guest who tapped "order" in the cart: after signing in, checkout in place of the auth screen.
    // The cart is on disk, so it is still there.
    var pendingCheckout by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(destination?.route) {
        val route = destination ?: return@LaunchedEffect
        if (!route.hasRoute<LoginRoute>() && !route.hasRoute<RegisterRoute>()) {
            pendingAdd = null
            pendingCheckout = false
            pendingFoodOrder = null
        }
    }
    val openAdd: (AddTarget) -> Unit = { target ->
        if (nav.isIdle()) {
            showAddSheet = false
            if (user == null) {
                pendingAdd = target.name
                nav.go(LoginRoute)
            } else {
                nav.go(target.route)
            }
        }
    }
    /** After login or register: the add screen a guest picked (or checkout, or a pushed order), in place of the auth screen; else back. */
    val afterAuth: () -> Unit = {
        val target: Any? = pendingAdd?.let { name -> AddTarget.entries.firstOrNull { it.name == name }?.route }
            ?: CheckoutRoute.takeIf { pendingCheckout }
            ?: pendingFoodOrder?.let { FoodOrderRoute(it) }
        pendingAdd = null
        pendingCheckout = false
        pendingFoodOrder = null
        val authId = nav.currentDestination?.id
        if (target != null && authId != null) {
            nav.navigate(target) { popUpTo(authId) { inclusive = true } }
        } else {
            nav.afterAuth()
        }
    }
    val openProfile: () -> Unit = { nav.go(AccountRoute) }
    val openFood: (AnalyticsEvent.FoodEntry) -> Unit = { entry ->
        container.analytics.log(AnalyticsEvent.FoodOpened(entry))
        nav.go(FoodRoute)
    }
    val c = Aghour.colors

    Scaffold(
        containerColor = c.page,
        contentColor = c.ink,
        bottomBar = {
            if (currentTab != null) {
                MainBottomBar(
                    current = currentTab,
                    onTab = { nav.navigateToTab(it.route) },
                    onAdd = openAddSheet,
                )
            }
        },
    ) { padding ->
        val bottom = PaddingValues(bottom = padding.calculateBottomPadding())
        NavHost(
            navController = nav,
            startDestination = HomeRoute,
            modifier = Modifier
                .padding(bottom)
                .consumeWindowInsets(bottom),
            // Tabs cross-fade; pushed screens slide in from the reading side (right-to-left aware) and
            // slide back on Back. Short distance + fade = smooth, no full-width jumps.
            enterTransition = { if (isTabSwitch()) fadeIn(tween(TAB_MS)) else pushEnter() },
            exitTransition = { if (isTabSwitch()) fadeOut(tween(TAB_MS)) else pushExit() },
            popEnterTransition = { if (isTabSwitch()) fadeIn(tween(TAB_MS)) else popEnter() },
            popExitTransition = { if (isTabSwitch()) fadeOut(tween(TAB_MS)) else popExit() },
        ) {
            // ---- Auth ----
            composable<LoginRoute> {
                LoginScreen(
                    onBack = { nav.back() },
                    onDone = afterAuth,
                    onGoToRegister = {
                        nav.go(RegisterRoute) {
                            popUpTo<LoginRoute> {
                                inclusive = true
                            }
                        }
                    },
                )
            }
            composable<RegisterRoute> {
                RegisterScreen(
                    onBack = { nav.back() },
                    onDone = afterAuth,
                    onGoToLogin = {
                        nav.go(LoginRoute) {
                            popUpTo<RegisterRoute> {
                                inclusive = true
                            }
                        }
                    },
                )
            }

            // ---- Tabs ----
            composable<HomeRoute> {
                HomeScreen(
                    onProfile = openProfile,
                    onNotifications = { nav.go(NotificationsRoute) },
                    onExplore = { request ->
                        container.exploreRequest.value = request
                        nav.navigateToTab(ExploreRoute)
                    },
                    onCategoryClick = { category ->
                        container.analytics.log(
                            AnalyticsEvent.SelectCategory(
                                category.id,
                                category.name,
                                AnalyticsEvent.Source.Home
                            )
                        )
                        container.exploreRequest.value = ExploreRequest(categoryId = category.id)
                        nav.navigateToTab(ExploreRoute)
                    },
                    onArticleClick = { nav.go(ArticleRoute(it)) },
                    onSeeAllNews = { nav.navigateToTab(NewsRoute) },
                    onListingClick = { nav.go(ListingRoute(it)) },
                    onSeeAllMarket = { nav.navigateToTab(MarketRoute) },
                    onSell = { openAdd(AddTarget.Sell) },
                    onFirmClick = { nav.go(FirmRoute(it.id)) },
                    onAddFirm = { openAdd(AddTarget.Firm) },
                    onEmergencyDirectory = { nav.go(emergencyContactsDirectoryRoute()) },
                    onSupport = if (supportOn) ({ nav.go(SupportRoute) }) else null,
                    food = if (foodOn) HomeFoodActions(
                        onOpen = { openFood(AnalyticsEvent.FoodEntry.HomeCard) },
                        onCart = if (foodOrdering) ({
                            container.analytics.log(AnalyticsEvent.FoodOpened(AnalyticsEvent.FoodEntry.HomeCart))
                            nav.go(CartRoute)
                        }) else null,
                        // Orders need the account's DorfSys token.
                        onOrder = if (foodOrdering && user != null) ({ token, restaurant ->
                            container.analytics.log(AnalyticsEvent.FoodOpened(AnalyticsEvent.FoodEntry.HomeOrder))
                            nav.go(FoodOrderRoute(token, restaurant))
                        }) else null,
                    ) else null,
                    onBanner = { target ->
                        when (target) {
                            is BannerTarget.Web -> context.openLink(target.url)
                            is BannerTarget.Firm -> nav.go(FirmRoute(target.id))
                            is BannerTarget.Article -> nav.go(ArticleRoute(target.id))
                            is BannerTarget.Listing -> nav.go(ListingRoute(target.id))
                            is BannerTarget.Category -> {
                                container.exploreRequest.value = ExploreRequest(categoryId = target.id)
                                nav.navigateToTab(ExploreRoute)
                            }
                        }
                    },
                )
            }
            composable<EmergencyContactsRoute> { entry ->
                EmergencyContactsScreen(
                    initialCategory = entry.toRoute<EmergencyContactsRoute>().categoryKey,
                    onBack = { nav.back() },
                )
            }
            composable<ExploreRoute> {
                ExploreScreen(
                    onFirmClick = { nav.go(FirmRoute(it.id)) },
                    onProfile = openProfile,
                    onLogin = { nav.go(LoginRoute) },
                    onFood = if (foodOn) ({ openFood(AnalyticsEvent.FoodEntry.Explore) }) else null,
                )
            }
            composable<MarketRoute> {
                MarketScreen(
                    onListingClick = { nav.go(ListingRoute(it.id)) },
                    onMyListings = { if (user == null) nav.go(LoginRoute) else nav.go(MyListingsRoute) },
                    onFavorites = { if (user == null) nav.go(LoginRoute) else nav.go(FavoritesRoute(com.aghourservices.ui.market.FavoritesTab.Listings)) },
                    onWanted = { nav.go(WantedHubRoute()) },
                    onLogin = { nav.go(LoginRoute) },
                )
            }
            composable<WantedHubRoute> { entry ->
                val route = entry.toRoute<WantedHubRoute>()
                com.aghourservices.ui.realestate.WantedHubScreen(
                    startTab = if (route.alerts) com.aghourservices.ui.realestate.WantedHubTab.Alerts else com.aghourservices.ui.realestate.WantedHubTab.Wanted,
                    startMine = route.mine,
                    onBack = { nav.back() },
                    onLogin = { nav.go(LoginRoute) },
                    onNewWanted = { nav.go(NewWantedRoute) },
                    // Opened from the market: go back to it. From a push: switch to the tab.
                    onOpenSearch = { if (!nav.popBackStack<MarketRoute>(inclusive = false)) nav.navigateToTab(MarketRoute) },
                )
            }
            composable<NewWantedRoute> {
                com.aghourservices.ui.realestate.WantedFormScreen(onBack = { nav.back() }, onSent = { nav.back() })
            }
            composable<FoodRoute> {
                FoodScreen(
                    onRestaurant = { nav.go(FoodMenuRoute(it.slug)) },
                    onCart = if (foodOrdering) ({ nav.go(CartRoute) }) else null,
                    onBack = { nav.back() },
                )
            }
            composable<FoodMenuRoute> { entry ->
                MenuScreen(
                    slug = entry.toRoute<FoodMenuRoute>().slug,
                    onBack = { nav.back() },
                    onCart = if (foodOrdering) ({ nav.go(CartRoute) }) else null,
                )
            }
            composable<CartRoute> {
                CartScreen(
                    onBack = { nav.back() },
                    // From that restaurant's menu: back to it, not a second copy on top.
                    onMenu = { slug ->
                        val previous = nav.previousBackStackEntry
                        val fromMenu = previous?.destination?.hasRoute<FoodMenuRoute>() == true &&
                            previous.toRoute<FoodMenuRoute>().slug == slug
                        if (fromMenu) nav.back() else nav.go(FoodMenuRoute(slug))
                    },
                    onCheckout = {
                        if (user != null) {
                            nav.go(CheckoutRoute)
                        } else if (nav.isIdle()) {
                            pendingCheckout = true
                            nav.go(LoginRoute)
                        }
                    },
                )
            }
            composable<CheckoutRoute> {
                CheckoutScreen(
                    onBack = { nav.back() },
                    onEditProfile = { nav.go(EditProfileRoute) },
                    onBackToCart = { nav.back() },
                    onPlaced = { token, restaurant ->
                        // The cart is empty now: Back from the order goes past it and checkout.
                        nav.navigate(FoodOrderRoute(token, restaurant)) { popUpTo<CartRoute> { inclusive = true } }
                    },
                )
            }
            composable<FoodOrderRoute> { entry ->
                val route = entry.toRoute<FoodOrderRoute>()
                FoodOrderScreen(
                    trackingToken = route.trackingToken,
                    restaurantName = route.restaurantName,
                    onBack = { nav.back() },
                )
            }
            composable<FoodOrdersRoute> {
                FoodOrdersScreen(
                    onBack = { nav.back() },
                    onOrder = { nav.go(FoodOrderRoute(it.trackingToken, it.restaurantName)) },
                )
            }
            composable<NewsRoute> {
                NewsScreen(
                    onArticleClick = { nav.go(ArticleRoute(it.id)) },
                    onOpenProfile = { nav.go(UserRoute(it)) },
                    access = contentAccess,
                    onEditArticle = { nav.go(EditArticleRoute(it.id)) },
                    onComments = { nav.go(ArticleRoute(it.id, comments = true)) },
                    onLogin = { nav.go(LoginRoute) },
                )
            }
            composable<AccountRoute> {
                AccountScreen(
                    onBack = { nav.back() },
                    onLogin = { nav.go(LoginRoute) },
                    onRegister = { nav.go(RegisterRoute) },
                    onSupport = if (supportOn) ({ nav.go(SupportRoute) }) else null,
                    onFacebook = contact?.facebookUrl?.takeIf { it.isNotBlank() }?.let { url ->
                        {
                            container.analytics.log(AnalyticsEvent.ContactUs("facebook"))
                            context.openLink(url)
                        }
                    },
                    onWhatsApp = contact?.whatsapp?.takeIf { it.isNotBlank() }?.let { number ->
                        {
                            container.analytics.log(AnalyticsEvent.ContactUs("whatsapp"))
                            context.openWhatsApp(number)
                        }
                    },
                    // An explicit tap goes to the Play listing: the in-app review flow is for prompts
                    // (RatePrompter), and Play may silently show nothing there.
                    onRateApp = {
                        container.analytics.log(AnalyticsEvent.RateApp("menu"))
                        context.openPlayStore()
                    },
                    onNotifications = { nav.go(NotificationsRoute) },
                    onEditProfile = { nav.go(EditProfileRoute) },
                    onChangePassword = { nav.go(ChangePasswordRoute) },
                    onMyFirms = { nav.go(MyFirmsRoute) },
                    onMyArticles = { nav.go(MyArticlesRoute) },
                    onMyListings = { nav.go(MyListingsRoute) },
                    onMyOrders = if (foodOrdering) ({ nav.go(FoodOrdersRoute) }) else null,
                    onFavorites = { nav.go(FavoritesRoute()) },
                    onDeleteAccount = { nav.go(DeleteAccountRoute) },
                    onFirmClick = { nav.go(FirmRoute(it.id)) },
                    onArticleClick = { nav.go(ArticleRoute(it.id)) },
                    onAddFirm = { nav.go(NewFirmRoute) },
                    onAdd = openAddSheet,
                )
            }

            // ---- Details ----
            composable<FavoritesRoute> { entry ->
                FavoritesScreen(
                    onBack = { nav.back() },
                    onListingClick = { nav.go(ListingRoute(it.id)) },
                    onFirmClick = { nav.go(FirmRoute(it.id)) },
                    initialTab = entry.toRoute<FavoritesRoute>().tab,
                )
            }
            composable<MyListingsRoute> {
                MyListingsScreen(
                    onBack = { nav.back() },
                    onNewListing = { nav.go(NewListingRoute) },
                    onOpen = { nav.go(ListingRoute(it)) },
                    onEdit = { nav.go(EditListingRoute(it)) },
                )
            }
            composable<NewListingRoute> {
                ListingFormScreen(
                    listingId = null,
                    onBack = { nav.back() },
                    // Replace the form; when it was opened from my listings, land back on that same screen.
                    onViewMyListings = {
                        nav.go(MyListingsRoute) {
                            popUpTo<NewListingRoute> { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                    onSaved = { nav.back() },
                    onHome = { nav.navigateToTab(HomeRoute) },
                )
            }
            composable<EditListingRoute> { entry ->
                ListingFormScreen(
                    listingId = entry.toRoute<EditListingRoute>().listingId,
                    onBack = { nav.back() },
                    onViewMyListings = { nav.back() },
                    onSaved = { nav.back() },
                    onHome = { nav.navigateToTab(HomeRoute) },
                )
            }
            composable<ListingRoute> { entry ->
                ListingDetailScreen(
                    listingId = entry.toRoute<ListingRoute>().listingId,
                    onBack = { nav.back() },
                    onLogin = { nav.go(LoginRoute) },
                    onManage = { nav.go(MyListingsRoute) },
                    onEdit = { nav.go(EditListingRoute(it)) },
                )
            }
            composable<FirmRoute> { entry ->
                val firmId = entry.toRoute<FirmRoute>().firmId
                FirmDetailScreen(
                    firmId = firmId,
                    onBack = { nav.back() },
                    access = contentAccess,
                    onEdit = { nav.go(EditFirmRoute(firmId)) },
                    onOpenProfile = { nav.go(UserRoute(it)) },
                    onLogin = { nav.go(LoginRoute) },
                )
            }
            composable<ArticleRoute> { entry ->
                val route = entry.toRoute<ArticleRoute>()
                val articleId = route.articleId
                ArticleScreen(
                    articleId = articleId,
                    onBack = { nav.back() },
                    access = contentAccess,
                    onEdit = { nav.go(EditArticleRoute(articleId)) },
                    onOpenProfile = { nav.go(UserRoute(it)) },
                    focusComments = route.comments,
                    onLogin = { nav.go(LoginRoute) },
                )
            }
            composable<UserRoute> { entry ->
                UserProfileScreen(
                    userId = entry.toRoute<UserRoute>().userId,
                    onBack = { nav.back() },
                    onFirmClick = { nav.go(FirmRoute(it.id)) },
                    onArticleClick = { nav.go(ArticleRoute(it.id)) },
                )
            }

            composable<SupportRoute> { SupportScreen(onBack = { nav.back() }) }
            composable<NotificationsRoute> {
                NotificationsScreen(
                    onBack = { nav.back() },
                    onOpenAction = { action ->
                        when (action) {
                            is NotificationClickAction.OpenArticle -> nav.go(ArticleRoute(action.articleId))
                            is NotificationClickAction.OpenFirm -> nav.go(FirmRoute(action.firmId))
                            is NotificationClickAction.OpenCategory -> {
                                container.exploreRequest.value = ExploreRequest(categoryId = action.categoryId)
                                nav.navigateToTab(ExploreRoute)
                            }

                            NotificationClickAction.OpenMyFirms -> nav.go(MyFirmsRoute)
                            NotificationClickAction.OpenNews -> nav.navigateToTab(NewsRoute)
                            NotificationClickAction.OpenNotifications -> {}
                            is NotificationClickAction.OpenListing -> nav.go(ListingRoute(action.listingId))
                            NotificationClickAction.OpenMyListings -> nav.go(MyListingsRoute)
                            NotificationClickAction.OpenMyWanted -> nav.go(WantedHubRoute(mine = true))
                            NotificationClickAction.OpenSavedSearches -> nav.go(WantedHubRoute(alerts = true))
                            is NotificationClickAction.OpenFoodOrder -> nav.go(FoodOrderRoute(action.trackingToken))
                        }
                    },
                )
            }
            composable<ChangePasswordRoute> { ChangePasswordScreen(onBack = { nav.back() }) }
            composable<EditProfileRoute> { EditProfileScreen(onBack = { nav.back() }) }
            composable<DeleteAccountRoute> { DeleteAccountScreen(onBack = { nav.back() }) }
            composable<MyFirmsRoute> {
                MyFirmsScreen(
                    onBack = { nav.back() },
                    onFirmClick = { nav.go(FirmRoute(it.id)) },
                    onEditFirm = { nav.go(EditFirmRoute(it.id)) },
                    onAddFirm = if (canManageFirms) ({ nav.go(NewFirmRoute) }) else null,
                )
            }
            composable<MyArticlesRoute> {
                MyArticlesScreen(
                    onBack = { nav.back() },
                    onArticleClick = { nav.go(ArticleRoute(it.id)) },
                    onEditArticle = { nav.go(EditArticleRoute(it.id)) },
                    onAddArticle = { nav.go(NewArticleRoute()) },
                )
            }

            // ---- Submissions: the user's own firms and articles; both go to review in the dashboard ----
            composable<NewFirmRoute> {
                FirmFormScreen(
                    firmId = null,
                    onBack = { nav.back() },
                    // Open the new firm in place of the form, so Back returns to the profile.
                    onSaved = { id ->
                        nav.go(FirmRoute(id)) {
                            popUpTo<NewFirmRoute> {
                                inclusive = true
                            }
                        }
                    },
                    onHome = { nav.navigateToTab(HomeRoute) },
                )
            }
            composable<EditFirmRoute> { entry ->
                FirmFormScreen(
                    firmId = entry.toRoute<EditFirmRoute>().firmId,
                    onBack = { nav.back() },
                    onSaved = { nav.back() },
                )
            }
            composable<NewArticleRoute> { entry ->
                ArticleFormScreen(
                    articleId = null,
                    initialKind = entry.toRoute<NewArticleRoute>().kind,
                    onBack = { nav.back() },
                    onSaved = { id ->
                        nav.go(ArticleRoute(id)) {
                            popUpTo<NewArticleRoute> {
                                inclusive = true
                            }
                        }
                    },
                    onHome = { nav.navigateToTab(HomeRoute) },
                )
            }
            composable<EditArticleRoute> { entry ->
                ArticleFormScreen(
                    articleId = entry.toRoute<EditArticleRoute>().articleId,
                    onBack = { nav.back() },
                    onSaved = { nav.back() },
                )
            }
        }
    }

    if (showAddSheet) {
        AddSheet(onDismiss = { showAddSheet = false }, onPick = openAdd)
    }

    // After a good moment (SupportPrompter decides when), while the dashboard offers support.
    val supportSheetDue by container.support.sheetDue.collectAsStateWithLifecycle()
    var showSupportSheet by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(supportSheetDue, supportOn) {
        if (supportSheetDue && supportOn) {
            container.support.markSheetShown()
            container.analytics.log(AnalyticsEvent.SupportPrompt("sheet", "shown"))
            showSupportSheet = true
        }
    }
    if (showSupportSheet && !showAddSheet) {
        SupportPromptSheet(
            onOpen = {
                showSupportSheet = false
                container.analytics.log(AnalyticsEvent.SupportPrompt("sheet", "open"))
                nav.go(SupportRoute)
            },
            onDismiss = {
                showSupportSheet = false
                container.analytics.log(AnalyticsEvent.SupportPrompt("sheet", "close"))
            },
        )
    }
}

/**
 * The bottom bar: four tabs around the + in the middle, on surface with a hairline on top
 * (design system, Navigation). The selected tab carries a soft primary pill behind its filled
 * icon; the + is an action, never the selected tab, so it is a solid primary button sitting
 * inside the bar (nothing rises over the content) and opens [AddSheet].
 */
@Composable
private fun MainBottomBar(current: Tab, onTab: (Tab) -> Unit, onAdd: () -> Unit) {
    val c = Aghour.colors
    Column(Modifier.fillMaxWidth().background(c.surface)) {
        HorizontalDivider(color = c.line)
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(BAR_HEIGHT)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Right to left: الرئيسية، استكشف، (+)، السوق، الأخبار. Always these five: features the
            // dashboard turns on and off get entry points inside screens (food: Home and Explore).
            BarTab(tabs[0], tabs[0] == current) { onTab(tabs[0]) }
            BarTab(tabs[1], tabs[1] == current) { onTab(tabs[1]) }
            AddButton(onAdd)
            BarTab(tabs[2], tabs[2] == current) { onTab(tabs[2]) }
            BarTab(tabs[3], tabs[3] == current) { onTab(tabs[3]) }
        }
    }
}

private val BAR_HEIGHT = 68.dp

@Composable
private fun RowScope.BarTab(tab: Tab, selected: Boolean, onClick: () -> Unit) {
    val c = Aghour.colors
    val color = if (selected) c.brand else c.muted
    // The one authored moment: the pill grows out from the icon when a tab becomes selected.
    val pill by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "tabPill",
    )
    Column(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .selectable(
                selected = selected,
                role = Role.Tab,
                interactionSource = null,
                indication = null,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(width = 56.dp, height = 30.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer { scaleX = 0.6f + 0.4f * pill; alpha = pill }
                    .background(c.primary.copy(alpha = 0.12f), RoundedCornerShape(50)),
            )
            Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(3.dp))
        Text(
            stringResource(tab.labelRes),
            color = color,
            fontFamily = NotoSansArabic,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            maxLines = 1,
        )
    }
}

/**
 * The + action: a 52 x 44 primary button with a radius of 16 (the design system's FAB shape),
 * centred in its slot. A soft, offset neutral shadow lifts it a little; it never leaves the bar.
 */
@Composable
private fun RowScope.AddButton(onClick: () -> Unit) {
    val c = Aghour.colors
    val description = stringResource(R.string.tab_add_description)
    val shape = RoundedCornerShape(16.dp)
    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(width = 52.dp, height = 44.dp)
                .shadow(elevation = 4.dp, shape = shape, ambientColor = Color.Black.copy(alpha = 0.10f), spotColor = Color.Black.copy(alpha = 0.22f))
                .clip(shape)
                .background(c.primary)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = c.onPrimary, modifier = Modifier.size(26.dp))
        }
    }
}

/** "What do you want to add?": five options, each opening its form. Everything added goes to review. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddSheet(onDismiss: () -> Unit, onPick: (AddTarget) -> Unit) {
    val c = Aghour.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.surface,
        contentColor = c.ink,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = c.line) },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(R.string.add_sheet_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = c.ink,
                        modifier = Modifier.asHeading(),
                    )
                    Text(stringResource(R.string.add_sheet_subtitle), style = MaterialTheme.typography.bodySmall, color = c.muted)
                }
                Spacer(Modifier.width(8.dp))
                val close = stringResource(R.string.close)
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(c.surface2)
                        .clickable(role = Role.Button) {
                            scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
                        }
                        .semantics { contentDescription = close },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null, tint = c.ink, modifier = Modifier.size(20.dp))
                }
            }
            AddOption(Icons.Outlined.Storefront, AccentTone.Green, R.string.add_firm, R.string.add_option_firm_hint) { onPick(AddTarget.Firm) }
            AddOption(Icons.Outlined.Newspaper, AccentTone.Blue, R.string.add_option_news, R.string.add_option_news_hint) { onPick(AddTarget.News) }
            AddOption(Icons.Outlined.Campaign, AccentTone.Orange, R.string.add_option_deaths, R.string.add_option_deaths_hint) { onPick(AddTarget.Deaths) }
            AddOption(Icons.Outlined.ShoppingBag, AccentTone.Pink, R.string.add_option_sell, R.string.add_option_sell_hint) { onPick(AddTarget.Sell) }
        }
    }
}

@Composable
private fun AddOption(icon: ImageVector, tone: AccentTone, title: Int, subtitle: Int, onClick: () -> Unit) {
    val c = Aghour.colors
    val a = accent(tone)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(c.surface)
            .border(1.dp, c.line, RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(a.bg), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = a.fg, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleSmall, color = c.ink)
            Text(stringResource(subtitle), style = MaterialTheme.typography.bodySmall, color = c.muted)
        }
        Spacer(Modifier.width(8.dp))
        Chevron()
    }
}

/** "com.aghourservices.ui.navigation.FirmRoute/{firmId}" -> "Firm". */
private fun screenName(route: String): String =
    route.substringBefore('/').substringBefore('?').substringAfterLast('.').removeSuffix("Route")

internal fun emergencyContactsDirectoryRoute(): EmergencyContactsRoute = EmergencyContactsRoute()

// ---- Safe navigation ----
//
// Taps that arrive while a screen is still animating in/out (double taps, fast back presses)
// used to push the same screen twice or pop the last screen and leave a blank page.
// Only the screen that is fully visible (RESUMED) may navigate.

internal fun NavHostController.isIdle(): Boolean =
    currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED

/** Navigate once, ignoring repeated taps during transitions. */
fun NavHostController.go(route: Any, builder: NavOptionsBuilder.() -> Unit = {}) {
    if (isIdle()) navigate(route, builder)
}

/** Back that never empties the stack. */
fun NavHostController.back() {
    if (isIdle() && previousBackStackEntry != null) popBackStack()
}

/** Bottom-bar behaviour: one copy per tab, state restored when switching back, Back returns to Home. */
fun NavHostController.navigateToTab(route: Any) {
    if (!isIdle()) return
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** After login/register: return to the screen that asked for it (Account or Home). */
private fun NavHostController.afterAuth() {
    if (previousBackStackEntry != null) {
        popBackStack()
    } else {
        navigate(HomeRoute)
    }
}

// ---- Transitions ----

private const val NAV_MS = 320
private const val TAB_MS = 220
private val navEasing = FastOutSlowInEasing

private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch(): Boolean =
    tabs.any { it.matches(initialState.destination) } && tabs.any { it.matches(targetState.destination) }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.pushEnter(): EnterTransition =
    slideIntoContainer(SlideDirection.Start, tween(NAV_MS, easing = navEasing)) { it / 4 } + fadeIn(
        tween(NAV_MS)
    )

private fun AnimatedContentTransitionScope<NavBackStackEntry>.pushExit(): ExitTransition =
    slideOutOfContainer(
        SlideDirection.Start,
        tween(NAV_MS, easing = navEasing)
    ) { it / 8 } + fadeOut(tween(NAV_MS / 2))

private fun AnimatedContentTransitionScope<NavBackStackEntry>.popEnter(): EnterTransition =
    slideIntoContainer(SlideDirection.End, tween(NAV_MS, easing = navEasing)) { it / 8 } + fadeIn(
        tween(NAV_MS)
    )

private fun AnimatedContentTransitionScope<NavBackStackEntry>.popExit(): ExitTransition =
    slideOutOfContainer(SlideDirection.End, tween(NAV_MS, easing = navEasing)) { it / 4 } + fadeOut(
        tween(NAV_MS / 2)
    )
