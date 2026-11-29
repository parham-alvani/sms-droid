package me.parham1995.sms.ui

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow

/**
 * A [TextFieldState] for a text that a ViewModel owns. The model's value goes into the
 * field when it differs (the model clears the search or the draft from code), and each
 * edit goes back to the model one frame later through [snapshotFlow].
 * The search filter and the draft do not need the edit in the same frame.
 */
@Composable
fun rememberSyncedTextFieldState(
    value: String,
    onValueChange: (String) -> Unit,
): TextFieldState {
    val state = rememberTextFieldState(value)
    val onChange by rememberUpdatedState(onValueChange)
    // The last text sent to the model. Its echo must not move the field back while the
    // person types on.
    val sent = remember { arrayOf(value) }
    LaunchedEffect(value) {
        if (value != sent[0] && state.text.toString() != value) {
            sent[0] = value
            state.setTextAndPlaceCursorAtEnd(value)
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { text ->
            sent[0] = text
            onChange(text)
        }
    }
    return state
}

/** Drops every character that is not a digit, also from pasted text. */
val DigitsOnly =
    InputTransformation {
        val text = asCharSequence()
        if (!text.all(Char::isDigit)) replace(0, length, text.filter(Char::isDigit))
    }
