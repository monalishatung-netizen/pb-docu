package com.universalconverter.app.tools.calc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.universalconverter.app.core.model.ToolMode
import com.universalconverter.app.core.ui.NoteText
import com.universalconverter.app.core.ui.ToolScaffold
import java.util.Locale

@Composable
fun TextToolsScreen(onBack: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    var mode by remember { mutableIntStateOf(0) }
    var input by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }

    ToolScaffold(title = "Text Tools", mode = ToolMode.OFFLINE, onBack = onBack) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Counter", "Change case", "Clean up").forEachIndexed { i, name ->
                FilterChip(selected = mode == i, onClick = { mode = i; result = "" }, label = { Text(name) })
            }
        }

        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            label = { Text("Type or paste your text") },
            minLines = 5,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                val pasted = clipboard.getText()?.text
                if (!pasted.isNullOrEmpty()) input = pasted
            }) { Text("Paste") }
            OutlinedButton(onClick = { input = ""; result = "" }, enabled = input.isNotEmpty()) { Text("Clear") }
        }

        when (mode) {
            0 -> {
                val st = TextTools.stats(input)
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatLine("Words", st.words.toString())
                        StatLine("Characters", st.characters.toString())
                        StatLine("Characters (no spaces)", st.charactersNoSpaces.toString())
                        StatLine("Lines", st.lines.toString())
                        StatLine("Sentences", st.sentences.toString())
                        StatLine("Paragraphs", st.paragraphs.toString())
                        StatLine("Reading time", if (st.words == 0) "0 min" else String.format(Locale.US, "%.1f min", st.readingMinutes))
                    }
                }
            }
            1 -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { result = input.uppercase(Locale.getDefault()) }) { Text("UPPER") }
                    Button(onClick = { result = input.lowercase(Locale.getDefault()) }) { Text("lower") }
                    Button(onClick = { result = TextTools.toggleCase(input) }) { Text("tOGGLE") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { result = TextTools.titleCase(input) }) { Text("Title Case") }
                    Button(onClick = { result = TextTools.sentenceCase(input) }) { Text("Sentence case") }
                }
            }
            else -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { result = TextTools.collapseSpaces(input) }) { Text("Extra spaces") }
                    Button(onClick = { result = TextTools.removeBlankLines(input) }) { Text("Blank lines") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { result = TextTools.joinLines(input) }) { Text("Join lines") }
                    Button(onClick = { result = TextTools.removeDuplicateLines(input) }) { Text("Duplicate lines") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { result = TextTools.sortLines(input) }) { Text("Sort A–Z") }
                }
            }
        }

        if (mode != 0 && result.isNotEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Result", style = MaterialTheme.typography.labelLarge)
                    Text(result, style = MaterialTheme.typography.bodyLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { clipboard.setText(AnnotatedString(result)) }) { Text("Copy") }
                        OutlinedButton(onClick = { input = result; result = "" }) { Text("Use as input") }
                    }
                }
            }
        }
        if (mode == 0) NoteText("Works with Bengali and English. Sentences end at . ! ? or ।")
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}
