package com.universalconverter.app.tools.calc

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.universalconverter.app.core.model.ToolMode
import com.universalconverter.app.core.ui.NoteText
import com.universalconverter.app.core.ui.ToolScaffold

@Composable
private fun UnitPicker(label: String, units: List<UnitDef>, selected: Int, modifier: Modifier, onPick: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text(units[selected].name, maxLines = 1)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            units.forEachIndexed { i, u ->
                DropdownMenuItem(
                    text = { Text(u.name) },
                    onClick = {
                        onPick(i)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun UnitConvertScreen(onBack: () -> Unit) {
    var catIndex by remember { mutableIntStateOf(0) }
    var fromIndex by remember { mutableIntStateOf(0) }
    var toIndex by remember { mutableIntStateOf(1) }
    var value by remember { mutableStateOf("1") }

    val cat = Units.categories[catIndex]
    val from = cat.units[fromIndex.coerceIn(0, cat.units.size - 1)]
    val to = cat.units[toIndex.coerceIn(0, cat.units.size - 1)]

    ToolScaffold(title = "Unit Converter", mode = ToolMode.OFFLINE, onBack = onBack) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Units.categories.forEachIndexed { i, c ->
                FilterChip(
                    selected = catIndex == i,
                    onClick = {
                        catIndex = i
                        fromIndex = 0
                        toIndex = 1
                    },
                    label = { Text(c.name) }
                )
            }
        }

        OutlinedTextField(
            value = value,
            onValueChange = { value = it },
            label = { Text("Value") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            UnitPicker("From", cat.units, fromIndex.coerceIn(0, cat.units.size - 1), Modifier.weight(1f)) { fromIndex = it }
            OutlinedButton(onClick = {
                val t = fromIndex
                fromIndex = toIndex
                toIndex = t
            }) { Text("⇄") }
            UnitPicker("To", cat.units, toIndex.coerceIn(0, cat.units.size - 1), Modifier.weight(1f)) { toIndex = it }
        }

        val x = normalizeDigits(value).replace(",", "").trim().toDoubleOrNull()
        if (x == null) {
            if (value.isNotBlank()) Text("Enter a valid number", color = MaterialTheme.colorScheme.error)
        } else {
            Text(
                "${ExprEngine.format(x)} ${from.name} = ${ExprEngine.format(Units.convert(cat, from, to, x))} ${to.name}",
                style = MaterialTheme.typography.titleLarge
            )
            Text("All ${cat.name.lowercase()} units", style = MaterialTheme.typography.titleSmall)
            cat.units.forEach { u ->
                if (u !== from) {
                    Text(
                        "${ExprEngine.format(Units.convert(cat, from, u, x))}  ${u.name}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
        if (cat.note.isNotBlank()) NoteText(cat.note)
    }
}
