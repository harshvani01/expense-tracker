package com.harshvani.expensetracker.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Shows a text from the assets. Of Markdown, it knows headings and lists. */
@Composable
fun TextPage(file: String, snackbar: SnackbarHostState, onBack: () -> Unit) {
    val context = LocalContext.current
    val paragraphs = remember(file) {
        context.assets.open(file).bufferedReader().use { it.readText() }
            .split(Regex("""\n\s*\n|\n(?=- )"""))
            .map { it.trim().replace(Regex("""\s+"""), " ") }
    }
    val listStyle = LocalTextStyle.current + TextStyle(textIndent = TextIndent(restLine = 12.sp))
    SubPage(paragraphs.first().removePrefix("# "), snackbar, onBack) {
        paragraphs.drop(1).forEach { paragraph ->
            val modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            when {
                paragraph.startsWith("## ") -> SectionTitle(paragraph.removePrefix("## "))
                paragraph.startsWith("- ") -> Text("• ${paragraph.removePrefix("- ")}", modifier, style = listStyle)
                else -> Text(paragraph, modifier)
            }
        }
    }
}
