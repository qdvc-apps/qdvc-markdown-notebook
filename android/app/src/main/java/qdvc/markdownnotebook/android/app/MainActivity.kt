package qdvc.markdownnotebook.android.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowInsetsControllerCompat
import androidx.documentfile.provider.DocumentFile
import qdvc.markdownnotebook.android.app.model.FontVariant
import qdvc.markdownnotebook.android.app.model.Tab
import qdvc.markdownnotebook.android.app.ui.browse.BrowseScreen
import qdvc.markdownnotebook.android.app.ui.components.BottomBar
import qdvc.markdownnotebook.android.app.ui.components.rememberHaptics
import qdvc.markdownnotebook.android.app.ui.edit.EditScreen
import qdvc.markdownnotebook.android.app.ui.jump.JumpScreen
import qdvc.markdownnotebook.android.app.ui.settings.SettingsScreen
import qdvc.markdownnotebook.android.app.ui.theme.LocalBarColors
import qdvc.markdownnotebook.android.app.ui.theme.MarkdownNotesTheme
import qdvc.markdownnotebook.android.app.ui.view.ViewScreen

class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()

    // Set just before launching the font picker; invoked with the picked file.
    private var onFontPicked: ((Uri) -> Unit)? = null

    // SAF folder picker. On result we persist read/write permission and add the
    // folder as a workspace.
    private val openFolder =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
            if (uri != null) {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                try {
                    contentResolver.takePersistableUriPermission(uri, flags)
                } catch (_: SecurityException) {
                }
                val name = DocumentFile.fromTreeUri(this, uri)?.name ?: uri.lastPathSegment ?: "Workspace"
                vm.addWorkspace(uri.toString(), name)
            }
        }

    // Font file picker. We accept any file and validate it as a font on copy;
    // the file is copied into app storage immediately, so no persistable URI
    // permission is needed.
    private val openFontFile =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) onFontPicked?.invoke(uri)
            onFontPicked = null
        }

    /** Launches the system file picker to choose a font file. */
    fun pickFontFile(onResult: (Uri) -> Unit) {
        onFontPicked = onResult
        // Common font MIME types plus a wildcard, since many providers report
        // fonts as application/octet-stream.
        openFontFile.launch(
            arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/octet-stream", "*/*")
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeMode by vm.themeMode.collectAsState()
            val lightTheme by vm.lightTheme.collectAsState()
            val darkThemeSpec by vm.darkTheme.collectAsState()

            MarkdownNotesTheme(
                themeMode = themeMode,
                lightTheme = lightTheme,
                darkTheme = darkThemeSpec,
            ) {
                SystemBars()
                AppRoot(
                    vm = vm,
                    onPickFolder = { openFolder.launch(null) },
                    onPickCustomVariant = { forView, variant ->
                        pickFontFile { uri ->
                            vm.setCustomFontVariant(forView, variant, uri)
                        }
                    },
                )
            }
        }
    }
}

/**
 * Themes the system bars. The status bar is coloured to match the app's top
 * app bars, and the navigation bar (back / home / menu) is coloured to match
 * the app's bottom navigation bar — both use the bar colour, so the system
 * bars blend into the app's own bars. Icons are dark or light to suit that
 * colour's luminance, so the bars never render as plain black.
 */
@Composable
private fun SystemBars() {
    val view = LocalView.current
    // The top app bars and the bottom NavigationBar all use the bar colour, so
    // a single colour matches both.
    val bars = LocalBarColors.current
    val barColor = bars.container.toArgb()
    val darkIcons = bars.wantsDarkSystemIcons
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as android.app.Activity).window
            window.statusBarColor = barColor
            window.navigationBarColor = barColor
            val controller = WindowInsetsControllerCompat(window, view)
            // "Light appearance" means dark icons, for a light bar.
            controller.isAppearanceLightStatusBars = darkIcons
            controller.isAppearanceLightNavigationBars = darkIcons
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppRoot(
    vm: AppViewModel,
    onPickFolder: () -> Unit,
    onPickCustomVariant: (forView: Boolean, variant: FontVariant) -> Unit,
) {
    val workspaces by vm.workspaces.collectAsState()
    val browse by vm.browse.collectAsState()
    val openNotes by vm.openNotes.collectAsState()
    val currentTab by vm.currentTab.collectAsState()
    val currentNoteUri by vm.currentNoteUri.collectAsState()
    val viewFontId by vm.viewFontId.collectAsState()
    val editFontId by vm.editFontId.collectAsState()
    val systemFonts by vm.systemFonts.collectAsState()
    val viewCustomSet by vm.viewCustomFontSet.collectAsState()
    val editCustomSet by vm.editCustomFontSet.collectAsState()
    val viewCustomFont by vm.viewCustomFont.collectAsState()
    val editCustomFont by vm.editCustomFont.collectAsState()

    var showSettings by remember { mutableStateOf(false) }
    val haptics = rememberHaptics()

    val currentNote = openNotes.firstOrNull { it.documentUri == currentNoteUri }
    val noteOpen = currentNoteUri != null

    if (showSettings) {
        SettingsScreen(
            themeMode = vm.themeMode.collectAsState().value,
            lightThemes = vm.lightThemes,
            darkThemes = vm.darkThemes,
            lightThemeId = vm.lightThemeId.collectAsState().value,
            darkThemeId = vm.darkThemeId.collectAsState().value,
            systemFonts = systemFonts,
            viewFontId = viewFontId,
            editFontId = editFontId,
            viewCustomSet = viewCustomSet,
            editCustomSet = editCustomSet,
            viewCustomFont = viewCustomFont,
            editCustomFont = editCustomFont,
            viewFontSize = vm.viewFontSize.collectAsState().value,
            editFontSize = vm.editFontSize.collectAsState().value,
            onThemeMode = vm::setThemeMode,
            onLightThemeId = vm::setLightThemeId,
            onDarkThemeId = vm::setDarkThemeId,
            onViewFontId = vm::setViewFontId,
            onEditFontId = vm::setEditFontId,
            onFontSize = vm::setFontSize,
            onSelectCustom = vm::selectCustomFont,
            onPickCustomVariant = onPickCustomVariant,
            onClearCustomVariant = { forView, variant ->
                vm.clearCustomFontVariant(forView, variant)
            },
            onClose = { showSettings = false },
        )
        return
    }

    // On the Browse tab, the system back button steps back through the browse
    // hierarchy (folders → overview → workspace list) instead of exiting, as
    // long as we're not already at the workspace list.
    val browseHasBack = currentTab == Tab.BROWSE && browse.mode != BrowseMode.WORKSPACES
    BackHandler(enabled = browseHasBack) { vm.browseUp() }

    // The keyboard and the bottom bar take turns at the bottom of the screen.
    // While the keyboard is up the bottom bar is hidden, and the one
    // imePadding() below lifts the content clear of the keyboard; the manifest
    // sets adjustNothing so the system doesn't resize the window as well. With
    // the bar left in place, imePadding() over-lifted the editor by the whole
    // bar plus its navigation-bar inset, leaving a big blank strip above the
    // keyboard (Cursed Knowledge: "The keyboard leaves a huge gap above it, or
    // covers the input").
    val imeVisible = WindowInsets.isImeVisible

    Scaffold(
        // Exactly one owner per inset edge: each screen's TopAppBar owns the
        // top, the NavigationBar owns the bottom, so this Scaffold adds none.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (!imeVisible) {
                BottomBar(
                    current = currentTab,
                    noteOpen = noteOpen,
                    onSelect = { tab ->
                        // A tap only when the screen changes: switching tab, or
                        // re-tapping Browse while it can step back. Re-tapping
                        // the current tab otherwise does nothing, so it stays
                        // silent, as does a disabled tab (never called).
                        if (tab == Tab.BROWSE && currentTab == Tab.BROWSE) {
                            // Re-tapping Browse while already in it returns to
                            // the workspace list.
                            if (browseHasBack) haptics.tap()
                            vm.resetBrowseToWorkspaces()
                        } else {
                            if (tab != currentTab) haptics.tap()
                            vm.selectTab(tab)
                        }
                    },
                )
            }
        },
    ) { padding ->
        // The bottom padding is the bottom bar's height (its own navigation-bar
        // inset included), or zero while the keyboard hides the bar. The top is
        // left to each screen's TopAppBar.
        Box(
            Modifier
                .fillMaxSize()
                .padding(bottom = padding.calculateBottomPadding())
                .imePadding()
        ) {
            when (currentTab) {
                Tab.BROWSE -> BrowseScreen(
                    workspaces = workspaces,
                    browse = browse,
                    onAddWorkspace = onPickFolder,
                    onRemoveWorkspace = vm::removeWorkspace,
                    onOpenWorkspace = vm::openWorkspace,
                    onOpenFolders = vm::openFolders,
                    onOpenAllNotes = vm::openAllNotes,
                    onOpenSearch = vm::openSearch,
                    onOpenIndexStatus = vm::openIndexStatus,
                    onRegenerateIndex = vm::regenerateIndex,
                    indexStatus = vm.indexStatus.collectAsState().value,
                    onOpenSubFolder = vm::openSubFolder,
                    onOpenNote = vm::openNote,
                    onOpenNoteFile = vm::openNoteFile,
                    onBrowseUp = { vm.browseUp() },
                    onCreateNote = vm::createNoteInCurrentFolder,
                    onSearchQueryChange = vm::updateSearchQuery,
                    onRunSearch = vm::runSearch,
                    onOpenSettings = { showSettings = true },
                )

                Tab.VIEW -> ViewScreen(
                    note = currentNote,
                    fontFamily = vm.fontFamilyFor(viewFontId, forView = true),
                    fontSize = vm.viewFontSize.collectAsState().value,
                )

                Tab.EDIT -> EditScreen(
                    note = currentNote,
                    fontFamily = vm.fontFamilyFor(editFontId, forView = false),
                    fontSize = vm.editFontSize.collectAsState().value,
                    onDraftChange = { draft ->
                        currentNoteUri?.let { vm.updateDraft(it, draft) }
                    },
                    onSave = { currentNoteUri?.let { vm.saveNote(it) } },
                )

                Tab.JUMP -> JumpScreen(
                    notes = openNotes,
                    currentUri = currentNoteUri,
                    onSelect = { uri ->
                        // JumpScreen taps for this itself.
                        vm.setCurrentNote(uri)
                        vm.selectTab(Tab.VIEW)
                    },
                    onCloseConfirmed = vm::closeNote,
                    onMove = vm::moveOpenNote,
                )
            }
        }
    }
}
