package qdvc.markdownnotebook.android.app.ui.view

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import qdvc.markdownnotebook.android.app.model.FontSizes
import qdvc.markdownnotebook.android.app.model.OpenNote
import qdvc.markdownnotebook.android.app.ui.components.rememberSyntaxColors
import qdvc.markdownnotebook.android.app.util.MarkdownHighlighter
import qdvc.markdownnotebook.android.app.ui.components.screenContentInsets

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewScreen(note: OpenNote?, fontFamily: FontFamily, fontSize: Float) {
    val syntaxColors = rememberSyntaxColors()
    Scaffold(
        contentWindowInsets = screenContentInsets(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = note?.displayName ?: "No note open",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { padding ->
        if (note == null) {
            Box(Modifier.fillMaxSize().padding(padding))
            return@Scaffold
        }
        val annotated = remember(note.draftContent, syntaxColors, fontFamily, fontSize) {
            MarkdownHighlighter.highlight(
                note.draftContent,
                syntaxColors,
                fontFamily,
                render = true,
                hangingIndentFontSizeSp = fontSize,
            )
        }
        // SelectionContainer makes the read-only text selectable/copyable.
        SelectionContainer {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                Text(
                    text = annotated,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = fontFamily,
                        fontSize = fontSize.sp,
                        lineHeight = FontSizes.lineHeightFor(fontSize).sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                )
            }
        }
    }
}
