package com.universalconverter.app.tools.calc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.universalconverter.app.core.model.ToolMode
import com.universalconverter.app.core.ui.NoteText
import com.universalconverter.app.core.ui.ToolScaffold

@Composable
private fun WordBlock(title: String, text: String) {
    val clipboard = LocalClipboardManager.current
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(text, style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = { clipboard.setText(AnnotatedString(text)) }) { Text("Copy") }
        }
    }
}

@Composable
fun NumberWordsScreen(onBack: () -> Unit) {
    var input by remember { mutableStateOf("") }
    var indian by remember { mutableStateOf(true) }

    ToolScaffold(title = "Number to Words", mode = ToolMode.OFFLINE, onBack = onBack) {
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            label = { Text("Amount, e.g. 1234567.50 or ১২৩৪৫") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = indian, onClick = { indian = true }, label = { Text("Lakh / Crore") })
            FilterChip(selected = !indian, onClick = { indian = false }, label = { Text("Million / Billion") })
        }

        if (input.isNotBlank()) {
            val amount = NumberWords.parseAmount(input)
            if (amount == null) {
                Text(
                    "Enter up to 12 digits with at most 2 decimals.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                val shown = Finance.inr(amount.whole + amount.paise / 100.0)
                Text("₹ $shown", style = MaterialTheme.typography.headlineSmall)
                WordBlock("English (rupees)", NumberWords.rupeesEnglish(amount, indian))
                WordBlock("English (number only)", if (indian) NumberWords.indian(amount.whole) else NumberWords.international(amount.whole))
                WordBlock("বাংলা (টাকা)", NumberWords.takaBengali(amount))
                WordBlock("বাংলা (শুধু সংখ্যা)", NumberWords.bengali(amount.whole))
            }
        }
        NoteText("Useful for cheques and receipts. Check the Bengali spelling before using it in a legal document.")
    }
}
