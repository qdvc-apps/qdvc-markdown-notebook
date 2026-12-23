package qdvc.markdownnotebook.android.app.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import qdvc.markdownnotebook.android.app.model.CustomFontSet
import qdvc.markdownnotebook.android.app.model.FontSizes
import qdvc.markdownnotebook.android.app.model.FontVariant
import qdvc.markdownnotebook.android.app.model.ThemeMode
import qdvc.markdownnotebook.android.app.model.ThemeSpec
import qdvc.markdownnotebook.android.app.ui.components.rememberHaptics
import qdvc.markdownnotebook.android.app.ui.theme.LocalBarColors
import qdvc.markdownnotebook.android.app.util.CustomFont
import qdvc.markdownnotebook.android.app.util.SystemFont

/** Sentinel id meaning "use the app's default (monospace)". */
const val DEFAULT_FONT_ID = "__default__"

/** Sentinel id meaning "use this tab's custom font set". */
const val CUSTOM_FONT_ID = "__custom__"

private enum class SettingsPage {
    ROOT, APPEARANCE, LIGHT_STYLE, DARK_STYLE, VIEW_FONT, EDIT_FONT, VIEW_CUSTOM, EDIT_CUSTOM
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    lightThemes: List<ThemeSpec>,
    darkThemes: List<ThemeSpec>,
    lightThemeId: String,
    darkThemeId: String,
    systemFonts: List<SystemFont>,
    viewFontId: String?,
    editFontId: String?,
    viewCustomSet: CustomFontSet,
    editCustomSet: CustomFontSet,
    viewCustomFont: CustomFont?,
    editCustomFont: CustomFont?,
    viewFontSize: Float,
    editFontSize: Float,
    onThemeMode: (ThemeMode) -> Unit,
    onLightThemeId: (String) -> Unit,
    onDarkThemeId: (String) -> Unit,
    onViewFontId: (String) -> Unit,
    onEditFontId: (String) -> Unit,
    onFontSize: (forView: Boolean, sizeSp: Float?) -> Unit,
    onSelectCustom: (forView: Boolean) -> Unit,
    onPickCustomVariant: (forView: Boolean, variant: FontVariant) -> Unit,
    onClearCustomVariant: (forView: Boolean, variant: FontVariant) -> Unit,
    onClose: () -> Unit,
) {
    var page by remember { mutableStateOf(SettingsPage.ROOT) }
    // A tap for opening a page, changing a value or picking a font file, reject
    // for clearing a custom font. Choosing the option that's already selected
    // changes nothing, so it stays silent; so does system back (see Haptics).
    val haptics = rememberHaptics()
    val openPage: (SettingsPage) -> Unit = { haptics.tap(); page = it }
    val changed: (Boolean) -> Unit = { isNew -> if (isNew) haptics.tap() }

    // The single back action, shared by the toolbar button and the Android
    // system back button so they always behave identically: step up one
    // settings level, or close Settings when already at the root.
    val goBack = {
        page = when (page) {
            SettingsPage.ROOT -> { onClose(); SettingsPage.ROOT }
            SettingsPage.APPEARANCE -> SettingsPage.ROOT
            SettingsPage.LIGHT_STYLE -> SettingsPage.ROOT
            SettingsPage.DARK_STYLE -> SettingsPage.ROOT
            SettingsPage.VIEW_FONT -> SettingsPage.ROOT
            SettingsPage.EDIT_FONT -> SettingsPage.ROOT
            SettingsPage.VIEW_CUSTOM -> SettingsPage.VIEW_FONT
            SettingsPage.EDIT_CUSTOM -> SettingsPage.EDIT_FONT
        }
    }

    // System back mirrors the toolbar back exactly (see goBack).
    BackHandler(enabled = true) { goBack() }

    val title = when (page) {
        SettingsPage.ROOT -> "Settings"
        SettingsPage.APPEARANCE -> "Appearance"
        SettingsPage.LIGHT_STYLE -> "Light Mode Style"
        SettingsPage.DARK_STYLE -> "Dark Mode Style"
        SettingsPage.VIEW_FONT -> "View Font"
        SettingsPage.EDIT_FONT -> "Edit Font"
        SettingsPage.VIEW_CUSTOM -> "Custom View Font"
        SettingsPage.EDIT_CUSTOM -> "Custom Edit Font"
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = { haptics.tap(); goBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = LocalBarColors.current.topAppBarColors(),
            )
        },
    ) { padding ->
        // Slide between the settings root and its submenus, matching the Browse
        // navigation animation: entering a submenu slides in from the right,
        // going back slides in from the left.
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                val deeper = settingsDepth(targetState) > settingsDepth(initialState)
                val spec = if (deeper) {
                    (slideInHorizontally(tween(280)) { it } + fadeIn()) togetherWith
                        (slideOutHorizontally(tween(280)) { -it / 4 } + fadeOut())
                } else {
                    (slideInHorizontally(tween(280)) { -it / 4 } + fadeIn()) togetherWith
                        (slideOutHorizontally(tween(280)) { it } + fadeOut())
                }
                // Snap container size so pages of different heights slide straight
                // across rather than drifting diagonally from a corner.
                spec.using(SizeTransform(clip = false) { _, _ -> snap() })
            },
            label = "settingsTransition",
            modifier = Modifier.fillMaxSize().padding(padding),
        ) { current ->
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                when (current) {
                    SettingsPage.ROOT -> {
                        SectionHeader("Display")
                        NavRow(
                            icon = { Icon(Icons.Filled.DarkMode, null, tint = MaterialTheme.colorScheme.primary) },
                            title = "Appearance",
                            subtitle = themeMode.label,
                            onClick = { openPage(SettingsPage.APPEARANCE) },
                        )
                        NavRow(
                            icon = { Icon(Icons.Filled.LightMode, null, tint = MaterialTheme.colorScheme.primary) },
                            title = "Light Mode Style",
                            subtitle = lightThemes.firstOrNull { it.id == lightThemeId }?.name ?: lightThemeId,
                            onClick = { openPage(SettingsPage.LIGHT_STYLE) },
                        )
                        NavRow(
                            icon = { Icon(Icons.Filled.Contrast, null, tint = MaterialTheme.colorScheme.primary) },
                            title = "Dark Mode Style",
                            subtitle = darkThemes.firstOrNull { it.id == darkThemeId }?.name ?: darkThemeId,
                            onClick = { openPage(SettingsPage.DARK_STYLE) },
                        )
                        SectionHeader("Fonts")
                        NavRow(
                            icon = { Icon(Icons.Filled.Visibility, null, tint = MaterialTheme.colorScheme.primary) },
                            title = "View Font",
                            subtitle = fontDisplayName(viewFontId, systemFonts),
                            onClick = { openPage(SettingsPage.VIEW_FONT) },
                        )
                        NavRow(
                            icon = { Icon(Icons.Filled.Edit, null, tint = MaterialTheme.colorScheme.primary) },
                            title = "Edit Font",
                            subtitle = fontDisplayName(editFontId, systemFonts),
                            onClick = { openPage(SettingsPage.EDIT_FONT) },
                        )
                        SectionHeader("Font size")
                        FontSizeRow(
                            title = "View Font Size",
                            sizeSp = viewFontSize,
                            onSet = { haptics.tap(); onFontSize(true, it) },
                            onReset = { haptics.tap(); onFontSize(true, null) },
                        )
                        FontSizeRow(
                            title = "Edit Font Size",
                            sizeSp = editFontSize,
                            onSet = { haptics.tap(); onFontSize(false, it) },
                            onReset = { haptics.tap(); onFontSize(false, null) },
                        )
                    }

                    SettingsPage.APPEARANCE -> {
                        SectionHeader("Theme")
                        ThemeMode.entries.forEach { mode ->
                            ChoiceRow(
                                label = mode.label,
                                selected = mode == themeMode,
                                onClick = { changed(mode != themeMode); onThemeMode(mode) },
                            )
                        }
                    }

                    SettingsPage.LIGHT_STYLE -> {
                        SectionHeader("When light mode is active")
                        lightThemes.forEach { theme ->
                            ChoiceRow(
                                label = theme.name,
                                selected = theme.id == lightThemeId,
                                onClick = { changed(theme.id != lightThemeId); onLightThemeId(theme.id) },
                            )
                        }
                    }

                    SettingsPage.DARK_STYLE -> {
                        SectionHeader("When dark mode is active")
                        darkThemes.forEach { theme ->
                            ChoiceRow(
                                label = theme.name,
                                selected = theme.id == darkThemeId,
                                onClick = { changed(theme.id != darkThemeId); onDarkThemeId(theme.id) },
                            )
                        }
                    }

                    SettingsPage.VIEW_FONT -> {
                        FontChoiceList(
                            header = "Font for the View tab",
                            systemFonts = systemFonts,
                            selectedId = viewFontId,
                            customSet = viewCustomSet,
                            customFont = viewCustomFont,
                            onSelect = { changed(it != viewFontId); onViewFontId(it) },
                            onOpenCustom = {
                                onSelectCustom(true)
                                openPage(SettingsPage.VIEW_CUSTOM)
                            },
                        )
                    }

                    SettingsPage.EDIT_FONT -> {
                        FontChoiceList(
                            header = "Font for the Edit tab",
                            systemFonts = systemFonts,
                            selectedId = editFontId,
                            customSet = editCustomSet,
                            customFont = editCustomFont,
                            onSelect = { changed(it != editFontId); onEditFontId(it) },
                            onOpenCustom = {
                                onSelectCustom(false)
                                openPage(SettingsPage.EDIT_CUSTOM)
                            },
                        )
                    }

                    SettingsPage.VIEW_CUSTOM -> {
                        CustomFontVariants(
                            set = viewCustomSet,
                            customFont = viewCustomFont,
                            onPick = { haptics.tap(); onPickCustomVariant(true, it) },
                            onClear = { haptics.reject(); onClearCustomVariant(true, it) },
                        )
                    }

                    SettingsPage.EDIT_CUSTOM -> {
                        CustomFontVariants(
                            set = editCustomSet,
                            customFont = editCustomFont,
                            onPick = { haptics.tap(); onPickCustomVariant(false, it) },
                            onClear = { haptics.reject(); onClearCustomVariant(false, it) },
                        )
                    }
                }
            }
        }
    }
}

/** Root is depth 0; font pages depth 1; the custom-variant pages depth 2. */
private fun settingsDepth(page: SettingsPage): Int = when (page) {
    SettingsPage.ROOT -> 0
    SettingsPage.VIEW_CUSTOM, SettingsPage.EDIT_CUSTOM -> 2
    else -> 1
}

@Composable
private fun FontSizeRow(
    title: String,
    sizeSp: Float,
    onSet: (Float) -> Unit,
    onReset: () -> Unit,
) {
    val atDefault = sizeSp == FontSizes.DEFAULT
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp)
            Text(
                text = "${sizeSp.toInt()} sp" + if (atDefault) " (default)" else "",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
            )
        }
        if (!atDefault) {
            TextButton(onClick = onReset) { Text("Reset") }
        }
        IconButton(
            onClick = { onSet((sizeSp - FontSizes.STEP).coerceAtLeast(FontSizes.MIN)) },
            enabled = sizeSp > FontSizes.MIN,
        ) {
            Icon(Icons.Filled.Remove, contentDescription = "Decrease $title")
        }
        Text(
            text = sizeSp.toInt().toString(),
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 16.sp,
            modifier = Modifier.widthIn(min = 24.dp),
            textAlign = TextAlign.Center,
        )
        IconButton(
            onClick = { onSet((sizeSp + FontSizes.STEP).coerceAtMost(FontSizes.MAX)) },
            enabled = sizeSp < FontSizes.MAX,
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Increase $title")
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text.uppercase(),
        color = MaterialTheme.colorScheme.primary,
        fontSize = 12.sp,
        modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 6.dp),
    )
}

@Composable
private fun NavRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp)
            if (subtitle != null) {
                Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
        }
        Icon(
            Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
}

@Composable
private fun ChoiceRow(
    label: String,
    subtitle: String? = null,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp)
            if (subtitle != null) {
                Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
        }
        if (selected) {
            Icon(
                Icons.Filled.Check,
                contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
}

private fun fontDisplayName(id: String?, systemFonts: List<SystemFont>): String {
    if (id == null || id == DEFAULT_FONT_ID) return "Default (Monospace)"
    if (id == CUSTOM_FONT_ID) return "Custom font"
    systemFonts.firstOrNull { it.id == id }?.let { return it.displayName }
    // A system path not yet scanned; safe fallback.
    return "Default (Monospace)"
}

@Composable
private fun FontChoiceList(
    header: String,
    systemFonts: List<SystemFont>,
    selectedId: String?,
    customSet: CustomFontSet,
    customFont: CustomFont?,
    onSelect: (String) -> Unit,
    onOpenCustom: () -> Unit,
) {
    val customSelected = selectedId == CUSTOM_FONT_ID
    // Preview family for the custom row: the loaded set, or a graceful default.
    val customPreview = customFont?.fontFamily ?: FontFamily.Default

    SectionHeader(header)
    // The app default first, previewed in monospace.
    FontRow(
        name = "Default (Monospace)",
        previewFamily = FontFamily.Monospace,
        selected = selectedId == null || selectedId == DEFAULT_FONT_ID,
        onClick = { onSelect(DEFAULT_FONT_ID) },
    )
    // Custom font (opens the four-variant submenu).
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenCustom)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.FontDownload,
            contentDescription = null,
            tint = if (customSelected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(
                text = "Custom font",
                color = MaterialTheme.colorScheme.onSurface,
                fontFamily = customPreview,
                fontSize = 16.sp,
            )
            Text(
                text = if (customSet.hasAny) "Set regular, italic, bold & bold-italic files"
                else "Choose font files for each style",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
            )
        }
        if (customSelected) {
            Icon(
                Icons.Filled.Check,
                contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
        }
        Icon(
            Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

    if (systemFonts.isEmpty()) {
        Text(
            "No installed fonts found on this device.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
    } else {
        SectionHeader("Installed fonts")
        systemFonts.forEach { font ->
            FontRow(
                name = font.displayName,
                previewFamily = font.fontFamily,
                selected = font.id == selectedId,
                onClick = { onSelect(font.id) },
            )
        }
    }
}

@Composable
private fun CustomFontVariants(
    set: CustomFontSet,
    customFont: CustomFont?,
    onPick: (FontVariant) -> Unit,
    onClear: (FontVariant) -> Unit,
) {
    SectionHeader("Custom font files")
    Text(
        "Pick a .ttf file for each style. The View and Edit tabs use these for " +
            "the matching syntax-highlighted text (e.g. bold headings use Bold).",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 13.sp,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
    FontVariant.entries.forEach { variant ->
        val chosenName = set.nameFor(variant)
        val previewFamily = customFont?.fontFamily ?: FontFamily.Default
        val (weight, style) = when (variant) {
            FontVariant.REGULAR -> FontWeight.Normal to FontStyle.Normal
            FontVariant.ITALIC -> FontWeight.Normal to FontStyle.Italic
            FontVariant.BOLD -> FontWeight.Bold to FontStyle.Normal
            FontVariant.BOLD_ITALIC -> FontWeight.Bold to FontStyle.Italic
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { onPick(variant) }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.FileOpen,
                contentDescription = null,
                tint = if (chosenName != null) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text(
                    variant.label,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontFamily = if (chosenName != null) previewFamily else FontFamily.Default,
                    fontWeight = if (chosenName != null) weight else FontWeight.Normal,
                    fontStyle = if (chosenName != null) style else FontStyle.Normal,
                    fontSize = 16.sp,
                )
                Text(
                    text = chosenName ?: "Not set — tap to choose a file",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (chosenName != null) {
                IconButton(onClick = { onClear(variant) }) {
                    Icon(
                        Icons.Filled.Clear,
                        contentDescription = "Clear ${variant.label}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    }
    if (!set.hasAny) {
        Text(
            "Until at least a Regular file is set, the Custom font falls back to " +
                "the app default (monospace).",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

@Composable
private fun FontRow(
    name: String,
    previewFamily: FontFamily,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            // The name is shown in the font itself, so the list previews fonts.
            Text(
                name,
                color = MaterialTheme.colorScheme.onSurface,
                fontFamily = previewFamily,
                fontSize = 16.sp,
            )
            Text(
                "AaBbCc 0123 — the quick brown fox",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = previewFamily,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selected) {
            Icon(
                Icons.Filled.Check,
                contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
}
