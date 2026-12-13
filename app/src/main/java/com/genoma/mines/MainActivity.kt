package com.genoma.mines
import com.genoma.mines.ads.RewardedAdState
import com.genoma.mines.ads.RewardedAdsManager
import com.genoma.mines.presentation.ui.WalletHistoryScreen
import com.genoma.mines.life.ui.LifeRecoveryAdUi
import com.genoma.mines.home.ui.LuckSpinUiState
import com.genoma.mines.home.ui.LuckSpinDialog
import com.genoma.mines.core.economy.AdEligibility
import com.genoma.mines.core.economy.IstCalendar
import com.genoma.mines.core.economy.StorePricing
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.genoma.mines.presentation.ui.StartupLoadingScreen
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.genoma.mines.auth.data.AccountDeletionResult
import com.genoma.mines.auth.data.GoogleAuthManager
import com.genoma.mines.auth.data.GoogleSignInResult
import com.genoma.mines.auth.data.UserSessionStore
import com.genoma.mines.achievements.domain.AchievementCalculator
import com.genoma.mines.game.data.GameHistoryItem
import com.genoma.mines.game.data.UserStatistics
import com.genoma.mines.game.data.local.GuestGameDatabase
import com.genoma.mines.game.data.local.GuestGameRepository
import com.genoma.mines.game.data.remote.FirestoreGameRepository
import com.genoma.mines.wallet.data.remote.FirestoreWalletRepository
import com.google.firebase.auth.FirebaseAuth
import com.genoma.mines.game.domain.Difficulty
import com.genoma.mines.game.domain.GameResultType
import com.genoma.mines.game.domain.GameStatus
import com.genoma.mines.game.domain.LevelCalculator
import com.genoma.mines.core.ui.components.BottomNavItem
import com.genoma.mines.core.ui.components.BottomNavbar
import com.genoma.mines.achievements.ui.AchievementScreen
import com.genoma.mines.celebration.ui.CelebrationScreen
import com.genoma.mines.game.ui.CellUiState
import com.genoma.mines.userfeedback.ui.FeedbackScreen
import com.genoma.mines.game.ui.GameScreen
import com.genoma.mines.game.ui.HistoryScreen
import com.genoma.mines.home.ui.HomeScreen
import com.genoma.mines.home.ui.displayName
import com.genoma.mines.specialboard.ui.SpecialBoardScreen
import com.genoma.mines.game.ui.HowToPlayScreen
import com.genoma.mines.auth.ui.LoginScreen
import com.genoma.mines.profile.domain.AvatarOption
import com.genoma.mines.profile.ui.AvatarPickerDialog
import com.genoma.mines.profile.ui.ProfileScreen
import com.genoma.mines.settings.ui.SettingsScreen
import com.genoma.mines.store.ui.StoreScreen
import com.genoma.mines.store.data.StoreCatalog
import com.genoma.mines.store.data.StoreDataStore
import com.genoma.mines.store.data.remote.FirestoreStoreRepository
import com.genoma.mines.settings.ui.ThemePreference
import com.genoma.mines.core.theme.MinesTheme
import com.genoma.mines.core.theme.MinesThemeVariant
import com.genoma.mines.presentation.viewmodel.MinesweeperViewModel
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.genoma.mines.moregames.ui.MoreGamesScreen
import com.genoma.mines.tournament.ui.TournamentScreen
import com.genoma.mines.wallet.data.CoinWalletDataStore
import com.genoma.mines.life.ui.EmptyLivesToast
import com.genoma.mines.life.ui.HeartsDialog
import com.genoma.mines.life.ui.rememberLifeStatus

/** Formats a duration in seconds as mm:ss, for best-time display on Profile. */
private fun formatBestTime(totalSeconds: Long): String {
    val clamped = totalSeconds.coerceIn(0, 99 * 60 + 59)
    val minutes = clamped / 60
    val seconds = clamped % 60
    return "%02d:%02d".format(minutes, seconds)
}

private sealed class Screen {
    object Login : Screen()
    object Home : Screen()
    object Settings : Screen()
    object HowToPlay : Screen()
    object Profile : Screen()
    data class History(val difficulty: Difficulty? = null) : Screen()
    object Achievements : Screen()
    object Feedback : Screen()
    object WalletHistory : Screen()
    object Celebration : Screen()

    object MoreGames : Screen()
    object Store : Screen()
    object Tournament : Screen()
    data class Game(val difficulty: Difficulty) : Screen()
    object SpecialBoard : Screen()
}

/**
 * Persists the current [Screen] across configuration changes and process
 * death as a "Name" or "Name:DIFFICULTY" string.
 */
private val ScreenSaver = Saver<Screen, String>(
    save = { screen ->
        when (screen) {
            Screen.Login -> "Login"
            Screen.Home -> "Home"
            Screen.Settings -> "Settings"
            Screen.HowToPlay -> "HowToPlay"
            Screen.Profile -> "Profile"
            is Screen.History -> "History:${screen.difficulty?.name.orEmpty()}"
            Screen.Achievements -> "Achievements"
            Screen.Feedback -> "Feedback"
            Screen.WalletHistory -> "WalletHistory"
            Screen.Celebration -> "Celebration"
            Screen.MoreGames -> "MoreGames"
            Screen.Store -> "Store"
            Screen.Tournament -> "Tournament"
            is Screen.Game -> "Game:${screen.difficulty.name}"
            Screen.SpecialBoard -> "SpecialBoard"
        }
    },
    restore = { saved ->
        val name = saved.substringBefore(':')
        val difficulty = saved.substringAfter(':', "")
            .takeIf { it.isNotEmpty() }
            ?.let { value -> Difficulty.entries.firstOrNull { it.name == value } }

        when (name) {
            "Home" -> Screen.Home
            "Settings" -> Screen.Settings
            "HowToPlay" -> Screen.HowToPlay
            "Profile" -> Screen.Profile
            "History" -> Screen.History(difficulty)
            "Achievements" -> Screen.Achievements
            "Feedback" -> Screen.Feedback
            "WalletHistory" -> Screen.WalletHistory
            "Celebration" -> Screen.Celebration
            "MoreGames" -> Screen.MoreGames
            "Store" -> Screen.Store
            "Tournament" -> Screen.Tournament
            "Game" -> difficulty?.let { Screen.Game(it) } ?: Screen.Home
            "SpecialBoard" -> Screen.SpecialBoard
            else -> Screen.Login
        }
    }
)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { it.remove() }
        }

        WindowCompat.setDecorFitsSystemWindows(window, false)

        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(
                WindowInsetsCompat.Type.statusBars() or
                        WindowInsetsCompat.Type.navigationBars()
            )

            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        enableEdgeToEdge()

        setContent {
            val viewModel: MinesweeperViewModel = viewModel()

            val darkThemePreference by viewModel.darkTheme.collectAsState()
            val systemInDarkTheme = isSystemInDarkTheme()
            val darkTheme = darkThemePreference ?: systemInDarkTheme

            val equippedBoardThemeId by viewModel.equippedBoardThemeId.collectAsState()
            val themeVariant = StoreCatalog.boardThemeById(equippedBoardThemeId)
                ?.style?.themeVariant ?: MinesThemeVariant.CLASSIC_TEAL

            MinesTheme(darkTheme = darkTheme, themeVariant = themeVariant) {
                val resumeAccount by viewModel.resumeAccountOnLaunch.collectAsState()

                val resumeSavedAccount = resumeAccount
                if (resumeSavedAccount == null) {
                    StartupLoadingScreen {
                        viewModel.finishStartup(FirebaseAuth.getInstance().currentUser != null)
                    }
                } else {
                    LaunchedEffect(Unit) {
                        // Present consent after startup and before requesting ads.
                        val app = application as MinesApplication
                        app.adConsentManager.gatherConsent(this@MainActivity) {
                            app.initializeMobileAds()
                        }
                    }
                    key(resumeSavedAccount) {
                        MinesweeperApp(viewModel = viewModel, resumeSavedAccount = resumeSavedAccount)
                    }
                }
            }
        }
    }

    // Returning to the foreground is a good moment to apply anything that
    // was earned offline. Same default key as `viewModel()` in setContent.
    override fun onStart() {
        super.onStart()
        ViewModelProvider(this)[MinesweeperViewModel::class.java].apply {
            refreshConnectivity()
            retryPendingSettlements()
        }
    }

    // Stop the clock when the app goes to the background. Same default
    // key as `viewModel()` in setContent, so this is the same instance.
    override fun onStop() {
        super.onStop()
        ViewModelProvider(this)[MinesweeperViewModel::class.java].pauseIfPlaying()
    }
}

@Composable
fun MinesweeperApp(
    viewModel: MinesweeperViewModel,
    resumeSavedAccount: Boolean
) {
    val internetAvailable by viewModel.internetAvailable.collectAsState()
    val isOffline = !internetAvailable
    val usingAccount by viewModel.usingAccount.collectAsState()
    var signingIn by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val app = context.applicationContext as MinesApplication
    val scope = rememberCoroutineScope()

    val authManager = remember {
        GoogleAuthManager(context)
    }

    val sessionStore = remember {
        UserSessionStore(context)
    }

    val firestoreRepository = remember {
        FirestoreGameRepository()
    }

    val firestoreWalletRepository = remember {
        FirestoreWalletRepository()
    }

    val guestWalletStore = remember {
        CoinWalletDataStore(context)
    }

    val firestoreStoreRepository = remember {
        FirestoreStoreRepository()
    }

    val guestStoreDataStore = remember {
        StoreDataStore(context)
    }

    val guestGameRepository = remember {
        GuestGameRepository(
            GuestGameDatabase.getInstance(context).guestGameDao()
        )
    }

    var isDeletingAccount by remember {
        mutableStateOf(false)
    }

    val savedProfile by sessionStore.userProfile.collectAsState(initial = null)
    val userProfile = savedProfile?.takeIf {
        usingAccount && it.id == FirebaseAuth.getInstance().currentUser?.uid
    }

    /**
     * Uploads guest progress (games, wallet, store items) into [uid]'s new
     * account. Every step is idempotent and the account stays marked as
     * "pending" until all steps succeed, so a failed upload is retried the
     * next time the app opens signed in - instead of being forgotten.
     */
    suspend fun migrateGuestData(uid: String): Boolean {
        if (sessionStore.migrationPendingUid() != uid) return true

        var allDone = true

        val localGuestGames = guestGameRepository.getHistory()
        if (localGuestGames.isNotEmpty()) {
            try {
                firestoreRepository.migrateGuestGames(
                    uid = uid,
                    guestGames = localGuestGames
                )
                guestGameRepository.clearHistory()
            } catch (_: Exception) {
                allDone = false
            }
        }

        // The migration id makes the wallet step safe to repeat: if clearing
        // fails, a retry can't credit the same guest Coins twice.
        val guestCoins = guestWalletStore.coins.first()
        val guestDiamonds = guestWalletStore.diamonds.first()
        val guestConversionsToday = guestWalletStore.conversionsUsedToday()
        if (guestCoins > 0 || guestDiamonds > 0 || guestConversionsToday > 0) {
            try {
                firestoreWalletRepository.migrateGuestWallet(
                    uid = uid,
                    migrationId = guestWalletStore.migrationId(),
                    coins = guestCoins,
                    diamonds = guestDiamonds,
                    conversionsUsedToday = guestConversionsToday
                )
                guestWalletStore.clear()
            } catch (_: Exception) {
                allDone = false
            }
        }

        val guestOwnedItemIds = guestStoreDataStore.ownedItemIds.first()
        val guestSelectedThemeId = guestStoreDataStore.equippedBoardThemeId.first()
        val guestSelectedAvatarId = guestStoreDataStore.equippedAvatarId.first()
        if (guestOwnedItemIds.isNotEmpty() || guestSelectedThemeId != null || guestSelectedAvatarId != null) {
            try {
                firestoreStoreRepository.migrateGuestStoreItems(
                    uid = uid,
                    ownedItemIds = guestOwnedItemIds,
                    equippedBoardThemeId = guestSelectedThemeId,
                    equippedCellSkinId = guestStoreDataStore.equippedCellSkinId.first(),
                    equippedAvatarId = guestSelectedAvatarId
                )
                guestStoreDataStore.clear()
            } catch (_: Exception) {
                allDone = false
            }
        }

        if (allDone) sessionStore.clearMigrationPending()
        return allDone
    }

    // Runs after sign-in and again on every launch while an upload is still
    // pending, so a failed sync is retried rather than silently lost.
    LaunchedEffect(userProfile?.id) {
        val uid = userProfile?.id ?: return@LaunchedEffect
        if (!migrateGuestData(uid)) {
            Toast.makeText(
                context,
                "Couldn't sync your guest progress yet. We'll retry next time you open the app.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val webClientId = androidx.compose.ui.res.stringResource(
        R.string.google_web_client_id
    )

    var screen by rememberSaveable(stateSaver = ScreenSaver) {
        mutableStateOf<Screen>(if (resumeSavedAccount) Screen.Home else Screen.Login)
    }
    LaunchedEffect(Unit) {
        if (!viewModel.hasEnteredPlay) screen = Screen.Login
    }

    // True while Settings / How to Play was opened from an unfinished game,
    // so leaving them returns to the board instead of Home.
    var returnToGame by rememberSaveable {
        mutableStateOf(false)
    }

    var selectedBottomNavItem by rememberSaveable {
        mutableStateOf(BottomNavItem.HOME)
    }

    var selectedDifficulty by rememberSaveable {
        mutableStateOf(Difficulty.EASY)
    }

    // Home shows the endless Special Board instead of the difficulty cards.
    var specialBoardSelected by rememberSaveable {
        mutableStateOf(false)
    }

    var gameHistory by remember {
        mutableStateOf<List<GameHistoryItem>>(emptyList())
    }

    var historyLoading by remember {
        mutableStateOf(true)
    }

    var userStatistics by remember {
        mutableStateOf(UserStatistics.EMPTY)
    }

    var statisticsLoading by remember {
        mutableStateOf(true)
    }

    val soundEnabled by viewModel.soundEnabled.collectAsState()
    val hapticsEnabled by viewModel.hapticsEnabled.collectAsState()
    val gameState by viewModel.gameState.collectAsState()
    val specialRun by viewModel.specialRun.collectAsState()
    val ratingPromptOwner by viewModel.ratingPromptOwner.collectAsState()
    val rewardedAdState by app.rewardedAdsManager.state.collectAsState()
    val winBonusAdState by app.winBonusAdsManager.state.collectAsState()
    val canRequestAds by app.adConsentManager.canRequestAds.collectAsState()
    val remoteConfig by app.remoteConfigManager.snapshot.collectAsState()
    val resultCoinReward by viewModel.resultCoinReward.collectAsState()
    val winAdBonusClaimed by viewModel.winAdBonusClaimed.collectAsState()
    val winAdBonusOffer by viewModel.winAdBonusOffer.collectAsState()
    val winBonusAdEligible by viewModel.winBonusAdEligible.collectAsState()
    val lifeRecoveryAd by viewModel.lifeRecoveryAd.collectAsState()
    val lifeRecoveryInProgress by viewModel.lifeRecoveryInProgress.collectAsState()
    val luckSpinStatus by viewModel.luckSpinStatus.collectAsState()
    val luckSpinEligibility by viewModel.luckSpinEligibility.collectAsState()
    val luckSpinOpen by viewModel.luckSpinOpen.collectAsState()
    val luckSpinBusy by viewModel.luckSpinBusy.collectAsState()
    val luckSpinResult by viewModel.luckSpinResult.collectAsState()
    val luckSpinItemOffer by viewModel.luckSpinItemOffer.collectAsState()
    val walletHistory by viewModel.walletHistory.collectAsState()
    val privacyOptionsRequired by app.adConsentManager.privacyOptionsRequired.collectAsState()

    val adReady = rewardedAdState == RewardedAdState.Ready
    val adBusy = rewardedAdState == RewardedAdState.Loading ||
            rewardedAdState == RewardedAdState.Showing ||
            rewardedAdState == RewardedAdState.Initializing

    // One place that shows a rewarded ad and reports failures once.
    fun showRewarded(
        manager: RewardedAdsManager = app.rewardedAdsManager,
        onEarned: () -> Unit
    ) {
        val shown = manager.showRewardedAd(
            activity = activity,
            onRewardEarned = onEarned,
            onAdFailed = { error ->
                Toast.makeText(context, "Ad unavailable: $error", Toast.LENGTH_SHORT).show()
            }
        )
        if (!shown) {
            Toast.makeText(context, "Rewarded ad isn't ready yet.", Toast.LENGTH_SHORT).show()
            manager.loadRewardedAd()
        }
    }

    // Ask for a fresh ad as soon as a win screen with a bonus offer appears,
    // instead of waiting for the background retry.
    val shouldPreloadWinAd = !isOffline && gameState?.status == GameStatus.WON && winAdBonusOffer != null
    LaunchedEffect(shouldPreloadWinAd) {
        if (shouldPreloadWinAd) app.winBonusAdsManager.loadRewardedAd()
    }
    val winAdBonusClaimInProgress by
    viewModel.winAdBonusClaimInProgress.collectAsState()
    val isNewBestTime by viewModel.isNewBestTime.collectAsState()
    val previousBestSeconds by viewModel.previousBestSeconds.collectAsState()
    val celebrationEvents by viewModel.celebrationEvents.collectAsState()
    val avatarChoice by viewModel.selectedAvatar.collectAsState()
    val selectedAvatar = avatarChoice ?: AvatarOption.Default
    val accountPhotoUrl = userProfile?.photoUrl?.takeIf { it.isNotBlank() }
    val displayedPhotoUrl = accountPhotoUrl.takeIf { avatarChoice == null }
    val coins by viewModel.coins.collectAsState()
    val diamonds by viewModel.diamonds.collectAsState()
    val redeemStatus by viewModel.redeemStatus.collectAsState()
    val redeemResultMessage by viewModel.redeemResultMessage.collectAsState()
    val gemShopState by viewModel.gemShopState.collectAsState()
    val ownedStoreItemIds by viewModel.ownedStoreItemIds.collectAsState()
    val activeStoreTrialIds by viewModel.activeStoreTrialIds.collectAsState()
    val defaultThemeId by viewModel.defaultBoardThemeId.collectAsState()
    val storeItems = remember(remoteConfig.newThemeEnabled, ownedStoreItemIds, defaultThemeId) {
        StoreCatalog.visibleItems(remoteConfig.newThemeEnabled, ownedStoreItemIds, defaultThemeId)
    }
    val storePrices = remember(storeItems, remoteConfig.storeItemOffersJson, remoteConfig.storeDiscountsEnabled) {
        StorePricing.quotes(
            remoteConfig.storeItemOffersJson,
            storeItems.associate { it.id to it.price },
            discountsEnabled = remoteConfig.storeDiscountsEnabled
        )
    }
    val storeOfferLive = storePrices.any { (id, quote) ->
        id != defaultThemeId && id !in ownedStoreItemIds && quote.finalPrice < quote.price
    }
    val isPurchasing by viewModel.isPurchasing.collectAsState()
    val isConverting by viewModel.isConverting.collectAsState()
    val equippedBoardThemeId by viewModel.equippedBoardThemeId.collectAsState()
    val equippedCellSkinId by viewModel.equippedCellSkinId.collectAsState()
    val themeVariant = StoreCatalog.boardThemeById(equippedBoardThemeId)?.style?.themeVariant ?: MinesThemeVariant.CLASSIC_TEAL
    val lifeSnapshot by viewModel.lifeSnapshot.collectAsState()
    val lifeStatus = rememberLifeStatus(lifeSnapshot, remoteConfig.lifeRegenIntervalMillis)
    val showHeartsDialog by viewModel.showHeartsDialog.collectAsState()
    val isRefillingHearts by viewModel.isRefillingHearts.collectAsState()
    val recoveryAdUi = lifeRecoveryAd?.let { eligibility ->
        lifeRecoveryAdUi(eligibility, adReady, adBusy, lifeRecoveryInProgress)
    }
    var lifePromptDismissed by rememberSaveable(lifeStatus.hasHearts) { mutableStateOf(false) }
    val showLifePrompt = !isOffline && !lifeStatus.hasHearts && !showHeartsDialog &&
            !lifePromptDismissed && (lifeRecoveryAd == AdEligibility.Eligible || lifeRecoveryInProgress) &&
            screen is Screen.Home

    LaunchedEffect(showLifePrompt) {
        if (showLifePrompt && rewardedAdState is RewardedAdState.Unavailable) {
            app.rewardedAdsManager.loadRewardedAd()
        }
    }

    fun watchLifeRecoveryAd() {
        viewModel.lifeRecoveryClaimId()?.let { claimId ->
            showRewarded { viewModel.claimLifeRecovery(claimId) }
        }
    }

    val equippedBoardTheme = StoreCatalog.boardThemeById(equippedBoardThemeId)
    val equippedCellSkin = StoreCatalog.cellSkinById(equippedCellSkinId)

    LaunchedEffect(redeemResultMessage) {
        redeemResultMessage?.let { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            viewModel.consumeRedeemResultMessage()
        }
    }

    val darkThemePreference by viewModel.darkTheme.collectAsState()
    val themePreference =
        ThemePreference.fromDarkThemeFlag(darkThemePreference)

    LaunchedEffect(celebrationEvents, screen, gameState?.status) {
        if (screen is Screen.Game && celebrationEvents.isNotEmpty()) {
            screen = Screen.Celebration
        } else if (screen is Screen.Celebration && celebrationEvents.isEmpty()) {
            val finishedGame = gameState
            if (finishedGame != null && finishedGame.status in setOf(GameStatus.WON, GameStatus.LOST)) {
                screen = Screen.Game(finishedGame.difficulty)
            } else {
                viewModel.goBackToHome()
                selectedBottomNavItem = BottomNavItem.HOME
                screen = Screen.Home
            }
        }
    }

    // Starting a game first spends a heart asynchronously, so Home only moves
    // to the board once the view model has actually created the game.
    val hasActiveGame = gameState != null
    LaunchedEffect(hasActiveGame, screen) {
        val state = gameState
        if (state != null && screen is Screen.Home) {
            screen = Screen.Game(state.difficulty)
        }
    }

    // Same for the Special Board: Home moves to it once the run exists. The
    // view model's live value is checked so leaving a run can't bounce back.
    val hasSpecialRun = specialRun != null
    LaunchedEffect(hasSpecialRun, screen) {
        if (viewModel.specialRun.value != null && screen is Screen.Home) {
            screen = Screen.SpecialBoard
        }
    }

    LaunchedEffect(screen, remoteConfig.conversionLimitDaily, coins, diamonds) {
        if (screen is Screen.Store) {
            while (true) {
                viewModel.refreshRedeemStatus()
                val now = System.currentTimeMillis()
                delay((IstCalendar.nextMidnightMillis(now) - now).coerceAtLeast(1))
            }
        }
    }

    LaunchedEffect(screen) {
        when (screen) {

            is Screen.History,
            is Screen.Achievements -> {
                historyLoading = true
                gameHistory = viewModel.loadGameHistory()
                historyLoading = false
            }

            is Screen.Store -> {
                // Gem pack prices, and Gems for any purchase left open.
                viewModel.refreshGemShop()
                historyLoading = true
                statisticsLoading = true
                gameHistory = viewModel.loadGameHistory()
                userStatistics = viewModel.loadStatistics()
                historyLoading = false
                statisticsLoading = false
            }

            is Screen.Profile -> {
                historyLoading = true
                statisticsLoading = true
                gameHistory = viewModel.loadGameHistory()
                userStatistics = viewModel.loadStatistics()
                historyLoading = false
                statisticsLoading = false
            }

            is Screen.MoreGames -> {
                statisticsLoading = true
                userStatistics = viewModel.loadStatistics()
                statisticsLoading = false
            }

            // Home needs history too: the level/XP header and per-difficulty
            // best times are both derived from it.
            is Screen.Home -> {
                historyLoading = true
                statisticsLoading = true
                gameHistory = viewModel.loadGameHistory()
                userStatistics = viewModel.loadStatistics()
                historyLoading = false
                statisticsLoading = false
            }

            else -> Unit
        }
    }

    val levelProgress = remember(gameHistory) {
        val wins = gameHistory.count { it.result == GameResultType.WIN }
        val losses = gameHistory.size - wins
        LevelCalculator.calculateProgress(
            LevelCalculator.calculateTotalXp(wins, losses)
        )
    }

    // Fastest win per difficulty, derived straight from game history — the
    // Profile screen already accepts this shape, it just wasn't being fed
    // real data before.
    val bestSecondsByDifficulty = remember(gameHistory) {
        gameHistory
            .filter { it.result == GameResultType.WIN }
            .groupBy { it.difficulty }
            .mapValues { (_, wins) -> wins.minOf { it.durationSeconds } }
    }

    val bestTimesByDifficultyLabel = remember(bestSecondsByDifficulty) {
        bestSecondsByDifficulty.mapKeys { (difficulty, _) ->
            difficulty.displayName()
        }.mapValues { (_, seconds) ->
            formatBestTime(seconds)
        }
    }

    val overallBestDifficulty = remember(bestSecondsByDifficulty) {
        bestSecondsByDifficulty.entries.minByOrNull { it.value }?.key
    }

    val bestTimeOverall = remember(overallBestDifficulty, bestSecondsByDifficulty) {
        overallBestDifficulty?.let { bestSecondsByDifficulty[it] }?.let(::formatBestTime)
    }

    val bestTimeDifficultyLabel = overallBestDifficulty?.displayName() ?: "Easy"

    val keepGoingMessage = remember(levelProgress) {
        val xpRemaining = (levelProgress.xpForNextLevel - levelProgress.currentXp)
            .coerceAtLeast(0)
        "Play more — $xpRemaining XP to level ${levelProgress.level + 1}."
    }

    val achievementTracks = remember(gameHistory) {
        AchievementCalculator.calculate(gameHistory)
    }

    // Leaves Settings / How to Play, returning to the game they were opened
    // from if it's still running.
    fun exitDetour(fallback: Screen) {
        val state = gameState
        screen = when {
            returnToGame && state != null -> Screen.Game(state.difficulty)
            returnToGame && specialRun != null -> Screen.SpecialBoard
            else -> fallback
        }
        returnToGame = false
    }

    // Game and Special Board handle back themselves, so they can confirm
    // before the player leaves.
    BackHandler(
        enabled = screen !is Screen.Home && screen !is Screen.Login && screen !is Screen.Game &&
                screen !is Screen.SpecialBoard
    ) {
        when (screen) {

            is Screen.Settings -> {
                exitDetour(fallback = Screen.Home)
            }

            is Screen.HowToPlay -> {
                exitDetour(fallback = Screen.Settings)
            }

            is Screen.Celebration -> {
                viewModel.consumeCelebrationEvent()
            }

            is Screen.Tournament -> {
                screen = Screen.Home
            }

            is Screen.Profile,
            is Screen.History,
            is Screen.Achievements -> {
                screen = Screen.Home
            }

            is Screen.Store -> {
                screen = Screen.Home
            }

            is Screen.Feedback, is Screen.WalletHistory -> {
                screen = Screen.Settings
            }

            is Screen.MoreGames -> {
                screen = Screen.Home
            }

            else -> {
                // Home/Login are excluded above.
            }
        }
    }

    Scaffold(
        // No insets here: each screen handles the camera cutout itself
        // (ScreenTopBar, Home, Login...). Padding here as well doubled the
        // top gap and left a plain strip above Deep Ocean's backdrop.
        contentWindowInsets = WindowInsets(0),
        snackbarHost = {
            EmptyLivesToast(
                visible = showLifePrompt,
                recoveryAd = recoveryAdUi,
                onWatchAd = ::watchLifeRecoveryAd,
                onDismiss = { lifePromptDismissed = true }
            )
        },
        bottomBar = {


            if (screen !is Screen.Login && screen !is Screen.Game && screen !is Screen.SpecialBoard && screen !is Screen.Celebration && screen !is Screen.Feedback && screen !is Screen.HowToPlay && screen !is Screen.Settings && screen !is Screen.Tournament) {

                BottomNavbar(
                    selectedItem = selectedBottomNavItem,
                    storeOfferLive = storeOfferLive,

                    /*
                     * HOME
                     */
                    onHome = {
                        selectedBottomNavItem = BottomNavItem.HOME
                        screen = Screen.Home
                    },

                    /*
                     * STATISTICS
                     */
                    onOpenSTORE = {
                        selectedBottomNavItem = BottomNavItem.STORE
                        screen = Screen.Store
                    },

                    onOpenAchievements = {
                        selectedBottomNavItem = BottomNavItem.ACHIEVEMENTS
                        screen = Screen.Achievements
                    },

                    onOpenMoreGames = {
                        selectedBottomNavItem = BottomNavItem.MORE_GAMES
                        screen = Screen.MoreGames
                    }
                )
            }
        }
    ) { innerPadding ->

        Box(
            modifier = Modifier.padding(innerPadding)
        ) {

            when (screen) {


                is Screen.Login -> {
                    val hasSavedAccount = FirebaseAuth.getInstance().currentUser != null
                    val accountAction = when {
                        isOffline -> stringResource(R.string.startup_connect_internet)
                        hasSavedAccount -> stringResource(R.string.startup_continue_saved)
                        else -> null
                    }
                    val accountHint = when {
                        isOffline && hasSavedAccount -> stringResource(R.string.startup_saved_offline)
                        isOffline -> stringResource(R.string.startup_signin_offline)
                        hasSavedAccount -> stringResource(R.string.startup_saved_online)
                        else -> null
                    }
                    LoginScreen(
                        accountActionLabel = accountAction,
                        accountHint = accountHint,
                        actionsEnabled = !signingIn,
                        onGoogleSignInClick = activateAccount@{
                            if (signingIn) return@activateAccount
                            if (!viewModel.refreshConnectivity()) {
                                val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    Settings.Panel.ACTION_INTERNET_CONNECTIVITY
                                } else {
                                    Settings.ACTION_WIFI_SETTINGS
                                }
                                try {
                                    activity.startActivity(Intent(action))
                                } catch (_: ActivityNotFoundException) {
                                    Toast.makeText(context, R.string.startup_signin_offline, Toast.LENGTH_SHORT).show()
                                }
                                return@activateAccount
                            }
                            if (FirebaseAuth.getInstance().currentUser != null) {
                                viewModel.goBackToHome()
                                viewModel.enterPlay(useAccount = true)
                                screen = Screen.Home
                                return@activateAccount
                            }
                            signingIn = true

                            scope.launch {
                                try {

                                    val result = authManager.signIn(
                                        webClientId = webClientId,
                                        activity = activity
                                    )

                                    when (result) {

                                        is GoogleSignInResult.Success -> {

                                            try {
                                                // Set the account up first. Only once that
                                                // worked is the person treated as signed in,
                                                // so an offline or denied request can't leave
                                                // a half-signed-in session (or crash the app).
                                                val isFirstTimeAccount =
                                                    firestoreRepository.ensureUserDocument(
                                                        uid = result.profile.id,
                                                        name = result.profile.displayName,
                                                        email = result.profile.email,
                                                        photoUrl = result.profile.photoUrl
                                                    )

                                                // Guest progress is uploaded by the effect above
                                                // as soon as the profile is saved, and retried
                                                // on later launches if anything fails.
                                                if (isFirstTimeAccount) {
                                                    sessionStore.markMigrationPending(
                                                        result.profile.id
                                                    )
                                                }

                                                sessionStore.save(result.profile)
                                                viewModel.goBackToHome()
                                                viewModel.enterPlay(useAccount = true)
                                                screen = Screen.Home

                                            } catch (e: Exception) {
                                                runCatching { authManager.signOut() }
                                                sessionStore.clear()

                                                Toast.makeText(
                                                    context,
                                                    "Couldn't finish signing in. " +
                                                            "Check your connection and try again.",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }
                                        }

                                        is GoogleSignInResult.Failure -> {

                                            Toast.makeText(
                                                context,
                                                result.message,
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }

                                        GoogleSignInResult.Cancelled -> {
                                            // User cancelled sign-in.
                                        }
                                    }
                                } finally {
                                    signingIn = false
                                }
                            }
                        },

                        onGuestClick = {
                            if (!signingIn) {
                                viewModel.enterPlay(useAccount = false)
                                screen = Screen.Home
                            }
                        }
                    )
                }


                is Screen.Home -> {

                    HomeScreen(
                        selectedDifficulty = selectedDifficulty,

                        onDifficultySelected = {
                            selectedDifficulty = it
                        },

                        onStartGame = {
                            if (specialBoardSelected) {
                                viewModel.startSpecialBoard()
                            } else {
                                viewModel.startGame(selectedDifficulty)
                            }
                        },

                        specialBoardSelected = specialBoardSelected,
                        onSpecialBoardToggle = {
                            specialBoardSelected = !specialBoardSelected
                        },

                        onOpenSettings = {
                            screen = Screen.Settings
                        },

                        onOpenProfile = {
                            screen = Screen.Profile
                        },

                        username = userProfile?.displayName ?: "Guest",
                        selectedAvatar = selectedAvatar,
                        photoUrl = displayedPhotoUrl,
                        coins = coins,
                        gems = diamonds,
                        lifeStatus = lifeStatus,
                        onHeartsClick = {
                            viewModel.openHeartsDialog()
                        },
                        onOpenTournament = if (remoteConfig.tournamentEnabled) {
                            { screen = Screen.Tournament }
                        } else {
                            null
                        },
                        hasPlayedGame = gameHistory.isNotEmpty(),
                        level = levelProgress.level,
                        currentXp = levelProgress.currentXp,
                        xpForNextLevel = levelProgress.xpForNextLevel,
                        bestTimes = bestSecondsByDifficulty.mapValues { (_, seconds) ->
                            formatBestTime(seconds)
                        },
                        themeVariant = themeVariant,
                        maintenanceMessage = remoteConfig.maintenanceMessage
                            .takeIf { remoteConfig.maintenanceMode },
                        eventBannerText = remoteConfig.eventBannerText
                            .takeIf { remoteConfig.isEventBannerVisible },
                        luckSpinStatus = luckSpinStatus,
                        onOpenLuckSpin = { viewModel.openLuckSpin() }
                    )
                }


                is Screen.Settings -> {

                    SettingsScreen(
                        onWalletHistoryClick = { screen = Screen.WalletHistory },
                        onPrivacyOptionsClick = if (privacyOptionsRequired) {
                            { app.adConsentManager.showPrivacyOptions(activity) }
                        } else {
                            null
                        },
                        soundEnabled = soundEnabled,
                        hapticsEnabled = hapticsEnabled,
                        themePreference = themePreference,
                        isSignedIn = userProfile != null,
                        userName = userProfile?.displayName,

                        onSoundToggle = { enabled ->
                            viewModel.setSoundEnabled(enabled)
                        },

                        onHapticsToggle = { enabled ->
                            viewModel.setHapticsEnabled(enabled)
                        },

                        onThemePreferenceChange = { preference ->
                            viewModel.setThemePreference(preference)
                        },

                        onFeedbackClick = {
                            screen = Screen.Feedback
                        },

                        onSignOut = {

                            scope.launch {

                                authManager.signOut()
                                viewModel.enterPlay(useAccount = false)
                                sessionStore.clear()

                                screen = Screen.Login
                            }
                        },

                        onSignInClick = { screen = Screen.Login },

                        onDeleteAccount = {

                            scope.launch {

                                isDeletingAccount = true

                                // Captured before deletion starts, since
                                // deleting the Firebase user below clears
                                // currentUser.
                                val uid = FirebaseAuth.getInstance()
                                    .currentUser?.uid

                                if (uid == null) {
                                    isDeletingAccount = false
                                    Toast.makeText(
                                        context,
                                        "No signed-in account to delete",
                                        Toast.LENGTH_LONG
                                    ).show()
                                    return@launch
                                }

                                try {
                                    // Order matters (see deleteAccount): confirm it is
                                    // really this account, then wipe its data while the
                                    // credentials are still valid, then delete the login.
                                    when (
                                        val result = authManager.deleteAccount(
                                            webClientId = webClientId,
                                            activity = activity,
                                            deleteData = { accountId ->
                                                // Stop queued rewards from re-creating
                                                // the document we are about to delete.
                                                viewModel.discardPendingForAccount(accountId)
                                                firestoreRepository.deleteAllUserData(accountId)
                                            }
                                        )
                                    ) {
                                        is AccountDeletionResult.Success -> {

                                            // Local data - any leftover on-device game
                                            // history, the cached profile and any
                                            // unfinished guest-progress upload.
                                            guestGameRepository.clearHistory()
                                            sessionStore.clearMigrationPending()
                                            sessionStore.clear()
                                            viewModel.enterPlay(useAccount = false)

                                            userStatistics = UserStatistics.EMPTY
                                            gameHistory = emptyList()

                                            Toast.makeText(
                                                context,
                                                "Your account has been deleted",
                                                Toast.LENGTH_LONG
                                            ).show()

                                            screen = Screen.Login
                                        }

                                        is AccountDeletionResult.Failure -> {
                                            Toast.makeText(
                                                context,
                                                result.message,
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    }

                                } catch (e: Exception) {
                                    Toast.makeText(
                                        context,
                                        e.message ?: "Failed to delete account",
                                        Toast.LENGTH_LONG
                                    ).show()
                                } finally {
                                    isDeletingAccount = false
                                }
                            }
                        },

                        isDeletingAccount = isDeletingAccount,
                        deleteAccountEnabled = remoteConfig.deleteAccountEnabled,

                        onHowToPlayClick = {
                            screen = Screen.HowToPlay
                        },

                        onBack = {
                            exitDetour(fallback = Screen.Home)
                        }
                    )
                }



                is Screen.WalletHistory -> {
                    WalletHistoryScreen(
                        transactions = walletHistory,
                        onBack = { screen = Screen.Settings }
                    )
                }

                /*
                 * FEEDBACK
                 */
                is Screen.Feedback -> {

                    val isSubmittingFeedback by
                    viewModel.isSubmittingFeedback.collectAsState()

                    val feedbackError by
                    viewModel.feedbackError.collectAsState()

                    val feedbackSubmitted by
                    viewModel.feedbackSubmitted.collectAsState()

                    LaunchedEffect(feedbackSubmitted) {

                        if (feedbackSubmitted) {

                            Toast.makeText(
                                context,
                                "Thanks for the feedback!",
                                Toast.LENGTH_LONG
                            ).show()

                            viewModel.resetFeedbackSubmitted()

                            screen = Screen.Settings
                        }
                    }

                    FeedbackScreen(
                        userName = userProfile?.displayName ?: "Guest",
                        userEmail = userProfile?.email ?: "",
                        isSubmitting = isSubmittingFeedback,
                        submitError = feedbackError,

                        onSubmit = { data ->

                            viewModel.submitFeedback(
                                data,
                                userId = userProfile?.id
                            )
                        },

                        onBack = {
                            screen = Screen.Settings
                        }
                    )
                }

                /*
                 * HOW TO PLAY
                 */
                is Screen.HowToPlay -> {
                    HowToPlayScreen(
                        onBack = {
                            exitDetour(fallback = Screen.Settings)
                        },
                        // Opened from the Special Board's help button.
                        startAtSpecialBoard = returnToGame && specialRun != null && gameState == null
                    )
                }

                /*
                 * ACHIEVEMENTS
                 *
                 * This is now a primary bottom-navigation destination.
                 */
                is Screen.Achievements -> {
                    AchievementScreen(
                        tracks = achievementTracks,
                        isLoading = historyLoading
                    )
                }

                /*
                 * GAME
                 */
                is Screen.Game -> {

                    val state = gameState

                    if (state != null) {

                        GameScreen(

                            difficulty = state.difficulty,

                            cells = state.cells.mapIndexed { index, cell ->

                                CellUiState(
                                    isRevealed = cell.isRevealed,
                                    isFlagged = cell.isFlagged,
                                    isMine = cell.isMine,
                                    adjacentMines = cell.adjacentMines,
                                    isDetonated =
                                        state.detonatedCellIndex == index
                                )
                            },

                            flagsPlaced = state.flagsPlaced,
                            elapsedSeconds = state.elapsedSeconds,
                            status = state.status,

                            isNewBestTime = isNewBestTime,
                            previousBestSeconds = previousBestSeconds,
                            resultCoinReward = resultCoinReward,
                            showResultOverlay = !showHeartsDialog,
                            boardTheme = equippedBoardTheme?.style,
                            cellSkinStyle = equippedCellSkin?.style,
                            // The offer was captured when this game started, so
                            // a Remote Config change mid-game can't change it.
                            showWinAdBonus = !isOffline && winAdBonusOffer != null &&
                                    (winBonusAdEligible || winAdBonusClaimed || winAdBonusClaimInProgress),
                            winAdBonusAmount = winAdBonusOffer ?: 0,
                            winAdBonusReady = winBonusAdState == RewardedAdState.Ready,
                            winAdBonusClaimed = winAdBonusClaimed,
                            winAdBonusLoading = winAdBonusClaimInProgress ||
                                    (canRequestAds && winBonusAdState == RewardedAdState.Initializing) ||
                                    winBonusAdState == RewardedAdState.Loading ||
                                    winBonusAdState == RewardedAdState.Showing,
                            onWinBonusAdRetry = {
                                if (canRequestAds) {
                                    app.initializeMobileAds()
                                    app.winBonusAdsManager.loadRewardedAd()
                                } else {
                                    app.adConsentManager.gatherConsent(activity) {
                                        app.initializeMobileAds()
                                    }
                                }
                            },
                            onWinAdBonusClick = onWinAdBonusClick@{
                                val ticket = viewModel.winAdBonusTicket()
                                    ?: return@onWinAdBonusClick

                                showRewarded(app.winBonusAdsManager) {
                                    viewModel.claimWinAdBonus(ticket)
                                }
                            },

                            onCellTap = { index ->
                                viewModel.revealCell(index)
                            },

                            onCellLongPress = { index ->
                                viewModel.toggleFlag(index)
                            },

                            onReset = {
                                viewModel.resetGame()
                            },

                            onBack = {
                                viewModel.goBackToHome()
                                screen = Screen.Home
                            },

                            onPause = {
                                viewModel.togglePause()
                            },

                            // Pause first so the timer doesn't run while
                            // the player is away from the board.
                            onSettings = {
                                viewModel.pauseIfPlaying()
                                returnToGame = true
                                screen = Screen.Settings
                            },

                            onHowToPlay = {
                                viewModel.pauseIfPlaying()
                                returnToGame = true
                                screen = Screen.HowToPlay
                            },
                            themeVariant = themeVariant
                        )

                    } else {

                        screen = Screen.Home
                    }
                }

                /*
                 * SPECIAL BOARD (endless)
                 */
                is Screen.SpecialBoard -> {

                    val run = specialRun

                    if (run != null) {
                        SpecialBoardScreen(
                            run = run,
                            lives = lifeStatus.hearts,
                            maxLives = lifeStatus.maxHearts,
                            onCellTap = { index -> viewModel.revealSpecialCell(index) },
                            onCellLongPress = { index -> viewModel.toggleSpecialFlag(index) },
                            onLeave = {
                                viewModel.leaveSpecialBoard()
                                screen = Screen.Home
                            },
                            onGetLives = { viewModel.openHeartsDialog() },
                            onContinue = { viewModel.continueSpecialBoard() },
                            onHowToPlay = {
                                returnToGame = true
                                screen = Screen.HowToPlay
                            },
                            boardTheme = equippedBoardTheme?.style,
                            cellSkinStyle = equippedCellSkin?.style,
                            themeVariant = themeVariant
                        )
                    } else {
                        // No run (process restarted, or it ended): back to Home.
                        LaunchedEffect(Unit) { screen = Screen.Home }
                    }
                }

                /*
                 * CELEBRATION
                 */
                is Screen.Celebration -> {

                    CelebrationScreen(
                        events = celebrationEvents,
                        onContinue = {
                            viewModel.consumeCelebrationEvent()
                        }
                    )
                }

                /*
                 * PROFILE / STATISTICS
                 */
                is Screen.Profile -> {
                    ProfileScreen(
                        username = userProfile?.displayName ?: "Player",
                        achievementTracks = achievementTracks,
                        statistics = userStatistics,
                        isLoading = statisticsLoading || historyLoading,
                        selectedAvatar = selectedAvatar,
                        photoUrl = displayedPhotoUrl,
                        history = gameHistory,
                        level = levelProgress.level,
                        currentXp = levelProgress.currentXp,
                        xpForNextLevel = levelProgress.xpForNextLevel,
                        keepGoingMessage = keepGoingMessage,
                        bestTimeOverall = bestTimeOverall,
                        bestTimeDifficultyLabel = bestTimeDifficultyLabel,
                        bestTimes = bestTimesByDifficultyLabel,
                        highlightedDifficultyLabel = bestTimeDifficultyLabel,
                        onAvatarSelected = viewModel::setAvatar,
                        onUseGooglePhoto = if (accountPhotoUrl != null && avatarChoice != null) {
                            { viewModel.setAvatar(null) }
                        } else null,
                        ownedStoreItemIds = ownedStoreItemIds,
                        onOpenSettings = { screen = Screen.Settings },
                        onKeepGoingClick = {
                            selectedBottomNavItem = BottomNavItem.ACHIEVEMENTS
                            screen = Screen.Achievements
                        },
                        onDifficultyClick = { label ->
                            val difficulty = Difficulty.entries.first { it.displayName() == label }
                            screen = Screen.History(difficulty)
                        },
                        onSeeAllHistory = { screen = Screen.History() },
                        onBack = { screen = Screen.Home }
                    )
                }

                is Screen.Store -> {
                    var avatarPairId by rememberSaveable { mutableStateOf<String?>(null) }
                    val selectedThemeId by viewModel.selectedBoardThemeId.collectAsState()
                    StoreScreen(
                        prices = storePrices,
                        offerLive = storeOfferLive,
                        coinBalance = coins,
                        diamondBalance = diamonds,
                        canRedeem = redeemStatus?.canConvertCoinsToGem ?: false,
                        canConvertGemToCoins =
                            redeemStatus?.canConvertGemToCoins ?: false,
                        redemptionsUsedToday = redeemStatus?.redemptionsUsedToday ?: 0,
                        maxRedemptionsPerWindow = redeemStatus?.maxRedemptionsPerWindow
                            ?: remoteConfig.conversionLimitDaily,
                        nextUnlockMillis = redeemStatus?.nextUnlockMillis,
                        onRedeemClick = viewModel::redeemDiamond,
                        onConvertGemToCoinsClick = viewModel::convertGemToCoins,
                        ownedItemIds = ownedStoreItemIds,
                        trialItemIds = activeStoreTrialIds,
                        equippedBoardThemeId = equippedBoardThemeId,
                        equippedCellSkinId = equippedCellSkinId,
                        onItemClick = { item, price ->
                            viewModel.purchaseOrEquipStoreItem(item, price) { avatarPairId = it }
                        },
                        onBack = { screen = Screen.Home },
                        items = storeItems,
                        equippedAvatarStoreItemId = selectedAvatar.storeItemId,
                        featuredItemId = StoreCatalog.featuredItemId(
                            remoteConfig.storeFeaturedItem,
                            storeItems
                        ),
                        isBusy = isPurchasing || isConverting,
                        onUnequip = { item -> viewModel.unequipStoreItem(item) },
                        onResetToDefaults = { viewModel.resetCosmeticsToDefault() },
                        defaultBoardThemeId = defaultThemeId,
                        hasBoardThemeOverride = selectedThemeId != null,
                        gemShop = gemShopState,
                        // Google Play's purchase sheet opens over this activity.
                        onBuyGemPack = { productId -> viewModel.buyGemPack(activity, productId) }
                    )
                    avatarPairId?.takeIf { it in ownedStoreItemIds }?.let { itemId ->
                        AvatarPickerDialog(
                            currentSelection = selectedAvatar,
                            options = AvatarOption.forStoreItem(itemId),
                            onConfirm = { avatar ->
                                viewModel.setAvatar(avatar)
                                avatarPairId = null
                            },
                            onDismiss = { avatarPairId = null }
                        )
                    }
                }

                is Screen.MoreGames -> {
                    MoreGamesScreen(
                        onPlayClick = {
                            selectedBottomNavItem = BottomNavItem.HOME
                            screen = Screen.Home
                        }
                    )
                }

                is Screen.Tournament -> {
                    if (remoteConfig.tournamentEnabled) {
                        TournamentScreen(
                            onBackClick = { screen = Screen.Home },
                            onPracticeClick = {
                                screen = Screen.Home
                                viewModel.startGame(selectedDifficulty)
                            }
                        )
                    } else {
                        LaunchedEffect(Unit) { screen = Screen.Home }
                    }
                }

                /*
                 * FULL GAME HISTORY
                 */
                is Screen.History -> {
                    val historyScreen = screen as Screen.History
                    val filteredHistory = historyScreen.difficulty?.let { diff ->
                        gameHistory.filter { it.difficulty == diff }
                    } ?: gameHistory

                    HistoryScreen(
                        isLoading = historyLoading,
                        history = filteredHistory,
                        title = historyScreen.difficulty?.let { "${it.displayName()} history" }
                            ?: "Game history",
                        onBack = { screen = Screen.Profile },
                        onPlayClick = {
                            selectedBottomNavItem = BottomNavItem.HOME
                            screen = Screen.Home
                        }
                    )
                }
            }

            // Luck Spin (Stage 3F), opened from the Home entry.
            if (luckSpinOpen) {
                LuckSpinDialog(
                    state = LuckSpinUiState(
                        statusText = when {
                            luckSpinEligibility != AdEligibility.Eligible ->
                                luckSpinStatus ?: "Luck Spin is unavailable right now."

                            adReady -> luckSpinStatus ?: ""
                            adBusy -> "Loading ad…"
                            else -> "Ad unavailable right now. Try again soon."
                        },
                        canSpin = luckSpinEligibility == AdEligibility.Eligible && adReady,
                        isBusy = luckSpinBusy || rewardedAdState == RewardedAdState.Showing,
                        result = luckSpinResult,
                        storeItemNames = if (luckSpinItemOffer.chance > 0) luckSpinItemOffer.items.map { it.name } else emptyList(),
                        currencyAvailable = luckSpinItemOffer.chance < 100 || luckSpinItemOffer.items.isEmpty()
                    ),
                    onSpin = {
                        viewModel.luckSpinTicket(luckSpinItemOffer)?.let { ticket ->
                            showRewarded { viewModel.claimLuckSpin(ticket) }
                        }
                    },
                    onDismiss = { viewModel.closeLuckSpin() }
                )

                // Ask for an ad as soon as the dialog opens if none is cached.
                LaunchedEffect(Unit) {
                    if (rewardedAdState is RewardedAdState.Unavailable) {
                        app.rewardedAdsManager.loadRewardedAd()
                    }
                }
            }

            val ratingOwner = ratingPromptOwner
            val canShowRating = !showHeartsDialog && !luckSpinOpen && celebrationEvents.isEmpty() &&
                    screen is Screen.Home
            var showingRatingFor by rememberSaveable { mutableStateOf<String?>(null) }
            LaunchedEffect(ratingOwner, canShowRating) {
                if (showingRatingFor != ratingOwner) {
                    showingRatingFor = ratingOwner.takeIf { canShowRating }
                }
            }

            if (canShowRating && ratingOwner != null && showingRatingFor == ratingOwner) {
                val remindLater = { viewModel.respondToRatingPrompt(ratingOwner, remindLater = true) }
                AlertDialog(
                    onDismissRequest = {},
                    properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
                    title = { Text(stringResource(R.string.rate_app_title)) },
                    text = { Text(stringResource(R.string.rate_app_message)) },
                    confirmButton = {
                        TextButton(onClick = {
                            val packageName = context.packageName
                            val listing = Intent(Intent.ACTION_VIEW, "market://details?id=$packageName".toUri())
                            val fallback = Intent(
                                Intent.ACTION_VIEW,
                                "https://play.google.com/store/apps/details?id=$packageName".toUri()
                            )
                            val opened = try {
                                activity.startActivity(listing)
                                true
                            } catch (_: ActivityNotFoundException) {
                                try {
                                    activity.startActivity(fallback)
                                    true
                                } catch (_: ActivityNotFoundException) {
                                    Toast.makeText(context, R.string.rate_app_unavailable, Toast.LENGTH_SHORT).show()
                                    false
                                }
                            }
                            if (opened) viewModel.respondToRatingPrompt(ratingOwner, remindLater = false)
                        }) {
                            Text(stringResource(R.string.rate_app_action))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = remindLater) { Text(stringResource(R.string.rate_app_later)) }
                    }
                )
            }

            // Drawn over whichever screen asked for it: Home (tapped the
            // hearts / Start with none left) or Game (Restart with none left).
            if (showHeartsDialog) {
                HeartsDialog(
                    status = lifeStatus,
                    diamondBalance = diamonds,
                    isRefilling = isRefillingHearts,
                    onRefill = { viewModel.refillHearts() },
                    onDismiss = { viewModel.dismissHeartsDialog() },
                    // Short on diamonds: go to the Store (coin redeem lives
                    // there). From a finished game, close it first so Home
                    // doesn't bounce back into it later.
                    onGetDiamonds = {
                        viewModel.dismissHeartsDialog()
                        if (screen is Screen.Game) viewModel.goBackToHome()
                        if (screen is Screen.SpecialBoard) viewModel.leaveSpecialBoard()
                        selectedBottomNavItem = BottomNavItem.STORE
                        screen = Screen.Store
                    },
                    recoveryAd = recoveryAdUi,
                    onWatchRecoveryAd = ::watchLifeRecoveryAd
                )
            }
        }
    }
}

/** Label/state for the Hearts dialog's "Watch ad · Recover 1 Life" action. */
private fun lifeRecoveryAdUi(
    eligibility: AdEligibility,
    adReady: Boolean,
    adBusy: Boolean,
    claiming: Boolean
): LifeRecoveryAdUi = when {
    claiming -> LifeRecoveryAdUi(enabled = false, label = "Recovering…", isLoading = true)

    eligibility is AdEligibility.CoolingDown -> {
        val minutes = ((eligibility.availableAtMillis - System.currentTimeMillis())
            .coerceAtLeast(0) + 59_999) / 60_000
        LifeRecoveryAdUi(enabled = false, label = "Next Life ad in ${minutes}m")
    }

    eligibility == AdEligibility.DailyCapReached ||
            eligibility == AdEligibility.TotalDailyCapReached ->
        LifeRecoveryAdUi(enabled = false, label = "Daily Life ad limit reached")

    eligibility == AdEligibility.Disabled ->
        LifeRecoveryAdUi(enabled = false, label = "Life ads unavailable")

    adReady -> LifeRecoveryAdUi(enabled = true, label = "Watch ad · Recover 1 Life")
    adBusy -> LifeRecoveryAdUi(enabled = false, label = "Loading ad…", isLoading = true)
    else -> LifeRecoveryAdUi(enabled = false, label = "Ad unavailable right now")
}
