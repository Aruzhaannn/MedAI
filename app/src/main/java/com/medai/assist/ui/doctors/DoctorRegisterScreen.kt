package com.medai.assist.ui.doctors

import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import androidx.navigation.NavHostController
import com.medai.assist.data.firebase.FirebaseService
import com.medai.assist.navigation.Screen
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DoctorRegisterScreen(
    navController: NavHostController,
    firebaseService: FirebaseService = FirebaseService()
) {
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var specialization by remember { mutableStateOf("") }
    var hospital by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val specializations = listOf(
        "Дерматолог", "Терапевт", "Хирург", "Педиатр",
        "Невролог", "Кардиолог", "Эндокринолог", "Онколог"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .verticalScroll(rememberScrollState())
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .background(Brush.verticalGradient(listOf(Color(0xFF1565C0), Color(0xFF42A5F5)))),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.MedicalServices, null, tint = Color.White, modifier = Modifier.size(40.dp))
                Spacer(Modifier.height(8.dp))
                Text("Регистрация врача", style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.Bold)
                Text("Создайте профессиональный аккаунт", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
            }
        }

        Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Личные данные", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color(0xFF1565C0))

            OutlinedTextField(value = fullName, onValueChange = { fullName = it },
                label = { Text("Полное имя (Ф.И.О.)") },
                leadingIcon = { Icon(Icons.Default.Person, null) },
                singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))

            OutlinedTextField(value = email, onValueChange = { email = it },
                label = { Text("Email") }, leadingIcon = { Icon(Icons.Default.Email, null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))

            OutlinedTextField(value = password, onValueChange = { password = it },
                label = { Text("Пароль") }, leadingIcon = { Icon(Icons.Default.Lock, null) },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff, null)
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))

            OutlinedTextField(value = confirmPassword, onValueChange = { confirmPassword = it },
                label = { Text("Подтвердите пароль") }, leadingIcon = { Icon(Icons.Default.Lock, null) },
                visualTransformation = PasswordVisualTransformation(), singleLine = true,
                isError = confirmPassword.isNotBlank() && confirmPassword != password,
                supportingText = { if (confirmPassword.isNotBlank() && confirmPassword != password) Text("Пароли не совпадают") },
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))

            Spacer(Modifier.height(4.dp))
            Text("Профессиональные данные", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color(0xFF1565C0))

            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                OutlinedTextField(
                    value = specialization, onValueChange = {}, readOnly = true,
                    label = { Text("Специализация") },
                    leadingIcon = { Icon(Icons.Default.MedicalServices, null) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(), shape = RoundedCornerShape(12.dp)
                )
                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    specializations.forEach { spec ->
                        DropdownMenuItem(text = { Text(spec) }, onClick = { specialization = spec; expanded = false })
                    }
                }
            }

            OutlinedTextField(value = hospital, onValueChange = { hospital = it },
                label = { Text("Больница / Клиника") }, leadingIcon = { Icon(Icons.Default.LocalHospital, null) },
                singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))

            Spacer(Modifier.height(8.dp))

            Button(
                onClick = {
                    isLoading = true
                    scope.launch {
                        try {
                            val uid = firebaseService.registerDoctor(
                                name = fullName.trim(), email = email.trim(),
                                password = password, specialization = specialization, hospital = hospital.trim()
                            )
                            isLoading = false
                            Toast.makeText(context, "Аккаунт врача создан!", Toast.LENGTH_SHORT).show()
                            navController.navigate(Screen.DoctorDashboard.createRoute(uid)) { popUpTo(0) { inclusive = true } }
                        } catch (e: Exception) {
                            isLoading = false
                            Toast.makeText(context, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0)),
                enabled = fullName.isNotBlank() && email.isNotBlank() && password.isNotBlank()
                        && password == confirmPassword && specialization.isNotBlank() && !isLoading
            ) {
                if (isLoading) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                } else {
                    Icon(Icons.Default.MedicalServices, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Зарегистрироваться как врач", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Text("Уже есть аккаунт?", color = Color(0xFF546E7A))
                Spacer(Modifier.width(4.dp))
                Text("Войти", color = Color(0xFF1565C0), fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { navController.popBackStack() })
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}
