package com.medai.assist.ui.profile

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.medai.assist.R
import com.medai.assist.data.firebase.FirebaseService
import com.medai.assist.data.model.SkinAnalysis
import com.medai.assist.data.model.SymptomCheck
import com.medai.assist.navigation.Screen
import com.medai.assist.ui.components.MedAIBottomNavBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    navController: NavHostController,
    isDarkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val firebaseService = remember { FirebaseService() }
    val currentUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
    val profileViewModel: ProfileViewModel = hiltViewModel()
    var notificationsEnabled by remember { mutableStateOf(true) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showPersonalInfoDialog by remember { mutableStateOf(false) }
    var showMedicalCardDialog by remember { mutableStateOf(false) }

    val symptomHistory by profileViewModel.symptomHistory.collectAsState(initial = emptyList())
    val skinHistory by profileViewModel.skinHistory.collectAsState(initial = emptyList())
    var isPdfGenerating by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    // Personal info state
    var userName by remember { mutableStateOf("") }
    var userPhone by remember { mutableStateOf("") }
    var userBirthDate by remember { mutableStateOf("") }
    var userGender by remember { mutableStateOf("") }

    // Загружаем профиль пациента
    LaunchedEffect(currentUser) {
        if (currentUser != null) {
            val profile = firebaseService.getUserProfile(currentUser.uid)
            userName = profile?.name ?: currentUser.email?.substringBefore("@") ?: ""
            userPhone = profile?.phone ?: ""
        }
    }

    // Medical card state
    var bloodType by remember { mutableStateOf("B+") }
    var allergies by remember { mutableStateOf("Нет") }
    var chronicDiseases by remember { mutableStateOf("Нет") }
    var height by remember { mutableStateOf("165") }
    var weight by remember { mutableStateOf("55") }
    
    // Get current language name
    val currentLanguage = Locale.getDefault().displayLanguage.replaceFirstChar { it.uppercase() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.profile_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.cancel))
                    }
                }
            )
        },
        bottomBar = { MedAIBottomNavBar(navController) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            // Profile header
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF1565C0), Color(0xFF42A5F5))
                            )
                        )
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        androidx.compose.foundation.Image(
                            painter = androidx.compose.ui.res.painterResource(id = R.drawable.aru),
                            contentDescription = null,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier
                                .size(90.dp)
                                .clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(userName.ifBlank { "Пользователь" }, style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
                        Text(currentUser?.email ?: "", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedButton(
                            onClick = { showPersonalInfoDialog = true },
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            border = BorderStroke(1.dp, Color.White)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.profile_edit))
                        }
                    }
                }
            }

            // Stats
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProfileStatCard("12", stringResource(R.string.profile_stats_analyses), Color(0xFF1565C0), Modifier.weight(1f))
                    ProfileStatCard("3", stringResource(R.string.upcoming), Color(0xFF00ACC1), Modifier.weight(1f))
                    ProfileStatCard("8", stringResource(R.string.profile_stats_visits), Color(0xFF388E3C), Modifier.weight(1f))
                }
            }

            // Account settings
            item {
                ProfileSectionHeader(stringResource(R.string.profile_account))
            }
            item {
                ProfileMenuItem(
                    icon = Icons.Default.Person,
                    title = stringResource(R.string.profile_personal_info),
                    subtitle = stringResource(R.string.profile_personal_sub),
                    onClick = { showPersonalInfoDialog = true },
                    color = Color(0xFF1565C0)
                )
            }
            item {
                ProfileMenuItem(
                    icon = Icons.Default.MedicalInformation,
                    title = stringResource(R.string.profile_medical_history),
                    subtitle = stringResource(R.string.profile_medical_sub),
                    onClick = { showMedicalCardDialog = true },
                    color = Color(0xFF00ACC1)
                )
            }
            item {
                ProfileMenuItem(
                    icon = Icons.Default.Favorite,
                    title = stringResource(R.string.profile_saved_doctors),
                    subtitle = stringResource(R.string.profile_saved_sub),
                    onClick = {},
                    color = Color(0xFFE53935)
                )
            }

            // Analysis history PDF export
            item {
                ProfileSectionHeader("История анализов")
            }
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 3.dp)
                        .clickable(enabled = !isPdfGenerating) {
                            if (symptomHistory.isEmpty() && skinHistory.isEmpty()) {
                                Toast.makeText(context, "Нет сохранённых анализов", Toast.LENGTH_SHORT).show()
                                return@clickable
                            }
                            isPdfGenerating = true
                            scope.launch {
                                try {
                                    val file = withContext(Dispatchers.IO) {
                                        PdfReportGenerator(context).generate(symptomHistory, skinHistory)
                                    }
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        file
                                    )
                                    val intent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(uri, "application/pdf")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Открыть PDF"))
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
                                } finally {
                                    isPdfGenerating = false
                                }
                            }
                        },
                    shape = RoundedCornerShape(14.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFE53935).copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isPdfGenerating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.dp,
                                    color = Color(0xFFE53935)
                                )
                            } else {
                                Icon(
                                    Icons.Default.PictureAsPdf,
                                    contentDescription = null,
                                    tint = Color(0xFFE53935),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (isPdfGenerating) "Формирование отчёта…" else "Скачать PDF отчёт",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium
                            )
                            val count = symptomHistory.size + skinHistory.size
                            Text(
                                if (count == 0) "Нет сохранённых анализов"
                                else "Всего анализов: $count",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!isPdfGenerating) {
                            Icon(
                                Icons.Default.Download,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
            item {
                val hasHistory = symptomHistory.isNotEmpty() || skinHistory.isNotEmpty()
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 3.dp)
                        .clickable(enabled = hasHistory) { showClearHistoryDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (hasHistory) Color(0xFFEF5350).copy(alpha = 0.07f)
                        else MaterialTheme.colorScheme.surface
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFEF5350).copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null,
                                tint = if (hasHistory) Color(0xFFEF5350) else Color(0xFFBDBDBD),
                                modifier = Modifier.size(22.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Очистить историю",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                                color = if (hasHistory) Color(0xFFEF5350) else MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Удалить все сохранённые анализы",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // App settings
            item {
                ProfileSectionHeader(stringResource(R.string.profile_settings))
            }
            item {
                ProfileToggleItem(
                    icon = Icons.Default.Notifications,
                    title = stringResource(R.string.profile_notifications),
                    subtitle = stringResource(R.string.profile_notif_sub),
                    checked = notificationsEnabled,
                    onCheckedChange = { notificationsEnabled = it },
                    color = Color(0xFF7B1FA2)
                )
            }
            item {
                ProfileToggleItem(
                    icon = Icons.Default.DarkMode,
                    title = stringResource(R.string.profile_dark_mode),
                    subtitle = stringResource(R.string.profile_dark_sub),
                    checked = isDarkMode,
                    onCheckedChange = onDarkModeChange,
                    color = Color(0xFF546E7A)
                )
            }
            // Support
            item {
                ProfileSectionHeader(stringResource(R.string.profile_support))
            }
            item {
                ProfileMenuItem(
                    icon = Icons.Default.HelpOutline,
                    title = stringResource(R.string.profile_help),
                    subtitle = stringResource(R.string.profile_help_sub),
                    onClick = {},
                    color = Color(0xFF1565C0)
                )
            }
            // Logout
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable { showLogoutDialog = true },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFEF5350).copy(alpha = 0.1f))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Logout, contentDescription = null, tint = Color(0xFFEF5350))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(stringResource(R.string.sign_out), style = MaterialTheme.typography.titleSmall, color = Color(0xFFEF5350), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    // Personal Info Dialog
    if (showPersonalInfoDialog) {
        AlertDialog(
            onDismissRequest = { showPersonalInfoDialog = false },
            title = { Text("Личная информация", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(value = userName, onValueChange = { userName = it },
                        label = { Text("Имя") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(value = userPhone, onValueChange = { userPhone = it },
                        label = { Text("Телефон") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(value = userBirthDate, onValueChange = { userBirthDate = it },
                        label = { Text("Дата рождения") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(value = userGender, onValueChange = { userGender = it },
                        label = { Text("Пол") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                }
            },
            confirmButton = {
                Button(onClick = {
                    showPersonalInfoDialog = false
                    scope.launch {
                        try {
                            if (currentUser != null) {
                                firebaseService.updatePatientProfile(currentUser.uid, userName, userPhone)
                                android.widget.Toast.makeText(context, "Профиль сохранён", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        } catch (e: Exception) {
                            android.widget.Toast.makeText(context, "Ошибка: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0))
                ) { Text("Сохранить") }
            },
            dismissButton = { TextButton(onClick = { showPersonalInfoDialog = false }) { Text("Отмена") } },
            shape = RoundedCornerShape(20.dp)
        )
    }

    // Medical Card Dialog
    if (showMedicalCardDialog) {
        AlertDialog(
            onDismissRequest = { showMedicalCardDialog = false },
            title = { Text("Медицинская карта", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(value = bloodType, onValueChange = { bloodType = it },
                        label = { Text("Группа крови") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(value = height, onValueChange = { height = it },
                        label = { Text("Рост (см)") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(value = weight, onValueChange = { weight = it },
                        label = { Text("Вес (кг)") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(value = allergies, onValueChange = { allergies = it },
                        label = { Text("Аллергии") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(value = chronicDiseases, onValueChange = { chronicDiseases = it },
                        label = { Text("Хронические заболевания") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                }
            },
            confirmButton = {
                Button(onClick = { showMedicalCardDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00ACC1))
                ) { Text("Сохранить") }
            },
            dismissButton = { TextButton(onClick = { showMedicalCardDialog = false }) { Text("Отмена") } },
            shape = RoundedCornerShape(20.dp)
        )
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            icon = { Icon(Icons.Default.DeleteSweep, null, tint = Color(0xFFEF5350), modifier = Modifier.size(36.dp)) },
            title = { Text("Очистить историю?", fontWeight = FontWeight.Bold) },
            text = {
                val count = symptomHistory.size + skinHistory.size
                Text("Будут удалены все $count сохранённых анализов. Это действие нельзя отменить.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearHistoryDialog = false
                        profileViewModel.clearAllHistory()
                        Toast.makeText(context, "История очищена", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF5350))
                ) { Text("Удалить всё") }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) { Text("Отмена") }
            },
            shape = RoundedCornerShape(20.dp)
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text(stringResource(R.string.sign_out)) },
            text = { Text(stringResource(R.string.logout_confirm)) },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        navController.navigate(Screen.Login.route) {
                            popUpTo(0) { inclusive = true }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF5350))
                ) { Text(stringResource(R.string.sign_out)) }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun ProfileStatCard(value: String, label: String, color: Color, modifier: Modifier = Modifier) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.1f)),
        modifier = modifier.height(72.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2)
        }
    }
}

@Composable
private fun ProfileSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
    )
}

@Composable
private fun ProfileMenuItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    color: Color
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 3.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(color.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun SymptomHistoryCard(check: SymptomCheck) {
    val sdf = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }
    val dateStr = remember(check.timestamp) { sdf.format(Date(check.timestamp)) }
    val topDiagnosis = remember(check.diagnosisJson) {
        try {
            val type = object : TypeToken<List<Map<String, Any>>>() {}.type
            val list: List<Map<String, Any>> = Gson().fromJson(check.diagnosisJson, type)
            val first = list.firstOrNull()
            val name = first?.get("ru") as? String ?: "—"
            val pct = (first?.get("pct") as? Double)?.toInt() ?: 0
            "$name — $pct%"
        } catch (e: Exception) { "—" }
    }
    var showReport by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 3.dp)
            .clickable { showReport = true },
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF7B1FA2).copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Healing, contentDescription = null, tint = Color(0xFF7B1FA2), modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Анализ симптомов", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                Text(topDiagnosis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(dateStr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }

    if (showReport) {
        SymptomReportDialog(check = check, onDismiss = { showReport = false })
    }
}

@Composable
private fun SkinHistoryCard(analysis: SkinAnalysis) {
    val sdf = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }
    val dateStr = remember(analysis.timestamp) { sdf.format(Date(analysis.timestamp)) }
    val pct = remember(analysis.confidence) { (analysis.confidence * 100).toInt() }
    var showReport by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 3.dp)
            .clickable { showReport = true },
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF00ACC1).copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Face, contentDescription = null, tint = Color(0xFF00ACC1), modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Анализ кожи", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                Text("${analysis.predictedDisease} — $pct%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(dateStr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }

    if (showReport) {
        SkinReportDialog(analysis = analysis, onDismiss = { showReport = false })
    }
}

@Composable
private fun SymptomReportDialog(check: SymptomCheck, onDismiss: () -> Unit) {
    val sdf = remember { SimpleDateFormat("yyyy MMM d HH:mm", Locale.getDefault()) }
    val dateStr = remember(check.timestamp) { sdf.format(Date(check.timestamp)) }
    val reportNumber = remember(check.timestamp) {
        "MDP-${SimpleDateFormat("yyyy", Locale.getDefault()).format(Date(check.timestamp))}-${(check.timestamp % 1_000_000).toString().padStart(6, '0')}"
    }

    data class DiagEntry(val ru: String, val pct: Int, val icd: String, val desc: String, val specialist: String, val urgency: String, val recs: List<String>)

    val diagnoses = remember(check.diagnosisJson) {
        try {
            val type = object : TypeToken<List<Map<String, Any>>>() {}.type
            val list: List<Map<String, Any>> = Gson().fromJson(check.diagnosisJson, type)
            list.map { m ->
                @Suppress("UNCHECKED_CAST")
                DiagEntry(
                    ru = m["ru"] as? String ?: "—",
                    pct = (m["pct"] as? Double)?.toInt() ?: 0,
                    icd = m["icd"] as? String ?: "",
                    desc = m["desc"] as? String ?: "",
                    specialist = m["specialist"] as? String ?: "",
                    urgency = m["urgency"] as? String ?: "",
                    recs = (m["recs"] as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                )
            }
        } catch (e: Exception) { emptyList() }
    }

    val symptoms = remember(check.symptoms) {
        try {
            val type = object : TypeToken<List<Map<String, Any>>>() {}.type
            val list: List<Map<String, Any>> = Gson().fromJson(check.symptoms, type)
            list.mapNotNull { it["ru"] as? String }
        } catch (e: Exception) { emptyList() }
    }

    val top = diagnoses.firstOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        containerColor = Color.White,
        modifier = Modifier.fillMaxWidth(),
        title = null,
        text = {
            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "MEDAI PRO DIAGNOSTICS",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = Color(0xFF1565C0)
                        )
                        Spacer(Modifier.height(12.dp))
                        ReportRow("Есеп нөмірі:", reportNumber)
                        ReportRow("Күні:", dateStr)
                        ReportRow("Науқас:", "Анонимді пациент")
                        if (top?.specialist?.isNotBlank() == true)
                            ReportRow("Маман:", top.specialist)
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = Color(0xFFE0E0E0))
                        Spacer(Modifier.height(12.dp))
                    }
                }
                if (top != null) {
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "ДИАГНОЗ: ${top.ru.uppercase()}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = Color(0xFF1A1A2E)
                            )
                            if (top.icd.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(top.icd, fontSize = 12.sp, color = Color(0xFF757575))
                            }
                            Spacer(Modifier.height(8.dp))
                            ReportRow("Сенімділік деңгейі:", "${top.pct}%")
                            if (top.urgency.isNotBlank()) ReportRow("Шұғылдық:", top.urgency)
                            if (top.desc.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(top.desc, fontSize = 12.sp, color = Color(0xFF424242), lineHeight = 18.sp)
                            }
                            Spacer(Modifier.height(12.dp))
                            HorizontalDivider(color = Color(0xFFE0E0E0))
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
                if (symptoms.isNotEmpty()) {
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text("ПАЦИЕНТ СИМПТОМДАРЫ:", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF1A1A2E))
                            Spacer(Modifier.height(6.dp))
                            symptoms.forEach { s ->
                                Row(modifier = Modifier.padding(vertical = 2.dp)) {
                                    Text("• ", fontWeight = FontWeight.Bold, color = Color(0xFF1565C0), fontSize = 13.sp)
                                    Text(s, fontSize = 13.sp, color = Color(0xFF424242))
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            HorizontalDivider(color = Color(0xFFE0E0E0))
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
                if (diagnoses.size > 1) {
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text("БАСҚА МҮМКІН ДИАГНОЗДАР:", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF1A1A2E))
                            Spacer(Modifier.height(6.dp))
                            diagnoses.drop(1).forEach { d ->
                                Row(modifier = Modifier.padding(vertical = 2.dp)) {
                                    Text("• ", fontWeight = FontWeight.Bold, color = Color(0xFF7B1FA2), fontSize = 13.sp)
                                    Text("${d.ru} — ${d.pct}%", fontSize = 13.sp, color = Color(0xFF424242))
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            HorizontalDivider(color = Color(0xFFE0E0E0))
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
                if (top?.recs?.isNotEmpty() == true) {
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text("ҰСЫНЫСТАР:", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF1A1A2E))
                            Spacer(Modifier.height(6.dp))
                            top.recs.forEach { r ->
                                Row(modifier = Modifier.padding(vertical = 2.dp)) {
                                    Text("• ", fontWeight = FontWeight.Bold, color = Color(0xFF388E3C), fontSize = 13.sp)
                                    Text(r, fontSize = 13.sp, color = Color(0xFF424242))
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1))
                    ) {
                        Text(
                            "Бұл анализ ақпараттық сипатта және дәрігер кеңесін алмастырмайды.",
                            modifier = Modifier.padding(10.dp),
                            fontSize = 11.sp,
                            color = Color(0xFFE65100)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0)),
                shape = RoundedCornerShape(10.dp)
            ) { Text("Жабу") }
        }
    )
}

@Composable
private fun SkinReportDialog(analysis: SkinAnalysis, onDismiss: () -> Unit) {
    val sdf = remember { SimpleDateFormat("yyyy MMM d HH:mm", Locale.getDefault()) }
    val dateStr = remember(analysis.timestamp) { sdf.format(Date(analysis.timestamp)) }
    val reportNumber = remember(analysis.timestamp) {
        "MDP-${SimpleDateFormat("yyyy", Locale.getDefault()).format(Date(analysis.timestamp))}-${(analysis.timestamp % 1_000_000).toString().padStart(6, '0')}"
    }
    val pct = (analysis.confidence * 100).toInt()

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        containerColor = Color.White,
        modifier = Modifier.fillMaxWidth(),
        title = null,
        text = {
            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "MEDAI PRO DIAGNOSTICS",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = Color(0xFF1565C0)
                        )
                        Spacer(Modifier.height(12.dp))
                        ReportRow("Есеп нөмірі:", reportNumber)
                        ReportRow("Күні:", dateStr)
                        ReportRow("Науқас:", "Анонимді пациент")
                        ReportRow("Маман:", "Дерматолог")
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = Color(0xFFE0E0E0))
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "ДИАГНОЗ: ${analysis.predictedDisease.uppercase()}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color(0xFF1A1A2E)
                        )
                        Spacer(Modifier.height(8.dp))
                        ReportRow("Сенімділік деңгейі:", "$pct%")
                        if (analysis.severityLabel.isNotBlank()) ReportRow("Ауырлық:", analysis.severityLabel)
                        if (analysis.skinType.isNotBlank()) ReportRow("Тері түрі:", analysis.skinType)
                        if (analysis.age.isNotBlank()) ReportRow("Жас:", analysis.age)
                        if (analysis.gender.isNotBlank()) ReportRow("Жынысы:", analysis.gender)
                        if (analysis.description.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            HorizontalDivider(color = Color(0xFFE0E0E0))
                            Spacer(Modifier.height(10.dp))
                            Text("СИПАТТАМА:", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF1A1A2E))
                            Spacer(Modifier.height(6.dp))
                            Text(analysis.description, fontSize = 13.sp, color = Color(0xFF424242), lineHeight = 18.sp)
                        }
                        Spacer(Modifier.height(12.dp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1))
                        ) {
                            Text(
                                "Бұл анализ ақпараттық сипатта және дәрігер кеңесін алмастырмайды.",
                                modifier = Modifier.padding(10.dp),
                                fontSize = 11.sp,
                                color = Color(0xFFE65100)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00ACC1)),
                shape = RoundedCornerShape(10.dp)
            ) { Text("Жабу") }
        }
    )
}

@Composable
private fun ReportRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Text(label, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF1A1A2E), modifier = Modifier.width(140.dp))
        Text(value, fontSize = 12.sp, color = Color(0xFF424242), modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ProfileToggleItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    color: Color
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 3.dp),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(color.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
