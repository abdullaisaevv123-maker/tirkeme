package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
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
import com.example.data.UserPrefs
import com.example.data.stringsFor
import com.example.ui.AppViewModel
import com.example.ui.MashyguuApp
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.onGoogleSignInClicked
import com.example.ui.screens.signOutUser
import com.example.ui.theme.MashyguuTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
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

            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
            var isConnectingGoogle by remember { mutableStateOf(false) }
            var connectGoogleError by remember { mutableStateOf<String?>(null) }

            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose { Firebase.auth.removeAuthStateListener(listener) }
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
                                githubRepoUrl = githubRepoUrl,
                                onSaveGithubRepoUrl = { url ->
                                    scope.launch { prefsRepo.setGithubRepoUrl(url) }
                                },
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
                        }
                    }
                }
            }
        }
    }
}
