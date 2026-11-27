package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Forest
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Forest
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.LedgerRepository
import com.example.data.UiState
import com.example.data.signOut
import com.example.ui.CanopyViewModel
import com.example.ui.components.StatusPillBadge
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CompanyDashboardScreen
import kotlinx.coroutines.launch
import com.example.ui.screens.DonorDashboardScreen
import com.example.ui.screens.LedgerScreen
import com.example.ui.screens.PlantationsScreen
import com.example.ui.theme.CanopyLedgerTheme
import com.example.ui.theme.VerifiedEmerald
import com.example.ui.theme.VerifiedEmeraldBg
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CanopyLedgerTheme {
                AppNavigation()
            }
        }
    }
}

private enum class CanopyTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    DONOR(R.string.nav_donor, Icons.Filled.VolunteerActivism, Icons.Outlined.VolunteerActivism, "nav_donor"),
    COMPANY(R.string.nav_company, Icons.Filled.Business, Icons.Outlined.Business, "nav_company"),
    TREES(R.string.nav_trees, Icons.Filled.Forest, Icons.Outlined.Forest, "nav_trees"),
    LEDGER(R.string.nav_ledger, Icons.Filled.AccountBalance, Icons.Outlined.AccountBalance, "nav_ledger"),
    ADMIN(R.string.nav_admin, Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, "nav_admin")
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = auth.currentUser
            }
        )
    } else {
        key(user.uid) {
            AuthenticatedCanopyApp(
                currentUserId = user.uid,
                userDisplayName = user.displayName?.takeIf { it.isNotBlank() } ?: "Eco Donor",
                userEmail = user.email,
                isEmailVerified = user.isEmailVerified
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedCanopyApp(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String?,
    isEmailVerified: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: CanopyViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CanopyViewModel(
                    repository = LedgerRepository(db),
                    currentUserId = currentUserId,
                    currentUserDisplayName = userDisplayName,
                    currentUserEmail = userEmail,
                    isEmailVerified = isEmailVerified
                )
            }
        }
    )

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(CanopyTab.DONOR) }

    BackHandler(enabled = currentTab != CanopyTab.DONOR) {
        currentTab = CanopyTab.DONOR
    }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val isAdmin = (dashboardState as? UiState.Success)?.data?.isAdmin == true

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    title = {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.headlineMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isAdmin) {
                                    StatusPillBadge(
                                        text = "Field Admin",
                                        containerColor = VerifiedEmeraldBg,
                                        contentColor = VerifiedEmerald
                                    )
                                }
                            }
                            Text(
                                text = userDisplayName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                signOut(credentialManager = credentialManager, scope = scope)
                            },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Logout,
                                contentDescription = "Sign out"
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        CanopyTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Spacer(Modifier.weight(1f))
                        CanopyTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    when (val state = dashboardState) {
                        UiState.Loading -> {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = "Syncing live CanopyLedger...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        is UiState.Error -> {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = "Ledger error",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = "Unable to load live ledger",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        is UiState.Success -> {
                            when (currentTab) {
                                CanopyTab.DONOR -> DonorDashboardScreen(
                                    data = state.data,
                                    currentUserId = currentUserId,
                                    defaultDisplayName = userDisplayName,
                                    isSubmitting = isSubmitting,
                                    onSubmitDonation = { name, type, company, amt, method, campaign, note, onDone ->
                                        viewModel.submitDonation(
                                            name, type, company, amt, method, campaign, note, onDone
                                        )
                                    },
                                    onNavigateToTrees = { currentTab = CanopyTab.TREES }
                                )
                                CanopyTab.COMPANY -> CompanyDashboardScreen(
                                    data = state.data,
                                    currentUserId = currentUserId,
                                    defaultDisplayName = userDisplayName,
                                    isSubmitting = isSubmitting,
                                    onSaveCompanyProfile = { name, type, company, csr ->
                                        viewModel.saveUserProfile(name, type, company, csr)
                                    },
                                    onSubmitCompanyDonation = { name, type, company, amt, method, campaign, note, onDone ->
                                        viewModel.submitDonation(
                                            name, type, company, amt, method, campaign, note, onDone
                                        )
                                    }
                                )
                                CanopyTab.TREES -> PlantationsScreen(
                                    data = state.data,
                                    currentUserId = currentUserId,
                                    defaultDisplayName = userDisplayName,
                                    isSubmitting = isSubmitting,
                                    onVerifyPlantation = { id, name, comment, onDone ->
                                        viewModel.verifyPlantationProof(id, name, comment, onDone)
                                    }
                                )
                                CanopyTab.LEDGER -> LedgerScreen(data = state.data)
                                CanopyTab.ADMIN -> AdminDashboardScreen(
                                    data = state.data,
                                    currentUserId = currentUserId,
                                    defaultAdminName = userDisplayName,
                                    isSubmitting = isSubmitting,
                                    onCreatePlantationDrive = { admin, title, species, loc, count, photo, onDone ->
                                        viewModel.createPlantationDrive(admin, title, species, loc, count, photo, onDone)
                                    },
                                    onRecordQrExpense = { admin, pId, driveTitle, amt, bal, cat, desc, vendor, payee, qr, bill, receipt, onDone ->
                                        viewModel.recordQrExpense(
                                            admin, pId, driveTitle, amt, bal, cat, desc, vendor, payee, qr, bill, receipt, onDone
                                        )
                                    },
                                    onMarkPlantedAndVerified = { pId, count, photo, onDone ->
                                        viewModel.markPlantedAndVerified(pId, count, photo, onDone)
                                    },
                                    onGrantFieldAdmin = { uid, label, onDone ->
                                        viewModel.grantFieldAdmin(uid, label, onDone)
                                    },
                                    onShowMessage = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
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
