package com.vsampl3.samphub

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val MANIFEST_URL = "https://raw.githubusercontent.com/vSampL3/Samlp/main/manifest.json"
private val HubBackground = Color(0xFF080D18)
private val HubSurface = Color(0xFF121C2D)
private val HubBlue = Color(0xFF2785FF)
private val HubMuted = Color(0xFF9AAAC1)

class MainActivity : ComponentActivity() {
    private var status by mutableStateOf("NOT CHECKED")
    private var detail by mutableStateOf("Tap the button to check the update server.")
    private var checking by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = HubBlue, background = HubBackground, surface = HubSurface, onBackground = Color.White, onSurface = Color.White)) {
                LauncherHome(status, detail, checking, ::checkForUpdates)
            }
        }
    }

    private fun checkForUpdates() {
        if (checking) return
        checking = true
        status = "CHECKING"
        detail = "Connecting to the update server..."
        Thread {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(MANIFEST_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15000
                    readTimeout = 15000
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Cache-Control", "no-cache")
                }
                val code = connection.responseCode
                if (code !in 200..299) error("Update server returned HTTP $code")
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val manifest = JSONObject(body)
                val version = manifest.optString("version", "")
                val files = manifest.optJSONArray("files")
                if (version.isBlank() || files == null) error("The update manifest is invalid.")
                runOnUiThread {
                    status = "SERVER ONLINE"
                    detail = "Manifest v" + version + " received. " + files.length() + " managed mod files are published. Local file comparison is the next step."
                    checking = false
                }
            } catch (error: Exception) {
                runOnUiThread {
                    status = "CHECK FAILED"
                    detail = error.message ?: "Could not contact the update server."
                    checking = false
                }
            } finally {
                connection?.disconnect()
            }
        }.start()
    }
}

@Composable
private fun LauncherHome(status: String, detail: String, checking: Boolean, onCheck: () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize(), color = HubBackground) {
        Column(modifier = Modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("SA-MP HUB", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Text("ANDROID LAUNCHER", color = HubMuted, fontSize = 10.sp, letterSpacing = 2.sp)
                }
                Text("v0.1.0", color = HubMuted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(18.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Welcome back", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text("Your game hub is getting ready.", color = HubMuted, fontSize = 14.sp)
            }
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = HubSurface)) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("UPDATE SERVER", color = HubMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(status, color = if (status == "SERVER ONLINE") Color(0xFF4ADE80) else if (status == "CHECK FAILED") Color(0xFFFF7777) else Color(0xFFFFC857), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(if (checking) "Checking for updates..." else "Update service status", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(detail, color = HubMuted, fontSize = 12.sp)
                }
            }
            Button(onClick = onCheck, enabled = !checking, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = HubBlue)) {
                Text(if (checking) "CHECKING..." else "CHECK FOR UPDATES", fontWeight = FontWeight.Bold)
            }
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.BottomCenter) {
                Text("SA-MP 0.3.7 R2 • CLIENT INTEGRATION PENDING", color = HubMuted, fontSize = 10.sp, letterSpacing = 1.sp)
            }
        }
    }
}
