package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ai.LocalBusinessQaEngine
import com.example.ai.QaAnswer
import com.example.ai.QaTopic
import com.example.domain.AppLanguage
import com.example.domain.DateUtil
import com.example.ui.LedgerUiState
import com.example.ui.components.SectionCard
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.KanakIcyBackground
import com.example.ui.theme.KanakNavy
import com.example.ui.theme.KanakOrange
import com.example.ui.theme.KanakRoyalBlue
import com.example.ui.theme.KanakSkyContainer
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TextSecondary
import com.example.voice.SummaryTtsHelper
import com.example.voice.TtsResult

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AskLedgerSheet(
    state: LedgerUiState,
    onMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val lang = LocalAppLanguage.current
    val isTa = lang == AppLanguage.TAMIL
    val context = LocalContext.current
    val today = remember { DateUtil.todayIso() }

    var query by remember { mutableStateOf("") }
    var answer by remember(lang, state) {
        mutableStateOf<QaAnswer?>(
            LocalBusinessQaEngine.answerTopic(
                topic = QaTopic.SUMMARY,
                language = lang,
                vehicles = state.vehicles,
                drivers = state.drivers,
                customers = state.customers,
                suppliers = state.suppliers,
                travelJobs = state.travelJobs,
                materialLoads = state.materialLoads,
                payments = state.payments,
                allocations = state.allocations,
                expenses = state.expenses,
                documents = state.documents,
                todayIso = today
            )
        )
    }
    var isSpeaking by remember { mutableStateOf(false) }

    val ttsHelper = remember(context) {
        SummaryTtsHelper(context) { speaking -> isSpeaking = speaking }
    }
    DisposableEffect(Unit) {
        onDispose { ttsHelper.shutdown() }
    }

    fun askTopic(topic: QaTopic) {
        answer = LocalBusinessQaEngine.answerTopic(
            topic = topic,
            language = lang,
            vehicles = state.vehicles,
            drivers = state.drivers,
            customers = state.customers,
            suppliers = state.suppliers,
            travelJobs = state.travelJobs,
            materialLoads = state.materialLoads,
            payments = state.payments,
            allocations = state.allocations,
            expenses = state.expenses,
            documents = state.documents,
            todayIso = today
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(horizontal = 12.dp, vertical = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = KanakIcyBackground
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.QuestionAnswer, contentDescription = null, tint = KanakRoyalBlue)
                        Column {
                            Text(
                                s.askBusinessTitle,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = KanakNavy
                            )
                            Text(
                                s.askBusinessSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = s.close, tint = KanakNavy)
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        QaTopic.TODAY_TRIPS to s.qaTodayTrips,
                        QaTopic.WEEKLY_EXPENSES to s.qaWeeklyExpenses,
                        QaTopic.RECEIVABLES to s.qaReceivables,
                        QaTopic.PAYABLES to s.qaPayables,
                        QaTopic.MONTHLY_PROFIT to s.qaProfit,
                        QaTopic.DUE_DOCUMENTS to s.qaDueDocs
                    ).forEach { (topic, label) ->
                        FilterChip(
                            selected = answer?.topic == topic,
                            onClick = { askTopic(topic) },
                            label = { Text(label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(s.askPlaceholder) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("qa_query_input")
                    )
                    Button(
                        onClick = {
                            answer = LocalBusinessQaEngine.answer(
                                query = query,
                                language = lang,
                                vehicles = state.vehicles,
                                drivers = state.drivers,
                                customers = state.customers,
                                suppliers = state.suppliers,
                                travelJobs = state.travelJobs,
                                materialLoads = state.materialLoads,
                                payments = state.payments,
                                allocations = state.allocations,
                                expenses = state.expenses,
                                documents = state.documents,
                                todayIso = today
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = KanakOrange),
                        modifier = Modifier.heightIn(min = 52.dp).testTag("qa_ask_btn")
                    ) {
                        Text(s.askButton)
                    }
                }

                answer?.let { ans ->
                    SectionCard(containerColor = SurfaceWhite) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                ans.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = KanakRoyalBlue
                            )
                            Text(
                                ans.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = KanakNavy
                            )
                            if (ans.highlights.isNotEmpty()) {
                                HorizontalDivider()
                                ans.highlights.forEach { (k, v) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(k, style = MaterialTheme.typography.bodySmall, color = TextSecondary, modifier = Modifier.weight(1f))
                                        Text(v, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = KanakNavy)
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            OutlinedButton(
                                onClick = {
                                    if (isSpeaking) {
                                        ttsHelper.stop()
                                    } else {
                                        ttsHelper.speak(ans.body, if (isTa) "ta-IN" else "en-IN") { res ->
                                            when (res) {
                                                TtsResult.ENGINE_UNAVAILABLE -> onMessage(s.ttsUnavailable)
                                                TtsResult.LANGUAGE_MISSING -> onMessage(if (isTa) s.ttsTamilMissing else s.ttsUnavailable)
                                                TtsResult.STARTED -> {}
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    if (isSpeaking) Icons.Default.Stop else Icons.Default.VolumeUp,
                                    contentDescription = if (isSpeaking) s.stopSpeaking else s.speakSummary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (isSpeaking) s.stopSpeaking else s.speakSummary)
                            }
                        }
                    }
                }

                Surface(shape = RoundedCornerShape(12.dp), color = KanakSkyContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (isTa)
                            "அனைத்து எண்களும் உங்கள் சாதன SQLite தரவுத்தளத்தில் இருந்து நேரடியாகக் கணக்கிடப்படுகின்றன."
                        else
                            "All figures are computed deterministically from your local SQLite database — zero cloud calls.",
                        style = MaterialTheme.typography.labelSmall,
                        color = KanakRoyalBlue,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}
