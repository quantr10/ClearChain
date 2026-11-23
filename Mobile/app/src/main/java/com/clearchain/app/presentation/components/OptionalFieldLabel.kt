package com.clearchain.app.presentation.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.clearchain.app.R

/** A field's label, followed by "(optional)" in italics when [isOptional]. */
@Composable
fun OptionalFieldLabel(
    text: String,
    modifier: Modifier = Modifier,
    isOptional: Boolean = true,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null
) {
    val optionalMark = stringResource(R.string.label_optional)
    Text(
        text = buildAnnotatedString {
            append(text)
            if (isOptional) {
                append(" ")
                withStyle(
                    SpanStyle(
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Normal
                    )
                ) {
                    append(optionalMark)
                }
            }
        },
        modifier = modifier,
        style = style,
        color = color,
        fontWeight = fontWeight
    )
}
