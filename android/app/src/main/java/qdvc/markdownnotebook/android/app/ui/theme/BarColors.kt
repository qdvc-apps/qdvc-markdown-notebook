package qdvc.markdownnotebook.android.app.ui.theme

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * Colours for the app's top bars, bottom bar and system bars, worked out from
 * the theme by ThemeRepository.barColors(). Read them through [LocalBarColors]
 * rather than from MaterialTheme.colorScheme, so a theme can give the bars a
 * colour of its own (Amber's orange) without changing the page colours.
 */
data class BarColors(
    /** The bars' background. */
    val container: Color,
    /** Titles and navigation icons on the bars. */
    val content: Color,
    /** Action icons on the top bars. */
    val action: Color,
    /** The bottom bar's selection pill, and the icon drawn on it. */
    val indicator: Color,
    val onIndicator: Color,
    /** The selected tab's label, and unselected and disabled tabs. */
    val selectedLabel: Color,
    val unselected: Color,
    val disabled: Color,
) {
    /**
     * Whether the system bars need dark icons over [container]: whichever of
     * black or white icons has the higher contrast. Luminance 0.18 is where
     * the two are equal.
     */
    val wantsDarkSystemIcons: Boolean get() = container.luminance() > 0.18f

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun topAppBarColors(): TopAppBarColors = TopAppBarDefaults.topAppBarColors(
        containerColor = container,
        titleContentColor = content,
        navigationIconContentColor = content,
        actionIconContentColor = action,
    )
}

/** Provided by MarkdownNotesTheme. */
val LocalBarColors = staticCompositionLocalOf<BarColors> {
    error("LocalBarColors is provided by MarkdownNotesTheme")
}
