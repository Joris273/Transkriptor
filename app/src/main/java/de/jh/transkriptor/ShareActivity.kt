package de.jh.transkriptor

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.jh.transkriptor.ui.TranskriptorTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Wird vom Android-Share-Sheet gestartet. Die Activity selbst ist vollständig
 * transparent – sichtbar ist nur das Material-3-Bottom-Sheet mit dem Transkript.
 */
class ShareActivity : ComponentActivity() {

    private sealed interface UiState {
        data object Loading : UiState
        data class Done(val transcript: String) : UiState
        data class Error(val message: String) : UiState
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val audioUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }

        setContent {
            TranskriptorTheme {
                var state by remember { mutableStateOf<UiState>(UiState.Loading) }

                LaunchedEffect(Unit) {
                    state = when {
                        audioUri == null ->
                            UiState.Error("Keine Audiodatei empfangen.")
                        SecureStore.apiKey(this@ShareActivity).isBlank() ->
                            UiState.Error("Kein API-Key hinterlegt. Bitte öffne Transkriptor und speichere zuerst deinen Gemini API-Key.")
                        else -> try {
                            val (file, mime) = withContext(Dispatchers.IO) {
                                copyToCache(audioUri)
                            }
                            val transcript = GeminiApi.transcribe(
                                apiKey = SecureStore.apiKey(this@ShareActivity),
                                model = SecureStore.model(this@ShareActivity),
                                file = file,
                                mimeType = mime
                            )
                            file.delete()
                            UiState.Done(transcript)
                        } catch (e: Exception) {
                            UiState.Error(e.message ?: "Unbekannter Fehler bei der Transkription.")
                        }
                    }
                }

                TranscriptSheet(state = state, onClose = { finish() })
            }
        }
    }

    /** Kopiert die geteilte (temporäre) Datei in den App-Cache und bestimmt den MIME-Type. */
    private fun copyToCache(uri: Uri): Pair<File, String> {
        val resolvedType = contentResolver.getType(uri)
        val name = uri.lastPathSegment?.substringAfterLast('/') ?: "voice_note"
        val mime = when {
            resolvedType != null && resolvedType != "application/octet-stream" -> resolvedType
            name.endsWith(".opus", ignoreCase = true) -> "audio/ogg"   // WhatsApp-Opus im Ogg-Container
            name.endsWith(".aac", ignoreCase = true) -> "audio/aac"
            name.endsWith(".m4a", ignoreCase = true) -> "audio/mp4"
            name.endsWith(".mp3", ignoreCase = true) -> "audio/mpeg"
            else -> "audio/ogg"
        }
        val target = File(cacheDir, "shared_${System.currentTimeMillis()}")
        contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Die geteilte Datei konnte nicht gelesen werden." }
            target.outputStream().use { output -> input.copyTo(output) }
        }
        return target to mime
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun TranscriptSheet(state: UiState, onClose: () -> Unit) {
        val context = LocalContext.current
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        ModalBottomSheet(
            onDismissRequest = onClose, // Tippen außerhalb schließt das Overlay
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, bottom = 28.dp)
            ) {
                when (state) {
                    is UiState.Loading -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                "Sprachnachricht wird transkribiert …",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    is UiState.Done -> {
                        Text("Transkript", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            state.transcript,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier
                                .heightIn(max = 320.dp)
                                .verticalScroll(rememberScrollState())
                        )
                        Spacer(Modifier.height(22.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val clipboard =
                                        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(
                                        ClipData.newPlainText("Transkript", state.transcript)
                                    )
                                    Toast.makeText(context, "Kopiert", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Outlined.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Kopieren")
                            }
                            Button(onClick = onClose, modifier = Modifier.weight(1f)) {
                                Text("Schließen")
                            }
                        }
                    }

                    is UiState.Error -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Fehler", style = MaterialTheme.typography.titleLarge)
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(state.message, style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(22.dp))
                        Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
                            Text("Schließen")
                        }
                    }
                }
            }
        }
    }
}
