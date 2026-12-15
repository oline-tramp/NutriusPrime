package com.example.kthealthsync.wear.presentation.ui

import android.content.Context
import android.graphics.Typeface
import android.text.InputType
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import com.example.kthealthsync.wear.presentation.LocalWearStrings
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WearSearchBar(
    placeholder: String,
    onSubmit: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalWearStrings.current
    val currentOnSubmit by rememberUpdatedState(onSubmit)
    var isFocused by remember { mutableStateOf(false) }
    var isOpeningKeyboard by remember { mutableStateOf(false) }
    var hasImeBeenVisible by remember { mutableStateOf(false) }
    var openRequestToken by remember { mutableIntStateOf(0) }
    var editTextRef by remember { mutableStateOf<EditText?>(null) }

    val focusManager = LocalFocusManager.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val imeVisible = WindowInsets.isImeVisible
    val currentImeVisible by rememberUpdatedState(imeVisible)

    fun showKeyboard(view: EditText?) {
        val target = view ?: return
        target.isFocusable = true
        target.isFocusableInTouchMode = true
        val imm = target.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        target.requestFocus()
        imm?.showSoftInput(target, InputMethodManager.SHOW_IMPLICIT)
    }

    fun hideKeyboardAndClearFocus(view: EditText?) {
        val target = view ?: editTextRef
        if (target != null) {
            val imm = target.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(target.windowToken, 0)
            target.clearFocus()
            target.isFocusable = false
            target.isFocusableInTouchMode = false
        }
        focusManager.clearFocus(force = true)
    }

    fun requestKeyboardOpen() {
        if (!currentImeVisible) {
            isOpeningKeyboard = true
            openRequestToken++
        }
        showKeyboard(editTextRef)
    }

    fun submitCurrentQuery(view: EditText?) {
        val target = view ?: editTextRef
        val trimmed = target?.text?.toString()?.replace("\n", "")?.trim().orEmpty()
        isOpeningKeyboard = false
        hasImeBeenVisible = false
        hideKeyboardAndClearFocus(target)
        if (trimmed.isNotEmpty()) {
            target?.setText("")
            currentOnSubmit(trimmed)
        }
    }

    BackHandler(enabled = isOpeningKeyboard || isFocused) {
        isOpeningKeyboard = false
        hasImeBeenVisible = false
        hideKeyboardAndClearFocus(editTextRef)
    }

    LaunchedEffect(openRequestToken) {
        if (openRequestToken == 0) return@LaunchedEffect
        delay(450)
        if (!currentImeVisible && (isFocused || isOpeningKeyboard)) {
            showKeyboard(editTextRef)
        }
        delay(4000)
        if (!currentImeVisible && isOpeningKeyboard) {
            isOpeningKeyboard = false
            hideKeyboardAndClearFocus(editTextRef)
        }
    }

    LaunchedEffect(imeVisible) {
        if (imeVisible) {
            hasImeBeenVisible = true
            isOpeningKeyboard = false
        } else if (hasImeBeenVisible) {
            delay(180)
            val isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            if (isResumed) {
                hasImeBeenVisible = false
                isOpeningKeyboard = false
                hideKeyboardAndClearFocus(editTextRef)
            }
        }
    }

    val shape = RoundedCornerShape(22.dp)
    val borderColor = MaterialTheme.colors.primary.copy(
        alpha = if (isFocused || isOpeningKeyboard) 0.75f else 0.35f
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(Color(0xFF26262B), shape)
            .border(1.dp, borderColor, shape)
            .clickable { requestKeyboardOpen() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(20.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isOpeningKeyboard && !imeVisible) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    indicatorColor = MaterialTheme.colors.primary,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = strings.searchContentDescription,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colors.primary
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            AndroidView(
                modifier = Modifier.fillMaxWidth(),
                factory = { context ->
                    EditText(context).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                        background = null
                        setPadding(0, 0, 0, 0)
                        includeFontPadding = false
                        setTextColor(android.graphics.Color.WHITE)
                        setHintTextColor(0xFFB8B8C0.toInt())
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        hint = placeholder
                        isSingleLine = true
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        gravity = Gravity.CENTER_VERTICAL or Gravity.START
                        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
                        imeOptions = EditorInfo.IME_ACTION_SEARCH
                        isFocusable = false
                        isFocusableInTouchMode = false
                        isClickable = true

                        setOnClickListener {
                            requestKeyboardOpen()
                        }

                        setOnFocusChangeListener { _, hasFocus ->
                            if (hasFocus && !isFocused) {
                                isFocused = true
                            } else if (!hasFocus && isFocused) {
                                isFocused = false
                                isOpeningKeyboard = false
                                hasImeBeenVisible = false
                            }
                        }

                        setOnEditorActionListener { v, actionId, event ->
                            val isSubmitAction = actionId == EditorInfo.IME_ACTION_SEARCH ||
                                actionId == EditorInfo.IME_ACTION_DONE ||
                                actionId == EditorInfo.IME_ACTION_GO ||
                                actionId == EditorInfo.IME_ACTION_SEND ||
                                (event != null && event.action == KeyEvent.ACTION_DOWN && event.keyCode == KeyEvent.KEYCODE_ENTER)
                            if (isSubmitAction) {
                                submitCurrentQuery(v as? EditText)
                                true
                            } else {
                                false
                            }
                        }
                    }.also { editTextRef = it }
                },
                update = { editText ->
                    editTextRef = editText
                    if (editText.hint?.toString() != placeholder) {
                        editText.hint = placeholder
                    }
                }
            )
        }
    }
}
