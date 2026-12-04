package com.myhisab.app.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.myhisab.app.data.ai.AiOperation
import com.myhisab.app.data.ai.AiTransactionProposal
import com.myhisab.app.data.ai.GroqAiClient
import com.myhisab.app.domain.model.CategoryType
import com.myhisab.app.ui.components.HisabTopBar
import com.myhisab.app.ui.i18n.AppStrings
import com.myhisab.app.ui.theme.EmeraldDeep
import com.myhisab.app.ui.theme.ExpenseRed
import com.myhisab.app.ui.viewmodel.AiProposalStatus
import com.myhisab.app.ui.viewmodel.AiUiMessage
import java.io.File

@Composable
fun AiAssistantScreen(
    strings: AppStrings,
    groqApiKey: String,
    messages: List<AiUiMessage>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSaveApiKey: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onSendVoiceFile: (File) -> Unit,
    onConfirmProposal: (String) -> Unit,
    onRejectProposal: (String) -> Unit,
    onClearChat: () -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()

    var keyDraft by remember { mutableStateOf("") }
    var keyCopied by remember { mutableStateOf(false) }
    var inputText by remember { mutableStateOf("") }
    var isRecording by remember { mutableStateOf(false) }
    var activeRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var activeAudioFile by remember { mutableStateOf<File?>(null) }

    fun stopRecording(send: Boolean) {
        val rec = activeRecorder
        val file = activeAudioFile
        activeRecorder = null
        activeAudioFile = null
        isRecording = false
        if (rec != null) {
            runCatching { rec.stop() }
            runCatching { rec.release() }
        }
        if (file != null) {
            if (send && file.exists() && file.length() > 0L) {
                onSendVoiceFile(file)
            } else {
                runCatching { file.delete() }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            stopRecording(send = false)
        }
    }

    fun startAudioRecording() {
        val outFile = File(context.cacheDir, "hisab_voice_${System.currentTimeMillis()}.m4a")
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        runCatching {
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioSamplingRate(16000)
            recorder.setAudioEncodingBitRate(64000)
            recorder.setOutputFile(outFile.absolutePath)
            recorder.prepare()
            recorder.start()
            activeRecorder = recorder
            activeAudioFile = outFile
            isRecording = true
        }.onFailure { err ->
            runCatching { recorder.release() }
            runCatching { outFile.delete() }
            onError(err.message ?: if (strings.isBn) "মাইক্রোফোন চালু করা যায়নি।" else "Could not start microphone.")
        }
    }

    val speechFallbackLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()
            if (!spoken.isNullOrBlank()) {
                onSendMessage(spoken)
            }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            startAudioRecording()
        } else {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (strings.isBn) "bn-BD" else "en-US")
            }
            runCatching { speechFallbackLauncher.launch(intent) }
                .onFailure {
                    onError(
                        if (strings.isBn) "ভয়েস ইনপুটের জন্য মাইক্রোফোন পারমিশন দিন।"
                        else "Please grant microphone permission for voice input."
                    )
                }
        }
    }

    LaunchedEffect(messages.size, isBusy) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem((messages.size - 1).coerceAtLeast(0))
        }
    }

    Scaffold(
        topBar = {
            HisabTopBar(strings.aiAssistantTitle, onBack = onBack) {
                if (messages.isNotEmpty()) {
                    IconButton(onClick = onClearChat) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = "Clear chat")
                    }
                }
            }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(pad)
                .imePadding()
        ) {
            if (groqApiKey.isBlank()) {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, EmeraldDeep.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Key, contentDescription = null, tint = EmeraldDeep)
                            Text(
                                if (strings.isBn) "AI চালু করার গাইড (গোপন কী)" else "AI Setup Guide (Hidden Key)",
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldDeep
                            )
                        }
                        Text(
                            if (strings.isBn) {
                                "১. নিচের «গোপন কী কপি করুন» বাটনে ট্যাপ করুন (নিরাপত্তার জন্য কী কখনো দেখা যাবে না)।\n২. নিচের বক্সে Paste করে «চালু করুন» চাপুন — ব্যাস চলবে!"
                            } else {
                                "1. Tap \"Copy Secret Key\" below (the key stays hidden for security).\n2. Paste it in the masked box below and tap \"Activate\"."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(GroqAiClient.getBuiltInSecretKey()))
                                keyCopied = true
                                onError(
                                    if (strings.isBn) "গোপন কী কপি হয়েছে (লুকানো)। এবার নিচের বক্সে পেস্ট করুন।"
                                    else "Hidden key copied! Now paste it below."
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                when {
                                    keyCopied && strings.isBn -> "গোপন কী কপি হয়েছে ✓"
                                    keyCopied -> "Secret Key Copied ✓"
                                    strings.isBn -> "গোপন কী কপি করুন"
                                    else -> "Copy Secret Key"
                                }
                            )
                        }
                        OutlinedTextField(
                            value = keyDraft,
                            onValueChange = { keyDraft = it },
                            label = { Text(if (strings.isBn) "এখানে কপি করা কী পেস্ট করুন" else "Paste copied key here") },
                            placeholder = { Text("••••••••••••••••") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            trailingIcon = {
                                IconButton(onClick = {
                                    clipboard.getText()?.text?.trim()?.takeIf { it.isNotEmpty() }?.let {
                                        keyDraft = it
                                    }
                                }) {
                                    Icon(Icons.Default.ContentPaste, contentDescription = "Paste")
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { onSaveApiKey(keyDraft) },
                            enabled = keyDraft.trim().length > 12,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldDeep)
                        ) {
                            Text(if (strings.isBn) "সেভ ও চালু করুন" else "Save & Activate")
                        }
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = EmeraldDeep)
                                    Text(
                                        if (strings.isBn) "আমি আপনার সব হিসাব বুঝি ও পরিচালনা করি" else "I manage your live ledger automatically",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = EmeraldDeep
                                    )
                                }
                                Text(
                                    if (strings.isBn) {
                                        "• বাংলা বা ইংরেজিতে টাইপ বা মাইকে ভয়েস দিন।\n• এন্ট্রি যোগ, পরিবর্তন বা মুছে ফেলার আগে আমি Yes/No নিশ্চিতকরণ নেব।\n• না বুঝলে আন্দাজে ভুল এন্ট্রি দেব না—স্পষ্টভাবে বলব বুঝতে পারিনি।"
                                    } else {
                                        "• Type or use voice in Bangla, Banglish, or English.\n• I always ask Yes/No before adding, editing, or deleting an entry.\n• If anything is unclear, I will never guess a wrong entry."
                                    },
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                    item {
                        val examples = if (strings.isBn) {
                            listOf(
                                "নতুন ক্যাটাগরি খেলনা গাড়ি কিনায় খরচ ৩০০০",
                                "খেলনা গাড়ি বিক্রি করে আয় ৪৫০০",
                                "ব্যাংক থেকে সব দেনা শোধ করলে কত বাকি থাকবে?",
                                "আজ খাবার খরচ ২২০ টাকা"
                            )
                        } else {
                            listOf(
                                "New category Toy Car expense 3000",
                                "Sold toy car income 4500",
                                "If I pay all debts from Bank, how much remains?",
                                "Food expense 220 today"
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                if (strings.isBn) "উদাহরণ (ট্যাপ করুন):" else "Try an example:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                examples.forEach { sample ->
                                    AssistChip(
                                        onClick = { onSendMessage(sample) },
                                        label = { Text(sample) }
                                    )
                                }
                            }
                        }
                    }
                }

                items(messages, key = { it.id }) { msg ->
                    AiChatBubble(
                        strings = strings,
                        msg = msg,
                        isBusy = isBusy,
                        onConfirm = { onConfirmProposal(msg.id) },
                        onReject = { onRejectProposal(msg.id) }
                    )
                }

                if (isBusy) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 6.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = EmeraldDeep)
                            Text(
                                if (strings.isBn) "AI হিসাব বিশ্লেষণ করছে..." else "AI is thinking...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (isRecording) {
                Surface(
                    color = ExpenseRed.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(modifier = Modifier.size(10.dp).background(ExpenseRed, CircleShape))
                            Text(strings.aiRecordingLabel, style = MaterialTheme.typography.labelMedium, color = ExpenseRed, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { stopRecording(send = true) },
                            colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed)
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.aiStopAndSend)
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        enabled = !isBusy,
                        onClick = {
                            if (isRecording) {
                                stopRecording(send = true)
                            } else {
                                val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                if (hasMic) startAudioRecording() else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = "Voice input",
                            tint = if (isRecording) ExpenseRed else EmeraldDeep
                        )
                    }
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text(strings.aiInputPlaceholder) },
                        maxLines = 3,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        enabled = inputText.isNotBlank() && !isBusy && !isRecording,
                        onClick = {
                            val toSend = inputText
                            inputText = ""
                            onSendMessage(toSend)
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = EmeraldDeep)
                    }
                }
            }
        }
    }
}

@Composable
private fun AiChatBubble(
    strings: AppStrings,
    msg: AiUiMessage,
    isBusy: Boolean,
    onConfirm: () -> Unit,
    onReject: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (msg.isUser) 16.dp else 4.dp,
                bottomEnd = if (msg.isUser) 4.dp else 16.dp
            ),
            color = when {
                msg.isUser -> EmeraldDeep
                msg.isUnclear -> ExpenseRed.copy(alpha = 0.08f)
                else -> MaterialTheme.colorScheme.surface
            },
            border = if (msg.isUser) null else BorderStroke(
                1.dp,
                if (msg.isUnclear) ExpenseRed.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            ),
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = msg.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (msg.isUser) Color.White else MaterialTheme.colorScheme.onSurface
                )

                val proposal = msg.proposal
                if (proposal != null) {
                    ProposalSummaryBox(strings = strings, proposal = proposal)
                    when (msg.proposalStatus) {
                        AiProposalStatus.PENDING -> {
                            val confirmText = when (proposal.operation) {
                                AiOperation.DELETE -> if (strings.isBn) "হ্যাঁ, মুছে ফেলুন" else "Yes, Delete"
                                AiOperation.EDIT -> if (strings.isBn) "হ্যাঁ, আপডেট করুন" else "Yes, Update"
                                AiOperation.ADD -> strings.aiConfirmYes
                            }
                            val confirmColor = if (proposal.operation == AiOperation.DELETE) ExpenseRed else EmeraldDeep
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = onConfirm,
                                    enabled = !isBusy,
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = confirmColor)
                                ) {
                                    Text(confirmText)
                                }
                                OutlinedButton(
                                    onClick = onReject,
                                    enabled = !isBusy,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(strings.aiConfirmNo, color = ExpenseRed)
                                }
                            }
                        }
                        AiProposalStatus.CONFIRMED -> {
                            val doneLabel = when (proposal.operation) {
                                AiOperation.DELETE -> if (strings.isBn) "হিসাব থেকে মুছে ফেলা হয়েছে" else "Deleted from ledger"
                                AiOperation.EDIT -> if (strings.isBn) "হিসাবে আপডেট সম্পন্ন" else "Updated in ledger"
                                AiOperation.ADD -> if (strings.isBn) "হিসাবে এন্ট্রি সম্পন্ন" else "Recorded to ledger"
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldDeep, modifier = Modifier.size(16.dp))
                                Text(
                                    doneLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldDeep,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        AiProposalStatus.REJECTED -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Default.Close, contentDescription = null, tint = ExpenseRed, modifier = Modifier.size(16.dp))
                                Text(
                                    if (strings.isBn) "বাতিল করা হয়েছে" else "Cancelled",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ExpenseRed
                                )
                            }
                        }
                        AiProposalStatus.NONE -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun ProposalSummaryBox(strings: AppStrings, proposal: AiTransactionProposal) {
    val isDelete = proposal.operation == AiOperation.DELETE
    val isEdit = proposal.operation == AiOperation.EDIT
    val opBadge = when (proposal.operation) {
        AiOperation.DELETE -> if (strings.isBn) "[মুছে ফেলা হবে] " else "[DELETE] "
        AiOperation.EDIT -> if (strings.isBn) "[আপডেট] " else "[EDIT] "
        AiOperation.ADD -> ""
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isDelete) ExpenseRed.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                "$opBadge${strings.txTypeLabel(proposal.transactionType)}${if (proposal.amount.isNotBlank()) " • ৳${proposal.amount}" else ""}",
                style = MaterialTheme.typography.labelLarge,
                color = if (isDelete) ExpenseRed else if (isEdit) EmeraldDeep else EmeraldDeep,
                fontWeight = FontWeight.Bold
            )
            if (proposal.targetTransactionId != null) {
                Text("ID: #${proposal.targetTransactionId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (proposal.description.isNotBlank()) {
                Text("${strings.description}: ${proposal.description}", style = MaterialTheme.typography.bodySmall)
            }
            if (proposal.newCategory != null) {
                val catTypeStr = if (proposal.newCategory.type == CategoryType.INCOME) strings.filterIncome else strings.filterExpense
                Text(
                    if (strings.isBn) {
                        "নতুন ক্যাটাগরি: ${proposal.newCategory.nameBn} (${proposal.newCategory.name}) [$catTypeStr]"
                    } else {
                        "New Category: ${proposal.newCategory.name} / ${proposal.newCategory.nameBn} [$catTypeStr]"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = EmeraldDeep,
                    fontWeight = FontWeight.SemiBold
                )
            } else if (proposal.existingCategoryName.isNotBlank()) {
                Text("${strings.category}: ${proposal.existingCategoryName}", style = MaterialTheme.typography.bodySmall)
            }
            if (proposal.accountName.isNotBlank()) {
                Text("${strings.account}: ${proposal.accountName}", style = MaterialTheme.typography.bodySmall)
            }
            if (proposal.personName.isNotBlank()) {
                Text("${strings.personName}: ${proposal.personName}", style = MaterialTheme.typography.bodySmall)
            }
            if (proposal.dateDdMmYyyy.isNotBlank()) {
                Text("${strings.dateDdMmYyyy}: ${proposal.dateDdMmYyyy}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
