package com.medai.assist.data.firebase

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseService @Inject constructor() {
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    data class DoctorModel(
        val uid: String = "",
        val name: String = "",
        val specialization: String = "",
        val hospital: String = "",
        val rating: Double = 0.0,
        val reviews: Int = 0,
        val experience: Int = 0,
        val patientsCount: Int = 0,
        val price: Int = 0,
        val photoUrl: String = "",
        val colorHex: String = "#1565C0"
    )

    data class Appointment(
        val id: String = "",
        val doctorId: String = "",
        val doctorName: String = "",
        val doctorSpecialization: String = "",
        val doctorHospital: String = "",
        val doctorPhotoUrl: String = "",
        val patientId: String = "",
        val patientName: String = "",
        val patientEmail: String = "",
        val date: String = "",
        val time: String = "",
        val callType: String = "Видеозвонок",
        val status: String = "Upcoming"
    )

    data class UserProfile(
        val uid: String = "",
        val name: String = "",
        val email: String = "",
        val role: String = "Patient",
        val specialization: String = "",
        val phone: String = "",
        val hospital: String = ""
    )

    data class PatientAnalysis(
        val id: String = "",
        val patientId: String = "",
        val patientName: String = "",
        val patientEmail: String = "",
        val doctorId: String = "",
        val diagnosis: String = "",
        val confidence: Float = 0f,
        val description: String = "",
        val recommendation: String = "",
        val imageUri: String = "",
        val timestamp: Long = 0L,
        val status: String = "pending",
        val analysisType: String = "skin",   // "symptom" or "skin"
        val symptomsJson: String = "",
        val diagnosisJson: String = "",
        val severityLabel: String = "",
        val specialistName: String = ""
    )

    suspend fun loginAndCheckRole(email: String, password: String): Pair<String, Boolean> {
        val result = auth.signInWithEmailAndPassword(email, password).await()
        val uid = result.user?.uid ?: throw Exception("Пользователь не найден")
        var profile = getUserProfile(uid)
        if (profile == null) {
            profile = UserProfile(uid, email.substringBefore("@"), email, "Patient")
            saveUserProfile(profile)
        }
        return Pair(uid, profile.role == "Doctor")
    }

    suspend fun loginOrCreateDoctor(
        email: String,
        password: String,
        defaultName: String = "",
        defaultSpecialization: String = "",
        defaultHospital: String = ""
    ): Pair<String, Boolean> {
        return try {
            val result = auth.signInWithEmailAndPassword(email, password).await()
            val uid = result.user?.uid ?: throw Exception("Пользователь не найден")
            var profile = getUserProfile(uid)
            if (profile == null) {
                profile = UserProfile(uid, defaultName.ifEmpty { email }, email, "Doctor",
                    defaultSpecialization, "", defaultHospital)
                saveUserProfile(profile)
            }
            Pair(uid, profile.role == "Doctor")
        } catch (e: Exception) {
            val msg = e.message ?: ""
            if (msg.contains("no user record", ignoreCase = true) ||
                msg.contains("user not found", ignoreCase = true) ||
                msg.contains("INVALID_LOGIN_CREDENTIALS", ignoreCase = true) ||
                msg.contains("INVALID_CREDENTIAL", ignoreCase = true) ||
                msg.contains("supplied auth credential", ignoreCase = true) ||
                msg.contains("There is no user", ignoreCase = true)
            ) {
                try {
                    val result = auth.createUserWithEmailAndPassword(email, password).await()
                    val uid = result.user?.uid ?: throw Exception("Ошибка создания аккаунта")
                    val name = defaultName.ifEmpty { email.substringBefore("@") }
                    val profile = UserProfile(uid, name, email, "Doctor",
                        defaultSpecialization, "", defaultHospital)
                    saveUserProfile(profile)
                    if (defaultSpecialization.isNotEmpty()) {
                        db.collection("doctors").document(uid).set(
                            DoctorModel(uid, name, defaultSpecialization, defaultHospital,
                                4.9, 1240, 12, 3400, 5000, "", "#1565C0")
                        ).await()
                    }
                    Pair(uid, true)
                } catch (createEx: Exception) {
                    val createMsg = createEx.message ?: ""
                    if (createMsg.contains("email address is already", ignoreCase = true) ||
                        createMsg.contains("EMAIL_EXISTS", ignoreCase = true)
                    ) {
                        throw Exception("Неверный пароль для этого аккаунта")
                    } else {
                        throw createEx
                    }
                }
            } else {
                throw e
            }
        }
    }

    suspend fun registerDoctor(
        name: String, email: String, password: String,
        specialization: String, hospital: String
    ): String {
        val result = auth.createUserWithEmailAndPassword(email, password).await()
        val uid = result.user?.uid ?: throw Exception("Ошибка регистрации")
        coroutineScope {
            val saveProfile = async {
                saveUserProfile(UserProfile(uid, name, email, "Doctor", specialization, "", hospital))
            }
            val saveDoctor = async {
                db.collection("doctors").document(uid).set(
                    DoctorModel(uid, name, specialization, hospital, 4.5, 0, 0, 0, 0, "", "#1565C0")
                ).await()
            }
            saveProfile.await()
            saveDoctor.await()
        }
        return uid
    }

    suspend fun bookAppointment(appointment: Appointment) {
        val docRef = db.collection("appointments").document()
        docRef.set(appointment.copy(id = docRef.id)).await()
    }

    suspend fun getUserAppointments(patientId: String): List<Appointment> {
        return try {
            db.collection("appointments").whereEqualTo("patientId", patientId)
                .get().await()
                .documents.map { doc ->
                    val appt = doc.toObject(Appointment::class.java) ?: Appointment()
                    if (appt.id.isBlank()) appt.copy(id = doc.id) else appt
                }
        } catch (e: Exception) { emptyList() }
    }

    suspend fun getDoctorAppointments(doctorId: String, doctorName: String = ""): List<Appointment> {
        return try {
            db.collection("appointments")
                .whereEqualTo("doctorId", doctorId)
                .get().await().documents
                .map { doc ->
                    val appt = doc.toObject(Appointment::class.java) ?: Appointment()
                    if (appt.id.isBlank()) appt.copy(id = doc.id) else appt
                }
        } catch (e: Exception) { emptyList() }
    }

    suspend fun saveUserProfile(profile: UserProfile) {
        db.collection("users").document(profile.uid).set(profile).await()
    }

    suspend fun getUserProfile(uid: String): UserProfile? {
        return try {
            db.collection("users").document(uid).get().await().toObject(UserProfile::class.java)
        } catch (e: Exception) { null }
    }

    suspend fun getDoctorPatientAnalyses(doctorId: String): List<PatientAnalysis> {
        return try {
            db.collection("patient_analyses").whereEqualTo("doctorId", doctorId).get().await().toObjects(PatientAnalysis::class.java)
        } catch (e: Exception) { emptyList() }
    }

    suspend fun savePatientAnalysis(analysis: PatientAnalysis) {
        val docRef = db.collection("patient_analyses").document()
        docRef.set(analysis.copy(id = docRef.id)).await()
    }

    suspend fun uploadAnalysisForDoctors(analysis: PatientAnalysis) {
        try {
            val appointments = getUserAppointments(analysis.patientId)
            val doctorIds = appointments
                .filter { it.status == "Upcoming" }
                .map { it.doctorId }
                .distinct()
            if (doctorIds.isEmpty()) {
                // No upcoming appointments — save without specific doctor
                val docRef = db.collection("patient_analyses").document()
                docRef.set(analysis.copy(id = docRef.id, doctorId = "")).await()
            } else {
                doctorIds.forEach { did ->
                    val docRef = db.collection("patient_analyses").document()
                    docRef.set(analysis.copy(id = docRef.id, doctorId = did)).await()
                }
            }
        } catch (e: Exception) { /* silent — local save already done */ }
    }

    suspend fun cancelAppointment(appointmentId: String) {
        db.collection("appointments").document(appointmentId)
            .update("status", "Cancelled").await()
    }

    suspend fun getAllAppointmentsCount(): Int {
        return try {
            db.collection("appointments").get().await().size()
        } catch (e: Exception) { -1 }
    }

    suspend fun cancelAppointmentByFields(patientId: String, doctorName: String, date: String, time: String) {
        val docs = db.collection("appointments")
            .whereEqualTo("patientId", patientId)
            .get().await()
        docs.documents
            .filter { doc ->
                (doc.getString("doctorName") == doctorName || doctorName.isBlank()) &&
                (doc.getString("date") == date || date.isBlank()) &&
                (doc.getString("time") == time || time.isBlank())
            }
            .forEach { it.reference.update("status", "Cancelled").await() }
    }

    suspend fun rescheduleAppointment(appointmentId: String, newDate: String, newTime: String) {
        db.collection("appointments").document(appointmentId)
            .update(mapOf("date" to newDate, "time" to newTime)).await()
    }

    suspend fun rescheduleAppointmentByFields(patientId: String, doctorName: String, date: String, time: String, newDate: String, newTime: String) {
        val docs = db.collection("appointments")
            .whereEqualTo("patientId", patientId)
            .get().await()
        docs.documents
            .filter { doc ->
                (doc.getString("doctorName") == doctorName || doctorName.isBlank()) &&
                (doc.getString("date") == date || date.isBlank()) &&
                (doc.getString("time") == time || time.isBlank())
            }
            .forEach { it.reference.update(mapOf("date" to newDate, "time" to newTime)).await() }
    }

    suspend fun deleteCancelledAppointments(patientId: String) {
        val docs = db.collection("appointments")
            .whereEqualTo("patientId", patientId)
            .whereEqualTo("status", "Cancelled")
            .get().await()
        docs.documents.forEach { it.reference.delete().await() }
    }

    suspend fun updatePatientProfile(uid: String, name: String, phone: String) {
        db.collection("users").document(uid).update(mapOf("name" to name, "phone" to phone)).await()
    }

    suspend fun updateDoctorProfile(uid: String, name: String, specialization: String, hospital: String) {
        val updates = mapOf("name" to name, "specialization" to specialization, "hospital" to hospital)
        db.collection("users").document(uid).update(updates).await()
        try { db.collection("doctors").document(uid).update(updates).await() } catch (_: Exception) {}
    }

    suspend fun saveDoctorSchedule(uid: String, schedule: Map<String, Map<String, String>>) {
        db.collection("users").document(uid).update("schedule", schedule).await()
    }
}
