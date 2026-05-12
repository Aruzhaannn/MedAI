@file:OptIn(ExperimentalMaterial3Api::class)

package com.medai.assist.ui.doctors

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavHostController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.medai.assist.R
import com.medai.assist.data.firebase.FirebaseService
import com.medai.assist.navigation.Screen
import com.medai.assist.ui.components.MedAIBottomNavBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private val DOCTOR_PHOTOS = mapOf(
    "1" to R.drawable.d12,
    "2" to R.drawable.d14,
    "3" to R.drawable.d13,
    "4" to R.drawable.d16,
    "5" to R.drawable.d15,
    "6" to R.drawable.d18,
    "7" to R.drawable.d19,
    "8" to R.drawable.d20
)

@Composable
fun DoctorsScreen(navController: NavHostController) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedSpecialty by remember { mutableStateOf("Все") }
    
    val firebaseService = remember { FirebaseService() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    
    val defaultDoctors = remember {
        listOf(
            FirebaseService.DoctorModel("1", "Dr. Aidana Bolatova", "Дерматолог", "City Medical Center", 4.9, 1240, 12, 3400, 5000, "", "#1565C0"),
            FirebaseService.DoctorModel("2", "Dr. Olzhas Kairatov", "Кардиолог", "Cardiology Hospital", 4.8, 987, 15, 5200, 7000, "", "#00BCD4"),
            FirebaseService.DoctorModel("3", "Dr. Dana Syrymbetova", "Терапевт", "Family Health Clinic", 4.7, 2105, 8, 7800, 4500, "", "#9C27B0"),
            FirebaseService.DoctorModel("4", "Dr. Bauyrzhan Muratov", "Невролог", "Brain & Spine Institute", 4.9, 756, 20, 2100, 8000, "", "#4CAF50"),
            FirebaseService.DoctorModel("5", "Dr. Zarina Saparova", "Ортопед", "Sports Medicine Center", 4.6, 1320, 10, 4500, 6000, "", "#E53935"),
            FirebaseService.DoctorModel("6", "Dr. Arman Serikov", "Офтальмолог", "Vision Care Hospital", 4.8, 890, 18, 3200, 5500, "", "#1976D2"),
            FirebaseService.DoctorModel("7", "Dr. Gaukhar Amangeldy", "Гастроэнтеролог", "Digestive Health Center", 4.7, 654, 11, 2800, 6500, "", "#00897B"),
            FirebaseService.DoctorModel("8", "Dr. Almas Isakov", "Терапевт", "Community Clinic", 4.5, 3200, 16, 9100, 4000, "", "#FB8C00")
        )
    }

    var doctorsList by remember { mutableStateOf(defaultDoctors) }
    var isSyncing by remember { mutableStateOf(false) }
    var showBookingDialog by remember { mutableStateOf<FirebaseService.DoctorModel?>(null) }

    LaunchedEffect(Unit) {
        isSyncing = true
        try {
            val db = FirebaseFirestore.getInstance()
            val snapshot = db.collection("doctors").get().await()
            val fetched = snapshot.toObjects(FirebaseService.DoctorModel::class.java)
            if (fetched.isNotEmpty()) {
                doctorsList = fetched
            } else {
                val batch = db.batch()
                defaultDoctors.forEach { doc ->
                    batch.set(db.collection("doctors").document(doc.uid), doc)
                }
                batch.commit().await()
            }
        } catch (e: Exception) { /* Fallback */ } finally { isSyncing = false }
    }

    val filteredDoctors = doctorsList.filter { doctor ->
        val matchesSpecialty = selectedSpecialty == "Все" || doctor.specialization == selectedSpecialty
        val matchesSearch = searchQuery.isBlank() || 
                           doctor.name.contains(searchQuery, ignoreCase = true) ||
                           doctor.specialization.contains(searchQuery, ignoreCase = true)
        matchesSpecialty && matchesSearch
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Поиск врачей", fontWeight = FontWeight.Bold, fontSize = 22.sp) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    if (isSyncing) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color(0xFF1565C0))
                    IconButton(onClick = { /* Filter */ }) {
                        Icon(Icons.Default.FilterList, contentDescription = "Фильтр")
                    }
                }
            )
        },
        bottomBar = { MedAIBottomNavBar(navController) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).background(Color(0xFFF8F9FE)),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(24.dp)),
                    placeholder = { Text("Поиск врачей, специальностей...", color = Color.Gray) },
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = Color(0xFF1565C0)) },
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    singleLine = true
                )
            }

            item {
                val specialties = listOf("Все", "Терапевт", "Дерматовенеролог", "Косметолог", "Эндокринолог", "Дерматолог")
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(specialties) { specialty ->
                        val isSelected = selectedSpecialty == specialty
                        Surface(
                            onClick = { selectedSpecialty = specialty },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) Color(0xFF1565C0) else Color.White,
                            border = if (isSelected) null else BorderStroke(1.dp, Color(0xFFE0E0E0)),
                            modifier = Modifier.height(40.dp)
                        ) {
                            Text(
                                text = specialty,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                color = if (isSelected) Color.White else Color.Black,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    "Найдено специалистов: ${filteredDoctors.size}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
            
            items(filteredDoctors) { doctor ->
                DoctorCard(
                    doctor = doctor,
                    onBook = { showBookingDialog = doctor },
                    onChat = {
                        val photoRes = DOCTOR_PHOTOS[doctor.uid]?.toString()
                        val route = Screen.MedicalChat.createRoute(doctor.name, photoRes)
                        navController.navigate(route)
                    }
                )
            }
        }
    }

    if (showBookingDialog != null) {
        BookingDialog(
            doctor = showBookingDialog!!,
            onDismiss = { showBookingDialog = null },
            onConfirm = { date, time ->
                scope.launch {
                    val user = FirebaseAuth.getInstance().currentUser
                    if (user != null) {
                        val profile = firebaseService.getUserProfile(user.uid)
                        firebaseService.bookAppointment(FirebaseService.Appointment(
                            doctorId = showBookingDialog!!.uid,
                            doctorName = showBookingDialog!!.name,
                            doctorSpecialization = showBookingDialog!!.specialization,
                            doctorHospital = showBookingDialog!!.hospital,
                            patientId = user.uid,
                            patientName = profile?.name ?: user.email?.substringBefore("@") ?: "Пациент",

                            patientEmail = user.email ?: "",
                            date = date,
                            time = time
                        ))
                    }
                }
            }
        )
    }
}

@Composable
fun DoctorCard(doctor: FirebaseService.DoctorModel, onBook: () -> Unit, onChat: () -> Unit) {
    val themeColor = Color(0xFF1565C0)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Box(modifier = Modifier.size(100.dp)) {
                    val photoRes = DOCTOR_PHOTOS[doctor.uid]
                    if (photoRes != null) {
                        Image(
                            painter = painterResource(photoRes),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp)),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp)).background(Color(0xFFF0F4FF)), Alignment.Center) {
                            Icon(Icons.Default.Person, null, Modifier.size(48.dp), tint = Color.LightGray)
                        }
                    }
                    Box(Modifier.size(12.dp).clip(CircleShape).background(Color.White).padding(2.dp).align(Alignment.TopEnd)) {
                        Box(Modifier.fillMaxSize().clip(CircleShape).background(Color(0xFF4CAF50)))
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(doctor.name, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = Color(0xFF1A1A2E))
                    Text(doctor.specialization, color = themeColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocationOn, null, tint = Color.Gray, modifier = Modifier.size(14.dp))
                        Text(doctor.hospital, color = Color.Gray, fontSize = 12.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        Icon(Icons.Default.Star, null, tint = Color(0xFFFFB300), modifier = Modifier.size(16.dp))
                        Text(" ${doctor.rating} ", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("(${doctor.reviews} отзывов)", color = Color.Gray, fontSize = 12.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFFF8F9FE)).padding(12.dp),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                StatItem("${doctor.patientsCount}+", "Пациентов", themeColor)
                StatItem("${doctor.experience} лет", "Стаж", themeColor)
                StatItem("${doctor.rating}", "Рейтинг", themeColor)
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onChat, Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Outlined.ChatBubbleOutline, null, modifier = Modifier.size(18.dp), tint = Color.Black)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Чат", color = Color.Black)

                }
                Button(onClick = onBook, Modifier.weight(1.5f).height(48.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = themeColor)) {
                    Icon(Icons.Default.CalendarMonth, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Записаться", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun StatItem(value: String, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = color)
        Text(label, fontSize = 11.sp, color = Color.Gray)
    }
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun BookingDialog(doctor: FirebaseService.DoctorModel, onDismiss: () -> Unit, onConfirm: (String, String) -> Unit) {
    val times = listOf("09:00", "10:00", "11:00", "12:00", "14:00", "15:30", "16:00", "17:00")

    val todayMillis = remember {
        java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = todayMillis,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= todayMillis
        }
    )
    var showDatePicker by remember { mutableStateOf(false) }
    var selectedTime by remember { mutableStateOf("09:00") }
    var isSuccess by remember { mutableStateOf(false) }
    var isBooking by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    val formattedDate = remember(datePickerState.selectedDateMillis) {
        datePickerState.selectedDateMillis?.let { millis ->
            val sdf = java.text.SimpleDateFormat("EEE, d MMMM", java.util.Locale("ru"))
            sdf.format(java.util.Date(millis))
        } ?: "Выберите дату"
    }

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("ОК") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Отмена") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    AlertDialog(
        onDismissRequest = if (!isBooking && !isSuccess) onDismiss else ({}),
        properties = DialogProperties(dismissOnBackPress = !isBooking, dismissOnClickOutside = !isBooking),
        text = {
            AnimatedContent(targetState = isSuccess, label = "booking_anim") { success ->
                if (success) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            Image(
                                painter = painterResource(id = R.drawable.doctor11),
                                contentDescription = null,
                                modifier = Modifier.size(160.dp),
                                contentScale = ContentScale.Fit
                            )
                            Box(
                                modifier = Modifier.size(40.dp).clip(CircleShape).background(Color.White).padding(2.dp)
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize().clip(CircleShape).background(Color(0xFF4CAF50)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(24.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Text("Успешно!", fontWeight = FontWeight.Bold, fontSize = 24.sp, color = Color(0xFF1B5E20))
                        Text("Ваша запись подтверждена", color = Color.Gray, fontSize = 14.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("$formattedDate в $selectedTime", fontWeight = FontWeight.Bold, color = Color(0xFF1565C0))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("Запись к ${doctor.name}", fontWeight = FontWeight.Bold, fontSize = 18.sp)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Выберите дату", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color(0xFF1565C0))
                            Surface(
                                onClick = { showDatePicker = true },
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFF0F4FF),
                                border = BorderStroke(1.5.dp, Color(0xFF1565C0)),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.CalendarMonth, null, tint = Color(0xFF1565C0), modifier = Modifier.size(20.dp))
                                    Text(formattedDate, fontWeight = FontWeight.SemiBold, color = Color(0xFF1565C0), fontSize = 15.sp)
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Выберите время", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color(0xFF1565C0))
                            times.chunked(4).forEach { row ->
                                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                                    row.forEach { time ->
                                        val isSelected = selectedTime == time
                                        Surface(
                                            onClick = { selectedTime = time },
                                            modifier = Modifier.weight(1f).height(40.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isSelected) Color(0xFF1565C0) else Color.White,
                                            contentColor = if (isSelected) Color.White else Color.Black,
                                            border = if (!isSelected) BorderStroke(1.dp, Color(0xFFE0E0E0)) else null
                                        ) { Box(contentAlignment = Alignment.Center) { Text(time, fontSize = 13.sp) } }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!isSuccess) {
                Button(
                    onClick = {
                        isBooking = true
                        scope.launch {
                            onConfirm(formattedDate, selectedTime)
                            delay(1200)
                            isBooking = false
                            isSuccess = true
                            delay(2500)
                            onDismiss()
                        }
                    },
                    enabled = !isBooking,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0))
                ) {
                    if (isBooking) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text("Записаться", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
            }
        },
        dismissButton = {
            if (!isSuccess && !isBooking) {
                TextButton(onClick = onDismiss) { Text("Отмена", color = Color(0xFF1565C0)) }
            }
        },
        shape = RoundedCornerShape(28.dp), containerColor = Color.White
    )
}
