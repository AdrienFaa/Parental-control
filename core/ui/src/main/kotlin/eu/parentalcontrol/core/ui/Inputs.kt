package eu.parentalcontrol.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

/** Champ de saisie épuré : libellé au-dessus, simple ligne fine dessous. */
@Composable
fun LabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = AppType.Small)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = AppType.Row,
            cursorBrush = SolidColor(AppColors.Ink),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            decorationBox = { inner ->
                Column {
                    Box(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                        if (value.isEmpty()) Text(placeholder, style = AppType.Row.copy(color = AppColors.GreyDot))
                        inner()
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(AppColors.SectionLine))
                }
            },
        )
    }
}

/** Saisie d'un code à N chiffres, une case à trait fin par chiffre. */
@Composable
fun CodeField(value: String, onValueChange: (String) -> Unit, label: String, length: Int = 6) {
    BasicTextField(
        value = value,
        onValueChange = { v -> onValueChange(v.filter(Char::isDigit).take(length)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
        modifier = Modifier.semantics { contentDescription = label },
        decorationBox = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(length) { i ->
                    val active = i == value.length
                    Box(
                        Modifier
                            .size(width = 46.dp, height = 60.dp)
                            .border(if (active) 2.dp else 1.5.dp, if (active || i < value.length) AppColors.Accent else AppColors.Line, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) { Text(value.getOrNull(i)?.toString() ?: "", style = AppType.Headline) }
                }
            }
        },
    )
}
