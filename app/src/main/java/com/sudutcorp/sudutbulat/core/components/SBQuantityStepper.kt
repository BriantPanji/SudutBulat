package com.sudutcorp.sudutbulat.core.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor

@Composable
fun SBQuantityStepper(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    heightDp: Int = 38,
    fieldWidthDp: Int = 52
) {
    val current = value.toIntOrNull() ?: 0
    val buttonWidth = (heightDp - 2).coerceAtLeast(36).dp
    val height = heightDp.dp

    Surface(
        modifier = modifier.height(height),
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        border = BorderStroke(1.dp, SBColor.Grey_200)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(buttonWidth, height)
                    .clickable(enabled = current > 0) {
                        val next = (current - 1).coerceAtLeast(0)
                        onValueChange(if (next == 0) "" else next.toString())
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "−",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (current > 0) SBColor.Grey_700 else SBColor.Grey_300
                )
            }

            Box(
                modifier = Modifier
                    .width(fieldWidthDp.dp)
                    .height(height)
                    .background(SBColor.Grey_100.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = { onValueChange(it.filter(Char::isDigit).take(5)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = TextStyle(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Grey_700,
                        textAlign = TextAlign.Center
                    ),
                    cursorBrush = SolidColor(SBColor.Primary_550),
                    decorationBox = { innerTextField ->
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (value.isEmpty()) {
                                Text(
                                    text = "0",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = SBColor.Grey_400
                                )
                            }
                            innerTextField()
                        }
                    }
                )
            }

            Box(
                modifier = Modifier
                    .size(buttonWidth, height)
                    .clickable { onValueChange((current + 1).toString()) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = SBColor.Primary_550
                )
            }
        }
    }
}
