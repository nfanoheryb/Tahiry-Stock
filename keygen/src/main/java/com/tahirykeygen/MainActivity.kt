package com.tahirykeygen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private val EmeraldDark = Color(0xFF0F2922)
private val EmeraldMid = Color(0xFF1A473B)
private val AmberGold = Color(0xFFD98B2B)
private val AmberContainer = Color(0xFFFFECD1)
private val PaperBg = Color(0xFFF5F3EE)
private val CardWhite = Color(0xFFFFFFFF)
private val InkDark = Color(0xFF151C1A)
private val InkMuted = Color(0xFF53605C)
private val DangerRed = Color(0xFFB3261E)

private val KeygenColorScheme = lightColorScheme(
    primary = EmeraldDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD4ECE3),
    onPrimaryContainer = Color(0xFF07211A),
    secondary = AmberGold,
    onSecondary = Color.White,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = Color(0xFF3E2200),
    background = PaperBg,
    onBackground = InkDark,
    surface = CardWhite,
    onSurface = InkDark,
    surfaceVariant = Color(0xFFE7EAE6),
    onSurfaceVariant = InkMuted,
    error = DangerRed,
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val historyStore = KeygenHistoryStore(this)
        setContent {
            MaterialTheme(colorScheme = KeygenColorScheme) {
                KeygenScreen(historyStore = historyStore)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeygenScreen(historyStore: KeygenHistoryStore) {
    val context = LocalContext.current

    var selectedPlan by remember { mutableStateOf(KeygenPlan.DAYS_30) }
    var targetInput by remember { mutableStateOf("") }
    var clientNote by remember { mutableStateOf("") }
    var activeEntry by remember { mutableStateOf<GeneratedKeyEntry?>(null) }
    var history by remember { mutableStateOf(historyStore.loadAll()) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    val qrBitmap = remember(activeEntry?.code) {
        activeEntry?.code?.let { KeygenLogic.generateQrBitmap(it, sizePx = 520) }
    }

    fun copyToClipboard(code: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("Kaody Lisansa Tahiry Stock", code))
        Toast.makeText(context, context.getString(R.string.code_copied_toast), Toast.LENGTH_SHORT).show()
    }

    fun shareLicense(entry: GeneratedKeyEntry) {
        val noteLine = if (entry.clientNote.isNotBlank()) "\nMpividy: ${entry.clientNote}" else ""
        val text = buildString {
            append("Kaody Lisansa Tahiry Stock\n")
            append("Karazany: ${entry.plan.labelMg}\n")
            append("Finday: ${entry.targetCode}")
            append(noteLine)
            append("\nKaody: ${entry.code}")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.share_code)))
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Hero header card
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(EmeraldDark, EmeraldMid)
                                    )
                                )
                                .padding(20.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = AmberGold.copy(alpha = 0.22f),
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Outlined.Key,
                                                contentDescription = null,
                                                tint = Color(0xFFFFCF86),
                                                modifier = Modifier.size(26.dp),
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.app_name),
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = stringResource(R.string.header_subtitle),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFC9DDD6),
                                        )
                                    }
                                }
                                Surface(
                                    color = Color.White.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Lock,
                                            contentDescription = null,
                                            tint = Color(0xFFFFCF86),
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = stringResource(R.string.offline_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFFFE6BF),
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 0.5.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Generator Form Card
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.plan_section_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                KeygenPlan.entries.forEach { plan ->
                                    FilterChip(
                                        selected = selectedPlan == plan,
                                        onClick = { selectedPlan = plan },
                                        label = { Text(plan.shortLabel, maxLines = 1) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = AmberContainer,
                                            selectedLabelColor = Color(0xFF3E2200),
                                        ),
                                        modifier = Modifier.testTag("keygen_plan_${plan.code}"),
                                    )
                                }
                            }

                            HorizontalDivider()

                            Text(
                                text = stringResource(R.string.target_section_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            OutlinedTextField(
                                value = targetInput,
                                onValueChange = { raw ->
                                    targetInput = raw.uppercase().filter { it.isLetterOrDigit() }.take(8)
                                },
                                label = { Text(stringResource(R.string.target_label)) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("keygen_target_input"),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = targetInput.isBlank() || targetInput == "ALL",
                                    onClick = { targetInput = "" },
                                    label = { Text(stringResource(R.string.target_all_chip)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                                    modifier = Modifier.testTag("keygen_all_chip"),
                                )
                            }
                            OutlinedTextField(
                                value = clientNote,
                                onValueChange = { clientNote = it.take(60) },
                                label = { Text(stringResource(R.string.client_note_label)) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("keygen_note_input"),
                            )

                            Button(
                                onClick = {
                                    val normalizedTarget = KeygenLogic.normalizeTarget(targetInput)
                                    val code = KeygenLogic.generateCode(selectedPlan, normalizedTarget)
                                    val entry = GeneratedKeyEntry(
                                        id = UUID.randomUUID().toString(),
                                        code = code,
                                        planCode = selectedPlan.code,
                                        targetCode = normalizedTarget,
                                        clientNote = clientNote.trim(),
                                        createdAtMillis = System.currentTimeMillis(),
                                    )
                                    activeEntry = entry
                                    history = historyStore.saveEntry(entry)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldDark,
                                    contentColor = Color.White,
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("keygen_generate_button"),
                            ) {
                                Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${stringResource(R.string.generate_button)} (${selectedPlan.shortLabel})",
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                // Active Generated Code Result Card
                activeEntry?.let { entry ->
                    item(key = "active_${entry.id}") {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = AmberContainer),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.VerifiedUser,
                                        contentDescription = null,
                                        tint = EmeraldDark,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = "${entry.plan.labelMg} • ${entry.targetCode}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = EmeraldDark,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                if (entry.clientNote.isNotBlank()) {
                                    Text(
                                        text = entry.clientNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF5A3706),
                                    )
                                }
                                Surface(
                                    color = Color.White,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = entry.code,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 19.sp,
                                        letterSpacing = 1.sp,
                                        textAlign = TextAlign.Center,
                                        color = EmeraldDark,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 14.dp)
                                            .testTag("keygen_result_code"),
                                    )
                                }
                                if (qrBitmap != null) {
                                    Image(
                                        bitmap = qrBitmap.asImageBitmap(),
                                        contentDescription = stringResource(R.string.qr_description),
                                        modifier = Modifier
                                            .size(200.dp)
                                            .background(Color.White, RoundedCornerShape(14.dp))
                                            .padding(10.dp),
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Button(
                                        onClick = { copyToClipboard(entry.code) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = EmeraldDark,
                                            contentColor = Color.White,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("keygen_copy_button"),
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.copy_code))
                                    }
                                    OutlinedButton(
                                        onClick = { shareLicense(entry) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("keygen_share_button"),
                                    ) {
                                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.share_code))
                                    }
                                }
                            }
                        }
                    }
                }

                // History Header
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${stringResource(R.string.history_title)} (${history.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (history.isNotEmpty()) {
                            TextButton(
                                onClick = { showClearHistoryDialog = true },
                                modifier = Modifier.testTag("keygen_clear_history_button"),
                            ) {
                                Text(stringResource(R.string.clear_history), color = DangerRed)
                            }
                        }
                    }
                }

                if (history.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(R.string.history_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                } else {
                    items(history, key = { it.id }) { entry ->
                        HistoryRowCard(
                            entry = entry,
                            onSelect = { activeEntry = entry },
                            onCopy = { copyToClipboard(entry.code) },
                            onShare = { shareLicense(entry) },
                            onDelete = {
                                history = historyStore.deleteEntry(entry.id)
                                if (activeEntry?.id == entry.id) activeEntry = null
                            },
                        )
                    }
                }
            }
        }
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text("Hamafa ny tantara rehetra?") },
            text = { Text("Ho voafafa daholo ny lisitry ny kaody noforonina ato anaty Tahiry Keygen.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                    onClick = {
                        history = historyStore.clearAll()
                        activeEntry = null
                        showClearHistoryDialog = false
                    },
                ) {
                    Text("Hamafa")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Aoka ihany")
                }
            },
        )
    }
}

@Composable
private fun HistoryRowCard(
    entry: GeneratedKeyEntry,
    onSelect: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val dateLabel = remember(entry.createdAtMillis) {
        if (entry.createdAtMillis <= 0L) ""
        else SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(entry.createdAtMillis))
    }

    Card(
        onClick = onSelect,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = entry.code,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = EmeraldDark,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    color = AmberContainer,
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text(
                        text = entry.plan.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF3E2200),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Text(
                text = buildString {
                    append("Finday: ${entry.targetCode}")
                    if (entry.clientNote.isNotBlank()) append(" • ${entry.clientNote}")
                    if (dateLabel.isNotBlank()) append(" • $dateLabel")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                IconButton(onClick = onCopy) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Adikao", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onShare) {
                    Icon(Icons.Outlined.Share, contentDescription = "Hizara", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = "Hamafa",
                        tint = DangerRed,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
