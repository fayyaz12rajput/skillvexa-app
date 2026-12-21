package com.skillvexa.app

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(val latestVersionCode: Int, val minSupportedVersionCode: Int, val updateUrl: String, val message: String)

suspend fun fetchUpdateInfo(): UpdateInfo? {
    // Primary version.json, redirect to repo fallback; if both fail
    // (offline), allow the app - never block on a network error.
    val text = Fallback.fetchText(Urls.VERSION_JSON) ?: return null
    return try {
        val j = JSONObject(text)
        UpdateInfo(
            j.optInt("latestVersionCode", 0),
            j.optInt("minSupportedVersionCode", 0),
            j.optString("updateUrl", "https://github.com/fayyaz12rajput/skillvexa-app/releases/latest"),
            j.optString("message", "A new version of Skillvexa is available. Please update to continue learning.")
        )
    } catch (e: Exception) { null } // bad data -> allow app
}

/** Forced update gate: if this build is below minSupportedVersionCode, block the whole app. */
@Composable
fun UpdateGate(content: @Composable () -> Unit) {
    var info by remember { mutableStateOf<UpdateInfo?>(null) }
    LaunchedEffect(Unit) { info = fetchUpdateInfo() }
    val blocked = info != null && BuildConfig.VERSION_CODE < info!!.minSupportedVersionCode
    Box(Modifier.fillMaxSize()) {
        content()
        if (blocked) {
            val ctx = LocalContext.current
            BackHandler { /* no way back into the old app */ }
            Column(
                Modifier.fillMaxSize().background(Color.White).padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("Skillvexa", color = Navy, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(20.dp))
                Text("Update Required", color = Charcoal, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Text(info!!.message, color = Color.Gray, fontSize = 16.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text("You are using version ${BuildConfig.VERSION_NAME}. This version is no longer supported.", color = Color.Gray, fontSize = 14.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(28.dp))
                Button(
                    onClick = { Fallback.openFirst(ctx, listOf(info!!.updateUrl) + Urls.UPDATE, "update page") },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Purple)
                ) { Text("Update Now", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}
