package eu.parentalcontrol.parent.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import eu.parentalcontrol.core.ui.AppColors
import eu.parentalcontrol.parent.ui.motion.DropWave
import eu.parentalcontrol.parent.ui.motion.Droplets
import eu.parentalcontrol.parent.ui.motion.WordByWordTitle
import eu.parentalcontrol.parent.ui.motion.entrance
import eu.parentalcontrol.parent.ui.motion.pressScale
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import eu.parentalcontrol.core.model.AgeRange
import eu.parentalcontrol.core.presentation.Brand
import eu.parentalcontrol.core.presentation.ChildPhone
import eu.parentalcontrol.core.presentation.SetupGuideTexts
import eu.parentalcontrol.core.ui.AppScreen
import eu.parentalcontrol.core.ui.AppType
import eu.parentalcontrol.core.ui.BackLink
import eu.parentalcontrol.core.ui.BodyText
import eu.parentalcontrol.core.ui.ChoiceChip
import eu.parentalcontrol.core.ui.CodeField
import eu.parentalcontrol.core.ui.Eyebrow
import eu.parentalcontrol.core.ui.LabeledField
import eu.parentalcontrol.core.ui.OutlinedBox
import eu.parentalcontrol.core.ui.PrimaryButton
import eu.parentalcontrol.core.ui.ScreenTitle
import eu.parentalcontrol.core.ui.SecondaryButton
import eu.parentalcontrol.core.ui.SmallText
import eu.parentalcontrol.core.ui.TextLink
import eu.parentalcontrol.parent.data.FamilyChild
import eu.parentalcontrol.parent.data.PairingState
import kotlinx.coroutines.launch

/** P01 Accueil. V2 : gouttes derrière le titre, titre mot par mot, puis le texte et le bouton. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WelcomeScreen(dropsFrozenAtMs: Long? = null, onStart: () -> Unit) {
    val title = "Être prévenu quand votre enfant a vraiment besoin de vous."
    val words = title.split(' ')
    Box(Modifier.fillMaxSize().background(AppColors.Background)) {
        Droplets(DropWave.Welcome, diameter = 1000.dp, modifier = Modifier.fillMaxSize(), centerX = 0.74f, centerY = 110.dp, frozenAtMs = dropsFrozenAtMs)
        AppScreen(
            topPadding = 72.dp,
            background = Color.Transparent,
            actions = { PrimaryButton("Commencer", onStart, modifier = Modifier.entrance(250 + words.size * 80 + 350).pressScale()) },
        ) {
            Box(Modifier.entrance(0)) { Eyebrow("${Brand.NAME} Parent") }
            // Un seul texte (mêmes retours à la ligne qu'en V1), chaque mot apparaît en fondu, l'un après l'autre.
            WordByWordTitle(title, startMs = 250, stepMs = 80)
            val bodyStart = 250 + words.size * 80
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                BodyText("Vous recevez une alerte uniquement pour les sujets graves.", modifier = Modifier.entrance(bodyStart), strong = true)
                BodyText("Vous pouvez choisir de lire ou non le message concerné. Si vous le décidez, votre enfant en est informé.", modifier = Modifier.entrance(bodyStart + 100), strong = true)
                BodyText("${Brand.NAME}, un pacte entre votre enfant et vous.", modifier = Modifier.entrance(bodyStart + 200), strong = true)
            }
        }
    }
}

/** P02 Adresse e-mail. */
@Composable
fun EmailScreen(onBack: () -> Unit, requestCode: suspend (String) -> String?, onCodeSent: (String) -> Unit) {
    var email by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val valid = email.contains('@') && email.substringAfter('@').contains('.')
    AppScreen(actions = {
        PrimaryButton(if (busy) "Envoi…" else "Recevoir le code", enabled = valid && !busy, onClick = {
            busy = true
            scope.launch {
                val failure = requestCode(email.trim())
                busy = false
                error = failure
                if (failure == null) onCodeSent(email.trim())
            }
        })
    }) {
        BackLink(onClick = onBack)
        ScreenTitle("Votre adresse e-mail")
        BodyText("Nous vous envoyons un code. Pas de mot de passe à retenir.")
        LabeledField("Adresse e-mail", email, { email = it; error = null }, "prenom@exemple.fr", KeyboardType.Email)
        error?.let { SmallText(it) }
    }
}

/** P02b Code reçu par e-mail. */
@Composable
fun CodeScreen(email: String, onBack: () -> Unit, resend: suspend (String) -> String?, verify: suspend (String) -> Boolean, onSignedIn: () -> Unit) {
    var code by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    AppScreen(actions = {
        PrimaryButton("Continuer", enabled = code.length == 6, onClick = {
            scope.launch { if (verify(code)) onSignedIn() else error = true }
        })
    }) {
        BackLink(onClick = onBack)
        ScreenTitle("Saisissez le code reçu")
        BodyText("Nous l'avons envoyé à $email. Il est valable 10 minutes.")
        CodeField(code, { code = it; error = false }, label = "Code reçu par e-mail")
        if (error) SmallText("Ce code ne correspond pas. Vérifiez-le ou demandez-en un nouveau.")
        info?.let { SmallText(it) }
        TextLink("Renvoyer le code", onClick = { scope.launch { info = resend(email) ?: "Un nouveau code vient d'être envoyé." } })
    }
}

/** P03 Ajouter un enfant. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddChildScreen(canGoBack: Boolean, onBack: () -> Unit, onAdd: (String, AgeRange) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var age by rememberSaveable { mutableStateOf(AgeRange.AGE_14_15) }
    AppScreen(actions = { PrimaryButton("Associer son téléphone", enabled = name.isNotBlank(), onClick = { onAdd(name, age) }) }) {
        if (canGoBack) BackLink(onClick = onBack)
        ScreenTitle("Qui accompagnez-vous ?")
        LabeledField("Prénom de votre enfant", name, { name = it.take(30) }, "Prénom")
        Text("Âge", style = AppType.Small)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AgeRange.entries.forEach { r -> ChoiceChip(r.labelFr, selected = r == age, onClick = { age = r }) }
        }
        SmallText("Le prénom et l'âge restent sur votre téléphone, jamais sur nos serveurs.")
    }
}

/**
 * QR code d'association. Masqué tant que l'appli Enfant ne sait pas le scanner (seul le code à 6 chiffres marche) :
 * passer à true quand le scan existera côté Enfant.
 */
const val SHOW_PAIRING_QR = false

/** P04 Associer le téléphone de l'enfant : QR + code, puis comparaison des empreintes. */
@Composable
fun PairScreen(
    child: FamilyChild,
    onBack: () -> Unit,
    onConfirm: () -> Unit,
    onMismatch: () -> Unit,
    phone: ChildPhone = ChildPhone.CHILD_PHONE,
    /** Même téléphone : ouvre l'appli Enfant (code copié). Renvoie false si elle n'est pas installée. */
    onOpenChildApp: ((String) -> Boolean)? = null,
) {
    val name = child.profile.firstName
    when (val p = child.pairing) {
        is PairingState.Verify -> AppScreen(actions = {
            PrimaryButton("Les nombres sont identiques", onConfirm)
            TextLink("Ils sont différents", onMismatch)
        }) {
            ScreenTitle("Vérifiez les nombres")
            BodyText(if (phone == ChildPhone.THIS_PHONE) SetupGuideTexts.VERIFY_SAME_PHONE else "Le téléphone de $name affiche aussi ces nombres. S'ils sont identiques, l'association est sûre.")
            OutlinedBox(accent = true) {
                Text(p.fingerprint, style = AppType.BigNumber, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            }
        }
        is PairingState.Waiting -> {
            var openInfo by remember(p.code) { mutableStateOf<String?>(null) }
            AppScreen(actions = if (phone == ChildPhone.THIS_PHONE && onOpenChildApp != null) {
                {
                    SecondaryButton(SetupGuideTexts.OPEN_CHILD_APP, {
                        openInfo = if (onOpenChildApp(p.code)) SetupGuideTexts.CODE_COPIED else SetupGuideTexts.CHILD_APP_MISSING
                    })
                }
            } else null) {
                BackLink(onClick = onBack)
                ScreenTitle("Associer le téléphone de $name")
                BodyText(SetupGuideTexts.pairBody(phone, name, SHOW_PAIRING_QR))
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (SHOW_PAIRING_QR) QrCode(p.qrPayload)
                    Text(p.code.chunked(3).joinToString(" "), style = AppType.BigNumber)
                    SmallText("Valable 10 minutes. En attente de $name…")
                    openInfo?.let { SmallText(it) }
                }
            }
        }
        else -> AppScreen { BackLink(onClick = onBack); BodyText("Préparation du code…") }
    }
}

/** P05 L'enfant a refusé. */
@Composable
fun RefusedScreen(name: String, onRetry: () -> Unit, onLater: () -> Unit) {
    AppScreen(topPadding = 72.dp, actions = {
        PrimaryButton("Relancer l'association", onRetry)
        SecondaryButton("Plus tard", onLater)
    }) {
        ScreenTitle("$name ne souhaite pas commencer pour l'instant")
        BodyText("Rien n'est activé sur son téléphone. Un échange simple aide souvent : expliquez pourquoi vous proposez ${Brand.NAME}, et ce que vous ne verrez pas.")
        BodyText("Vous pourrez relancer l'association depuis cet écran quand vous en aurez parlé.")
    }
}
