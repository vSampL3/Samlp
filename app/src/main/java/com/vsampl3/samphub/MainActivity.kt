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
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import android.util.Base64

// Read the manifest through GitHub's Contents API, not raw.githubusercontent.com.
private const val MANIFEST_API_URL = "https://api.github.com/repos/vSampL3/Samlp/contents/manifest.json?ref=main"
private fun currentManifestUrl() = "$MANIFEST_API_URL&cacheBust=${System.currentTimeMillis()}"
private fun cacheBusted(url: String): String =
    url + (if (url.contains("?")) "&" else "?") + "hub_cache=${System.currentTimeMillis()}"
private val HubBackground = Color(0xFF080D18)
private val HubSurface = Color(0xFF121C2D)
private val HubBlue = Color(0xFF2785FF)
private val HubMuted = Color(0xFF9AAAC1)

class MainActivity : ComponentActivity() {
    private var status by mutableStateOf("NOT CHECKED")
    private var detail by mutableStateOf("Tap the button to check and download managed test files.")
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
        detail = "Reading update manifest..."
        Thread {
            try {
                val apiResponse = JSONObject(downloadText(currentManifestUrl()))
                if (apiResponse.optString("encoding") != "base64") error("GitHub did not return a Base64 manifest.")
                val encodedManifest = apiResponse.optString("content", "").replace("\\n", "")
                if (encodedManifest.isBlank()) error("GitHub returned an empty manifest.")
                val manifestText = String(Base64.decode(encodedManifest, Base64.DEFAULT), Charsets.UTF_8)
                val manifest = JSONObject(manifestText)
                val version = manifest.optString("version", "")
                val files = manifest.optJSONArray("files") ?: error("Manifest has no files array.")
                if (version.isBlank()) error("Manifest version is missing.")

                val managedRoot = File(filesDir, "managed").canonicalFile
                if (!managedRoot.exists() && !managedRoot.mkdirs()) error("Cannot create managed files directory.")

                var downloaded = 0
                var unchanged = 0
                val fileReport = mutableListOf<String>()
                for (index in 0 until files.length()) {
                    val item = files.getJSONObject(index)
                    val relativePath = item.getString("path")
                    val url = item.getString("url")
                    val expectedHash = item.getString("sha256").lowercase()
                    val expectedSize = item.getLong("size")

                    val destination = File(managedRoot, relativePath).canonicalFile
                    if (!destination.toPath().startsWith(managedRoot.toPath())) error("Unsafe file path in manifest.")
                    if (!url.startsWith("https://")) error("Only HTTPS file URLs are allowed.")
                    if (!expectedHash.matches(Regex("[a-f0-9]{64}"))) error("Invalid SHA-256 for $relativePath.")

                    val localState = when {
                        !destination.isFile -> "MISSING"
                        destination.length() != expectedSize -> "SIZE MISMATCH"
                        sha256(destination) != expectedHash -> "OUTDATED"
                        else -> "CURRENT"
                    }
                    if (localState == "CURRENT") {
                        unchanged++
                        fileReport += "CURRENT • $relativePath"
                        continue
                    }

                    destination.parentFile?.let {
                        if (!it.exists() && !it.mkdirs()) error("Cannot create folder for $relativePath.")
                    }
                    val temporary = File(destination.parentFile, destination.name + ".part")
                    try {
                        val connection = (URL(cacheBusted(url)).openConnection() as HttpURLConnection).apply {
                            connectTimeout = 20000
                            readTimeout = 30000
                            requestMethod = "GET"
                            setRequestProperty("Cache-Control", "no-cache, no-store")
                            setRequestProperty("Pragma", "no-cache")
                            // Keep downloaded bytes consistent with the manifest size.
                            setRequestProperty("Accept-Encoding", "identity")
                        }
                        try {
                            if (connection.responseCode !in 200..299) error("Download failed for $relativePath: HTTP ${connection.responseCode}")
                            connection.inputStream.use { input -> temporary.outputStream().use { output -> input.copyTo(output) } }
                        } finally {
                            connection.disconnect()
                        }
                        if (temporary.length() != expectedSize) {
                            error("Size verification failed for $relativePath. Expected: $expectedSize bytes; received: ${temporary.length()} bytes.")
                        }
                        if (sha256(temporary) != expectedHash) error("SHA-256 verification failed for $relativePath.")
                        if (destination.exists() && !destination.delete()) error("Cannot replace $relativePath.")
                        if (!temporary.renameTo(destination)) error("Cannot finalize $relativePath.")
                        downloaded++
                        fileReport += "UPDATED • $relativePath"
                    } finally {
                        if (temporary.exists()) temporary.delete()
                    }
                }

                runOnUiThread {
                    status = "FILES VERIFIED"
                    detail = "SERVER MANIFEST: v$version\nREMOTE FILES: ${files.length()}\nDOWNLOADED: $downloaded\nALREADY CURRENT: $unchanged\n\n${fileReport.joinToString("\n")}\n\nLocal files are checked by size + SHA-256. Stored in the app-managed folder, not the GTA game folder."
                    checking = false
                }
            } catch (error: Exception) {
                runOnUiThread {
                    status = "CHECK FAILED"
                    detail = error.message ?: "Update check failed."
                    checking = false
                }
            }
        }.start()
    }

    private fun downloadText(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 15000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "SA-MP-HUB-Android")
            setRequestProperty("Cache-Control", "no-cache, no-store, max-age=0")
            setRequestProperty("Pragma", "no-cache")
            useCaches = false
        }
        return try {
            if (connection.responseCode !in 200..299) error("Manifest request failed: HTTP ${connection.responseCode}")
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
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
                        Text(status, color = if (status == "FILES VERIFIED") Color(0xFF4ADE80) else if (status == "CHECK FAILED") Color(0xFFFF7777) else Color(0xFFFFC857), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(if (checking) "Checking and downloading..." else "Update service status", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(detail, color = HubMuted, fontSize = 12.sp)
                }
            }
            Button(onClick = onCheck, enabled = !checking, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = HubBlue)) {
                Text(if (checking) "WORKING..." else "CHECK FOR UPDATES", fontWeight = FontWeight.Bold)
            }
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.BottomCenter) {
                Text("SA-MP 0.3.7 R2 • CLIENT INTEGRATION PENDING", color = HubMuted, fontSize = 10.sp, letterSpacing = 1.sp)
            }
        }
    }
}
