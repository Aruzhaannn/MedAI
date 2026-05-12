package com.medai.assist.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.compose.runtime.remember
import com.medai.assist.data.firebase.FirebaseService
import com.medai.assist.ui.appointments.AppointmentsScreen
import com.medai.assist.ui.chat.MedicalChatScreen
import com.medai.assist.ui.doctors.DoctorDashboardScreen
import com.medai.assist.ui.doctors.DoctorLoginScreen
import com.medai.assist.ui.doctors.DoctorRegisterScreen
import com.medai.assist.ui.doctors.DoctorsScreen
import com.medai.assist.ui.home.HomeScreen
import com.medai.assist.ui.profile.ProfileScreen
import com.medai.assist.ui.skin.SkinDiseaseScreen
import com.medai.assist.ui.symptom.SymptomCheckerScreen
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

sealed class Screen(val route: String) {
    data object Splash : Screen("splash")
    data object Onboarding : Screen("onboarding")
    data object Login : Screen("login")
    data object Register : Screen("register")
    data object Home : Screen("home")
    data object SkinDisease : Screen("skin_disease")
    data object SymptomChecker : Screen("symptom_checker")
    data object MedicalChat : Screen("medical_chat?name={name}&image={image}") {
        fun createRoute(name: String? = null, image: String? = null): String {
            val encodedName = name?.let { URLEncoder.encode(it, StandardCharsets.UTF_8.toString()) } ?: ""
            val encodedImage = image?.let { URLEncoder.encode(it, StandardCharsets.UTF_8.toString()) } ?: ""
            return "medical_chat?name=$encodedName&image=$encodedImage"
        }
    }
    data object Doctors : Screen("doctors")
    data object Appointments : Screen("appointments")
    data object Profile : Screen("profile")
    data object DoctorDashboard : Screen("doctor_dashboard/{doctorId}") {
        fun createRoute(doctorId: String) = "doctor_dashboard/$doctorId"
    }
    data object DoctorRegister : Screen("doctor_register")
    data object DoctorLogin : Screen("doctor_login")
}

@Composable
fun MedAINavGraph(
    navController: NavHostController = rememberNavController(),
    startDestination: String = Screen.Splash.route,
    isDarkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit
) {
    val firebaseService = remember { FirebaseService() }

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(Screen.Splash.route) {
            SplashScreen(navController = navController)
        }
        composable(Screen.Onboarding.route) {
            OnboardingScreen(navController = navController)
        }
        composable(Screen.Login.route) {
            LoginScreen(navController = navController)
        }
        composable(Screen.Register.route) {
            RegisterScreen(navController = navController)
        }
        composable(Screen.Home.route) {
            HomeScreen(navController = navController)
        }
        composable(Screen.SkinDisease.route) {
            SkinDiseaseScreen(navController = navController)
        }
        composable(Screen.SymptomChecker.route) {
            SymptomCheckerScreen(navController = navController)
        }
        composable(
            route = Screen.MedicalChat.route,
            arguments = listOf(
                navArgument("name") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("image") { type = NavType.StringType; nullable = true; defaultValue = null }
            )
        ) { backStackEntry ->
            val name = backStackEntry.arguments?.getString("name")?.let { URLDecoder.decode(it, StandardCharsets.UTF_8.toString()) }
            val image = backStackEntry.arguments?.getString("image")?.let { URLDecoder.decode(it, StandardCharsets.UTF_8.toString()) }
            MedicalChatScreen(navController = navController, doctorName = name, doctorImage = image)
        }
        composable(Screen.Doctors.route) {
            DoctorsScreen(navController = navController)
        }
        composable(Screen.Appointments.route) {
            AppointmentsScreen(navController = navController)
        }
        composable(Screen.Profile.route) {
            ProfileScreen(
                navController = navController,
                isDarkMode = isDarkMode,
                onDarkModeChange = onDarkModeChange
            )
        }
        composable(
            route = Screen.DoctorDashboard.route,
            arguments = listOf(
                navArgument("doctorId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val doctorId = backStackEntry.arguments?.getString("doctorId") ?: ""
            DoctorDashboardScreen(
                navController = navController,
                firebaseService = firebaseService,
                doctorId = doctorId
            )
        }
        composable(Screen.DoctorRegister.route) {
            DoctorRegisterScreen(
                navController = navController,
                firebaseService = firebaseService
            )
        }
        composable(Screen.DoctorLogin.route) {
            DoctorLoginScreen(
                navController = navController,
                firebaseService = firebaseService
            )
        }
    }
}
