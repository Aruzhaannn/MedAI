package com.medai.assist.ui.doctors

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.*
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.navigation.NavHostController
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.medai.assist.R
import com.medai.assist.data.firebase.FirebaseService
import com.medai.assist.navigation.Screen
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.*

data class DoctorStats(
    val totalPatients: Int = 0,
    val pendingReviews: Int = 0,
    val todayAppointments: Int = 0,
    val urgentCases: Int = 0
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DoctorDashboardScreen(
    navController: NavHostController,
    firebaseService: FirebaseService,
    doctorId: String
) {
    val auth = FirebaseAuth.getInstance()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableIntStateOf(0) }
    var appointments by remember { mutableStateOf<List<FirebaseService.Appointment>>(emptyList()) }
    var analyses by remember { mutableStateOf<List<FirebaseService.PatientAnalysis>>(emptyList()) }
    var stats by remember { mutableStateOf(DoctorStats()) }
    var isLoading by remember { mutableStateOf(true) }
    var doctorName by remember { mutableStateOf("Врач") }
    var doctorSpecialization by remember { mutableStateOf("Специалист") }
    var patientProfiles by remember { mutableStateOf<Map<String, FirebaseService.UserProfile>>(emptyMap()) }

    LaunchedEffect(Unit) {
        try {
            val profile = firebaseService.getUserProfile(doctorId)
            doctorName = profile?.name ?: "Dr. Aidana Bolatova"
            doctorSpecialization = profile?.specialization ?: "Дерматолог"

            if (profile == null) {
                val email = auth.currentUser?.email ?: ""
                firebaseService.saveUserProfile(
                    FirebaseService.UserProfile(doctorId, "Dr. Aidana Bolatova", email, "Doctor", "Дерматолог", "", "City Medical Center")
                )
            }

            val loaded = firebaseService.getDoctorAppointments(doctorId, doctorName)
            appointments = loaded

            val uniquePatientIds = loaded.map { it.patientId }.distinct()
            patientProfiles = uniquePatientIds.mapNotNull { pid ->
                firebaseService.getUserProfile(pid)?.let { pid to it }
            }.toMap()

            val upcomingCount = loaded.filter { it.status == "Upcoming" }.map { it.patientId }.distinct().size
            if (upcomingCount > 0) {
                val suffix = when {
                    upcomingCount % 10 == 1 && upcomingCount % 100 != 11 -> "клиент"
                    upcomingCount % 10 in 2..4 && upcomingCount % 100 !in 12..14 -> "клиента"
                    else -> "клиентов"
                }
                snackbarHostState.showSnackbar(
                    message = "Записались $upcomingCount $suffix",
                    duration = SnackbarDuration.Short
                )
            }

            analyses = firebaseService.getDoctorPatientAnalyses(doctorId)
            val today = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date())
            stats = DoctorStats(
                totalPatients = appointments.map { it.patientId }.distinct().size,
                pendingReviews = analyses.count { it.status == "pending" },
                todayAppointments = appointments.count { it.date == today },
                urgentCases = analyses.count { it.status == "urgent" }
            )
        } catch (e: Exception) {
            Toast.makeText(context, "Ошибка загрузки: ${e.message}", Toast.LENGTH_LONG).show()
        }
        isLoading = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Кабинет врача", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color.White)
                        Text("$doctorName • $doctorSpecialization", fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF1565C0)),
                actions = {
                    BadgedBox(badge = {
                        if (stats.urgentCases > 0) {
                            Badge(containerColor = Color(0xFFD32F2F)) {
                                Text("${stats.urgentCases}", color = Color.White, fontSize = 10.sp)
                            }
                        }
                    }) {
                        IconButton(onClick = {}) {
                            Icon(Icons.Default.Notifications, contentDescription = null, tint = Color.White)
                        }
                    }
                    IconButton(onClick = {
                        auth.signOut()
                        navController.navigate(Screen.Login.route) { popUpTo(0) }
                    }) {
                        Icon(Icons.Default.Logout, contentDescription = "Выход", tint = Color.White)
                    }
                }
            )
        },
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    modifier = androidx.compose.ui.Modifier.padding(12.dp),
                    containerColor = Color(0xFF1565C0),
                    contentColor = Color.White,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
                ) {
                    Row(
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Notifications, contentDescription = null, tint = Color.White, modifier = androidx.compose.ui.Modifier.size(18.dp))
                        Text(data.visuals.message, color = Color.White)
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White, tonalElevation = 8.dp) {
                val tabs = listOf(
                    Triple("Главная", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
                    Triple("Пациенты", Icons.Filled.People, Icons.Outlined.People),
                    Triple("Анализы", Icons.Filled.ContentPaste, Icons.Outlined.ContentPaste),
                    Triple("Профиль", Icons.Filled.Person, Icons.Outlined.Person)
                )
                tabs.forEachIndexed { index, (label, filled, outlined) ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(if (selectedTab == index) filled else outlined, contentDescription = label) },
                        label = { Text(label, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFF1565C0),
                            selectedTextColor = Color(0xFF1565C0),
                            indicatorColor = Color(0xFFE3F2FD)
                        )
                    )
                }
            }
        }
    ) { padding ->
        if (isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF1565C0))
            }
        } else {
            when (selectedTab) {
                0 -> HomeTab(padding, stats, appointments, analyses,
                    onSeeAllAppointments = { selectedTab = 1 },
                    onSeeAllAnalyses = { selectedTab = 2 })
                1 -> PatientsTab(padding, appointments, patientProfiles)
                2 -> AnalysesTab(padding, analyses, onStatusChange = { id, status ->
                    analyses = analyses.map { if (it.id == id) it.copy(status = status) else it }
                    stats = stats.copy(
                        pendingReviews = analyses.count { it.status == "pending" },
                        urgentCases = analyses.count { it.status == "urgent" }
                    )
                })
                3 -> ProfileTab(
                    padding = padding,
                    doctorName = doctorName,
                    specialization = doctorSpecialization,
                    email = auth.currentUser?.email ?: "",
                    navController = navController,
                    auth = auth,
                    doctorId = doctorId,
                    firebaseService = firebaseService,
                    onProfileUpdated = { name, spec ->
                        doctorName = name
                        doctorSpecialization = spec
                    }
                )
            }
        }
    }
}

// ── Tab 0 ─────────────────────────────────────────────────────────────────────
@Composable
fun HomeTab(
    padding: PaddingValues,
    stats: DoctorStats,
    appointments: List<FirebaseService.Appointment>,
    analyses: List<FirebaseService.PatientAnalysis>,
    onSeeAllAppointments: () -> Unit,
    onSeeAllAnalyses: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding).background(Color(0xFFF5F7FA)),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { Text("Обзор", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFF1A237E)) }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(Modifier.weight(1f), "${stats.totalPatients}", "Пациентов",
                    Icons.Default.People, Color(0xFFE3F2FD), Color(0xFF1565C0))
                StatCard(Modifier.weight(1f), "${stats.todayAppointments}", "Сегодня",
                    Icons.Default.CalendarMonth, Color(0xFFE8F5E9), Color(0xFF2E7D32))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(Modifier.weight(1f), "${stats.pendingReviews}", "На проверке",
                    Icons.Default.Pending, Color(0xFFFFF3E0), Color(0xFFE65100))
                StatCard(Modifier.weight(1f), "${stats.urgentCases}", "Срочных",
                    Icons.Default.Warning, Color(0xFFFFEBEE), Color(0xFFD32F2F))
            }
        }
        item { SectionRow("Ближайшие записи", onSeeAllAppointments) }
        if (appointments.isEmpty()) {
            item { EmptyCard(Icons.Default.CalendarMonth, "Нет предстоящих записей") }
        } else {
            items(appointments.take(3)) { AppointmentItem(it) }
        }
        item { SectionRow("Анализы на проверку", onSeeAllAnalyses) }
        val pending = analyses.filter { it.status == "pending" || it.status == "urgent" }
        if (pending.isEmpty()) {
            item { EmptyCard(Icons.Default.CheckCircle, "Все анализы проверены ✓") }
        } else {
            items(pending.take(3)) { AnalysisItem(it, showActions = false, onStatusChange = { _, _ -> }) }
        }
    }
}

// ── Tab 1 ─────────────────────────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PatientsTab(padding: PaddingValues, appointments: List<FirebaseService.Appointment>, patientProfiles: Map<String, FirebaseService.UserProfile> = emptyMap()) {
    var searchQuery by remember { mutableStateOf("") }
    val patients = appointments.groupBy { it.patientId }
        .map { (patientId, appts) ->
            val profile = patientProfiles[patientId]
            val name = profile?.name?.takeIf { it.isNotBlank() } ?: appts.first().patientName
            val email = profile?.email ?: appts.first().patientEmail
            Triple(patientId, Pair(name, email), appts)
        }
        .filter { searchQuery.isEmpty() || it.second.first.contains(searchQuery, ignoreCase = true) || it.second.second.contains(searchQuery, ignoreCase = true) }

    Column(Modifier.fillMaxSize().padding(padding).background(Color(0xFFF5F7FA))) {
        OutlinedTextField(
            value = searchQuery, onValueChange = { searchQuery = it },
            placeholder = { Text("Поиск пациента...") },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = Color(0xFF1565C0)) },
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            shape = RoundedCornerShape(14.dp), singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color(0xFF1565C0),
                focusedContainerColor = Color.White, unfocusedContainerColor = Color.White
            )
        )
        if (patients.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.People, null, Modifier.size(64.dp), tint = Color.Gray.copy(alpha = 0.4f))
                    Spacer(Modifier.height(16.dp))
                    Text(if (searchQuery.isEmpty()) "Нет пациентов" else "Не найдено", color = Color.Gray)
                }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Text("${patients.size} пациент(ов)", color = Color.Gray, fontSize = 13.sp, modifier = Modifier.padding(bottom = 4.dp)) }
                items(patients) { (_, nameEmail, appts) ->
                    PatientItem(
                        name = nameEmail.first,
                        email = nameEmail.second,
                        appointmentCount = appts.size,
                        lastDate = appts.maxByOrNull { it.date }?.date ?: "",
                        status = appts.first().status,
                        appointments = appts
                    )
                }
            }
        }
    }
}

// ── Tab 2 ─────────────────────────────────────────────────────────────────────
@Composable
fun AnalysesTab(
    padding: PaddingValues,
    analyses: List<FirebaseService.PatientAnalysis>,
    onStatusChange: (String, String) -> Unit
) {
    var selectedFilter by remember { mutableStateOf("all") }
    val filtered = when (selectedFilter) {
        "pending" -> analyses.filter { it.status == "pending" }
        "urgent" -> analyses.filter { it.status == "urgent" }
        "reviewed" -> analyses.filter { it.status == "reviewed" }
        else -> analyses
    }

    Column(Modifier.fillMaxSize().padding(padding).background(Color(0xFFF5F7FA))) {
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val filters = listOf(
                "all" to "Все (${analyses.size})",
                "pending" to "Ожидают (${analyses.count { it.status == "pending" }})",
                "reviewed" to "Проверено (${analyses.count { it.status == "reviewed" }})"
            )
            items(filters) { (key, label) ->
                FilterChip(selected = selectedFilter == key, onClick = { selectedFilter = key },
                    label = { Text(label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFF1565C0), selectedLabelColor = Color.White))
            }
        }
        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.ContentPaste, null, Modifier.size(64.dp), tint = Color.Gray.copy(alpha = 0.4f))
                    Spacer(Modifier.height(16.dp))
                    Text("Анализов нет", color = Color.Gray)
                }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filtered, key = { it.id }) { AnalysisItem(it, showActions = true, onStatusChange) }
            }
        }
    }
}

// ── Tab 3 ─────────────────────────────────────────────────────────────────────
data class DaySchedule(val enabled: Boolean = false, val start: String = "09:00", val end: String = "18:00")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileTab(
    padding: PaddingValues,
    doctorName: String,
    specialization: String,
    email: String,
    navController: NavHostController,
    auth: FirebaseAuth,
    doctorId: String,
    firebaseService: FirebaseService,
    onProfileUpdated: (String, String) -> Unit = { _, _ -> }
) {
    var showEditProfile by remember { mutableStateOf(false) }
    var showSchedule by remember { mutableStateOf(false) }
    var showNotifications by remember { mutableStateOf(false) }
    var showSecurity by remember { mutableStateOf(false) }

    var currentName by remember(doctorName) { mutableStateOf(doctorName) }
    var currentSpec by remember(specialization) { mutableStateOf(specialization) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding).background(Color(0xFFF5F7FA)),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1565C0))) {
                Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val doctorPhotoRes = mapOf(
                        "Dr. Aidana Bolatova"   to R.drawable.d12,
                        "Dr. Olzhas Kairatov"   to R.drawable.d14,
                        "Dr. Dana Syrymbetova"  to R.drawable.d13,
                        "Dr. Bauyrzhan Muratov" to R.drawable.d16,
                        "Dr. Zarina Saparova"   to R.drawable.d15,
                        "Dr. Arman Serikov"     to R.drawable.d18,
                        "Dr. Gaukhar Amangeldy" to R.drawable.d19,
                        "Dr. Almas Isakov"      to R.drawable.d20
                    )
                    val photoRes = doctorPhotoRes[currentName]
                    Box(Modifier.size(80.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center) {
                        if (photoRes != null) {
                            Image(
                                painter = painterResource(id = photoRes),
                                contentDescription = currentName,
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                modifier = Modifier.size(80.dp).clip(CircleShape)
                            )
                        } else {
                            Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(48.dp))
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("$currentName", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Text(email, color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    Surface(shape = RoundedCornerShape(20.dp), color = Color.White.copy(alpha = 0.2f)) {
                        Text(currentSpec, color = Color.White, fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                    }
                }
            }
        }
        item {
            ProfileOption(Icons.Default.Edit, "Редактировать профиль", "Имя, специализация, больница") {
                showEditProfile = true
            }
        }
        item {
            ProfileOption(Icons.Default.Schedule, "Расписание", "Часы приёма и доступность") {
                showSchedule = true
            }
        }
        item {
            ProfileOption(Icons.Default.Notifications, "Уведомления", "Настройки оповещений") {
                showNotifications = true
            }
        }
        item {
            ProfileOption(Icons.Default.Security, "Безопасность", "Сменить пароль") {
                showSecurity = true
            }
        }
        item {
            Button(
                onClick = { auth.signOut(); navController.navigate(Screen.Login.route) { popUpTo(0) } },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
            ) {
                Icon(Icons.Default.Logout, null)
                Spacer(Modifier.width(8.dp))
                Text("Выйти из аккаунта", fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (showEditProfile) {
        EditProfileDialog(
            currentName = currentName,
            currentSpec = currentSpec,
            doctorId = doctorId,
            firebaseService = firebaseService,
            onDismiss = { showEditProfile = false },
            onSaved = { name, spec ->
                currentName = name
                currentSpec = spec
                onProfileUpdated(name, spec)
                showEditProfile = false
            }
        )
    }
    if (showSchedule) {
        ScheduleDialog(doctorId = doctorId, firebaseService = firebaseService, onDismiss = { showSchedule = false })
    }
    if (showNotifications) {
        NotificationsDialog(onDismiss = { showNotifications = false })
    }
    if (showSecurity) {
        SecurityDialog(auth = auth, onDismiss = { showSecurity = false })
    }
}

// ── Edit Profile Dialog ───────────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileDialog(
    currentName: String,
    currentSpec: String,
    doctorId: String,
    firebaseService: FirebaseService,
    onDismiss: () -> Unit,
    onSaved: (String, String) -> Unit
) {
    var name by remember { mutableStateOf(currentName) }
    var specialization by remember { mutableStateOf(currentSpec) }
    var hospital by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val specializations = listOf(
        "Дерматолог", "Терапевт", "Хирург", "Педиатр",
        "Невролог", "Кардиолог", "Офтальмолог", "Ортопед",
        "Эндокринолог", "Гастроэнтеролог", "Онколог"
    )

    LaunchedEffect(Unit) {
        try {
            val profile = firebaseService.getUserProfile(doctorId)
            hospital = profile?.hospital ?: ""
        } catch (_: Exception) {}
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Редактировать профиль", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("Полное имя") },
                    leadingIcon = { Icon(Icons.Default.Person, null, tint = Color(0xFF1565C0)) },
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), singleLine = true
                )
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                    OutlinedTextField(
                        value = specialization, onValueChange = {}, readOnly = true,
                        label = { Text("Специализация") },
                        leadingIcon = { Icon(Icons.Default.MedicalServices, null, tint = Color(0xFF1565C0)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(), shape = RoundedCornerShape(12.dp)
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        specializations.forEach { spec ->
                            DropdownMenuItem(text = { Text(spec) }, onClick = { specialization = spec; expanded = false })
                        }
                    }
                }
                OutlinedTextField(
                    value = hospital, onValueChange = { hospital = it },
                    label = { Text("Больница / Клиника") },
                    leadingIcon = { Icon(Icons.Default.LocalHospital, null, tint = Color(0xFF1565C0)) },
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    isLoading = true
                    scope.launch {
                        try {
                            firebaseService.updateDoctorProfile(doctorId, name.trim(), specialization, hospital.trim())
                            Toast.makeText(context, "Профиль обновлён", Toast.LENGTH_SHORT).show()
                            onSaved(name.trim(), specialization)
                        } catch (e: Exception) {
                            Toast.makeText(context, "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                        isLoading = false
                    }
                },
                enabled = name.isNotBlank() && !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0))
            ) {
                if (isLoading) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp))
                else Text("Сохранить")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
        shape = RoundedCornerShape(20.dp), containerColor = Color.White
    )
}

// ── Schedule Dialog ───────────────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleDialog(doctorId: String, firebaseService: FirebaseService, onDismiss: () -> Unit) {
    val times = listOf("07:00","08:00","09:00","10:00","11:00","12:00",
        "13:00","14:00","15:00","16:00","17:00","18:00","19:00","20:00")
    val dayNames = listOf("Понедельник","Вторник","Среда","Четверг","Пятница","Суббота","Воскресенье")
    val dayKeys  = listOf("mon","tue","wed","thu","fri","sat","sun")

    var schedule by remember {
        mutableStateOf(mapOf(
            "mon" to DaySchedule(true), "tue" to DaySchedule(true),
            "wed" to DaySchedule(true), "thu" to DaySchedule(true),
            "fri" to DaySchedule(true), "sat" to DaySchedule(false),
            "sun" to DaySchedule(false)
        ))
    }
    var isLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Расписание приёма", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                dayNames.forEachIndexed { i, dayName ->
                    val key = dayKeys[i]
                    val day = schedule[key] ?: DaySchedule()
                    Card(
                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (day.enabled) Color(0xFFE3F2FD) else Color(0xFFF5F5F5)
                        )
                    ) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Text(dayName, fontWeight = if (day.enabled) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (day.enabled) Color(0xFF1565C0) else Color.Gray, fontSize = 14.sp)
                                Switch(
                                    checked = day.enabled,
                                    onCheckedChange = { schedule = schedule + (key to day.copy(enabled = it)) },
                                    colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF1565C0))
                                )
                            }
                            if (day.enabled) {
                                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                                    TimeDropdown("С", day.start, times, Modifier.weight(1f)) {
                                        schedule = schedule + (key to day.copy(start = it))
                                    }
                                    TimeDropdown("До", day.end, times, Modifier.weight(1f)) {
                                        schedule = schedule + (key to day.copy(end = it))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    isLoading = true
                    scope.launch {
                        try {
                            val data = schedule.mapValues { (_, d) ->
                                mapOf("enabled" to d.enabled.toString(), "start" to d.start, "end" to d.end)
                            }
                            firebaseService.saveDoctorSchedule(doctorId, data)
                            Toast.makeText(context, "Расписание сохранено", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        } catch (e: Exception) {
                            Toast.makeText(context, "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                        isLoading = false
                    }
                },
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0))
            ) {
                if (isLoading) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp))
                else Text("Сохранить")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
        shape = RoundedCornerShape(20.dp), containerColor = Color.White
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDropdown(label: String, selected: String, times: List<String>, modifier: Modifier, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }, modifier = modifier) {
        OutlinedTextField(
            value = "$label  $selected", onValueChange = {}, readOnly = true,
            modifier = Modifier.fillMaxWidth().menuAnchor(),
            shape = RoundedCornerShape(8.dp),
            textStyle = LocalTextStyle.current.copy(fontSize = 12.sp),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
                focusedBorderColor = Color(0xFF1565C0)
            )
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            times.forEach { time ->
                DropdownMenuItem(text = { Text(time, fontSize = 13.sp) },
                    onClick = { onSelect(time); expanded = false })
            }
        }
    }
}

// ── Notifications Dialog ──────────────────────────────────────────────────────
@Composable
fun NotificationsDialog(onDismiss: () -> Unit) {
    var newAppointments by remember { mutableStateOf(true) }
    var patientMessages  by remember { mutableStateOf(true) }
    var urgentCases      by remember { mutableStateOf(true) }
    var dailySummary     by remember { mutableStateOf(false) }
    var systemUpdates    by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Уведомления", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column {
                NotifSwitch("Новые записи", "Пациент записался на приём", newAppointments) { newAppointments = it }
                HorizontalDivider(color = Color(0xFFF0F0F0))
                NotifSwitch("Сообщения пациентов", "Входящие сообщения", patientMessages) { patientMessages = it }
                HorizontalDivider(color = Color(0xFFF0F0F0))
                NotifSwitch("Срочные случаи", "Анализы со статусом «Срочно»", urgentCases) { urgentCases = it }
                HorizontalDivider(color = Color(0xFFF0F0F0))
                NotifSwitch("Сводка за день", "Ежедневный отчёт вечером", dailySummary) { dailySummary = it }
                HorizontalDivider(color = Color(0xFFF0F0F0))
                NotifSwitch("Системные", "Обновления приложения", systemUpdates) { systemUpdates = it }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0))) {
                Text("Готово")
            }
        },
        shape = RoundedCornerShape(20.dp), containerColor = Color.White
    )
}

@Composable
fun NotifSwitch(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Text(subtitle, fontSize = 12.sp, color = Color.Gray)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF1565C0)))
    }
}

// ── Security Dialog ───────────────────────────────────────────────────────────
@Composable
fun SecurityDialog(auth: FirebaseAuth, onDismiss: () -> Unit) {
    var currentPassword by remember { mutableStateOf("") }
    var newPassword     by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var currentVisible  by remember { mutableStateOf(false) }
    var newVisible      by remember { mutableStateOf(false) }
    var isLoading       by remember { mutableStateOf(false) }
    val scope   = rememberCoroutineScope()
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Сменить пароль", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = currentPassword, onValueChange = { currentPassword = it },
                    label = { Text("Текущий пароль") },
                    leadingIcon = { Icon(Icons.Default.Lock, null, tint = Color(0xFF1565C0)) },
                    trailingIcon = {
                        IconButton(onClick = { currentVisible = !currentVisible }) {
                            Icon(if (currentVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility, null, tint = Color.Gray)
                        }
                    },
                    visualTransformation = if (currentVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), singleLine = true
                )
                OutlinedTextField(
                    value = newPassword, onValueChange = { newPassword = it },
                    label = { Text("Новый пароль") },
                    leadingIcon = { Icon(Icons.Default.LockOpen, null, tint = Color(0xFF1565C0)) },
                    trailingIcon = {
                        IconButton(onClick = { newVisible = !newVisible }) {
                            Icon(if (newVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility, null, tint = Color.Gray)
                        }
                    },
                    visualTransformation = if (newVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), singleLine = true
                )
                OutlinedTextField(
                    value = confirmPassword, onValueChange = { confirmPassword = it },
                    label = { Text("Подтвердите пароль") },
                    leadingIcon = { Icon(Icons.Default.Lock, null, tint = Color(0xFF1565C0)) },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), singleLine = true,
                    isError = confirmPassword.isNotBlank() && confirmPassword != newPassword,
                    supportingText = {
                        if (confirmPassword.isNotBlank() && confirmPassword != newPassword)
                            Text("Пароли не совпадают", color = MaterialTheme.colorScheme.error)
                    }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    isLoading = true
                    scope.launch {
                        try {
                            val user = auth.currentUser ?: throw Exception("Не авторизован")
                            val credential = EmailAuthProvider.getCredential(user.email ?: "", currentPassword)
                            user.reauthenticate(credential).await()
                            user.updatePassword(newPassword).await()
                            Toast.makeText(context, "Пароль успешно изменён!", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        } catch (e: Exception) {
                            val msg = when {
                                e.message?.contains("wrong-password", true) == true ||
                                e.message?.contains("INVALID_LOGIN_CREDENTIALS", true) == true -> "Неверный текущий пароль"
                                e.message?.contains("weak-password", true) == true -> "Новый пароль слишком простой (мин. 6 символов)"
                                else -> "Ошибка: ${e.message}"
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                        isLoading = false
                    }
                },
                enabled = currentPassword.isNotBlank() && newPassword.isNotBlank()
                        && newPassword == confirmPassword && !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0))
            ) {
                if (isLoading) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp))
                else Text("Изменить")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
        shape = RoundedCornerShape(20.dp), containerColor = Color.White
    )
}

// ── Components ────────────────────────────────────────────────────────────────

@Composable
fun StatCard(modifier: Modifier = Modifier, value: String, label: String,
             icon: androidx.compose.ui.graphics.vector.ImageVector, iconBg: Color, iconTint: Color) {
    Card(modifier, shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp)) {
        Column(Modifier.padding(16.dp)) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(iconBg), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(value, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, color = iconTint)
            Text(label, fontSize = 12.sp, color = Color.Gray)
        }
    }
}

@Composable
fun AppointmentItem(appointment: FirebaseService.Appointment) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(1.dp)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            val displayName = appointment.patientName.ifBlank { "Пациент" }
            val initials = displayName.split(" ").mapNotNull { it.firstOrNull()?.toString() }.take(2).joinToString("")
            Box(Modifier.size(48.dp).clip(CircleShape).background(Color(0xFFE3F2FD)), contentAlignment = Alignment.Center) {
                Text(initials.ifEmpty { "П" }, color = Color(0xFF1565C0), fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(displayName, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CalendarMonth, null, Modifier.size(13.dp), tint = Color.Gray)
                    Spacer(Modifier.width(4.dp))
                    Text("${appointment.date}  •  ${appointment.time}", fontSize = 12.sp, color = Color.Gray)
                }
            }
            StatusBadge(appointment.status)
        }
    }
}

@Composable
fun AnalysisItem(
    analysis: FirebaseService.PatientAnalysis,
    showActions: Boolean,
    onStatusChange: (String, String) -> Unit
) {
    var showReport by remember { mutableStateOf(false) }

    val typeLabel = if (analysis.analysisType == "symptom") "Анализ симптомов" else "Анализ кожи"
    val typeColor = if (analysis.analysisType == "symptom") Color(0xFF7B1FA2) else Color(0xFF00ACC1)

    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(1.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(
                    when (analysis.status) {
                        "urgent" -> Color(0xFFD32F2F)
                        "pending" -> Color(0xFFE65100)
                        else -> Color(0xFF2E7D32)
                    }
                ))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(analysis.patientName.ifEmpty { "Пациент" }, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text(analysis.diagnosis.ifEmpty { typeLabel }, fontSize = 13.sp, color = Color(0xFF1565C0), fontWeight = FontWeight.Medium)
                    Surface(shape = RoundedCornerShape(6.dp), color = typeColor.copy(alpha = 0.1f),
                        modifier = Modifier.padding(top = 2.dp)) {
                        Text(typeLabel, fontSize = 10.sp, color = typeColor, fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
                if (analysis.confidence > 0) {
                    Surface(shape = RoundedCornerShape(20.dp), color = Color(0xFFE3F2FD)) {
                        Text("${(analysis.confidence * 100).toInt()}%", fontSize = 12.sp, color = Color(0xFF1565C0),
                            fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = Color(0xFFEEEEEE))
            Spacer(Modifier.height(10.dp))

            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { showReport = true },
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0xFF1565C0)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF1565C0))
                ) {
                    Icon(Icons.Default.Description, null, Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Полный отчёт", fontSize = 12.sp)
                }
                if (showActions && analysis.status != "reviewed") {
                    Button(
                        onClick = { onStatusChange(analysis.id, "reviewed") },
                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0))
                    ) {
                        Icon(Icons.Default.CheckCircle, null, Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Проверено", fontSize = 12.sp)
                    }
                }
            }

            Text(formatTime(analysis.timestamp), fontSize = 11.sp,
                color = Color.Gray, modifier = Modifier.padding(top = 8.dp))
        }
    }

    if (showReport) {
        AnalysisReportDialog(analysis = analysis, onDismiss = { showReport = false })
    }
}

@Composable
private fun AnalysisReportDialog(
    analysis: FirebaseService.PatientAnalysis,
    onDismiss: () -> Unit
) {
    val sdf = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }
    val dateStr = remember(analysis.timestamp) { sdf.format(Date(analysis.timestamp)) }
    val reportNum = remember(analysis.timestamp) {
        "MDP-${SimpleDateFormat("yyyy", Locale.getDefault()).format(Date(analysis.timestamp))}-${(analysis.timestamp % 1_000_000).toString().padStart(6, '0')}"
    }

    data class DiagEntry(val ru: String, val pct: Int, val icd: String, val desc: String,
                         val specialist: String, val urgency: String, val recs: List<String>)

    val diagnoses = remember(analysis.diagnosisJson) {
        if (analysis.diagnosisJson.isBlank()) return@remember emptyList()
        try {
            val type = object : TypeToken<List<Map<String, Any>>>() {}.type
            val list: List<Map<String, Any>> = Gson().fromJson(analysis.diagnosisJson, type)
            list.map { m ->
                @Suppress("UNCHECKED_CAST")
                DiagEntry(
                    ru = m["ru"] as? String ?: "",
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

    val symptoms = remember(analysis.symptomsJson) {
        if (analysis.symptomsJson.isBlank()) return@remember emptyList()
        try {
            val type = object : TypeToken<List<Map<String, Any>>>() {}.type
            val list: List<Map<String, Any>> = Gson().fromJson(analysis.symptomsJson, type)
            list.mapNotNull { it["ru"] as? String }
        } catch (e: Exception) { emptyList() }
    }

    val top = diagnoses.firstOrNull()
    val typeLabel = if (analysis.analysisType == "symptom") "Анализ симптомов" else "Анализ кожи"
    val typeColor = if (analysis.analysisType == "symptom") Color(0xFF7B1FA2) else Color(0xFF00ACC1)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        containerColor = Color.White,
        modifier = Modifier.fillMaxWidth(),
        title = null,
        text = {
            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                item {
                    Column(Modifier.fillMaxWidth()) {
                        // Header
                        Text("MEDAI PRO DIAGNOSTICS", fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp, color = Color(0xFF1565C0))
                        Spacer(Modifier.height(4.dp))
                        Surface(shape = RoundedCornerShape(6.dp), color = typeColor.copy(alpha = 0.1f)) {
                            Text(typeLabel, fontSize = 11.sp, color = typeColor, fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                        }
                        Spacer(Modifier.height(10.dp))
                        DReportRow("Номер отчёта:", reportNum)
                        DReportRow("Дата:", dateStr)
                        DReportRow("Пациент:", analysis.patientName.ifEmpty { "Анонимный пациент" })
                        if (analysis.patientEmail.isNotBlank()) DReportRow("Email:", analysis.patientEmail)
                        val spec = top?.specialist?.takeIf { it.isNotBlank() }
                            ?: analysis.specialistName.takeIf { it.isNotBlank() }
                            ?: if (analysis.analysisType == "skin") "Дерматолог" else ""
                        if (spec.isNotBlank()) DReportRow("Специалист:", spec)
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = Color(0xFFE0E0E0))
                        Spacer(Modifier.height(10.dp))
                    }
                }

                // Diagnosis block
                item {
                    val diagName = top?.ru?.takeIf { it.isNotBlank() } ?: analysis.diagnosis
                    Column(Modifier.fillMaxWidth()) {
                        Text("ДИАГНОЗ: ${diagName.uppercase()}",
                            fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF1A1A2E))
                        if (top?.icd?.isNotBlank() == true) {
                            Text(top.icd, fontSize = 11.sp, color = Color(0xFF757575))
                        }
                        Spacer(Modifier.height(6.dp))
                        val pct = if ((top?.pct ?: 0) > 0) top!!.pct
                        else if (analysis.confidence > 0) (analysis.confidence * 100).toInt() else 0
                        if (pct > 0) DReportRow("Уверенность:", "$pct%")
                        val urgency = top?.urgency?.takeIf { it.isNotBlank() }
                        if (urgency != null) DReportRow("Срочность:", urgency)
                        if (analysis.severityLabel.isNotBlank()) DReportRow("Тяжесть:", analysis.severityLabel)
                        val desc = top?.desc?.takeIf { it.isNotBlank() } ?: analysis.description
                        if (desc.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(desc, fontSize = 12.sp, color = Color(0xFF424242), lineHeight = 18.sp)
                        }
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = Color(0xFFE0E0E0))
                        Spacer(Modifier.height(10.dp))
                    }
                }

                // Symptoms
                if (symptoms.isNotEmpty()) {
                    item {
                        Column(Modifier.fillMaxWidth()) {
                            Text("СИМПТОМЫ ПАЦИЕНТА:", fontWeight = FontWeight.Bold,
                                fontSize = 12.sp, color = Color(0xFF1A1A2E))
                            Spacer(Modifier.height(4.dp))
                            symptoms.forEach { s ->
                                Row(Modifier.padding(vertical = 1.dp)) {
                                    Text("• ", fontWeight = FontWeight.Bold,
                                        color = Color(0xFF7B1FA2), fontSize = 12.sp)
                                    Text(s, fontSize = 12.sp, color = Color(0xFF424242))
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = Color(0xFFE0E0E0))
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                }

                // Other diagnoses
                if (diagnoses.size > 1) {
                    item {
                        Column(Modifier.fillMaxWidth()) {
                            Text("ДРУГИЕ ВОЗМОЖНЫЕ ДИАГНОЗЫ:", fontWeight = FontWeight.Bold,
                                fontSize = 12.sp, color = Color(0xFF1A1A2E))
                            Spacer(Modifier.height(4.dp))
                            diagnoses.drop(1).forEach { d ->
                                Row(Modifier.padding(vertical = 1.dp)) {
                                    Text("• ", fontWeight = FontWeight.Bold,
                                        color = Color(0xFF1565C0), fontSize = 12.sp)
                                    Text("${d.ru} — ${d.pct}%", fontSize = 12.sp, color = Color(0xFF424242))
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = Color(0xFFE0E0E0))
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                }

                // Recommendations
                val recs = top?.recs?.takeIf { it.isNotEmpty() }
                    ?: analysis.recommendation.takeIf { it.isNotBlank() }?.let { listOf(it) }
                    ?: emptyList()
                if (recs.isNotEmpty()) {
                    item {
                        Column(Modifier.fillMaxWidth()) {
                            Text("РЕКОМЕНДАЦИИ:", fontWeight = FontWeight.Bold,
                                fontSize = 12.sp, color = Color(0xFF1A1A2E))
                            Spacer(Modifier.height(4.dp))
                            recs.forEach { r ->
                                Row(Modifier.padding(vertical = 1.dp)) {
                                    Text("• ", fontWeight = FontWeight.Bold,
                                        color = Color(0xFF2E7D32), fontSize = 12.sp)
                                    Text(r, fontSize = 12.sp, color = Color(0xFF424242))
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                }

                item {
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1))) {
                        Text("Данный анализ носит информационный характер и не заменяет " +
                                "консультацию врача.",
                            modifier = Modifier.padding(10.dp),
                            fontSize = 11.sp, color = Color(0xFFE65100))
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0)),
                shape = RoundedCornerShape(10.dp)) { Text("Закрыть") }
        }
    )
}

@Composable
private fun DReportRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, fontWeight = FontWeight.Bold, fontSize = 12.sp,
            color = Color(0xFF1A1A2E), modifier = Modifier.width(130.dp))
        Text(value, fontSize = 12.sp, color = Color(0xFF424242), modifier = Modifier.weight(1f))
    }
}

@Composable
fun PatientItem(
    name: String,
    email: String = "",
    appointmentCount: Int,
    lastDate: String,
    status: String,
    appointments: List<FirebaseService.Appointment> = emptyList()
) {
    val displayName = name.ifBlank { email.substringBefore("@").replaceFirstChar { it.uppercase() } }
    val initial = displayName.firstOrNull()?.toString()?.uppercase() ?: "П"
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(48.dp).clip(CircleShape).background(
                        Brush.radialGradient(listOf(Color(0xFF42A5F5), Color(0xFF1565C0)))
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(initial, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(displayName, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    if (email.isNotBlank()) {
                        Text(email, fontSize = 11.sp, color = Color(0xFF1565C0))
                    }
                    Text("$appointmentCount записей  •  Последняя: $lastDate", fontSize = 12.sp, color = Color.Gray)
                }
                Icon(
                    if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = Color(0xFF1565C0)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
                    HorizontalDivider(color = Color(0xFFEEEEEE))
                    Spacer(Modifier.height(10.dp))
                    Text("Записи", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color(0xFF1A237E))
                    Spacer(Modifier.height(8.dp))
                    appointments.sortedByDescending { it.date }.forEach { appt ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.CalendarMonth, null, Modifier.size(16.dp), tint = Color(0xFF1565C0))
                            Spacer(Modifier.width(6.dp))
                            Column(Modifier.weight(1f)) {
                                Text("${appt.date}  •  ${appt.time}", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                if (appt.callType.isNotBlank()) {
                                    Text(appt.callType, fontSize = 11.sp, color = Color.Gray)
                                }
                            }
                            StatusBadge(appt.status)
                        }
                        if (appt != appointments.sortedByDescending { it.date }.last()) {
                            HorizontalDivider(color = Color(0xFFF5F5F5))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileOption(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit = {}
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFE3F2FD)),
                contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color(0xFF1565C0))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(subtitle, fontSize = 12.sp, color = Color.Gray)
            }
            Icon(Icons.Default.ChevronRight, null, tint = Color.Gray)
        }
    }
}

@Composable
fun SectionRow(title: String, onSeeAll: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF1A237E))
        TextButton(onClick = onSeeAll) { Text("Все", color = Color(0xFF1565C0)) }
    }
}

@Composable
fun EmptyCard(icon: androidx.compose.ui.graphics.vector.ImageVector, message: String) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(24.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, Modifier.size(40.dp), tint = Color.Gray.copy(alpha = 0.4f))
            Spacer(Modifier.height(8.dp))
            Text(message, color = Color.Gray, fontSize = 14.sp)
        }
    }
}

@Composable
fun InfoBlock(title: String, content: String) {
    Column {
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color(0xFF1A237E))
        Spacer(Modifier.height(4.dp))
        Text(content, fontSize = 13.sp, color = Color(0xFF546E7A), lineHeight = 20.sp)
    }
}

@Composable
fun StatusBadge(status: String) {
    val (bg, text, label) = when (status) {
        "Upcoming" -> Triple(Color(0xFFE3F2FD), Color(0xFF1565C0), "Предстоит")
        "Completed" -> Triple(Color(0xFFE8F5E9), Color(0xFF2E7D32), "Завершён")
        "Cancelled" -> Triple(Color(0xFFFFEBEE), Color(0xFFC62828), "Отменено")
        else -> Triple(Color(0xFFFFF3E0), Color(0xFFE65100), status)
    }
    Surface(shape = RoundedCornerShape(20.dp), color = bg) {
        Text(label, fontSize = 11.sp, color = text, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
    }
}

@Composable
fun AnalysisStatusBadge(status: String) {
    val (bg, text, label) = when (status) {
        "urgent" -> Triple(Color(0xFFFFEBEE), Color(0xFFD32F2F), "Срочно")
        "pending" -> Triple(Color(0xFFFFF3E0), Color(0xFFE65100), "Ожидает")
        else -> Triple(Color(0xFFE8F5E9), Color(0xFF2E7D32), "Проверено")
    }
    Surface(shape = RoundedCornerShape(20.dp), color = bg) {
        Text(label, fontSize = 11.sp, color = text, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
    }
}

fun formatTime(timestamp: Long): String {
    if (timestamp == 0L) return ""
    return try { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(timestamp)) } catch (e: Exception) { "" }
}

fun getMockAppointments() = listOf(
    FirebaseService.Appointment(id = "1", doctorId = "doc1", patientId = "p1", patientName = "Айгерим Сейткали",
        date = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date()), time = "10:00", status = "Upcoming"),
    FirebaseService.Appointment(id = "2", doctorId = "doc1", patientId = "p2", patientName = "Нурлан Бектемиров",
        date = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date()), time = "11:30", status = "Upcoming"),
    FirebaseService.Appointment(id = "3", doctorId = "doc1", patientId = "p3", patientName = "Дана Ахметова",
        date = "20.04.2026", time = "14:00", status = "Completed")
)

fun getMockAnalyses() = listOf(
    FirebaseService.PatientAnalysis(id = "a1", patientId = "p1", patientName = "Айгерим Сейткали",
        diagnosis = "Acne", confidence = 0.87f,
        description = "Акне вульгарис — закупорка сальных желез кожи.",
        recommendation = "Рекомендуется бензоил пероксид 2.5%, консультация дерматолога.",
        status = "pending", timestamp = System.currentTimeMillis() - 3600000),
    FirebaseService.PatientAnalysis(id = "a2", patientId = "p2", patientName = "Нурлан Бектемиров",
        diagnosis = "Покраснение кожи", confidence = 0.72f,
        description = "Возможная розацея или аллергическая реакция.",
        recommendation = "Избегать горячей воды, использовать гипоаллергенные средства.",
        status = "urgent", timestamp = System.currentTimeMillis() - 7200000),
    FirebaseService.PatientAnalysis(id = "a3", patientId = "p3", patientName = "Дана Ахметова",
        diagnosis = "Жирная кожа", confidence = 0.65f,
        description = "Расширенные поры, склонность к акне.",
        recommendation = "Матирующие средства, глиняные маски 1-2 раза в неделю.",
        status = "reviewed", timestamp = System.currentTimeMillis() - 86400000)
)
