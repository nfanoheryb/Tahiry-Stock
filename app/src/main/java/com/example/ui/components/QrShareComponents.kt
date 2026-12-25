package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ShareLinkHelper
import com.example.ui.theme.LocalWorkshopColors
import com.example.ui.theme.MonoSmallStyle

@Composable
fun QrShareDialog(
    title: String,
    subtitle: String,
    qrContent: String,
    shareLink: String,
    isSummaryQr: Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val qrBitmap = remember(qrContent) {
        ShareLinkHelper.generateQrBitmap(qrContent, sizePx = 720)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.QrCode2, contentDescription = null) },
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = 2.dp,
                ) {
                    Box(
                        modifier = Modifier
                            .size(220.dp)
                            .padding(12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (qrBitmap != null) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "QR Code",
                                modifier = Modifier
                                    .size(196.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White),
                            )
                        } else {
                            Text(
                                text = "Tsy afaka namorona QR code.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.DarkGray,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                if (isSummaryQr) {
                    Surface(
                        color = LocalWorkshopColors.current.warningContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Satria be loatra ny angona (${shareLink.length} litera), ny QR code dia mampiseho famintinana. Ampiasao 'Adikao' na 'Hizara Rohy' mba hizara ny tahiry manontolo!",
                            style = MaterialTheme.typography.labelSmall,
                            color = LocalWorkshopColors.current.warning,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Tahiry Stock Link", shareLink))
                            Toast.makeText(
                                context,
                                context.getString(R.string.qr_link_copied),
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("qr_copy_link_button"),
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.qr_copy_link), maxLines = 1, style = MaterialTheme.typography.labelMedium)
                    }

                    Button(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Tahiry Stock - Rohy Fizarana")
                                putExtra(Intent.EXTRA_TEXT, shareLink)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Hizara Rohy Tahiry Stock"))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("qr_share_link_button"),
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.qr_share_link), maxLines = 1, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.qr_close))
            }
        },
    )
}

@Composable
fun ShareLinkImportDialog(
    initialLink: String = "",
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onImport: (link: String, replaceExisting: Boolean) -> Unit,
) {
    var linkText by remember(initialLink) { mutableStateOf(initialLink) }
    var replaceExisting by remember { mutableStateOf(false) }

    val preview = remember(linkText) {
        if (linkText.isBlank()) null else ShareLinkHelper.parseShareLinkOrCode(linkText).getOrNull()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initialLink.isBlank()) stringResource(R.string.link_import_title)
                else stringResource(R.string.incoming_link_title)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (initialLink.isBlank()) stringResource(R.string.link_import_hint)
                    else stringResource(R.string.incoming_link_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (initialLink.isBlank()) {
                    OutlinedTextField(
                        value = linkText,
                        onValueChange = { linkText = it },
                        minLines = 3,
                        maxLines = 6,
                        placeholder = { Text("tahirystock://import?d=...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("share_link_input"),
                    )
                }

                if (preview != null) {
                    Text(
                        text = "Hita: kojakoja ${preview.parts.size} sy fandaniana ${preview.expenses.size}",
                        style = MonoSmallStyle,
                        color = LocalWorkshopColors.current.healthy,
                    )
                } else if (linkText.isNotBlank()) {
                    Text(
                        text = "Tsy mety ilay rohy na kaody.",
                        style = MonoSmallStyle,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Checkbox(
                        checked = replaceExisting,
                        onCheckedChange = { replaceExisting = it },
                    )
                    Text(
                        text = stringResource(R.string.link_import_replace),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy && preview != null,
                onClick = { onImport(linkText, replaceExisting) },
                modifier = Modifier.testTag("confirm_link_import_button"),
            ) {
                Text(stringResource(R.string.link_import_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
