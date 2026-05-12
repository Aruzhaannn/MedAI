@file:OptIn(ExperimentalMaterial3Api::class)

package com.medai.assist.ui.skin


import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Environment
import android.util.Base64
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.medai.assist.BuildConfig
import com.medai.assist.R
import com.medai.assist.data.model.*
import com.medai.assist.ml.AiApiService
import com.medai.assist.ml.LocalSkinAdvisor
import com.medai.assist.ml.SkinDiseaseClassifier
import com.medai.assist.navigation.Screen
import com.medai.assist.ui.components.MedAIBottomNavBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

// ── Roboflow model endpoints ──────────────────────────────────────────────────
private enum class ModelType { ACNE, SKIN_CONDITIONS }

// ── Shared HTTP client (one instance for the whole screen) ────────────────────
private val roboflowHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
}

// ── Color palette per class index ─────────────────────────────────────────────
private val detectionColors = listOf(
    Color(0xFFE53935), //  0 papules / acne
    Color(0xFF1565C0), //  1 pustules
    Color(0xFF43A047), //  2 blackheads
    Color(0xFFFB8C00), //  3 whiteheads
    Color(0xFF8E24AA), //  4 nodules
    Color(0xFF00ACC1), //  5 cysts
    Color(0xFF6D4C41), //  6 dark_spots
    Color(0xFFD81B60), //  7 redness
    Color(0xFF00897B), //  8 atrophic scars
    Color(0xFF546E7A), //  9 eyebags
    Color(0xFFF57F17), // 10 oily skin
    Color(0xFF558B2F), // 11 wrinkles
    Color(0xFF26C6DA), // 12 dry skin
    Color(0xFF7E57C2), // 13 pores
    Color(0xFFEC407A), // 14 hyperpigmentation
    Color(0xFF78909C), // 15 dullness
    Color(0xFFC0CA33)  // 16 other / unknown
)

private fun Severity.color() = when (this) {
    Severity.MILD     -> Color(0xFF43A047)
    Severity.MODERATE -> Color(0xFFFFB300)
    Severity.SEVERE   -> Color(0xFFE53935)
}

// ── Screen ────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkinDiseaseScreen(
    navController: NavHostController,
    viewModel: SkinViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val aiApiService = remember { AiApiService() }
    val classifier = remember { SkinDiseaseClassifier(context) }
    val scope = rememberCoroutineScope()
    val history by viewModel.history.collectAsState()

    DisposableEffect(Unit) { onDispose { classifier.close() } }

    // ── Personalization ───────────────────────────────────────────────────────
    var selectedSkinType by remember { mutableStateOf<SkinType?>(null) }
    var selectedGender    by remember { mutableStateOf<String?>(null) }
    var selectedAge       by remember { mutableStateOf("") }

    // ── Image ─────────────────────────────────────────────────────────────────
    var selectedImageUri  by remember { mutableStateOf<Uri?>(null) }
    var capturedImageUri  by remember { mutableStateOf<Uri?>(null) }

    // ── Analysis ──────────────────────────────────────────────────────────────
    var isAnalyzing       by remember { mutableStateOf(false) }
    var analyzeError      by remember { mutableStateOf<String?>(null) }
    var detectionResult   by remember { mutableStateOf<DetectionResult?>(null) }
    var usedLocalModel    by remember { mutableStateOf(false) }

    // ── AI structured analysis ────────────────────────────────────────────
    var aiAnalysis    by remember { mutableStateOf<AnalysisResult?>(null) }
    var isAiAnalyzing by remember { mutableStateOf(false) }
    var aiAnalysisError by remember { mutableStateOf<String?>(null) }

    // ── XAI (Explainable AI) ───────────────────────────────────────────
    var xaiResult         by remember { mutableStateOf<XaiResult?>(null) }
    var isXaiLoading      by remember { mutableStateOf(false) }
    var xaiError          by remember { mutableStateOf<String?>(null) }

    // ── Ask AI ────────────────────────────────────────────────────────────────
    var showAskAiSheet    by remember { mutableStateOf(false) }
    var aiQuestion        by remember { mutableStateOf("") }
    var aiMessages        by remember { mutableStateOf<List<Pair<String,String>>>(emptyList()) }
    var isLoadingAnswer   by remember { mutableStateOf(false) }

    // ── Questionnaire ─────────────────────────────────────────────────────────
    var showQuestionnaire    by remember { mutableStateOf(false) }
    var qSkincareRoutine     by remember { mutableStateOf("") }
    var qProblemDuration     by remember { mutableStateOf("") }
    var qSkinConditionNote   by remember { mutableStateOf("") }
    var qCosmeticsUsed       by remember { mutableStateOf("") }

    // ── Tabs ──────────────────────────────────────────────────────────────────
    var selectedTab by remember { mutableIntStateOf(0) }

    // ── Launchers ─────────────────────────────────────────────────────────────

    val imagePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            selectedImageUri = it
            detectionResult = null; aiMessages = emptyList()
            aiAnalysis = null; aiAnalysisError = null
            xaiResult = null; xaiError = null; usedLocalModel = false
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success) {
            selectedImageUri = capturedImageUri
            detectionResult = null; aiMessages = emptyList()
            aiAnalysis = null; aiAnalysisError = null
            xaiResult = null; xaiError = null; usedLocalModel = false
            Toast.makeText(context, context.getString(R.string.skin_capture_success), Toast.LENGTH_SHORT).show()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val uri = createTempImageUri(context); capturedImageUri = uri; cameraLauncher.launch(uri)
        } else {
            Toast.makeText(context, context.getString(R.string.skin_permission_required), Toast.LENGTH_SHORT).show()
        }
    }

    fun handleCamera() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            val uri = createTempImageUri(context); capturedImageUri = uri; cameraLauncher.launch(uri)
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun buildContext(): String = buildString {
        detectionResult?.let { r ->
            append("Обнаружено: ${r.detections.map { it.diseaseInfo.name }.distinct().joinToString(", ")}. ")
            append("Тяжесть: ${r.severity().label}. ")
            selectedSkinType?.let { append("Тип кожи: ${it.label}. ") }
            if (selectedAge.isNotBlank()) append("Возраст: $selectedAge. ")
            selectedGender?.let { append("Пол: $it.") }
        }
    }

    fun analyzeWithAi(questionnaireCtx: String = "") {
        val result = detectionResult ?: return
        if (result.isEmpty) return
        isAiAnalyzing = true; aiAnalysisError = null; aiAnalysis = null
        scope.launch {
            val unique = result.detections.groupBy { it.classIndex }.map { (_, d) -> d.maxBy { it.confidence } }
            val ageInt = selectedAge.trim().toIntOrNull()
            aiApiService.analyzeSkinDetections(unique, selectedSkinType?.label, selectedGender, ageInt, questionnaireCtx.ifBlank { null })
                .onSuccess { aiAnalysis = it }
                .onFailure { aiAnalysisError = it.message }
            isAiAnalyzing = false
        }
    }

    fun explainWithAi() {
        val result = detectionResult ?: return
        if (result.isEmpty) return
        isXaiLoading = true; xaiError = null; xaiResult = null
        scope.launch {
            val ageInt = selectedAge.trim().toIntOrNull()
            aiApiService.explainDetections(result, selectedSkinType?.label, selectedGender, ageInt)
                .onSuccess { xaiResult = it }
                .onFailure { xaiError = it.message }
            isXaiLoading = false
        }
    }

    fun analyzeImage() {
        val uri = selectedImageUri ?: return
        isAnalyzing = true; analyzeError = null; detectionResult = null; aiMessages = emptyList()
        aiAnalysis = null; aiAnalysisError = null; xaiResult = null; xaiError = null
        usedLocalModel = false

        scope.launch {
            // Run both models in parallel and merge results
            val (acneResult, skinResult) = coroutineScope {
                val a = async { withTimeoutOrNull(30_000L) { analyzeWithRoboflow(context, uri, ModelType.ACNE) } }
                val b = async { withTimeoutOrNull(20_000L) { analyzeWithRoboflow(context, uri, ModelType.SKIN_CONDITIONS) } }
                a.await() to b.await()
            }

            val acneDets = acneResult?.getOrNull()
            val skinDets = skinResult?.getOrNull()

            val result: DetectionResult = when {
                // Both timed out
                acneResult == null && skinResult == null -> {
                    analyzeError = "Анализ занял слишком долго. Попробуйте другое изображение."
                    isAnalyzing = false; return@launch
                }
                // Both failed (network errors) and no successful result
                acneDets == null && skinDets == null -> {
                    Log.w("SkinAnalysis", "Оба Roboflow запроса не удались, использую локальную модель")
                    usedLocalModel = true
                    withContext(Dispatchers.Default) { classifier.detect(uri) }
                }
                // At least one model returned data
                else -> {
                    val imgW = acneDets?.imageWidth  ?: skinDets?.imageWidth  ?: 640
                    val imgH = acneDets?.imageHeight ?: skinDets?.imageHeight ?: 480
                    val raw = (acneDets?.detections ?: emptyList()) +
                              (skinDets?.detections ?: emptyList())
                    val merged = applyNMS(raw, iouThreshold = 0.45f)
                    Log.d("Roboflow", "Merged: ${raw.size} raw → ${merged.size} after NMS")
                    DetectionResult(merged, imgW, imgH)
                }
            }

            detectionResult = result
            isAnalyzing = false

            // Save to history
            val primary = result.primaryDetection
            if (primary != null) {
                val unique = result.detections.groupBy { it.classIndex }.map { (_, d) -> d.maxBy { it.confidence } }
                viewModel.save(
                    SkinAnalysis(
                        imageUri         = uri.toString(),
                        predictedDisease = primary.diseaseInfo.name,
                        confidence       = primary.confidence,
                        description      = primary.diseaseInfo.description,
                        severityLabel    = result.severity().label,
                        skinType         = selectedSkinType?.label ?: "",
                        age              = selectedAge,
                        gender           = selectedGender ?: "",
                        detectionsCount  = unique.size
                    )
                )
            }

        }
    }

    // ── Scaffold ──────────────────────────────────────────────────────────────

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(stringResource(R.string.skin_disease_title), fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                )
                TabRow(selectedTabIndex = selectedTab, containerColor = MaterialTheme.colorScheme.surface) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Анализ") },
                        icon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(18.dp)) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("История") },
                        icon = { Icon(Icons.Default.History, null, modifier = Modifier.size(18.dp)) }
                    )
                }
            }
        },
        bottomBar = { MedAIBottomNavBar(navController) }
    ) { innerPadding ->

        when (selectedTab) {
            0 -> AnalysisTab(
                innerPadding         = innerPadding,
                selectedImageUri     = selectedImageUri,
                selectedSkinType     = selectedSkinType,
                selectedGender       = selectedGender,
                selectedAge          = selectedAge,
                isAnalyzing          = isAnalyzing,
                analyzeError         = analyzeError,
                detectionResult      = detectionResult,
                usedLocalModel       = usedLocalModel,
                aiAnalysis           = aiAnalysis,
                isAiAnalyzing        = isAiAnalyzing,
                aiAnalysisError      = aiAnalysisError,
                xaiResult            = xaiResult,
                isXaiLoading         = isXaiLoading,
                xaiError             = xaiError,
                onSkinTypeSelect     = { selectedSkinType = it },
                onGenderSelect       = { selectedGender = it },
                onAgeChange          = { selectedAge = it },
                onGalleryClick       = { imagePickerLauncher.launch("image/*") },
                onCameraClick        = { handleCamera() },
                onAnalyzeClick       = { analyzeImage() },
                onAiAnalyzeClick     = { showQuestionnaire = true },
                onXaiClick           = { explainWithAi() },
                onAskAiClick         = { showAskAiSheet = true; aiQuestion = "" },
                onFindDoctorClick    = { navController.navigate(Screen.Doctors.route) }
            )
            1 -> HistoryTab(
                innerPadding = innerPadding,
                history      = history,
                onDelete     = viewModel::delete
            )
        }
    }

    // ── Questionnaire Dialog ──────────────────────────────────────────────────

    if (showQuestionnaire) {
        ModalBottomSheet(
            onDismissRequest = { showQuestionnaire = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            SkinQuestionnaireContent(
                skincareRoutine       = qSkincareRoutine,
                problemDuration       = qProblemDuration,
                skinConditionNote     = qSkinConditionNote,
                cosmeticsUsed         = qCosmeticsUsed,
                onSkincareRoutine     = { qSkincareRoutine = it },
                onProblemDuration     = { qProblemDuration = it },
                onSkinConditionNote   = { qSkinConditionNote = it },
                onCosmeticsUsed       = { qCosmeticsUsed = it },
                onDismiss             = { showQuestionnaire = false },
                onSubmit              = {
                    showQuestionnaire = false
                    val ctx = buildString {
                        if (qSkincareRoutine.isNotBlank())   append("Режим ухода за кожей: $qSkincareRoutine. ")
                        if (qProblemDuration.isNotBlank())   append("Проблема появилась: $qProblemDuration. ")
                        if (qSkinConditionNote.isNotBlank()) append("Текущее состояние кожи: $qSkinConditionNote. ")
                        if (qCosmeticsUsed.isNotBlank())     append("Используемая косметика: $qCosmeticsUsed.")
                    }
                    analyzeWithAi(ctx)
                }
            )
        }
    }

    // ── Ask AI Sheet ──────────────────────────────────────────────────────────

    if (showAskAiSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAskAiSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            AskAiSheetContent(
                question         = aiQuestion,
                onQuestionChange = { aiQuestion = it },
                messages         = aiMessages,
                isLoading        = isLoadingAnswer,
                onSend           = {
                    if (aiQuestion.isNotBlank() && !isLoadingAnswer) {
                        val q = aiQuestion.trim()
                        aiQuestion = ""
                        scope.launch {
                            isLoadingAnswer = true
                            try {
                                val raw = aiApiService.answerSkinQuestion(q, buildContext())
                                val answer = if (
                                    raw.contains("credit balance", ignoreCase = true) ||
                                    raw.contains("Ошибка:", ignoreCase = true) ||
                                    raw.contains("upgrade or purchase", ignoreCase = true) ||
                                    raw.contains("Нет подключения", ignoreCase = true) ||
                                    raw.contains("Время ожидания", ignoreCase = true)
                                ) {
                                    withContext(Dispatchers.Default) {
                                        LocalSkinAdvisor.answerQuestion(q, buildContext())
                                    }
                                } else raw
                                aiMessages = aiMessages + (q to answer)
                            } catch (e: Exception) {
                                val fallback = withContext(Dispatchers.Default) {
                                    LocalSkinAdvisor.answerQuestion(q, buildContext())
                                }
                                aiMessages = aiMessages + (q to fallback)
                            } finally {
                                isLoadingAnswer = false
                            }
                        }
                    }
                }
            )
        }
    }
}

// ── Analysis Tab ──────────────────────────────────────────────────────────────

@Composable
private fun AnalysisTab(
    innerPadding: PaddingValues,
    selectedImageUri: Uri?,
    selectedSkinType: SkinType?,
    selectedGender: String?,
    selectedAge: String,
    isAnalyzing: Boolean,
    analyzeError: String?,
    detectionResult: DetectionResult?,
    usedLocalModel: Boolean,
    aiAnalysis: AnalysisResult?,
    isAiAnalyzing: Boolean,
    aiAnalysisError: String?,
    xaiResult: XaiResult?,
    isXaiLoading: Boolean,
    xaiError: String?,
    onSkinTypeSelect: (SkinType) -> Unit,
    onGenderSelect: (String) -> Unit,
    onAgeChange: (String) -> Unit,
    onGalleryClick: () -> Unit,
    onCameraClick: () -> Unit,
    onAnalyzeClick: () -> Unit,
    onAiAnalyzeClick: () -> Unit,
    onXaiClick: () -> Unit,
    onAskAiClick: () -> Unit,
    onFindDoctorClick: () -> Unit
) {
    val hasDetections = detectionResult != null && detectionResult.isEmpty == false

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Info card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1565C0).copy(alpha = 0.08f))
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Default.Info, null, tint = Color(0xFF1565C0), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.skin_info_text), style = MaterialTheme.typography.bodySmall, color = Color(0xFF1565C0))
            }
        }

        // Personalization
        PersonalizationSection(
            selectedSkinType = selectedSkinType,
            selectedGender   = selectedGender,
            selectedAge      = selectedAge,
            onSkinTypeSelect = onSkinTypeSelect,
            onGenderSelect   = onGenderSelect,
            onAgeChange      = onAgeChange
        )

        // Image area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(400.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(
                    2.dp,
                    Brush.horizontalGradient(listOf(Color(0xFF1565C0), Color(0xFF42A5F5))),
                    RoundedCornerShape(20.dp)
                )
                .clickable { onGalleryClick() },
            contentAlignment = Alignment.Center
        ) {
            if (selectedImageUri != null) {
                DetectionOverlay(selectedImageUri, detectionResult, Modifier.fillMaxSize())
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.AddAPhoto, null, tint = Color(0xFF1565C0), modifier = Modifier.size(56.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.skin_upload_hint), style = MaterialTheme.typography.titleSmall, color = Color(0xFF1565C0), fontWeight = FontWeight.SemiBold)
                    Text("Нажмите для выбора", style = MaterialTheme.typography.bodySmall, color = Color(0xFF1565C0).copy(alpha = 0.6f))
                }
            }
        }

        // Gallery / Camera
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onGalleryClick, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Default.Upload, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.skin_button_upload))
            }
            OutlinedButton(onClick = onCameraClick, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Default.CameraAlt, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.skin_button_camera))
            }
        }

        // Analyze button
        Button(
            onClick = onAnalyzeClick,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0)),
            enabled = selectedImageUri != null && !isAnalyzing
        ) {
            if (isAnalyzing) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.skin_analyzing))
            } else {
                Icon(Icons.Default.Search, null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.skin_analyze_button), fontWeight = FontWeight.SemiBold)
            }
        }

        // Offline model indicator
        AnimatedVisibility(visible = usedLocalModel && detectionResult != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1))
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.WifiOff, null, tint = Color(0xFFF57F17), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Офлайн-режим: использована локальная модель. Результаты могут отличаться от облачного анализа.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFF57F17)
                    )
                }
            }
        }

        // Error
        analyzeError?.let { error ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE))
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Default.ErrorOutline, null, tint = Color(0xFFE53935), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(error, style = MaterialTheme.typography.bodySmall, color = Color(0xFFE53935))
                }
            }
        }

        // Detection result
        AnimatedVisibility(visible = detectionResult != null, enter = fadeIn() + slideInVertically { it / 2 }) {
            detectionResult?.let { result ->
                DetectionResultCard(result, onFindDoctor = onFindDoctorClick)
            }
        }

        // Zone breakdown
        AnimatedVisibility(visible = hasDetections, enter = fadeIn() + slideInVertically { it / 2 }) {
            detectionResult?.let { ZoneBreakdownCard(it) }
        }

        // ── Deep Analysis ──────────────────────────────────────────────
        AnimatedVisibility(visible = hasDetections, enter = fadeIn()) {
            DeepAnalysisSection(
                aiAnalysis          = aiAnalysis,
                isAiAnalyzing       = isAiAnalyzing,
                aiAnalysisError     = aiAnalysisError,
                xaiResult           = xaiResult,
                isXaiLoading        = isXaiLoading,
                xaiError            = xaiError,
                onAiAnalyzeClick    = onAiAnalyzeClick,
                onXaiClick          = onXaiClick
            )
        }

        // Ask AI button
        AnimatedVisibility(visible = hasDetections, enter = fadeIn()) {
            OutlinedButton(
                onClick = onAskAiClick,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.5.dp, Color(0xFF1565C0))
            ) {
                Icon(Icons.AutoMirrored.Filled.Chat, null, modifier = Modifier.size(18.dp), tint = Color(0xFF1565C0))
                Spacer(Modifier.width(8.dp))
                Text("Задать вопрос ИИ", fontWeight = FontWeight.SemiBold, color = Color(0xFF1565C0))
            }
        }

        // Disclaimer
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0))
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Default.Warning, null, tint = Color(0xFFF57C00), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.skin_disclaimer), style = MaterialTheme.typography.bodySmall, color = Color(0xFFF57C00))
            }
        }
    }
}

// ── Skin Questionnaire ────────────────────────────────────────────────────────

@Composable
private fun SkinQuestionnaireContent(
    skincareRoutine: String,
    problemDuration: String,
    skinConditionNote: String,
    cosmeticsUsed: String,
    onSkincareRoutine: (String) -> Unit,
    onProblemDuration: (String) -> Unit,
    onSkinConditionNote: (String) -> Unit,
    onCosmeticsUsed: (String) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit
) {
    val routineOptions   = listOf("Нет ухода", "Базовый (умывание + крем)", "Регулярный (тоник, сыворотка, крем)", "Расширенный (маски, пилинги)")
    val durationOptions  = listOf("Несколько дней", "1–4 недели", "1–6 месяцев", "Более 6 месяцев")
    val conditionOptions = listOf("Без изменений", "Ухудшается", "Улучшается", "Циклично")
    val cosmeticsOptions = listOf("Не использую", "Масс-маркет (обычная)", "Аптечная / гипоаллергенная", "Органическая / натуральная", "Декоративная (тональный, пудра)", "Несколько типов смешанно")

    val canSubmit = skincareRoutine.isNotBlank() && problemDuration.isNotBlank() &&
                    skinConditionNote.isNotBlank() && cosmeticsUsed.isNotBlank()

    Column(modifier = Modifier.fillMaxWidth()) {
        // Scrollable content
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 4.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF6A1B9A).copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.QuestionAnswer, null, tint = Color(0xFF6A1B9A), modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Уточняющие вопросы", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(0xFF6A1B9A))
                    Text("Для более точного анализа ответьте на 4 вопроса", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            HorizontalDivider(color = Color(0xFF6A1B9A).copy(alpha = 0.15f))

            QuestionBlock(number = "1", question = "Ваш режим ухода за кожей?",
                options = routineOptions, selected = skincareRoutine, onSelect = onSkincareRoutine)

            QuestionBlock(number = "2", question = "Как давно появились эти проблемы?",
                options = durationOptions, selected = problemDuration, onSelect = onProblemDuration)

            QuestionBlock(number = "3", question = "Как сейчас изменяется состояние кожи?",
                options = conditionOptions, selected = skinConditionNote, onSelect = onSkinConditionNote)

            QuestionBlock(number = "4", question = "Какую косметику вы используете?",
                options = cosmeticsOptions, selected = cosmeticsUsed, onSelect = onCosmeticsUsed)

        }

        // Sticky buttons — always visible at bottom
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) { Text("Отмена") }

            Button(
                onClick = onSubmit,
                enabled = canSubmit,
                modifier = Modifier.weight(2f).height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6A1B9A))
            ) {
                Icon(Icons.Default.Psychology, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Начать анализ", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun QuestionBlock(
    number: String,
    question: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF6A1B9A)),
                contentAlignment = Alignment.Center
            ) {
                Text(number, style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(8.dp))
            Text(question, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
        options.chunked(2).forEach { rowOptions ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowOptions.forEach { option ->
                    val isSelected = selected == option
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelect(option) },
                        label = { Text(option, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.weight(1f),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF6A1B9A),
                            selectedLabelColor = Color.White
                        )
                    )
                }
                if (rowOptions.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

// ── Deep Analysis Section ──────────────────────────────────────────────

@Composable
private fun DeepAnalysisSection(
    aiAnalysis: AnalysisResult?,
    isAiAnalyzing: Boolean,
    aiAnalysisError: String?,
    xaiResult: XaiResult?,
    isXaiLoading: Boolean,
    xaiError: String?,
    onAiAnalyzeClick: () -> Unit,
    onXaiClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {

        // Кнопка Детальный анализ кожи
        Button(
            onClick = onAiAnalyzeClick,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6A1B9A)),
            enabled = !isAiAnalyzing
        ) {
            if (isAiAnalyzing) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Анализирую…")
            } else {
                Icon(Icons.Default.Psychology, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Детальный анализ кожи", fontWeight = FontWeight.SemiBold)
            }
        }

        // Ошибка анализа
        aiAnalysisError?.let {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE))
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Default.ErrorOutline, null, tint = Color(0xFFE53935), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = Color(0xFFE53935))
                }
            }
        }

        // Результат анализа
        aiAnalysis?.let { analysis ->
            AnalysisCard(analysis)
        }

        // Кнопка XAI
        OutlinedButton(
            onClick = onXaiClick,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.5.dp, Color(0xFF00695C)),
            enabled = !isXaiLoading
        ) {
            if (isXaiLoading) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF00695C))
                Spacer(Modifier.width(8.dp))
                Text("Загружаю объяснение…", color = Color(0xFF00695C))
            } else {
                Icon(Icons.Default.Visibility, null, modifier = Modifier.size(18.dp), tint = Color(0xFF00695C))
                Spacer(Modifier.width(8.dp))
                Text("Объяснение результата", fontWeight = FontWeight.SemiBold, color = Color(0xFF00695C))
            }
        }

        // Ошибка XAI
        xaiError?.let {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE))
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Default.ErrorOutline, null, tint = Color(0xFFE53935), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = Color(0xFFE53935))
                }
            }
        }

        // Результат XAI
        xaiResult?.let { xai ->
            XaiResultCard(xai)
        }
    }
}

// ── Analysis Card ──────────────────────────────────────────────────────

@Composable
private fun AnalysisCard(analysis: AnalysisResult) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFF3E5F5)),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Psychology, null, tint = Color(0xFF6A1B9A), modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Детальный анализ кожи", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFF6A1B9A))
                Spacer(Modifier.weight(1f))
                // Skin score badge
                if (analysis.skinScore > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF6A1B9A).copy(alpha = 0.12f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Оценка: ${analysis.skinScore}/100", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFF6A1B9A))
                    }
                }
            }

            HorizontalDivider(color = Color(0xFF6A1B9A).copy(alpha = 0.2f))

            // Explanation
            if (analysis.explanation.isNotBlank()) {
                Text(analysis.explanation, style = MaterialTheme.typography.bodySmall, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurface)
            }

            // Acne details
            if (analysis.acne.hasAcne) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Акне: ${analysis.acne.type}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color(0xFFB71C1C))
                        Text("Тяжесть акне: ${analysis.acne.severity}", style = MaterialTheme.typography.labelSmall, color = Color(0xFFE53935))
                        if (analysis.acne.compedones_count > 0)
                            Text("Комедонов: ${analysis.acne.compedones_count}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                        if (analysis.acne.inflammatoryCount > 0)
                            Text("Воспалительных: ${analysis.acne.inflammatoryCount}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }

            // Zones
            val activeZones = buildList {
                if (analysis.zones.forehead.issue) add("Лоб" to analysis.zones.forehead.mainCause)
                if (analysis.zones.leftCheek.issue) add("Левая щека" to analysis.zones.leftCheek.mainCause)
                if (analysis.zones.rightCheek.issue) add("Правая щека" to analysis.zones.rightCheek.mainCause)
                if (analysis.zones.nose.issue) add("Нос" to analysis.zones.nose.mainCause)
                if (analysis.zones.chin.issue) add("Подбородок" to analysis.zones.chin.mainCause)
            }
            if (activeZones.isNotEmpty()) {
                Text("Проблемные зоны:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                activeZones.forEach { (zone, cause) ->
                    Row(verticalAlignment = Alignment.Top) {
                        Text("• ", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6A1B9A))
                        Column {
                            Text(zone, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                            if (cause.isNotBlank()) Text(cause, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // Other issues
            if (analysis.otherIssues.isNotEmpty()) {
                Text("Другие проблемы: ${analysis.otherIssues.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // Recommendations
            val rec = analysis.recommendations
            if (rec.morningRoutine.isNotEmpty()) {
                Text("☀️ Утро:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color(0xFFE65100))
                rec.morningRoutine.forEach { step ->
                    Text("  • $step", style = MaterialTheme.typography.bodySmall, lineHeight = 16.sp)
                }
            }
            if (rec.eveningRoutine.isNotEmpty()) {
                Text("🌙 Вечер:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color(0xFF4527A0))
                rec.eveningRoutine.forEach { step ->
                    Text("  • $step", style = MaterialTheme.typography.bodySmall, lineHeight = 16.sp)
                }
            }
            if (rec.avoid.isNotEmpty()) {
                Text("⚠️ Избегать:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color(0xFFBF360C))
                rec.avoid.forEach { item ->
                    Text("  • $item", style = MaterialTheme.typography.bodySmall, lineHeight = 16.sp)
                }
            }

            // See doctor
            if (analysis.seeDoctor) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE))
                ) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocalHospital, null, tint = Color(0xFFE53935), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Рекомендуется консультация дерматолога", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFFE53935))
                    }
                }
            }
        }
    }
}

// ── XAI Result Card ───────────────────────────────────────────────────────────

@Composable
private fun XaiResultCard(xai: XaiResult) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFE0F2F1)),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Visibility, null, tint = Color(0xFF00695C), modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Объяснение результата", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFF00695C))
            }
            HorizontalDivider(color = Color(0xFF00695C).copy(alpha = 0.2f))

            if (xai.summary.isNotBlank()) {
                Text(xai.summary, style = MaterialTheme.typography.bodySmall, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurface)
            }

            xai.detections.forEach { det ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFB2DFDB).copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(det.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color(0xFF004D40))
                            val intensityColor = when (det.heatmap.intensity) {
                                "high"   -> Color(0xFFE53935)
                                "medium" -> Color(0xFFFFB300)
                                else     -> Color(0xFF43A047)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(intensityColor.copy(alpha = 0.15f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    "${(det.confidence * 100).toInt()}% · ${det.heatmap.intensity}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = intensityColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (det.subtype.isNotBlank()) {
                            Text("Подтип: ${det.subtype}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF00695C))
                        }
                        if (det.explanation.isNotBlank()) {
                            Text(det.explanation, style = MaterialTheme.typography.bodySmall, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

// ── History Tab ───────────────────────────────────────────────────────────────

@Composable
private fun HistoryTab(
    innerPadding: PaddingValues,
    history: List<com.medai.assist.data.model.SkinAnalysis>,
    onDelete: (com.medai.assist.data.model.SkinAnalysis) -> Unit
) {
    if (history.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f), modifier = Modifier.size(64.dp))
                Spacer(Modifier.height(16.dp))
                Text("История пуста", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Результаты анализов будут сохраняться здесь", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(history, key = { it.id }) { analysis ->
                HistoryItemCard(analysis, onDelete = { onDelete(analysis) })
            }
        }
    }
}

@Composable
private fun HistoryItemCard(
    analysis: com.medai.assist.data.model.SkinAnalysis,
    onDelete: () -> Unit
) {
    val dateStr = remember(analysis.timestamp) {
        SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("ru")).format(Date(analysis.timestamp))
    }
    val severityColor = when (analysis.severityLabel) {
        "Тяжёлая" -> Color(0xFFE53935)
        "Средняя" -> Color(0xFFFFB300)
        else       -> Color(0xFF43A047)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                AsyncImage(
                    model = analysis.imageUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            analysis.predictedDisease,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            dateStr,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    }
                }

                Spacer(Modifier.height(6.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (analysis.severityLabel.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(severityColor.copy(alpha = 0.12f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(analysis.severityLabel, style = MaterialTheme.typography.labelSmall, color = severityColor, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(
                        "${(analysis.confidence * 100).toInt()}% уверенность",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (analysis.detectionsCount > 1) {
                        Text(
                            "+${analysis.detectionsCount - 1} ещё",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (analysis.skinType.isNotBlank()) {
                    Text(
                        "Тип кожи: ${analysis.skinType}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// ── Personalization Section ───────────────────────────────────────────────────

@Composable
private fun PersonalizationSection(
    selectedSkinType: SkinType?,
    selectedGender: String?,
    selectedAge: String,
    onSkinTypeSelect: (SkinType) -> Unit,
    onGenderSelect: (String) -> Unit,
    onAgeChange: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Персонализация", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)

            Text("Тип кожи", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(SkinType.entries) { type ->
                    FilterChip(
                        selected = selectedSkinType == type,
                        onClick  = { onSkinTypeSelect(type) },
                        label    = { Text(type.label, style = MaterialTheme.typography.labelSmall) },
                        colors   = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF1565C0),
                            selectedLabelColor     = Color.White
                        )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Пол", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Муж.", "Жен.").forEach { g ->
                            FilterChip(
                                selected = selectedGender == g,
                                onClick  = { onGenderSelect(g) },
                                label    = { Text(g, style = MaterialTheme.typography.labelSmall) },
                                colors   = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFF1565C0),
                                    selectedLabelColor     = Color.White
                                )
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value         = selectedAge,
                    onValueChange = { if (it.length <= 3 && it.all(Char::isDigit)) onAgeChange(it) },
                    label         = { Text("Возраст", style = MaterialTheme.typography.labelSmall) },
                    modifier      = Modifier.width(90.dp),
                    singleLine    = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape         = RoundedCornerShape(10.dp)
                )
            }
        }
    }
}

// ── Detection Overlay ─────────────────────────────────────────────────────────

@Composable
private fun DetectionOverlay(
    imageUri: Uri,
    detectionResult: DetectionResult?,
    modifier: Modifier = Modifier
) {
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current

    Box(modifier = modifier.onSizeChanged { boxSize = it }) {
        AsyncImage(
            model = imageUri,
            contentDescription = "Skin image",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )

        val result = detectionResult
        if (result != null && result.detections.isNotEmpty() && boxSize != IntSize.Zero && result.imageWidth > 0) {
            androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                val imgAspect = result.imageWidth.toFloat() / result.imageHeight
                val boxAspect = size.width / size.height

                val (imgOffX, imgOffY, imgW, imgH) = if (imgAspect > boxAspect) {
                    val w = size.width
                    val h = w / imgAspect
                    listOf(0f, (size.height - h) / 2f, w, h)
                } else {
                    val h = size.height
                    val w = h * imgAspect
                    listOf((size.width - w) / 2f, 0f, w, h)
                }

                val baseTextPx  = with(density) { 12.sp.toPx() }
                val strokeW     = with(density) { 2.5.dp.toPx() }

                // Draw larger boxes first so small ones appear on top
                val sorted = result.detections.sortedByDescending {
                    (it.right - it.left) * (it.bottom - it.top)
                }

                sorted.forEach { det ->
                    val color  = detectionColors[det.classIndex % detectionColors.size]
                    val left   = imgOffX + det.left   * imgW
                    val top    = imgOffY + det.top    * imgH
                    val right  = imgOffX + det.right  * imgW
                    val bottom = imgOffY + det.bottom * imgH

                    // Semi-transparent fill
                    drawRect(
                        color   = color.copy(alpha = 0.15f),
                        topLeft = Offset(left, top),
                        size    = Size(right - left, bottom - top)
                    )

                    // Dark shadow border for contrast on all skin tones
                    drawRect(
                        color   = Color.Black.copy(alpha = 0.35f),
                        topLeft = Offset(left + strokeW * 0.5f, top + strokeW * 0.5f),
                        size    = Size(right - left, bottom - top),
                        style   = Stroke(width = strokeW * 0.6f)
                    )

                    // Colored border
                    drawRect(
                        color   = color,
                        topLeft = Offset(left, top),
                        size    = Size(right - left, bottom - top),
                        style   = Stroke(width = strokeW)
                    )

                    // Corner accent marks
                    val boxW    = right - left
                    val boxH    = bottom - top
                    val markLen = minOf(boxW, boxH) * 0.22f
                    listOf(
                        Offset(left, top)    to listOf(Offset(left + markLen, top),    Offset(left, top + markLen)),
                        Offset(right, top)   to listOf(Offset(right - markLen, top),   Offset(right, top + markLen)),
                        Offset(left, bottom) to listOf(Offset(left + markLen, bottom), Offset(left, bottom - markLen)),
                        Offset(right, bottom)to listOf(Offset(right - markLen, bottom),Offset(right, bottom - markLen))
                    ).forEach { (corner, ends) ->
                        ends.forEach { end ->
                            drawLine(color = color, start = corner, end = end, strokeWidth = strokeW * 1.8f)
                        }
                    }

                    // Adaptive label: scale text based on box size
                    drawContext.canvas.nativeCanvas.apply {
                        val confPct     = (det.confidence * 100).toInt()
                        val isSmallBox  = boxW < size.width * 0.12f || boxH < size.height * 0.08f
                        // small boxes → show just "64%", large boxes → "Акне 64%"
                        val label       = if (isSmallBox) "$confPct%" else "${det.diseaseInfo.name} $confPct%"
                        val labelTextPx = if (isSmallBox) baseTextPx * 0.85f else baseTextPx
                        val padH        = labelTextPx * 0.5f
                        val padV        = labelTextPx * 0.3f

                        val textPaint = android.graphics.Paint().apply {
                            this.color    = android.graphics.Color.WHITE
                            this.textSize = labelTextPx
                            isFakeBoldText = true
                            isAntiAlias    = true
                        }

                        val textW    = textPaint.measureText(label)
                        val pillW    = textW + padH * 2
                        val pillH    = labelTextPx + padV * 2
                        val pillTop  = if (top - pillH - 1 >= 0f) top - pillH - 1f else top + 1f
                        val pillLeft = left.coerceIn(0f, (size.width - pillW).coerceAtLeast(0f))

                        // Shadow
                        val shadowPaint = android.graphics.Paint().apply {
                            this.color = android.graphics.Color.BLACK; this.alpha = 90; isAntiAlias = true
                        }
                        drawRoundRect(pillLeft+1.5f, pillTop+1.5f, pillLeft+pillW+1.5f, pillTop+pillH+1.5f, pillH/2, pillH/2, shadowPaint)

                        // Background
                        val bgPaint = android.graphics.Paint().apply { this.color = color.toArgb(); isAntiAlias = true }
                        drawRoundRect(pillLeft, pillTop, pillLeft+pillW, pillTop+pillH, pillH/2, pillH/2, bgPaint)

                        // Text
                        drawText(label, pillLeft + padH, pillTop + labelTextPx + padV * 0.55f, textPaint)
                    }
                }
            }
        }
    }
}

// ── Zone Breakdown Card ───────────────────────────────────────────────────────

@Composable
private fun ZoneBreakdownCard(result: DetectionResult) {
    val zoneMap = result.detections.groupBy { it.faceZone() }
    val presentZones = FaceZone.entries.filter { (zoneMap[it]?.size ?: 0) > 0 }
    if (presentZones.isEmpty()) return

    val zoneColors = mapOf(
        FaceZone.FOREHEAD to Color(0xFF1E88E5),
        FaceZone.CHEEKS   to Color(0xFFE53935),
        FaceZone.NOSE     to Color(0xFF43A047),
        FaceZone.CHIN     to Color(0xFFFB8C00),
        FaceZone.GENERAL  to Color(0xFF8E24AA)
    )

    Card(
        modifier  = Modifier.fillMaxWidth(),
        shape     = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocationOn, null, tint = Color(0xFF1565C0), modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Анализ по зонам лица", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            HorizontalDivider()

            presentZones.forEach { zone ->
                val dets  = zoneMap[zone]!!.sortedByDescending { it.confidence }
                val top   = dets.first()
                val conf  = (top.confidence * 100).toInt()
                val color = zoneColors[zone] ?: Color(0xFF1565C0)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(color.copy(alpha = 0.07f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(zone.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = color)
                        dets.take(2).forEach { det ->
                            Text(det.diseaseInfo.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (dets.size > 2) {
                            Text("+${dets.size - 2} ещё", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (zone.possibleCause.isNotEmpty()) {
                            Text(
                                "Возможная причина: ${zone.possibleCause}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text("$conf%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
                        if (dets.size > 1) {
                            Text("${dets.size} уч.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

// ── Detection Result Card ─────────────────────────────────────────────────────

@Composable
private fun DetectionResultCard(result: DetectionResult, onFindDoctor: () -> Unit) {
    Card(
        modifier  = Modifier.fillMaxWidth(),
        shape     = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(stringResource(R.string.skin_result_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            if (result.isEmpty) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF43A047), modifier = Modifier.size(32.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Проблем не обнаружено", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Кожа выглядит здоровой.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                val uniqueDetections = result.detections
                    .groupBy { it.classIndex }
                    .map { (_, d) -> d.maxBy { it.confidence } }
                    .sortedByDescending { it.confidence }

                val severity = result.severity()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Обнаружено: ${uniqueDetections.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SeverityBadge(severity)
                }

                Spacer(Modifier.height(14.dp))

                uniqueDetections.forEach { det ->
                    DetectionItem(det)
                    Spacer(Modifier.height(12.dp))
                }

                val zoneMap = result.detections.groupBy { it.faceZone() }
                if (zoneMap.isNotEmpty()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("📍 Зоны лица", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    FaceZone.entries.forEach { zone ->
                        val dets = zoneMap[zone]?.sortedByDescending { it.confidence } ?: return@forEach
                        if (dets.isEmpty()) return@forEach
                        val topDet = dets.first()
                        val color = detectionColors[topDet.classIndex % detectionColors.size]
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.08f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(zone.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    dets.take(3).forEach { det ->
                                        Text(
                                            "${det.diseaseInfo.name} — ${(det.confidence * 100).toInt()}%",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (dets.size > 3) {
                                        Text("+${dets.size - 3} ещё", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Text(
                                    "${(topDet.confidence * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = color
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                Button(
                    onClick = onFindDoctor,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0))
                ) {
                    Icon(Icons.Default.PersonSearch, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.skin_find_dermatologist))
                }
            }
        }
    }
}

@Composable
private fun SeverityBadge(severity: Severity) {
    val color = severity.color()
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(5.dp))
        Text("${severity.emoji} ${severity.label}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun DetectionItem(detection: Detection) {
    val color      = detectionColors[detection.classIndex % detectionColors.size]
    val zone       = detection.faceZone()
    val confPct    = (detection.confidence * 100).toInt()
    val severity   = when {
        detection.confidence >= 0.75f -> Severity.SEVERE
        detection.confidence >= 0.50f -> Severity.MODERATE
        else                          -> Severity.MILD
    }

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(color))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(detection.diseaseInfo.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("$confPct%", style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.Bold)
                        SeverityBadge(severity)
                    }
                }
                Text(detection.diseaseInfo.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { detection.confidence },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                    color      = color,
                    trackColor = color.copy(alpha = 0.15f)
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.LocationOn, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Зона: ${zone.label}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

// ── Recommendations Card ──────────────────────────────────────────────────────

@Composable
private fun RecommendationsCard(recommendation: String?, isLoading: Boolean) {
    Card(
        modifier  = Modifier.fillMaxWidth(),
        shape     = RoundedCornerShape(20.dp),
        colors    = CardDefaults.cardColors(containerColor = Color(0xFFE3F2FD)),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AutoAwesome, null, tint = Color(0xFF1565C0), modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Персональные рекомендации", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFF1565C0))
            }
            Spacer(Modifier.height(14.dp))

            when {
                isLoading -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF1565C0))
                        Spacer(Modifier.width(10.dp))
                        Text("Формирование рекомендаций…", style = MaterialTheme.typography.bodySmall, color = Color(0xFF1565C0))
                    }
                }
                recommendation != null -> {
                    val parsed = parseRecommendation(recommendation)
                    val hasSections = parsed.morning != null || parsed.evening != null
                    if (hasSections) {
                        parsed.morning?.let  { RecommendationSection("☀️ Утренний уход", it, Color(0xFFFB8C00)) }
                        parsed.evening?.let  { Spacer(Modifier.height(10.dp)); RecommendationSection("🌙 Вечерний уход", it, Color(0xFF7B1FA2)) }
                        parsed.avoid?.let    { Spacer(Modifier.height(10.dp)); RecommendationSection("⚠️ Избегать", it, Color(0xFFE53935)) }
                        parsed.doctor?.let   { Spacer(Modifier.height(10.dp)); RecommendationSection("👨‍⚕️ Консультация врача", it, Color(0xFF1565C0)) }
                    } else {
                        Text(recommendation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, lineHeight = 20.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun RecommendationSection(title: String, content: String, color: Color) {
    Column {
        Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = color)
        Spacer(Modifier.height(4.dp))
        Text(content, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f), lineHeight = 18.sp)
    }
}

// ── Ask AI Sheet ──────────────────────────────────────────────────────────────

@Composable
private fun AskAiSheetContent(
    question: String,
    onQuestionChange: (String) -> Unit,
    messages: List<Pair<String, String>>,   // list of (question, answer)
    isLoading: Boolean,
    onSend: () -> Unit
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val scrollState = rememberScrollState()

    LaunchedEffect(messages.size, isLoading) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 16.dp)
            .navigationBarsPadding()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
            Icon(Icons.Default.AutoAwesome, null, tint = Color(0xFF1565C0), modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Задать вопрос ИИ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))

        // Chat history
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .heightIn(max = 380.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty() && !isLoading) {
                Text(
                    "Спросите что-нибудь о вашей коже или результатах анализа",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(4.dp)
                )
            }

            messages.forEach { (q, a) ->
                // User bubble
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Card(
                        shape = RoundedCornerShape(18.dp, 4.dp, 18.dp, 18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1565C0))
                    ) {
                        Text(
                            q,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            lineHeight = 18.sp
                        )
                    }
                }
                // AI bubble
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                    Card(
                        shape = RoundedCornerShape(4.dp, 18.dp, 18.dp, 18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFE3F2FD))
                    ) {
                        Text(
                            a,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            if (isLoading) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                    Card(
                        shape = RoundedCornerShape(4.dp, 18.dp, 18.dp, 18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFE3F2FD))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF1565C0)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("ИИ думает…", style = MaterialTheme.typography.bodySmall, color = Color(0xFF1565C0))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Input row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value         = question,
                onValueChange = onQuestionChange,
                modifier      = Modifier.weight(1f),
                placeholder   = { Text("Написать вопрос…", style = MaterialTheme.typography.bodySmall) },
                shape         = RoundedCornerShape(20.dp),
                maxLines      = 4,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    if (question.isNotBlank() && !isLoading) { onSend(); keyboardController?.hide() }
                })
            )
            FilledIconButton(
                onClick  = { onSend(); keyboardController?.hide() },
                enabled  = question.isNotBlank() && !isLoading,
                modifier = Modifier.size(52.dp),
                colors   = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFF1565C0))
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Отправить", tint = Color.White)
            }
        }
    }
}

// ── Helpers ───────────────────────────────────────────────────────────────────

private fun createTempImageUri(context: Context): Uri {
    val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
    val storageDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
    val file = File.createTempFile("JPEG_${timeStamp}_", ".jpg", storageDir)
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

private fun roboflowClassToInfo(className: String): Pair<Int, SkinDiseaseInfo> = when (className.trim().lowercase()) {
    // ── Acne lesion types (indices 0-5) ──────────────────────────────────────
    "papules", "papule",
    "acne", "acne_vulgaris", "comedones",
    "comedo", "inflammatory acne"                ->  0 to SkinDiseaseInfo("acne",       "Акне",                "Воспалённые элементы акне на коже.")
    "pustules", "pustule"                        ->  1 to SkinDiseaseInfo("pustules",   "Пустулы",             "Прыщи с гнойным содержимым.")
    "blackheads", "blackhead",
    "open comedones", "open comedo"              ->  2 to SkinDiseaseInfo("blackheads", "Чёрные точки",        "Открытые комедоны — закупорка пор.")
    "whiteheads", "whitehead",
    "closed comedones", "closed comedo"          ->  3 to SkinDiseaseInfo("whiteheads", "Белые угри",          "Закрытые комедоны под кожей.")
    "nodules", "nodule"                          ->  4 to SkinDiseaseInfo("nodules",    "Узловое акне",        "Глубокие воспалённые узелки.")
    "cysts", "cyst", "cystic acne", "cystic"     ->  5 to SkinDiseaseInfo("cysts",      "Кистозное акне",      "Кистозные образования в глубоких слоях кожи.")
    // ── General skin conditions (indices 6-15) ────────────────────────────────
    "dark_spots", "dark-spots", "dark spot",
    "dark spots", "post-inflammatory", "pih",
    "dark spot acne"                             ->  6 to SkinDiseaseInfo("dark_spots", "Тёмные пятна",        "Гиперпигментация от воспалений.")
    "skin-redness", "skin_redness",
    "redness", "erythema", "inflammatory",
    "inflammation", "red skin"                   ->  7 to SkinDiseaseInfo("redness",    "Покраснение",         "Раздражение или воспаление кожи.")
    "atrophic scars", "atrophic scar",
    "atrophic_scars", "atrophic-scars",
    "ice pick", "boxcar", "rolling scars",
    "acne scars", "scars", "scar"                ->  8 to SkinDiseaseInfo("scars",      "Атрофические рубцы",  "Рубцы после заживления акне.")
    "eyebags", "eye-bags", "eye bags",
    "eye_bags", "under-eye", "dark circles",
    "puffiness"                                  ->  9 to SkinDiseaseInfo("eyebags",    "Мешки под глазами",   "Отёчность или тёмные круги под глазами.")
    "oily-skin", "oily_skin", "oily skin",
    "oily", "sebum", "sebaceous", "shiny"        -> 10 to SkinDiseaseInfo("oily",       "Жирная кожа",         "Избыточная выработка себума.")
    "wrinkles", "wrinkle", "fine lines",
    "fine-lines", "aging", "lines"               -> 11 to SkinDiseaseInfo("wrinkles",   "Морщины",             "Возрастные изменения кожи.")
    "dry-skin", "dry_skin", "dry skin",
    "dry", "dehydrated", "flaky"                 -> 12 to SkinDiseaseInfo("dry",        "Сухая кожа",          "Недостаток влаги и обезвоженность кожи.")
    "pores", "enlarged pores", "open pores",
    "large pores"                                -> 13 to SkinDiseaseInfo("pores",      "Расширенные поры",    "Увеличенные поры, чаще при жирной коже.")
    "hyperpigmentation", "pigmentation",
    "melasma", "sun spots", "age spots",
    "freckles"                                   -> 14 to SkinDiseaseInfo("pigment",    "Пигментация",         "Тёмные пятна от избытка меланина.")
    "uneven skin tone", "uneven tone", "dullness" -> 15 to SkinDiseaseInfo("dullness",  "Тусклый цвет",        "Неравномерный тон и тусклость кожи.")
    "rosacea", "sensitivity", "sensitive"        ->  7 to SkinDiseaseInfo("rosacea",    "Розацеа",             "Хроническое покраснение чувствительной кожи.")
    else                                         -> 16 to SkinDiseaseInfo(
        className,
        className.replace("-", " ").replace("_", " ")
            .split(" ").joinToString(" ") { it.replaceFirstChar(Char::uppercase) },
        "Кожное состояние."
    )
}

private fun iou(a: com.medai.assist.data.model.Detection, b: com.medai.assist.data.model.Detection): Float {
    val interLeft   = maxOf(a.left,   b.left)
    val interTop    = maxOf(a.top,    b.top)
    val interRight  = minOf(a.right,  b.right)
    val interBottom = minOf(a.bottom, b.bottom)
    if (interRight <= interLeft || interBottom <= interTop) return 0f
    val interArea = (interRight - interLeft) * (interBottom - interTop)
    val aArea = (a.right - a.left) * (a.bottom - a.top)
    val bArea = (b.right - b.left) * (b.bottom - b.top)
    return interArea / (aArea + bArea - interArea)
}

private fun applyNMS(
    detections: List<com.medai.assist.data.model.Detection>,
    iouThreshold: Float = 0.45f
): List<com.medai.assist.data.model.Detection> {
    val sorted = detections.sortedByDescending { it.confidence }
    val suppressed = BooleanArray(sorted.size)
    val kept = mutableListOf<com.medai.assist.data.model.Detection>()
    for (i in sorted.indices) {
        if (suppressed[i]) continue
        kept.add(sorted[i])
        for (j in i + 1 until sorted.size) {
            if (!suppressed[j] && iou(sorted[i], sorted[j]) > iouThreshold) {
                suppressed[j] = true
            }
        }
    }
    return kept
}

private suspend fun analyzeWithRoboflow(
    context: Context,
    uri: Uri,
    modelType: ModelType = ModelType.ACNE
): Result<DetectionResult> =
    withContext(Dispatchers.IO) {
        suspendCancellableCoroutine { cont ->
            val base64 = uriToBase64(context, uri)
            val requestBody = base64.toRequestBody("text/plain".toMediaType())
            val apiKey = BuildConfig.ROBOFLOW_API_KEY
            val modelPath = when (modelType) {
                ModelType.ACNE            -> "aruzhans-workspace-qioj5/acne-detection-wmk8k-2wbfa/2"
                // Multi-class face skin conditions (Skin-Redness, Oily-Skin, Eyebags, Wrinkles, Dry-Skin)
                // Change this to your Roboflow multi-class model if the default is unavailable
                ModelType.SKIN_CONDITIONS -> "skin-problem-detection-relabel-clean3-g7s3p/3"
            }
            val modelUrl = "https://serverless.roboflow.com/$modelPath" +
                "?api_key=$apiKey&confidence=15&overlap=30"
            val request = Request.Builder()
                .url(modelUrl)
                .post(requestBody)
                .build()
            val call = roboflowHttpClient.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    Log.e("Roboflow", "Request failed: ${e.message}")
                    cont.resume(Result.failure(e))
                }
                override fun onResponse(call: Call, response: Response) {
                    try {
                        val body = response.body?.string()
                        if (body == null) {
                            cont.resume(Result.failure(IOException("Empty response body"))); return
                        }
                        if (!response.isSuccessful) {
                            val errMsg = runCatching { JSONObject(body).optString("message", body) }.getOrDefault(body)
                            Log.e("Roboflow", "HTTP ${response.code} for $modelType: $errMsg")
                            cont.resume(Result.failure(IOException("HTTP ${response.code}: $errMsg"))); return
                        }
                        val json = JSONObject(body)
                        val imgW = json.optJSONObject("image")?.optInt("width", 640) ?: 640
                        val imgH = json.optJSONObject("image")?.optInt("height", 480) ?: 480
                        val predictions = json.optJSONArray("predictions")
                        if (predictions == null || predictions.length() == 0) {
                            cont.resume(Result.success(DetectionResult(emptyList(), imgW, imgH))); return
                        }
                        val detections = mutableListOf<Detection>()
                        for (i in 0 until predictions.length()) {
                            val pred = predictions.getJSONObject(i)
                            val cls  = pred.optString("class", "acne")
                            val conf = pred.optDouble("confidence", 0.0).toFloat()
                            Log.d("Roboflow", "Prediction[$i]: class='$cls' conf=${"%.2f".format(conf)}")
                            if (conf < 0.15f) continue
                            val cx   = pred.optDouble("x", 0.0).toFloat()
                            val cy   = pred.optDouble("y", 0.0).toFloat()
                            val bw   = pred.optDouble("width",  1.0).toFloat()
                            val bh   = pred.optDouble("height", 1.0).toFloat()
                            val left   = ((cx - bw / 2f) / imgW).coerceIn(0f, 1f)
                            val top    = ((cy - bh / 2f) / imgH).coerceIn(0f, 1f)
                            val right  = ((cx + bw / 2f) / imgW).coerceIn(0f, 1f)
                            val bottom = ((cy + bh / 2f) / imgH).coerceIn(0f, 1f)
                            val (classIdx, info) = roboflowClassToInfo(cls)
                            detections.add(Detection(classIdx, conf, left, top, right, bottom, info))
                        }
                        val classNames = (0 until predictions.length())
                            .map { predictions.getJSONObject(it).optString("class", "?") }
                            .distinct().joinToString(", ")
                        Log.d("Roboflow", "Detected ${detections.size} objects. Classes in response: [$classNames]")
                        cont.resume(Result.success(DetectionResult(detections, imgW, imgH)))
                    } catch (e: Exception) {
                        Log.e("Roboflow", "Parse error: ${e.message}")
                        cont.resume(Result.failure(e))
                    }
                }
            })
        }
    }

private fun uriToBase64(context: Context, uri: Uri): String {
    return context.contentResolver.openInputStream(uri)?.use { stream ->
        Base64.encodeToString(stream.readBytes(), Base64.DEFAULT)
    } ?: ""
}
