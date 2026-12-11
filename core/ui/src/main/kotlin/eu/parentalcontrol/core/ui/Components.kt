package eu.parentalcontrol.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Écran type : contenu qui défile en haut, actions collées en bas (comme les maquettes).
 * Fond clair, marges larges, pas de carte colorée.
 */
@Composable
fun AppScreen(
    modifier: Modifier = Modifier,
    topPadding: Dp = 32.dp,
    /** Fond de l'écran. Transparent quand l'écran dessine lui-même un décor dessous (accueil Parent V2). */
    background: Color = AppColors.Background,
    actions: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxSize()
            .background(background)
            .safeDrawingPadding(),
    ) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = topPadding, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
        if (actions != null) {
            Column(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 24.dp, top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = actions,
            )
        }
    }
}

@Composable
fun Eyebrow(text: String) = Text(text.uppercase(), style = AppType.Eyebrow)

@Composable
fun ScreenTitle(text: String, large: Boolean = false) =
    Text(text, style = if (large) AppType.Display else AppType.Title, modifier = Modifier.semantics { heading() })

@Composable
fun BodyText(text: String, modifier: Modifier = Modifier, strong: Boolean = false) =
    Text(text, style = if (strong) AppType.BodyLarge else AppType.Body, modifier = modifier)

@Composable
fun SmallText(text: String, modifier: Modifier = Modifier) = Text(text, style = AppType.Small, modifier = modifier)

/** Bouton principal : fond encre, texte blanc. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(26.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = AppColors.Ink,
            contentColor = Color.White,
            disabledContainerColor = AppColors.Line,
            disabledContentColor = AppColors.InkMuted,
        ),
        elevation = null,
    ) { Text(text, style = AppType.Button) }
}

/** Bouton secondaire : fond blanc, trait fin turquoise, texte encre. */
@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.5.dp, if (enabled) AppColors.Accent else AppColors.Line),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = AppColors.Surface, contentColor = AppColors.Ink),
    ) { Text(text, style = AppType.Button) }
}

/** Lien texte discret (« Renvoyer le code », « Je refuse pour l'instant »). */
@Composable
fun TextLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .heightIn(min = 44.dp)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) { Text(text, style = AppType.Body.copy(color = AppColors.Ink)) }
}

/** « ‹ Retour » en haut d'écran. */
@Composable
fun BackLink(text: String = "Retour", onClick: () -> Unit) = TextLink("‹ $text", onClick)

/** Titre de section en petites capitales suivi d'une ligne fine. */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(), style = AppType.Section, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f).height(1.dp).background(AppColors.SectionLine))
    }
}

@Composable
fun ThinDivider(modifier: Modifier = Modifier) =
    Box(modifier.fillMaxWidth().height(1.dp).background(AppColors.Line))

/** Ligne de réglage cliquable : libellé, valeur à droite, chevron, ligne fine dessous. */
@Composable
fun NavRow(label: String, onClick: () -> Unit, value: String? = null) {
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = AppType.Row, modifier = Modifier.weight(1f))
            if (value != null) Text(value, style = AppType.Small, modifier = Modifier.padding(start = 12.dp))
            Text("›", style = AppType.Row, modifier = Modifier.padding(start = 10.dp))
        }
        ThinDivider()
    }
}

/** Ligne d'information non cliquable : libellé à gauche, valeur à droite. */
@Composable
fun InfoRow(label: String, value: String) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(label, style = AppType.Body, modifier = Modifier.weight(1f))
            Text(value, style = AppType.Row, textAlign = TextAlign.End, modifier = Modifier.weight(1.4f))
        }
        ThinDivider()
    }
}

/** Interrupteur avec description, sur une ligne fine. */
@Composable
fun ToggleRow(label: String, description: String?, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = AppType.Row, modifier = Modifier.weight(1f))
            Switch(
                checked = checked,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = AppColors.Accent,
                    checkedBorderColor = AppColors.Accent,
                    uncheckedThumbColor = AppColors.GreyDot,
                    uncheckedTrackColor = AppColors.Track,
                    uncheckedBorderColor = AppColors.Track,
                ),
            )
        }
        if (description != null) SmallText(description)
        Spacer(Modifier.height(4.dp))
        ThinDivider()
    }
}

/** Option exclusive présentée en carte à trait fin (Sensibilité, Notifications). */
@Composable
fun RadioOption(label: String, description: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .border(1.5.dp, if (selected) AppColors.Accent else AppColors.Line, RoundedCornerShape(16.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.padding(top = 2.dp).size(22.dp).border(1.5.dp, AppColors.Ink, CircleShape),
            contentAlignment = Alignment.Center,
        ) { if (selected) Box(Modifier.size(12.dp).background(AppColors.Ink, CircleShape)) }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = AppType.RowStrong)
            SmallText(description)
        }
    }
}

/** Pastille à trait fin, remplie de turquoise pâle quand elle est choisie. */
@Composable
fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .heightIn(min = 44.dp)
            .background(if (selected) AppColors.AccentPale else AppColors.Surface, RoundedCornerShape(22.dp))
            .border(1.dp, if (selected) AppColors.Accent else AppColors.Line, RoundedCornerShape(22.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = AppType.Body.copy(color = AppColors.Ink)) }
}

@Composable
fun Dot(color: Color, size: Dp = 10.dp, modifier: Modifier = Modifier) =
    Box(modifier.size(size).background(color, CircleShape))

/** Pastille de gravité : orange (problème) ou gris. Texte toujours encre. */
@Composable
fun StatusPill(text: String, problem: Boolean) {
    Box(
        Modifier
            .background(if (problem) AppColors.Problem else AppColors.Grey, RoundedCornerShape(12.dp))
            .padding(PaddingValues(horizontal = 10.dp, vertical = 3.dp)),
    ) { Text(text, style = AppType.Small.copy(color = AppColors.Ink)) }
}

/** Encadré à trait fin (pas d'aplat) pour une information importante : numéro d'aide, statut. */
@Composable
fun OutlinedBox(modifier: Modifier = Modifier, accent: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .border(1.dp, if (accent) AppColors.Accent else AppColors.Line, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

data class TabItem(val label: String, val icon: ImageVector, val selected: Boolean, val onClick: () -> Unit)

/** Barre d'onglets du bas : icônes au trait, ligne fine au-dessus. */
@Composable
fun BottomTabs(items: List<TabItem>) {
    Column(Modifier.fillMaxWidth().background(AppColors.Background)) {
        ThinDivider()
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            items.forEach { item ->
                Column(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .selectable(selected = item.selected, role = Role.Tab, onClick = item.onClick),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    val color = if (item.selected) AppColors.Ink else AppColors.InkMuted
                    Image(item.icon, contentDescription = null, colorFilter = ColorFilter.tint(color), modifier = Modifier.size(24.dp))
                    Text(item.label, style = AppType.Small.copy(color = color))
                    Box(Modifier.padding(top = 4.dp).width(24.dp).height(2.dp).background(if (item.selected) AppColors.Accent else Color.Transparent))
                }
            }
        }
    }
}
