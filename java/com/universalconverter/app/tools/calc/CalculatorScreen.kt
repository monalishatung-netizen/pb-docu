package com.universalconverter.app.tools.calc

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.universalconverter.app.core.model.ToolMode
import com.universalconverter.app.core.ui.NoteText
import com.universalconverter.app.core.ui.ToolScaffold
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun num(text: String): Double? =
    normalizeDigits(text).replace(",", "").trim().toDoubleOrNull()

private fun fmt(v: Double): String = ExprEngine.format(v)

@Composable
private fun NumField(label: String, value: String, modifier: Modifier = Modifier.fillMaxWidth(), onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}

@Composable
private fun ResultCard(lines: List<Pair<String, String>>) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            lines.forEach { (label, value) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label, style = MaterialTheme.typography.bodyMedium)
                    Text(value, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun ErrorText(message: String) {
    if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
}

@Composable
fun CalculatorScreen(onBack: () -> Unit) {
    val modes = listOf("Scientific", "Percentage", "GST", "Discount", "EMI", "Marks & Grade", "Time")
    var mode by remember { mutableIntStateOf(0) }

    ToolScaffold(title = "Calculators", mode = ToolMode.OFFLINE, onBack = onBack) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            modes.forEachIndexed { i, name ->
                FilterChip(selected = mode == i, onClick = { mode = i }, label = { Text(name) })
            }
        }
        when (mode) {
            0 -> ScientificCalc()
            1 -> PercentageCalc()
            2 -> GstCalc()
            3 -> DiscountCalc()
            4 -> EmiCalc()
            5 -> MarksCalc()
            else -> TimeCalc()
        }
    }
}

// ---------------------------------------------------------------------------------------------
@Composable
private fun ScientificCalc() {
    var expr by remember { mutableStateOf("") }
    var degrees by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    val history = remember { mutableStateListOf<String>() }
    val clipboard = LocalClipboardManager.current

    val preview = remember(expr, degrees) {
        if (expr.isBlank()) "" else runCatching { fmt(ExprEngine.evaluate(expr, degrees)) }.getOrElse { "" }
    }

    fun calculate() {
        runCatching { fmt(ExprEngine.evaluate(expr, degrees)) }
            .onSuccess { r ->
                history.add(0, "$expr = $r")
                if (history.size > 10) history.removeAt(history.size - 1)
                expr = r
                error = ""
            }
            .onFailure { error = it.message ?: "Error" }
    }

    fun press(label: String) {
        error = ""
        when (label) {
            "sin", "cos", "tan", "ln", "log" -> expr += "$label("
            "√" -> expr += "√("
            "⌫" -> expr = expr.dropLast(1)
            "AC" -> expr = ""
            "=" -> calculate()
            else -> expr += label
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = degrees, onClick = { degrees = true }, label = { Text("Degrees") })
        FilterChip(selected = !degrees, onClick = { degrees = false }, label = { Text("Radians") })
    }
    OutlinedTextField(
        value = expr,
        onValueChange = { expr = it; error = "" },
        label = { Text("Expression") },
        modifier = Modifier.fillMaxWidth(),
        textStyle = MaterialTheme.typography.titleLarge
    )
    if (error.isNotBlank()) ErrorText(error)
    else if (preview.isNotBlank() && preview != expr) Text("= $preview", style = MaterialTheme.typography.headlineSmall)

    val rows = listOf(
        listOf("sin", "cos", "tan", "ln", "log"),
        listOf("√", "^", "(", ")", "!"),
        listOf("7", "8", "9", "÷", "⌫"),
        listOf("4", "5", "6", "×", "AC"),
        listOf("1", "2", "3", "−", "π"),
        listOf("0", ".", "%", "+", "=")
    )
    rows.forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            row.forEach { label ->
                if (label == "=") {
                    Button(
                        onClick = { press(label) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 14.dp)
                    ) { Text(label) }
                } else {
                    FilledTonalButton(
                        onClick = { press(label) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 14.dp)
                    ) { Text(label) }
                }
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { clipboard.setText(AnnotatedString(if (preview.isNotBlank()) preview else expr)) }) { Text("Copy result") }
        if (history.isNotEmpty()) OutlinedButton(onClick = { history.clear() }) { Text("Clear history") }
    }
    history.forEach { line ->
        Text(
            line,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expr = line.substringBefore(" =") }
                .padding(vertical = 4.dp)
        )
    }
    NoteText("Also type: e, pi, mod, log2, sqrt, cbrt, abs, exp, floor, ceil, round. Examples: 2(3+4), 5!, 200 mod 7, 50% , sin(30). Bengali digits work too.")
}

// ---------------------------------------------------------------------------------------------
@Composable
private fun PercentageCalc() {
    val labels = listOf("A% of B", "A is what % of B", "% change A → B", "Add / subtract A% on B")
    var mode by remember { mutableIntStateOf(0) }
    var a by remember { mutableStateOf("") }
    var b by remember { mutableStateOf("") }

    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, l -> FilterChip(selected = mode == i, onClick = { mode = i }, label = { Text(l) }) }
    }
    NumField(if (mode == 3) "A (percent)" else "A", a) { a = it }
    NumField("B", b) { b = it }

    val x = num(a)
    val y = num(b)
    if (x != null && y != null) {
        when (mode) {
            0 -> ResultCard(listOf("${fmt(x)}% of ${fmt(y)}" to fmt(x * y / 100.0)))
            1 -> if (y == 0.0) ErrorText("B cannot be zero") else
                ResultCard(listOf("${fmt(x)} out of ${fmt(y)}" to fmt(x / y * 100.0) + "%"))
            2 -> if (x == 0.0) ErrorText("A cannot be zero") else {
                val change = (y - x) / x * 100.0
                ResultCard(listOf((if (change >= 0) "Increase" else "Decrease") to fmt(kotlin.math.abs(change)) + "%"))
            }
            else -> ResultCard(
                listOf(
                    "${fmt(y)} + ${fmt(x)}%" to fmt(y * (1 + x / 100.0)),
                    "${fmt(y)} − ${fmt(x)}%" to fmt(y * (1 - x / 100.0))
                )
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
@Composable
private fun GstCalc() {
    var amount by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf("18") }
    var inclusive by remember { mutableStateOf(false) }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = !inclusive, onClick = { inclusive = false }, label = { Text("Add GST") })
        FilterChip(selected = inclusive, onClick = { inclusive = true }, label = { Text("Remove GST") })
    }
    NumField(if (inclusive) "Amount including GST (₹)" else "Amount before GST (₹)", amount) { amount = it }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("5", "12", "18", "28").forEach { r ->
            FilterChip(selected = rate == r, onClick = { rate = r }, label = { Text("$r%") })
        }
    }
    NumField("GST rate (%)", rate) { rate = it }

    val a = num(amount)
    val r = num(rate)
    if (a != null && r != null && a >= 0 && r >= 0) {
        val g = Finance.gst(a, r, inclusive)
        ResultCard(
            listOf(
                "Amount before GST" to "₹ " + Finance.inr(g.base),
                "CGST (${fmt(r / 2)}%)" to "₹ " + Finance.inr(g.gst / 2),
                "SGST (${fmt(r / 2)}%)" to "₹ " + Finance.inr(g.gst / 2),
                "Total GST (IGST for other states)" to "₹ " + Finance.inr(g.gst),
                "Amount including GST" to "₹ " + Finance.inr(g.total)
            )
        )
    }
    NoteText("Enter the rate that applies to your item. CGST + SGST apply inside a state, IGST between states.")
}

// ---------------------------------------------------------------------------------------------
@Composable
private fun DiscountCalc() {
    var price by remember { mutableStateOf("") }
    var d1 by remember { mutableStateOf("") }
    var d2 by remember { mutableStateOf("") }

    NumField("Original price (₹)", price) { price = it }
    NumField("Discount (%)", d1) { d1 = it }
    NumField("Extra discount (%) – optional", d2) { d2 = it }

    val p = num(price)
    val first = num(d1) ?: 0.0
    val second = if (d2.isBlank()) 0.0 else num(d2)
    if (p != null && second != null && p >= 0 && first in 0.0..100.0 && second in 0.0..100.0) {
        val finalPrice = p * (1 - first / 100.0) * (1 - second / 100.0)
        val saved = p - finalPrice
        val effective = if (p == 0.0) 0.0 else saved / p * 100.0
        ResultCard(
            listOf(
                "You pay" to "₹ " + Finance.inr(finalPrice),
                "You save" to "₹ " + Finance.inr(saved),
                "Overall discount" to fmt(effective) + "%"
            )
        )
    }
}

// ---------------------------------------------------------------------------------------------
@Composable
private fun EmiCalc() {
    var principal by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf("") }
    var tenure by remember { mutableStateOf("") }
    var years by remember { mutableStateOf(true) }

    NumField("Loan amount (₹)", principal) { principal = it }
    NumField("Interest rate (% per year)", rate) { rate = it }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = years, onClick = { years = true }, label = { Text("Years") })
        FilterChip(selected = !years, onClick = { years = false }, label = { Text("Months") })
    }
    NumField(if (years) "Tenure (years)" else "Tenure (months)", tenure) { tenure = it }

    val p = num(principal)
    val r = num(rate)
    val t = num(tenure)
    if (p != null && r != null && t != null && p > 0 && r >= 0 && t > 0) {
        val months = Math.round(if (years) t * 12 else t).toInt()
        val result = runCatching {
            val emi = Finance.emi(p, r, months)
            Triple(emi, emi * months, Finance.schedule(p, r, months, 12))
        }
        val data = result.getOrNull()
        if (data != null) {
            val emi = data.first
            val total = data.second
            val rows = data.third
            ResultCard(
                listOf(
                    "Monthly EMI" to "₹ " + Finance.inr(emi),
                    "Total interest" to "₹ " + Finance.inr(total - p),
                    "Total payment" to "₹ " + Finance.inr(total),
                    "Number of EMIs" to months.toString()
                )
            )
            Text("First ${rows.size} month(s)", style = MaterialTheme.typography.titleSmall)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.horizontalScroll(rememberScrollState()).padding(12.dp)) {
                    Text(
                        String.format(Locale.US, "%-3s %12s %12s %14s", "#", "Interest", "Principal", "Balance"),
                        fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall
                    )
                    rows.forEach { row ->
                        Text(
                            String.format(
                                Locale.US, "%-3d %12s %12s %14s", row.month,
                                Finance.inr(row.interest), Finance.inr(row.principal), Finance.inr(row.balance)
                            ),
                            fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        } else {
            ErrorText(result.exceptionOrNull()?.message ?: "Check the numbers")
        }
    }
}

// ---------------------------------------------------------------------------------------------
private data class Subject(val name: String, val got: String, val max: String)

@Composable
private fun MarksCalc() {
    val subjects = remember {
        mutableStateListOf(Subject("", "", "100"), Subject("", "", "100"), Subject("", "", "100"))
    }
    var pass by remember { mutableStateOf("33") }

    subjects.forEachIndexed { idx, s ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = s.name,
                onValueChange = { subjects[idx] = s.copy(name = it) },
                label = { Text("Subject ${idx + 1}") },
                singleLine = true,
                modifier = Modifier.weight(1.4f)
            )
            NumField("Marks", s.got, Modifier.weight(1f)) { subjects[idx] = s.copy(got = it) }
            NumField("Out of", s.max, Modifier.weight(1f)) { subjects[idx] = s.copy(max = it) }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { subjects.add(Subject("", "", "100")) }) { Text("Add subject") }
        if (subjects.size > 1) OutlinedButton(onClick = { subjects.removeAt(subjects.size - 1) }) { Text("Remove last") }
    }
    NumField("Pass mark (%)", pass) { pass = it }

    var got = 0.0
    var max = 0.0
    val failed = ArrayList<String>()
    val passPercent = num(pass) ?: 33.0
    var counted = 0
    subjects.forEachIndexed { idx, s ->
        val g = num(s.got)
        val m = num(s.max)
        if (g != null && m != null && m > 0) {
            got += g
            max += m
            counted++
            if (g / m * 100.0 < passPercent) failed.add(s.name.ifBlank { "Subject ${idx + 1}" })
        }
    }
    if (counted > 0 && max > 0) {
        val percent = got / max * 100.0
        ResultCard(
            listOf(
                "Total" to fmt(got) + " / " + fmt(max),
                "Percentage" to String.format(Locale.US, "%.2f%%", percent),
                "Grade" to Finance.gradeFor(percent, passPercent),
                "Result" to Finance.divisionFor(percent, passPercent)
            )
        )
        if (failed.isNotEmpty()) ErrorText("Below the pass mark in: " + failed.joinToString(", "))
    }
    NoteText("Grades and divisions differ between boards and universities. Use this as a quick estimate.")
}

// ---------------------------------------------------------------------------------------------
private fun parseTime(text: String): LocalTime? {
    val t = normalizeDigits(text).trim()
    val m = Regex("^(\\d{1,2})[:.](\\d{2})\\s*([aApP][mM])?$").find(t) ?: return null
    var h = m.groupValues[1].toInt()
    val min = m.groupValues[2].toInt()
    val ampm = m.groupValues[3].lowercase()
    if (ampm.isNotEmpty()) {
        if (h < 1 || h > 12) return null
        if (ampm == "pm" && h < 12) h += 12
        if (ampm == "am" && h == 12) h = 0
    }
    if (h > 23 || min > 59) return null
    return LocalTime.of(h, min)
}

private val timeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH)

@Composable
private fun TimeCalc() {
    var between by remember { mutableStateOf(false) }
    var start by remember { mutableStateOf("") }
    var end by remember { mutableStateOf("") }
    var days by remember { mutableStateOf("") }
    var hours by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf("") }
    var subtract by remember { mutableStateOf(false) }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = !between, onClick = { between = false }, label = { Text("Add / subtract") })
        FilterChip(selected = between, onClick = { between = true }, label = { Text("Time between") })
    }
    OutlinedTextField(
        value = start, onValueChange = { start = it }, singleLine = true,
        label = { Text(if (between) "From (e.g. 09:30 or 9:30 PM)" else "Start time (e.g. 09:30 or 9:30 PM)") },
        modifier = Modifier.fillMaxWidth()
    )
    val s = parseTime(start)

    if (between) {
        OutlinedTextField(
            value = end, onValueChange = { end = it }, singleLine = true,
            label = { Text("To (e.g. 17:45)") }, modifier = Modifier.fillMaxWidth()
        )
        val e = parseTime(end)
        if (s != null && e != null) {
            val a = s.hour * 60 + s.minute
            val b = e.hour * 60 + e.minute
            val diff = Math.floorMod(b - a, 1440)
            ResultCard(
                listOf(
                    "Duration" to "${diff / 60} h ${diff % 60} min",
                    "In minutes" to diff.toString()
                )
            )
            if (b < a) NoteText("The end time is treated as the next day.")
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !subtract, onClick = { subtract = false }, label = { Text("Add") })
            FilterChip(selected = subtract, onClick = { subtract = true }, label = { Text("Subtract") })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField("Days", days, Modifier.weight(1f)) { days = it }
            NumField("Hours", hours, Modifier.weight(1f)) { hours = it }
            NumField("Minutes", minutes, Modifier.weight(1f)) { minutes = it }
        }
        val d = if (days.isBlank()) 0.0 else num(days)
        val h = if (hours.isBlank()) 0.0 else num(hours)
        val m = if (minutes.isBlank()) 0.0 else num(minutes)
        if (s != null && d != null && h != null && m != null) {
            val delta = Math.round(d * 1440 + h * 60 + m).toInt() * (if (subtract) -1 else 1)
            val total = s.hour * 60 + s.minute + delta
            val dayShift = Math.floorDiv(total, 1440)
            val minuteOfDay = Math.floorMod(total, 1440)
            val result = LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)
            val dayText = when {
                dayShift == 0 -> "same day"
                dayShift == 1 -> "next day"
                dayShift == -1 -> "previous day"
                dayShift > 1 -> "+$dayShift days"
                else -> "$dayShift days"
            }
            ResultCard(
                listOf(
                    "Time (12 hour)" to result.format(timeFormat),
                    "Time (24 hour)" to String.format(Locale.US, "%02d:%02d", result.hour, result.minute),
                    "Day" to dayText
                )
            )
        }
    }
}
