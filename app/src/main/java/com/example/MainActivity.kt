package com.example

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppLanguage
import com.example.data.CloudSyncRepository
import com.example.data.LocalAppStrings
import com.example.data.PreferencesRepository
import com.example.data.ReleaseInfo
import com.example.data.UpdateCheckResult
import com.example.data.UpdateChecker
import com.example.data.UserPrefs
import com.example.data.stringsFor
import com.example.ui.AppViewModel
import com.example.ui.MashyguuApp
import com.example.ui.components.UpdateAvailableDialog
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.onGoogleSignInClicked
import com.example.ui.screens.signOutUser
import com.example.ui.theme.MashyguuTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val app = context.applicationContext as Application
            val prefsRepo = remember(app) { PreferencesRepository(app) }
            val localPrefs by prefsRepo.prefsFlow.collectAsStateWithLifecycle(initialValue = UserPrefs())
            val guestModeEnabled by prefsRepo.guestModeFlow.collectAsStateWithLifecycle(initialValue = false)
            val githubRepoUrl by prefsRepo.githubRepoUrlFlow.collectAsStateWithLifecycle(initialValue = "")
            val scope = rememberCoroutineScope()
            val credentialManager = remember(context) { CredentialManager.create(context) }

            val defaultGithubRepoUrl = remember {
                UpdateChecker.buildRepoUrlFromSlug(BuildConfig.DEFAULT_GITHUB_REPO).orEmpty()
            }
            val effectiveRepoUrl = githubRepoUrl.ifBlank { defaultGithubRepoUrl }

            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
            var isConnectingGoogle by remember { mutableStateOf(false) }
            var connectGoogleError by remember { mutableStateOf<String?>(null) }

            var pendingUpdateRelease by remember { mutableStateOf<ReleaseInfo?>(null) }
            var autoCheckedRepo by remember { mutableStateOf<String?>(null) }
            var isCheckingUpdates by remember { mutableStateOf(false) }
            var updateStatusMessage by remember { mutableStateOf<String?>(null) }
            var updateStatusIsError by remember { mutableStateOf(false) }

            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose { Firebase.auth.removeAuthStateListener(listener) }
            }

            LaunchedEffect(effectiveRepoUrl) {
                if (effectiveRepoUrl.isBlank() || autoCheckedRepo == effectiveRepoUrl) return@LaunchedEffect
                autoCheckedRepo = effectiveRepoUrl
                val dismissedKey = prefsRepo.dismissedUpdateKeyFlow.first()
                when (val result = UpdateChecker.checkForUpdate(
                    repoUrl = effectiveRepoUrl,
                    currentBuildNumber = BuildConfig.BUILD_NUMBER,
                    currentCommitSha = BuildConfig.BUILD_COMMIT_SHA
                )) {
                    is UpdateCheckResult.UpdateAvailable -> {
                        if (result.release.uniqueKey != dismissedKey) {
                            pendingUpdateRelease = result.release
                        }
                    }
                    else -> Unit
                }
            }

            val triggerManualUpdateCheck: (String) -> Unit = { repoUrl ->
                val activeStrings = stringsFor(localPrefs.language)
                if (!isCheckingUpdates) {
                    isCheckingUpdates = true
                    updateStatusMessage = null
                    updateStatusIsError = false
                    scope.launch {
                        val result = UpdateChecker.checkForUpdate(
                            repoUrl = repoUrl,
                            currentBuildNumber = BuildConfig.BUILD_NUMBER,
                            currentCommitSha = BuildConfig.BUILD_COMMIT_SHA
                        )
                        isCheckingUpdates = false
                        when (result) {
                            is UpdateCheckResult.UpdateAvailable -> {
                                pendingUpdateRelease = result.release
                                updateStatusMessage = activeStrings.updateAvailableTitle
                                updateStatusIsError = false
                            }
                            is UpdateCheckResult.UpToDate -> {
                                updateStatusMessage = activeStrings.upToDateText
                                updateStatusIsError = false
                            }
                            UpdateCheckResult.MissingRepo -> {
                                updateStatusMessage = activeStrings.invalidGithubUrlError
                                updateStatusIsError = true
                            }
                            is UpdateCheckResult.Error -> {
                                updateStatusMessage = activeStrings.updateCheckFailed
                                updateStatusIsError = true
                            }
                        }
                    }
                }
            }

            if (currentUser == null && !guestModeEnabled) {
                MashyguuTheme(themeMode = localPrefs.themeMode) {
                    CompositionLocalProvider(LocalAppStrings provides stringsFor(localPrefs.language)) {
                        AuthScreen(
                            selectedLanguage = localPrefs.language,
                            onLanguageChange = { lang: AppLanguage ->
                                scope.launch { prefsRepo.setLanguage(lang) }
                            },
                            onAuthSuccess = {
                                scope.launch { prefsRepo.setGuestMode(false) }
                                currentUser = Firebase.auth.currentUser
                            },
                            onContinueAsGuest = {
                                connectGoogleError = null
                                isConnectingGoogle = false
                                scope.launch { prefsRepo.setGuestMode(true) }
                            }
                        )
                        pendingUpdateRelease?.let { release ->
                            UpdateAvailableDialog(
                                release = release,
                                onUpdateNow = {
                                    pendingUpdateRelease = null
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.htmlUrl)))
                                    }
                                },
                                onLater = {
                                    pendingUpdateRelease = null
                                    scope.launch { prefsRepo.setDismissedUpdateKey(release.uniqueKey) }
                                }
                            )
                        }
                    }
                }
            } else {
                val user = currentUser
                val isGuest = user == null
                val uid = user?.uid ?: AppViewModel.GUEST_USER_ID
                val isAdmin = user != null &&
                    user.isEmailVerified &&
                    user.email.equals(CloudSyncRepository.ADMIN_EMAIL, ignoreCase = true)
                key(uid) {
                    val vm: AppViewModel = viewModel(
                        key = uid,
                        factory = AppViewModel.Factory(app, uid, isAdmin = isAdmin)
                    )
                    val uiState by vm.uiState.collectAsStateWithLifecycle()
                    val currentStrings = stringsFor(uiState.prefs.language)
                    MashyguuTheme(themeMode = uiState.prefs.themeMode) {
                        CompositionLocalProvider(LocalAppStrings provides currentStrings) {
                            MashyguuApp(
                                viewModel = vm,
                                userEmail = user?.email.orEmpty(),
                                userDisplayName = user?.displayName.orEmpty(),
                                isGuest = isGuest,
                                isConnectingGoogle = isConnectingGoogle,
                                connectGoogleError = connectGoogleError,
                                githubRepoUrl = effectiveRepoUrl,
                                onSaveGithubRepoUrl = { url ->
                                    scope.launch { prefsRepo.setGithubRepoUrl(url) }
                                },
                                isCheckingUpdates = isCheckingUpdates,
                                updateStatusMessage = updateStatusMessage,
                                updateStatusIsError = updateStatusIsError,
                                onCheckUpdatesNow = triggerManualUpdateCheck,
                                onConnectGoogle = {
                                    connectGoogleError = null
                                    isConnectingGoogle = true
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = {
                                            isConnectingGoogle = false
                                            connectGoogleError = null
                                            scope.launch { prefsRepo.setGuestMode(false) }
                                            currentUser = Firebase.auth.currentUser
                                        },
                                        onAuthError = { msg ->
                                            isConnectingGoogle = false
                                            connectGoogleError = msg.ifBlank { currentStrings.authErrorGeneric }
                                        },
                                        scope = scope,
                                        onAuthCancelled = { detail ->
                                            isConnectingGoogle = false
                                            connectGoogleError = if (detail.isNullOrBlank()) {
                                                currentStrings.authCancelled
                                            } else {
                                                "${currentStrings.authCancelled} ($detail)"
                                            }
                                        }
                                    )
                                },
                                onSignOut = {
                                    connectGoogleError = null
                                    isConnectingGoogle = false
                                    if (isGuest) {
                                        scope.launch { prefsRepo.setGuestMode(false) }
                                    } else {
                                        signOutUser(
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            onComplete = {
                                                scope.launch { prefsRepo.setGuestMode(false) }
                                                currentUser = null
                                            }
                                        )
                                    }
                                }
                            )
                            pendingUpdateRelease?.let { release ->
                                UpdateAvailableDialog(
                                    release = release,
                                    onUpdateNow = {
                                        pendingUpdateRelease = null
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.htmlUrl)))
                                        }
                                    },
                                    onLater = {
                                        pendingUpdateRelease = null
                                        scope.launch { prefsRepo.setDismissedUpdateKey(release.uniqueKey) }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
