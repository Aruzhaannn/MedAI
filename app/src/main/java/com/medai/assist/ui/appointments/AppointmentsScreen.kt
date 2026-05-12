package com.medai.assist.ui.appointments

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth
import com.medai.assist.R
import com.medai.assist.data.firebase.FirebaseService
import com.medai.assist.ui.components.MedAIBottomNavBar
import kotlinx.coroutines.launch

private val DOCTOR_INFO_FALLBACK = mapOf(
    "Dr. Aidana Bolatova"   to Pair("Дерматолог",       "Городской медицинский центр"),
    "Dr. Olzhas Kairatov"   to Pair("Кардиолог",         "Кардиологическая больница"),
    "Dr. Dana Syrymbetova"  to Pair("Терапевт",          "Семейная клиника"),
    "Dr. Bauyrzhan Muratov" to Pair("Невролог",          "Институт мозга и позвоночника"),
    "Dr. Zarina Saparova"   to Pair("Ортопед",           "Центр спортивной медицины"),
    "Dr. Arman Serikov"     to Pair("Офтальмолог",       "Больница Vision Care"),
    "Dr. Gaukhar Amangeldy" to Pair("Гастроэнтеролог",  "Центр здоровья пищеварения"),
    "Dr. Almas Isakov"      to Pair("Терапевт",          "Районная клиника")
)

private val DOCTOR_PHOTO_FALLBACK = mapOf(
    "Dr. Aidana Bolatova"   to R.drawable.d12,
    "Dr. Olzhas Kairatov"   to R.drawable.d14,
    "Dr. Dana Syrymbetova"  to R.drawable.d13,
    "Dr. Bauyrzhan Muratov" to R.drawable.d16,
    "Dr. Zarina Saparova"   to R.drawable.d15,
    "Dr. Arman Serikov"     to R.drawable.d18,
    "Dr. Gaukhar Amangeldy" to R.drawable.d19,
    "Dr. Almas Isakov"      to R.drawable.d20
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppointmentsScreen(navController: NavHostController) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        stringResource(R.string.upcoming),
        stringResource(R.string.completed),
        stringResource(R.string.cancelled)
    )

    val firebaseService = remember { FirebaseService() }
    val currentUser = FirebaseAuth.getInstance().currentUser
    var appointments by remember { mutableStateOf<List<FirebaseService.Appointment>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var cancelTarget by remember { mutableStateOf<FirebaseService.Appointment?>(null) }
    var rescheduleTarget by remember { mutableStateOf<FirebaseService.Appointment?>(null) }
    var showClearCancelledDialog by remember { mutableStateOf(false) }

    // Перезагружаем при каждом входе на экран
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    LaunchedEffect(navBackStackEntry) {
        if (currentUser != null) {
            isLoading = true
            val loaded = firebaseService.getUserAppointments(currentUser.uid)
            appointments = loaded
            isLoading = false
        } else {
            isLoading = false
            Toast.makeText(context, "Пользователь не авторизован!", Toast.LENGTH_LONG).show()
        }
    }

    val filteredAppointments = appointments.filter {
        when (selectedTab) {
            0 -> it.status == "Upcoming"
            1 -> it.status == "Completed"
            else -> it.status == "Cancelled"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.appointments_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    if (selectedTab == 2 && filteredAppointments.isNotEmpty()) {
                        IconButton(onClick = { showClearCancelledDialog = true }) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "Очистить отменённые", tint = Color(0xFFC62828))
                        }
                    }
                    IconButton(onClick = { navController.navigate(com.medai.assist.navigation.Screen.Doctors.route) }) {
                        Icon(Icons.Default.Add, contentDescription = "Новая запись")
                    }
                }
            )
        },
        bottomBar = { MedAIBottomNavBar(navController) }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 16.dp,
                divider = {},
                indicator = { tabPositions ->
                    if (selectedTab < tabPositions.size) {
                        TabRowDefaults.SecondaryIndicator(
                            Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Text(title, fontSize = 13.sp,
                                fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal)
                        }
                    )
                }
            }

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (filteredAppointments.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.CalendarMonth, null,
                            modifier = Modifier.size(80.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Нет записей в категории \"${tabs[selectedTab].lowercase()}\"",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredAppointments, key = { it.id.ifEmpty { it.date + it.time + it.doctorName } }) { appt ->
                        AppointmentCard(
                            appointment = appt,
                            onCancel = { cancelTarget = appt },
                            onReschedule = { rescheduleTarget = appt }
                        )
                    }
                }
            }
        }
    }

    // Cancel confirmation dialog
    cancelTarget?.let { appt ->
        AlertDialog(
            onDismissRequest = { cancelTarget = null },
            icon = {
                Icon(Icons.Default.Cancel, null, tint = Color(0xFFC62828), modifier = Modifier.size(36.dp))
            },
            title = { Text("Отменить запись?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Запись к ${appt.doctorName}\n${appt.date} в ${appt.time} будет отменена.",
                    color = Color(0xFF424242)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val targetAppt = appt
                        cancelTarget = null
                        scope.launch {
                            try {
                                if (targetAppt.id.isNotBlank()) {
                                    firebaseService.cancelAppointment(targetAppt.id)
                                } else {
                                    firebaseService.cancelAppointmentByFields(
                                        patientId = targetAppt.patientId,
                                        doctorName = targetAppt.doctorName,
                                        date = targetAppt.date,
                                        time = targetAppt.time
                                    )
                                }
                                
                                // Обновляем локальный список для мгновенного отклика в UI
                                appointments = appointments.map {
                                    val isMatch = if (targetAppt.id.isNotBlank() && it.id.isNotBlank()) {
                                        it.id == targetAppt.id
                                    } else {
                                        it.doctorName == targetAppt.doctorName &&
                                                it.date == targetAppt.date &&
                                                it.time == targetAppt.time
                                    }
                                    if (isMatch) it.copy(status = "Cancelled") else it
                                }
                                
                                // Автоматически переключаем на вкладку "Отмененные"
                                selectedTab = 2
                                
                                Toast.makeText(context, "Запись отменена", Toast.LENGTH_SHORT).show()
                            } catch (e: Exception) {
                                Toast.makeText(context, "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))
                ) { Text("Да, отменить") }
            },
            dismissButton = {
                TextButton(onClick = { cancelTarget = null }) { Text("Нет") }
            },
            shape = RoundedCornerShape(20.dp), containerColor = Color.White
        )
    }

    // Clear cancelled dialog
    if (showClearCancelledDialog) {
        AlertDialog(
            onDismissRequest = { showClearCancelledDialog = false },
            icon = {
                Icon(Icons.Default.DeleteSweep, null, tint = Color(0xFFC62828), modifier = Modifier.size(36.dp))
            },
            title = { Text("Очистить историю?", fontWeight = FontWeight.Bold) },
            text = { Text("Все отменённые записи будут удалены. Это действие нельзя отменить.") },
            confirmButton = {
                Button(
                    onClick = {
                        showClearCancelledDialog = false
                        scope.launch {
                            try {
                                currentUser?.let { firebaseService.deleteCancelledAppointments(it.uid) }
                                appointments = appointments.filter { it.status != "Cancelled" }
                                Toast.makeText(context, "Отменённые записи удалены", Toast.LENGTH_SHORT).show()
                            } catch (e: Exception) {
                                Toast.makeText(context, "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))
                ) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { showClearCancelledDialog = false }) { Text("Отмена") }
            },
            shape = RoundedCornerShape(20.dp), containerColor = Color.White
        )
    }

    // Reschedule dialog
    rescheduleTarget?.let { appt ->
        RescheduleDialog(
            appointment = appt,
            onDismiss = { rescheduleTarget = null },
            onConfirm = { newDate, newTime ->
                val targetAppt = appt
                rescheduleTarget = null
                scope.launch {
                    try {
                        if (targetAppt.id.isNotBlank()) {
                            firebaseService.rescheduleAppointment(targetAppt.id, newDate, newTime)
                        } else {
                            firebaseService.rescheduleAppointmentByFields(
                                patientId = targetAppt.patientId,
                                doctorName = targetAppt.doctorName,
                                date = targetAppt.date,
                                time = targetAppt.time,
                                newDate = newDate,
                                newTime = newTime
                            )
                        }
                        
                        // Обновляем локальный список для мгновенного отклика
                        appointments = appointments.map {
                            val isMatch = if (targetAppt.id.isNotBlank() && it.id.isNotBlank()) {
                                it.id == targetAppt.id
                            } else {
                                it.doctorName == targetAppt.doctorName &&
                                        it.date == targetAppt.date &&
                                        it.time == targetAppt.time
                            }
                            if (isMatch) it.copy(date = newDate, time = newTime) else it
                        }

                        Toast.makeText(context, "Запись перенесена на $newDate в $newTime", Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        Toast.makeText(context, "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }
}

@Composable
private fun RescheduleDialog(
    appointment: FirebaseService.Appointment,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    val sdf      = remember { java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.getDefault()) }
    val dayFmt   = remember { java.text.SimpleDateFormat("EEE, d MMM", java.util.Locale("ru")) }
    val dates = remember {
        (1..7).map { offset ->
            val cal = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, offset) }
            Pair(sdf.format(cal.time), dayFmt.format(cal.time))
        }
    }
    var selectedDate      by remember { mutableStateOf(dates[0].first) }
    var selectedDateLabel by remember { mutableStateOf(dates[0].second) }
    var selectedTime      by remember { mutableStateOf("09:00") }
    val times = listOf("09:00", "10:00", "11:00", "12:00", "14:00", "15:30", "16:00", "17:00")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Перенести запись", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Current appointment info
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0))
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Info, null, tint = Color(0xFFE65100), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Текущая: ${appointment.date} в ${appointment.time}",
                            fontSize = 13.sp, color = Color(0xFFE65100))
                    }
                }

                Text("Новая дата", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color(0xFF1565C0))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(dates) { (dateStr, label) ->
                        val isSelected = selectedDate == dateStr
                        Surface(
                            onClick = { selectedDate = dateStr; selectedDateLabel = label },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) Color(0xFF1565C0) else Color(0xFFF0F4FF),
                            modifier = Modifier.height(44.dp)
                        ) {
                            Box(Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                Text(label, fontSize = 12.sp,
                                    color = if (isSelected) Color.White else Color(0xFF1565C0),
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                }

                Text("Новое время", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color(0xFF1565C0))
                times.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                        row.forEach { time ->
                            val isSelected = selectedTime == time
                            Surface(
                                onClick = { selectedTime = time },
                                modifier = Modifier.weight(1f).height(36.dp),
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) Color(0xFF1565C0) else Color(0xFFF5F5F5)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(time, fontSize = 13.sp,
                                        color = if (isSelected) Color.White else Color.Black)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedDate, selectedTime) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0))
            ) {
                Icon(Icons.Default.CalendarMonth, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Перенести")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
        shape = RoundedCornerShape(20.dp), containerColor = Color.White
    )
}

@Composable
private fun AppointmentCard(
    appointment: FirebaseService.Appointment,
    onCancel: () -> Unit,
    onReschedule: () -> Unit
) {
    val fallback       = DOCTOR_INFO_FALLBACK[appointment.doctorName]
    val specialization = appointment.doctorSpecialization.ifBlank { fallback?.first ?: "" }
    val hospital       = appointment.doctorHospital.ifBlank { fallback?.second ?: "" }
    val photoModel: Any? = appointment.doctorPhotoUrl.ifBlank { null }
        ?: DOCTOR_PHOTO_FALLBACK[appointment.doctorName]

    val statusLabel = when (appointment.status) {
        "Upcoming"  -> "Предстоящие"
        "Completed" -> "Завершённые"
        else        -> "Отменённые"
    }
    val statusColor = when (appointment.status) {
        "Upcoming"  -> Color(0xFF1565C0)
        "Completed" -> Color(0xFF2E7D32)
        else        -> Color(0xFFC62828)
    }
    val callIcon = if (appointment.callType.contains("Видео", ignoreCase = true))
        Icons.Default.Videocam else Icons.Default.Phone

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier.size(62.dp).clip(CircleShape).background(Color(0xFFE8EAF6)),
                    contentAlignment = Alignment.Center
                ) {
                    if (photoModel != null) {
                        AsyncImage(model = photoModel, contentDescription = null,
                            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Icon(Icons.Default.Person, null, tint = Color(0xFF5C6BC0), modifier = Modifier.size(32.dp))
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(appointment.doctorName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold, color = Color(0xFF1A1A2E))
                    if (specialization.isNotBlank())
                        Text(specialization, style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF1565C0), fontWeight = FontWeight.Medium)
                    if (hospital.isNotBlank())
                        Text(hospital, style = MaterialTheme.typography.bodySmall, color = Color(0xFF757575))
                }
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(20.dp))
                        .background(statusColor.copy(alpha = 0.12f))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(statusLabel, style = MaterialTheme.typography.labelSmall,
                        color = statusColor, fontWeight = FontWeight.SemiBold)
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFEEEEEE))

            Row(modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CalendarMonth, null, modifier = Modifier.size(15.dp), tint = Color(0xFF757575))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(appointment.date, style = MaterialTheme.typography.bodySmall, color = Color(0xFF424242))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Schedule, null, modifier = Modifier.size(15.dp), tint = Color(0xFF757575))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(appointment.time, style = MaterialTheme.typography.bodySmall, color = Color(0xFF424242))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(callIcon, null, modifier = Modifier.size(15.dp), tint = Color(0xFF757575))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(appointment.callType, style = MaterialTheme.typography.bodySmall, color = Color(0xFF424242))
                }
            }

            if (appointment.status == "Upcoming") {
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFC62828)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFC62828))
                    ) {
                        Text("Отменить", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = onReschedule,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0))
                    ) {
                        Text("Перенести", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
