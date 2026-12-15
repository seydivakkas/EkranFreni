package com.ekranfreni.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ekranfreni.app.privacy.RedactionCandidate

@Composable
fun PrivacyWarningDialog(
    remaining: List<RedactionCandidate>,
    action: ExportAction,
    onAutoRedactAndProceed: () -> Unit,
    onBackToEdit: () -> Unit,
    onProceedAnyway: () -> Unit
) {
    val actionVerb = if (action == ExportAction.SHARE) "Paylaş" else "Kaydet"

    AlertDialog(
        onDismissRequest = onBackToEdit,
        title = { Text("Gizlilik Kontrolü Uyarısı") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Sansürlü görüntüde hâlâ okunabilen ${remaining.size} hassas alan tespit edildi:")
                Spacer(Modifier.height(4.dp))
                remaining.take(5).forEach { item ->
                    Text("• ${item.type.label}: ${item.previewText}", style = MaterialTheme.typography.bodyMedium)
                }
                if (remaining.size > 5) {
                    Text("• ve ${remaining.size - 5} alan daha...", style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(4.dp))
                TextButton(
                    onClick = onProceedAnyway,
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "Yine de $actionVerb",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onAutoRedactAndProceed) {
                Text("Kapat ve $actionVerb", maxLines = 1)
            }
        },
        dismissButton = {
            TextButton(onClick = onBackToEdit) {
                Text("Düzenle")
            }
        }
    )
}
