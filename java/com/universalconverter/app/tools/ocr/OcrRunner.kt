package com.universalconverter.app.tools.ocr

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

enum class OcrEngineType(val label: String) {
    MLKIT("Google ML Kit (offline, English/Latin)"),
    TESSERACT("Tesseract (open-source: Bangla, Hindi, English)"),
    PADDLE("PaddleOCR (best for printed English/Hindi, model downloads once)")
}

data class OcrConfig(
    val engine: OcrEngineType = OcrEngineType.MLKIT,
    val langIndex: Int = 0,
    val paddle: PaddleModel = PaddleModel.LATIN
)

/** One entry point for every tool that needs text + boxes from an image. */
object OcrRunner {

    suspend fun lines(
        context: Context,
        bmp: Bitmap,
        cfg: OcrConfig,
        words: Boolean = false,
        onStatus: (String) -> Unit = {}
    ): List<OcrLine> = when (cfg.engine) {
        OcrEngineType.MLKIT ->
            if (words) OcrEngine.recognizeWordsMlKit(bmp) else OcrEngine.recognizeLinesMlKit(bmp)

        OcrEngineType.TESSERACT -> withContext(Dispatchers.IO) {
            val spec = OcrEngine.languages[cfg.langIndex].spec
            for (code in OcrEngine.missingPacks(context, spec)) {
                onStatus("Downloading language pack '$code' (one time)…")
                OcrEngine.downloadPack(context, code)?.let { throw IOException(it) }
            }
            onStatus("Recognising…")
            if (words) OcrEngine.recognizeWords(context, bmp, spec) else OcrEngine.recognizeLines(context, bmp, spec)
        }

        OcrEngineType.PADDLE -> withContext(Dispatchers.IO) {
            if (!PaddleOcr.isReady(context, cfg.paddle)) {
                onStatus("Downloading the PaddleOCR model (one time)…")
                PaddleOcr.download(context, cfg.paddle)?.let { throw IOException(it) }
            }
            onStatus("Recognising…")
            PaddleOcr.recognize(context, bmp, cfg.paddle)
        }
    }
}

@Composable
fun OcrEnginePicker(cfg: OcrConfig, onChange: (OcrConfig) -> Unit) {
    Text("Recognition engine")
    OcrEngineType.entries.forEach { e ->
        FilterChip(
            selected = cfg.engine == e,
            onClick = { onChange(cfg.copy(engine = e)) },
            label = { Text(e.label) },
            modifier = Modifier.fillMaxWidth()
        )
    }
    when (cfg.engine) {
        OcrEngineType.TESSERACT -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OcrEngine.languages.forEachIndexed { i, l ->
                    FilterChip(selected = i == cfg.langIndex, onClick = { onChange(cfg.copy(langIndex = i)) }, label = { Text(l.label) })
                }
            }
            TesseractPackStatus(cfg.langIndex)
        }
        OcrEngineType.PADDLE -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PaddleModel.entries.forEach { m ->
                FilterChip(selected = m == cfg.paddle, onClick = { onChange(cfg.copy(paddle = m)) }, label = { Text(m.label) })
            }
        }
        OcrEngineType.MLKIT -> Unit
    }
}

/** Shows whether the chosen Tesseract language data is on the phone and lets the user download it now. */
@Composable
private fun TesseractPackStatus(langIndex: Int) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val spec = OcrEngine.languages[langIndex].spec
    var refresh by remember { mutableIntStateOf(0) }
    var downloading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val missing = remember(spec, refresh) { OcrEngine.missingPacks(context, spec) }

    Text(
        if (missing.isEmpty()) "✔ Language data is on this phone. Recognition works offline."
        else "⬇ Language data not downloaded yet (${missing.joinToString(", ")}). Needs internet once."
    )
    if (missing.isNotEmpty()) {
        Button(
            enabled = !downloading,
            onClick = {
                downloading = true
                message = "Downloading… keep the internet on, this can take a minute."
                scope.launch {
                    val failure = withContext(Dispatchers.IO) {
                        var err: String? = null
                        for (code in OcrEngine.missingPacks(context, spec)) {
                            val e = OcrEngine.downloadPack(context, code)
                            if (e != null) {
                                err = e
                                break
                            }
                        }
                        err
                    }
                    message = failure ?: "Downloaded. You can recognise now."
                    downloading = false
                    refresh++
                }
            }
        ) { Text(if (downloading) "Downloading…" else "Download language data now") }
        if (downloading) LinearProgressIndicator(Modifier.fillMaxWidth())
    }
    if (message.isNotBlank()) Text(message)
}
