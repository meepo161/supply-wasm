package org.example.project.ui.theme

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

private val ErpFieldShape = RoundedCornerShape(8.dp)

/** Поверхность формы, акцент при фокусе и отдельный фон для чтения. */
@Composable
fun erpTextFieldColors(
    readOnlyDisplay: Boolean = false
): TextFieldColors {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalBrandPalette.current
    val editableFill = if (palette.isDark) scheme.surfaceContainer else scheme.surface
    val focusedFill = if (palette.isDark) scheme.surfaceContainerHigh else scheme.surface
    val readonlyFill = if (palette.isDark) scheme.surfaceContainerLowest else scheme.surfaceContainerLow
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = if (readOnlyDisplay) readonlyFill else focusedFill,
        unfocusedContainerColor = if (readOnlyDisplay) readonlyFill else editableFill,
        disabledContainerColor = readonlyFill,
        errorContainerColor = editableFill,
        errorBorderColor = scheme.error,
        focusedBorderColor = if (readOnlyDisplay) scheme.outlineVariant else scheme.primary,
        unfocusedBorderColor = if (readOnlyDisplay) scheme.outlineVariant else scheme.outline.copy(alpha = 0.72f),
        disabledBorderColor = scheme.outlineVariant,
        focusedLabelColor = if (readOnlyDisplay) scheme.onSurfaceVariant else scheme.primary,
        unfocusedLabelColor = scheme.onSurfaceVariant,
        disabledLabelColor = scheme.onSurfaceVariant.copy(alpha = 0.78f),
        focusedTextColor = if (readOnlyDisplay) scheme.onSurfaceVariant else scheme.onSurface,
        unfocusedTextColor = if (readOnlyDisplay) scheme.onSurfaceVariant else scheme.onSurface,
        disabledTextColor = scheme.onSurfaceVariant.copy(alpha = 0.85f),
        focusedPlaceholderColor = scheme.onSurfaceVariant,
        unfocusedPlaceholderColor = scheme.onSurfaceVariant
    )
}

/**
 * Единая обёртка над `OutlinedTextField` с фирменными цветами и скруглением.
 * Поля с `readOnly = true` (например, выпадающие списки) сохраняют активный вид;
 * для нередактируемых информационных полей передавайте `readOnlyDisplay = true` или `enabled = false`.
 */
@Composable
fun OutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    readOnlyDisplay: Boolean = false,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    prefix: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    interactionSource: MutableInteractionSource? = null,
    shape: Shape = ErpFieldShape,
    colors: TextFieldColors = erpTextFieldColors(readOnlyDisplay = readOnlyDisplay)
) = androidx.compose.material3.OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    modifier = modifier,
    enabled = enabled,
    readOnly = readOnly,
    textStyle = textStyle,
    label = label,
    placeholder = placeholder,
    leadingIcon = leadingIcon,
    trailingIcon = trailingIcon,
    prefix = prefix,
    suffix = suffix,
    supportingText = supportingText,
    isError = isError,
    visualTransformation = visualTransformation,
    keyboardOptions = keyboardOptions,
    keyboardActions = keyboardActions,
    singleLine = singleLine,
    maxLines = maxLines,
    minLines = minLines,
    interactionSource = interactionSource,
    shape = shape,
    colors = colors
)

@Composable
fun OutlinedTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    readOnlyDisplay: Boolean = false,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    prefix: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    interactionSource: MutableInteractionSource? = null,
    shape: Shape = ErpFieldShape,
    colors: TextFieldColors = erpTextFieldColors(readOnlyDisplay = readOnlyDisplay)
) = androidx.compose.material3.OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    modifier = modifier,
    enabled = enabled,
    readOnly = readOnly,
    textStyle = textStyle,
    label = label,
    placeholder = placeholder,
    leadingIcon = leadingIcon,
    trailingIcon = trailingIcon,
    prefix = prefix,
    suffix = suffix,
    supportingText = supportingText,
    isError = isError,
    visualTransformation = visualTransformation,
    keyboardOptions = keyboardOptions,
    keyboardActions = keyboardActions,
    singleLine = singleLine,
    maxLines = maxLines,
    minLines = minLines,
    interactionSource = interactionSource,
    shape = shape,
    colors = colors
)
