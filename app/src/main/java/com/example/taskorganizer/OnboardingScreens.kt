package com.example.taskorganizer

import androidx.compose.ui.res.stringResource

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun OpeningScreen() {
    val progress by animateFloatAsState(
        targetValue = 0.92f,
        animationSpec = tween(durationMillis = 1_100),
        label = "openingProgress"
    )
    Box(
        modifier = Modifier.fillMaxSize().organizerBackground(),
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.fillMaxSize().background(openingHaloBrush()))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.splash_mark_transparent),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier.size(210.dp),
                contentScale = ContentScale.Fit
            )
            Text(stringResource(R.string.onboardings_task_organizer), color = MainText, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.onboardings_sto_preparando_tutto), color = SoftText, fontSize = 13.sp)
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(0.46f).height(5.dp),
                color = Gold,
                trackColor = CardBlueLight
            )
        }
    }
}

@Composable
fun PrivacyConsentScreen(onContinueAsGuest: () -> Unit, onBack: (() -> Unit)? = null) {
    var confirmed by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxSize().organizerBackground()) {
        PageColumn(safeBottom = true, safeTop = true) {
            if (onBack != null) FirstRunProgress(2, onBack)
            Text(stringResource(R.string.onboardings_prima_di_iniziare), color = MainText, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.onboardings_la_tua_privacy_viene_prima_dell_organizzazion), color = SoftText)
            InfoCard(
                stringResource(R.string.onboardings_i_tuoi_dati_restano_qui),
                stringResource(R.string.onboardings_attivita_note_liste_e_categorie_restano_sul_t),
                stringResource(R.string.onboardings_solo_sul_telefono)
            )
            InfoCard(
                stringResource(R.string.onboardings_account_facoltativo),
                stringResource(R.string.onboardings_puoi_accedere_con_google_oppure_continuare_co),
                stringResource(R.string.onboardings_potrai_decidere_in_seguito)
            )
            InfoCard(
                stringResource(R.string.onboardings_niente_pubblicita_o_tracciamento),
                stringResource(R.string.onboardings_non_vendiamo_dati_non_mostriamo_pubblicita_e),
                stringResource(R.string.onboardings_trasparenza)
            )
            Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = confirmed, onCheckedChange = { confirmed = it })
                Text(stringResource(R.string.onboardings_ho_letto_come_vengono_trattati_i_miei_dati), color = MainText, fontSize = 14.sp, modifier = Modifier.padding(start = 6.dp))
            }
            Button(
                onClick = onContinueAsGuest,
                enabled = confirmed,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = NightBlue)
            ) { Text(stringResource(R.string.first_run_continue), fontWeight = FontWeight.Bold) }
            Text(stringResource(R.string.onboardings_potrai_aggiungere_un_account_in_qualsiasi_mom), color = SoftText, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun ArchiveRecoveryScreen(onRetry: () -> Unit, onStartFresh: (onFinished: (Boolean) -> Unit) -> Unit) {
    var showConfirmation by remember { mutableStateOf(false) }
    var recoveryError by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxSize().organizerBackground()) {
        PageColumn(safeBottom = true, safeTop = true) {
            Text(stringResource(R.string.onboardings_archivio_da_recuperare), color = MainText, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.onboardings_task_organizer_non_riesce_a_leggere_l_archivi), color = SoftText)
            InfoCard(
                stringResource(R.string.onboardings_i_dati_restano_al_sicuro),
                stringResource(R.string.onboardings_potrebbe_trattarsi_di_un_file_danneggiato_o_d),
                stringResource(R.string.onboardings_nessuna_cancellazione_automatica)
            )
            Button(
                onClick = { recoveryError = false; onRetry() },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = NightBlue)
            ) { Text(stringResource(R.string.onboardings_riprova), fontWeight = FontWeight.Bold) }
            OutlinedButton(
                onClick = { showConfirmation = true },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) { Text(stringResource(R.string.onboardings_inizia_con_un_nuovo_archivio), color = MainText) }
            if (recoveryError) {
                Text(stringResource(R.string.onboardings_non_e_stato_possibile_preparare_una_copia_di), color = Danger, fontSize = 13.sp)
            }
        }
    }
    if (showConfirmation) {
        AlertDialog(
            onDismissRequest = { showConfirmation = false },
            title = { Text(stringResource(R.string.onboardings_iniziare_da_zero), color = MainText) },
            text = { Text(stringResource(R.string.onboardings_prima_conserveremo_una_copia_dell_archivio_no), color = SoftText) },
            confirmButton = {
                TextButton(onClick = {
                    showConfirmation = false
                    onStartFresh { succeeded -> recoveryError = !succeeded }
                }) { Text(stringResource(R.string.onboardings_conserva_copia_e_continua), color = Gold) }
            },
            dismissButton = { TextButton(onClick = { showConfirmation = false }) { Text(stringResource(R.string.onboardings_annulla), color = SoftText) } }
        )
    }
}
