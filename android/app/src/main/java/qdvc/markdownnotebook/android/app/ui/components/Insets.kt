package qdvc.markdownnotebook.android.app.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.Composable

/**
 * Content insets for the Scaffold of each screen shown inside AppRoot (Browse,
 * View, Edit, Jump). Every inset edge has exactly one owner: each screen's
 * TopAppBar owns the top, AppRoot's bottom NavigationBar owns the bottom (and
 * AppRoot's imePadding() owns the keyboard), so these Scaffolds keep only the
 * left and right system-bar insets, for a landscape navigation bar. Letting them
 * add the bottom inset as well leaves a phantom gap above the bottom bar
 * (Cursed Knowledge: "A phantom gap above the bottom navigation bar").
 */
@Composable
fun screenContentInsets(): WindowInsets =
    WindowInsets.systemBars.only(WindowInsetsSides.Horizontal)
