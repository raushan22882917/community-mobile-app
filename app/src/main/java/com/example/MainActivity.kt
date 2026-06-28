package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.SuccessScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.SignupScreen
import com.example.ui.screens.AiAdvisorScreen
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.room.Room
import com.example.data.CommunityDatabase
import com.example.data.IssueRepository
import com.example.ui.CommunityViewModel
import com.example.ui.CommunityViewModelFactory
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DetailsScreen
import com.example.ui.screens.MapScreen
import com.example.ui.screens.ReportScreen
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // 1. Initialize Supabase Service dynamically
        com.example.data.SupabaseService.initialize(applicationContext)

        // 2. Initialize Room Database and Repository
        val database = Room.databaseBuilder(
            applicationContext,
            CommunityDatabase::class.java,
            "community_hero_database"
        )
            .fallbackToDestructiveMigration()
            .build()

        val repository = IssueRepository(database.issueDao())
        val viewModelFactory = CommunityViewModelFactory(repository)
        val viewModel = ViewModelProvider(this, viewModelFactory)[CommunityViewModel::class.java]

        setContent {
            MyApplicationTheme {
                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = {
                        // Show bottom navigation bar only for main screens to avoid cluttering forms/details
                        if (currentRoute == "dashboard" || currentRoute == "map" || currentRoute == "leaderboard" || currentRoute == "notifications") {
                            NavigationBar(
                                modifier = Modifier.testTag("bottom_nav_bar")
                            ) {
                                NavigationBarItem(
                                    selected = currentRoute == "dashboard",
                                    onClick = {
                                        navController.navigate("dashboard") {
                                            popUpTo("dashboard") { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (currentRoute == "dashboard") Icons.Filled.Dashboard else Icons.Outlined.Dashboard,
                                            contentDescription = "Dashboard"
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_dashboard_tab")
                                )

                                NavigationBarItem(
                                    selected = currentRoute == "map",
                                    onClick = {
                                        navController.navigate("map") {
                                            popUpTo("dashboard") { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (currentRoute == "map") Icons.Filled.Map else Icons.Outlined.Map,
                                            contentDescription = "Interactive Map"
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_map_tab")
                                )

                                NavigationBarItem(
                                    selected = false, // Always acts as trigger to report
                                    onClick = {
                                        // Navigate to report with default coordinates
                                        navController.navigate("report/37.7749/-122.4194/124 Main Street, Downtown Sector")
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Outlined.AddCircle,
                                            contentDescription = "Report Issue"
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_report_tab")
                                )

                                NavigationBarItem(
                                    selected = currentRoute == "leaderboard",
                                    onClick = {
                                        navController.navigate("leaderboard") {
                                            popUpTo("dashboard") { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (currentRoute == "leaderboard") Icons.Filled.Leaderboard else Icons.Outlined.Leaderboard,
                                            contentDescription = "Leaderboard"
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_leaderboard_tab")
                                )

                                NavigationBarItem(
                                    selected = currentRoute == "notifications",
                                    onClick = {
                                        navController.navigate("notifications") {
                                            popUpTo("dashboard") { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (currentRoute == "notifications") Icons.Filled.Notifications else Icons.Outlined.Notifications,
                                            contentDescription = "Notifications"
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_notifications_tab")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = "splash",
                        modifier = Modifier.padding(innerPadding)
                    ) {
                        // Splash Screen
                        composable("splash") {
                            SplashScreen(
                                onTimeout = {
                                    navController.navigate("login") {
                                        popUpTo("splash") { inclusive = true }
                                    }
                                }
                            )
                        }

                        // Login Screen
                        composable("login") {
                            LoginScreen(
                                viewModel = viewModel,
                                onNavigateToSignup = {
                                    navController.navigate("signup")
                                },
                                onLoginSuccess = {
                                    navController.navigate("dashboard") {
                                        popUpTo("login") { inclusive = true }
                                    }
                                }
                            )
                        }

                        // Signup Screen
                        composable("signup") {
                            SignupScreen(
                                viewModel = viewModel,
                                onNavigateToLogin = {
                                    navController.navigate("login") {
                                        popUpTo("signup") { inclusive = true }
                                    }
                                },
                                onSignupSuccess = {
                                    navController.navigate("dashboard") {
                                        popUpTo("signup") { inclusive = true }
                                    }
                                }
                            )
                        }

                        // Dashboard Screen
                        composable("dashboard") {
                            DashboardScreen(
                                viewModel = viewModel,
                                onNavigateToReport = {
                                    navController.navigate("report/37.7749/-122.4194/124 Main Street, Downtown Sector")
                                },
                                onNavigateToDetails = { id ->
                                    viewModel.selectIssue(id)
                                    navController.navigate("details")
                                },
                                onNavigateToAiAdvisor = {
                                    navController.navigate("ai_advisor")
                                }
                            )
                        }

                        // Map Screen
                        composable("map") {
                            MapScreen(
                                viewModel = viewModel,
                                onNavigateToReportWithLocation = { lat, lng, address ->
                                    navController.navigate("report/$lat/$lng/$address")
                                },
                                onNavigateToDetails = { id ->
                                    viewModel.selectIssue(id)
                                    navController.navigate("details")
                                }
                            )
                        }

                        // Report Screen (with parameters)
                        composable(
                            route = "report/{lat}/{lng}/{address}",
                            arguments = listOf(
                                navArgument("lat") { type = NavType.FloatType },
                                navArgument("lng") { type = NavType.FloatType },
                                navArgument("address") { type = NavType.StringType }
                            )
                        ) { backStackEntry ->
                            val lat = backStackEntry.arguments?.getFloat("lat")?.toDouble() ?: 37.7749
                            val lng = backStackEntry.arguments?.getFloat("lng")?.toDouble() ?: -122.4194
                            val address = backStackEntry.arguments?.getString("address") ?: "124 Main Street, Downtown Sector"

                            ReportScreen(
                                viewModel = viewModel,
                                initialLat = lat,
                                initialLng = lng,
                                initialAddress = address,
                                onNavigateBack = {
                                    navController.popBackStack()
                                },
                                onNavigateToSuccess = {
                                    navController.navigate("success") {
                                        popUpTo("dashboard") { inclusive = false }
                                    }
                                }
                            )
                        }

                        // Success Screen
                        composable("success") {
                            SuccessScreen(
                                onNavigateBackToDashboard = {
                                    navController.navigate("dashboard") {
                                        popUpTo("dashboard") { inclusive = false }
                                    }
                                },
                                onNavigateToTracker = {
                                    val lastIssue = viewModel.issues.value.lastOrNull()
                                    if (lastIssue != null) {
                                        viewModel.selectIssue(lastIssue.id)
                                        navController.navigate("details") {
                                            popUpTo("dashboard") { inclusive = false }
                                        }
                                    } else {
                                        navController.navigate("dashboard")
                                    }
                                }
                            )
                        }

                        // Leaderboard Screen
                        composable("leaderboard") {
                            LeaderboardScreen(
                                viewModel = viewModel,
                                onNavigateBack = {
                                    navController.popBackStack()
                                }
                            )
                        }

                        // Notifications Screen
                        composable("notifications") {
                            NotificationsScreen(
                                viewModel = viewModel,
                                onNavigateBack = {
                                    navController.popBackStack()
                                }
                            )
                        }

                        // Details Screen
                        composable("details") {
                            DetailsScreen(
                                viewModel = viewModel,
                                onNavigateBack = {
                                    navController.popBackStack()
                                    viewModel.selectIssue(null)
                                }
                            )
                        }

                        // AI Advisor Screen
                        composable("ai_advisor") {
                            AiAdvisorScreen(
                                viewModel = viewModel,
                                onNavigateBack = {
                                    navController.popBackStack()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
