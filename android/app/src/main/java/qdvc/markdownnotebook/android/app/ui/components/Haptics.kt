package qdvc.markdownnotebook.android.app.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * Short tactile confirmations for the actions that change what the app is
 * showing, following the QDVC Android app specification (A9 and B14), as
 * qdvc-checklists-android does.
 *
 * Routed through [View.performHapticFeedback] rather than the
 * [android.os.Vibrator] for three reasons: it honours the system's own
 * touch-feedback setting, so a person who has turned haptics off is not
 * overridden; it needs no `VIBRATE` permission; and it does nothing, quietly,
 * on a device with no vibrator.
 *
 * Call it where the person acts (the click handler), never from the ViewModel:
 * the same ViewModel call can be reached in other ways, and only a real tap
 * should buzz. Feedback marks a change, not a touch: opening a menu, scrolling,
 * typing, a dialog's Cancel and a disabled control all stay silent.
 *
 * Get one with [rememberHaptics].
 */
class Haptics(private val view: View) {

    // Roughly, the platform maps these to three intensities:
    //   CONTEXT_CLICK / CLOCK_TICK -> a faint tick
    //   VIRTUAL_KEY / KEYBOARD_TAP -> a normal click, as used for button presses
    //   LONG_PRESS                 -> a heavy click
    // If a sensation below needs more or less weight, move it a rung. Don't use
    // CONTEXT_CLICK for taps: on many phones it is barely perceptible, so the
    // app feels broken next to every other app.

    /** A tap that navigates, presses a button, or toggles a state. */
    fun tap() = perform(HapticFeedbackConstants.VIRTUAL_KEY)

    /**
     * One notch of a continuous gesture, such as a swipe crossing the point
     * where it reveals Close. The faintest effect, since it can repeat; call it
     * only when a boundary is crossed, never on every movement.
     */
    fun step() = perform(HapticFeedbackConstants.CLOCK_TICK)

    /**
     * An action going through: a confirmation accepted, a note created or
     * closed, or a mode entered. Weightier than a tap, so committing feels
     * different from merely tapping.
     */
    fun confirm() = perform(
        r(HapticFeedbackConstants.CONFIRM, HapticFeedbackConstants.LONG_PRESS)
    )

    /** Work being thrown away: unsaved edits discarded, a custom font cleared. */
    fun reject() = perform(
        r(HapticFeedbackConstants.REJECT, HapticFeedbackConstants.LONG_PRESS)
    )

    // The spec's pickUp(), drop() (GESTURE_START / GESTURE_END) aren't here:
    // this app has no drag gesture (Jump rearranges with up/down buttons). Add
    // them from the spec if one arrives.

    /** An API 30+ constant, else a minSdk-26-safe equivalent. */
    private fun r(api30: Int, fallback: Int): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) api30 else fallback

    private fun perform(constant: Int) {
        // Deliberately without FLAG_IGNORE_GLOBAL_SETTING: if haptics are off,
        // they stay off.
        view.performHapticFeedback(constant)
    }
}

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    return remember(view) { Haptics(view) }
}
