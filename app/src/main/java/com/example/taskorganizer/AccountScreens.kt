package com.example.taskorganizer

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
@Composable
fun AccountProfileScreen(
    nickname: String,
    onNicknameChanged: (String) -> Unit,
    signedInAccount: SignedInAccount?,
    accountWorking: Boolean,
    accountMessage: String?,
    onGoogleSignIn: () -> Unit,
    onBack: () -> Unit
) {
    var nicknameDialogOpen by remember { mutableStateOf(false) }
    var nicknameDraft by remember(nickname) { mutableStateOf(nickname) }
    BackHandler(onBack = onBack)
    PageColumn {
        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.Start)) { Text(stringResource(R.string.accounts_torna_ad_account), color = Gold) }
        Text(stringResource(R.string.accounts_profilo_e_accesso), color = MainText, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.accounts_gestisci_nickname_e_accesso_facoltativo), color = SoftText)
        Text(stringResource(R.string.accounts_stato_accesso), color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        if (signedInAccount == null) {
            InfoCard(stringResource(R.string.accounts_stai_usando_l_app_come_ospite), stringResource(R.string.accounts_puoi_organizzare_tutte_le_attivita_senza_crea), stringResource(R.string.accounts_accesso_facoltativo))
            Button(
                onClick = onGoogleSignIn,
                enabled = !accountWorking,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = NightBlue)
            ) {
                if (accountWorking) CircularProgressIndicator(modifier = Modifier.size(20.dp), color = NightBlue, strokeWidth = 2.dp)
                else Text(stringResource(R.string.accounts_accedi_con_google), fontWeight = FontWeight.Bold)
            }
        } else {
            InfoCard(stringResource(R.string.account_signed_in, signedInAccount.displayName), signedInAccount.email, stringResource(R.string.account_google_optional_label))
        }
        accountMessage?.let { InfoCard(stringResource(R.string.accounts_accesso), it, stringResource(R.string.accounts_puoi_riprovare)) }
        Text(stringResource(R.string.accounts_profilo), color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Card(colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().clickable { nicknameDialogOpen = true }) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(stringResource(R.string.accounts_il_tuo_nickname), color = MainText, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(if (nickname.isBlank()) stringResource(R.string.account_choose_nickname) else nickname, color = Gold, fontSize = 15.sp)
            }
        }
    }
    if (nicknameDialogOpen) {
        AlertDialog(
            onDismissRequest = { nicknameDialogOpen = false }, containerColor = CardBlue,
            title = { Text(stringResource(R.string.accounts_come_vuoi_essere_chiamata), color = MainText) },
            text = { OutlinedTextField(value = nicknameDraft, onValueChange = { nicknameDraft = it }, label = { Text(stringResource(R.string.accounts_nickname)) }, singleLine = true, colors = editorFieldColors()) },
            confirmButton = { TextButton(onClick = { onNicknameChanged(nicknameDraft.trim()); nicknameDialogOpen = false }) { Text(stringResource(R.string.accounts_salva), color = Gold) } },
            dismissButton = { TextButton(onClick = { nicknameDialogOpen = false }) { Text(stringResource(R.string.accounts_annulla), color = SoftText) } }
        )
    }
}

@Composable
fun PrivacyInfoScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val privacyUrl = stringResource(R.string.settings_privacy_policy_url)
    Box(modifier = Modifier.fillMaxSize().organizerBackground()) {
        PageColumn(safeBottom = true, safeTop = true) {
            Text(stringResource(R.string.accounts_privacy_e_dati), color = MainText, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            OutlinedButton(
                onClick = {
                    try {
                        uriHandler.openUri(privacyUrl)
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(context, R.string.settings_privacy_browser_unavailable, Toast.LENGTH_LONG).show()
                    } catch (_: IllegalArgumentException) {
                        Toast.makeText(context, R.string.settings_privacy_browser_unavailable, Toast.LENGTH_LONG).show()
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.settings_privacy_open_policy), color = Gold, fontWeight = FontWeight.SemiBold)
            }
            Text(stringResource(R.string.accounts_informazioni_sempre_disponibili_e_comprensibi), color = SoftText)
            InfoCard(stringResource(R.string.accounts_dati_sul_telefono), stringResource(R.string.accounts_attivita_note_liste_e_categorie_restano_in_ar), stringResource(R.string.accounts_locale_e_cifrato))
            InfoCard(stringResource(R.string.accounts_account_facoltativo), stringResource(R.string.accounts_l_accesso_google_serve_solo_a_riconoscere_il), stringResource(R.string.accounts_a_tua_scelta))
            InfoCard(stringResource(R.string.accounts_backup_sotto_il_tuo_controllo), stringResource(R.string.accounts_puoi_creare_un_file_cifrato_con_password_dall), stringResource(R.string.accounts_manuale_e_cifrato))
            InfoCard(stringResource(R.string.accounts_niente_tracciamento), stringResource(R.string.accounts_non_vendiamo_dati_non_mostriamo_pubblicita_e), stringResource(R.string.accounts_nessuna_pubblicita))
            InfoCard(stringResource(R.string.accounts_il_tuo_controllo), stringResource(R.string.accounts_quando_uscirai_dall_account_potrai_scegliere), stringResource(R.string.accounts_decidi_tu))
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(16.dp)) {
                Text(stringResource(R.string.settings_back), color = Gold, fontWeight = FontWeight.Bold)
            }
        }
    }
}
