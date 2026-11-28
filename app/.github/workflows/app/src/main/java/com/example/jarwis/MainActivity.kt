package com.example.jarwis

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mediapipe.framework.image.MediaImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.ImageProcessingOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors
import kotlin.math.cos
import kotlin.math.sin

private val Cyan = Color(0xFF48E8F4)
private val Deep = Color(0xFF06111F)
private val Panel = Color(0xFF0C2032)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { JarwisApp() }
    }
}

@Composable
private fun JarwisApp() {
    var page by remember { mutableStateOf("HOME") }
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("jarwis", Context.MODE_PRIVATE) }
    var endpoint by remember { mutableStateOf(prefs.getString("endpoint", "https://api.openai.com/v1/chat/completions") ?: "") }
    var apiKey by remember { mutableStateOf(prefs.getString("key", "") ?: "") }
    var model by remember { mutableStateOf(prefs.getString("model", "gpt-4o-mini") ?: "") }
    var prompt by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("Systems online. How can I help?") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Cyan, background = Deep, surface = Panel,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF071B2A), Deep)))) {
            TopBar()
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf("HOME", "AI BRAIN", "CERA", "GLOBE").forEach { item ->
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                        .background(if (page == item) Color(0xFF123C4D) else Panel)
                        .border(1.dp, if (page == item) Cyan else Color(0xFF1B4558), RoundedCornerShape(12.dp))
                        .clickable { page = item }.padding(vertical = 11.dp), Alignment.Center) {
                        Text(item, color = if (page == item) Cyan else Color.LightGray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            when (page) {
                "HOME" -> HomeScreen(onOpen = { page = it })
                "AI BRAIN" -> {
                    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("AI NEURAL LINK", color = Cyan, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("Connect an OpenAI-compatible chat API. Your key stays in this app's local preferences; never share it.", color = Color.LightGray, fontSize = 12.sp)
                        Field("API endpoint", endpoint) { endpoint = it }
                        Field("Model", model) { model = it }
                        Field("API key", apiKey, secret = true) { apiKey = it }
                        Button(onClick = {
                            prefs.edit().putString("endpoint", endpoint).putString("model", model).putString("key", apiKey).apply()
                            answer = "Settings saved on this device."
                        }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF14566A))) { Text("SAVE CONNECTION") }
                        HorizontalDivider(color = Cyan.copy(alpha = .3f))
                        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Panel).padding(12.dp)) {
                            LazyColumn { item { Text(answer, color = Color.White, fontSize = 14.sp) } }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Field("Ask JARWIS...", prompt, Modifier.weight(1f)) { prompt = it }
                            Spacer(Modifier.width(8.dp))
                            Button(enabled = !busy && prompt.isNotBlank(), onClick = {
                                val question = prompt
                                prompt = ""
                                busy = true
                                scope.launch {
                                    answer = askAi(endpoint, apiKey, model, question)
                                    busy = false
                                }
                            }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF14566A))) {
                                Text(if (busy) "..." else "SEND")
                            }
                        }
                    }
                }
                "CERA" -> CameraScreen()
                "GLOBE" -> GlobeScreen()
            }
        }
    }
}

@Composable
private fun TopBar() {
    Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
        HoloCore(58.dp)
        Spacer(Modifier.width(12.dp))
        Column {
            Text("J.A.R.W.I.S.", color = Cyan, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
            Text("PERSONAL AI INTERFACE  •  ONLINE", color = Color(0xFF8BBAC5), fontSize = 9.sp, letterSpacing = 1.5.sp)
        }
    }
}

@Composable
private fun HoloCore(size: androidx.compose.ui.unit.Dp) {
    val transition = rememberInfiniteTransition(label = "holo")
    val rotation by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(5000, easing = LinearEasing)), label = "rotation")
    val pulse by transition.animateFloat(.82f, 1.08f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "pulse")
    Canvas(Modifier.size(size)) {
        val c = center
        val r = this.size.minDimension * .38f * pulse
        drawCircle(Cyan.copy(alpha = .10f), r * 1.55f, c)
        drawCircle(Cyan.copy(alpha = .9f), r, c, style = Stroke(2.dp.toPx()))
        drawCircle(Color(0xFFB5FBFF), r * .55f, c, style = Stroke(1.dp.toPx()))
        rotate(rotation, c) {
            drawArc(Cyan, 20f, 115f, false, c - androidx.compose.ui.geometry.Offset(r * 1.28f, r * 1.28f), androidx.compose.ui.geometry.Size(r * 2.56f, r * 2.56f), style = Stroke(2.dp.toPx()))
            drawLine(Cyan, Offset(c.x-r*1.35f,c.y), Offset(c.x+r*1.35f,c.y), 1.dp.toPx())
        }
        drawCircle(Cyan, r * .12f, c)
    }
}

@Composable
private fun HomeScreen(onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(22.dp))
        HoloCore(190.dp)
        Spacer(Modifier.height(18.dp))
        Text("GOOD EVENING, COMMANDER", color = Cyan, fontSize = 13.sp, letterSpacing = 2.sp)
        Text("All systems standing by.", color = Color.LightGray, fontSize = 13.sp)
        Spacer(Modifier.height(30.dp))
        listOf(
            Triple("AI BRAIN", "Connect an AI model and chat", "AI BRAIN"),
            Triple("CERA MODE", "Open live camera hand tracking", "CERA"),
            Triple("3D GLOBE", "Rotate and zoom the holographic Earth", "GLOBE")
        ).forEach { item ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(16.dp))
                .background(Panel).border(1.dp, Cyan.copy(alpha = .35f), RoundedCornerShape(16.dp))
                .clickable { onOpen(item.third) }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                HoloCore(42.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.first, color = Cyan, fontWeight = FontWeight.Bold)
                    Text(item.second, color = Color.LightGray, fontSize = 11.sp)
                }
                Text("›", color = Cyan, fontSize = 28.sp)
            }
        }
        Spacer(Modifier.weight(1f))
        Text("Prototype build 2.0  •  Listening only when you send a message", color = Color(0xFF7896A2), fontSize = 9.sp)
    }
}

@Composable
private fun Field(label: String, value: String, modifier: Modifier = Modifier, secret: Boolean = false, onValue: (String) -> Unit) {
    Column(modifier) {
        if (value.isEmpty()) Text(label, color = Color(0xFF88AAB5), fontSize = 12.sp)
        BasicTextField(value, onValue, singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF102A3B)).padding(12.dp))
    }
}

private suspend fun askAi(endpoint: String, key: String, model: String, question: String): String = withContext(Dispatchers.IO) {
    if (endpoint.isBlank() || key.isBlank() || model.isBlank()) return@withContext "Please enter and save your API endpoint, model name and API key first."
    try {
        val body = JSONObject().put("model", model)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", question)))
            .toString().toRequestBody("application/json".toMediaType())
        val request = Request.Builder().url(endpoint).addHeader("Authorization", "Bearer $key").post(body).build()
        OkHttpClient().newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) "AI service error ${response.code}: ${raw.take(350)}"
            else JSONObject(raw).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")
                ?: "The AI service returned an unexpected response."
        }
    } catch (e: Exception) { "Connection failed: ${e.message ?: "check your internet and API settings"}" }
}

@OptIn(ExperimentalGetImage::class)
@Composable
private fun CameraScreen() {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var permission by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var handStatus by remember { mutableStateOf("Waiting for camera permission") }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permission = it }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("CERA • LIVE HAND TRACKING", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text("Keep your hand visible in the camera frame. Camera starts only on this screen.", color = Color.LightGray, fontSize = 11.sp)
        Spacer(Modifier.height(12.dp))
        if (!permission) {
            Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }) { Text("ALLOW CAMERA") }
        } else {
            AndroidView(
                modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(16.dp)),
                factory = { viewContext ->
                    val previewView = PreviewView(viewContext)
                    val executor = Executors.newSingleThreadExecutor()
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(viewContext)
                    cameraProviderFuture.addListener({
                        val provider = cameraProviderFuture.get()
                        val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                        val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                        val landmarker = try {
                            val base = BaseOptions.builder().setModelAssetPath("hand_landmarker.task").build()
                            HandLandmarker.createFromOptions(viewContext, HandLandmarker.HandLandmarkerOptions.builder()
                                .setBaseOptions(base).setRunningMode(RunningMode.VIDEO).setNumHands(2).build())
                        } catch (e: Exception) { null }
                        analysis.setAnalyzer(executor) { imageProxy ->
                            try {
                                val mediaImage = imageProxy.image
                                if (mediaImage != null && landmarker != null) {
                                    val mpImage = MediaImageBuilder(mediaImage).build()
                                    val options = ImageProcessingOptions.builder().setRotationDegrees(imageProxy.imageInfo.rotationDegrees).build()
                                    val result = landmarker.detectForVideo(mpImage, options, System.currentTimeMillis())
                                    handStatus = if (result.landmarks().isNotEmpty()) "Hand detected • ${result.landmarks().size} hand(s)" else "Show your hand to the camera"
                                } else if (landmarker == null) handStatus = "Model file missing. Add hand_landmarker.task to app/src/main/assets."
                            } catch (e: Exception) { handStatus = "Tracking initializing..." }
                            imageProxy.close()
                        }
                        try {
                            provider.unbindAll()
                            provider.bindToLifecycle(owner, CameraSelector.DEFAULT_FRONT_CAMERA, preview, analysis)
                        } catch (e: Exception) { handStatus = "Unable to start camera on this device." }
                    }, ContextCompat.getMainExecutor(viewContext))
                    previewView
                }
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(handStatus, color = Cyan, fontSize = 13.sp)
        Text("Gesture tracking detects hands; globe gesture control is a touch/drag prototype in this build.", color = Color.LightGray, fontSize = 10.sp)
    }
}

@Composable
private fun GlobeScreen() {
    var rotation by remember { mutableFloatStateOf(0f) }
    var zoom by remember { mutableFloatStateOf(1f) }
    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("HOLOGRAPHIC EARTH", color = Cyan, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text("Drag to rotate • Use the controls to zoom", color = Color.LightGray, fontSize = 11.sp)
        Spacer(Modifier.height(12.dp))
        Canvas(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(18.dp)).background(Color(0xFF061827))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitPointerEvent()
                        val start = down.changes.firstOrNull()?.position ?: continue
                        var previous = start
                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            rotation += (change.position.x - previous.x) * .7f
                            previous = change.position
                        } while (event.changes.any { it.pressed })
                    }
                }
            }) {
            val radius = size.minDimension * .36f * zoom
            val c = center
            drawCircle(Brush.radialGradient(listOf(Color(0xFF1C7790), Color(0xFF0A2B50), Color(0xFF020B1A)), c, radius), radius, c)
            drawCircle(Cyan.copy(alpha = .8f), radius, c, style = Stroke(2.dp.toPx()))
            // Latitude curves
            for (i in -2..2) {
                val y = i * radius * .30f
                val w = kotlin.math.sqrt((radius*radius-y*y).coerceAtLeast(0f))
                drawOval(Cyan.copy(alpha = .35f), Offset(c.x-w, c.y+y-radius*.12f), androidx.compose.ui.geometry.Size(w*2, radius*.24f), style = Stroke(1.dp.toPx()))
            }
            // Longitude curves with horizontal rotation offset
            for (i in 0..5) {
                val phase = Math.toRadians((i * 30f + rotation).toDouble())
                val width = kotlin.math.abs(cos(phase)).toFloat() * radius
                drawOval(Cyan.copy(alpha = .35f), Offset(c.x-width, c.y-radius), androidx.compose.ui.geometry.Size(width*2, radius*2), style = Stroke(1.dp.toPx()))
            }
            drawCircle(Color(0xFFB6FBFF).copy(alpha = .15f), radius*.12f, Offset(c.x-radius*.28f, c.y-radius*.30f))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { zoom = (zoom - .1f).coerceAtLeast(.7f) }) { Text("−") }
            Text("  ${(zoom*100).toInt()}%  ", color = Cyan)
            Button(onClick = { zoom = (zoom + .1f).coerceAtMost(1.5f) }) { Text("+") }
            Spacer(Modifier.width(10.dp))
            OutlinedButton(onClick = { rotation = 0f; zoom = 1f }) { Text("RESET", color = Cyan) }
        }
    }
}
