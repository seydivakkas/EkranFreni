package com.ekranfreni.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.ekranfreni.app.privacy.ImageRedactor
import com.ekranfreni.app.privacy.RedactionEditorState
import kotlin.math.abs
import kotlin.math.min

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RedactionScreen(
    sourceBitmap: Bitmap?,
    editorState: RedactionEditorState,
    isAnalyzing: Boolean,
    isProcessingExport: Boolean,
    snackbarHostState: SnackbarHostState,
    onPickImage: () -> Unit,
    onSaveRedacted: () -> Unit,
    onShareRedacted: () -> Unit
) {
    var showOriginal by remember { mutableStateOf(false) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragCurrent by remember { mutableStateOf<Offset?>(null) }

    LaunchedEffect(sourceBitmap) {
        showOriginal = false
        dragStart = null
        dragCurrent = null
    }

    val imageBitmap = remember(sourceBitmap) { sourceBitmap?.asImageBitmap() }
    val selectedCount = editorState.candidates.count { it.isSelected } + editorState.manualBoxes.size

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (sourceBitmap != null) {
                Surface(tonalElevation = 3.dp) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onPickImage,
                            enabled = !isProcessingExport,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Başka Seç", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onSaveRedacted,
                            enabled = !isProcessingExport && !isAnalyzing,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Kaydet", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = onShareRedacted,
                            enabled = !isProcessingExport && !isAnalyzing,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1.25f)
                        ) {
                            if (isProcessingExport) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Kontrol...", maxLines = 1, softWrap = false)
                            } else {
                                Text("Paylaş", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (sourceBitmap == null || imageBitmap == null) {
                Spacer(Modifier.weight(1f))
                Text(
                    text = "Paylaşmadan önce kişisel bilgilerini gizle.",
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Galeriden ekran görüntüsü seç veya Paylaş menüsünden EkranFreni'ne gönder.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = onPickImage) { Text("Galeriden Seç") }
                Spacer(Modifier.weight(1f))
            } else {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(onClick = { editorState.undo() }, enabled = editorState.canUndo) {
                            Text("Geri Al")
                        }
                        TextButton(onClick = { editorState.redo() }, enabled = editorState.canRedo) {
                            Text("İleri Al")
                        }
                    }

                    SingleChoiceSegmentedButtonRow {
                        SegmentedButton(
                            selected = showOriginal,
                            onClick = { showOriginal = true },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                        ) {
                            Text("Orijinal")
                        }
                        SegmentedButton(
                            selected = !showOriginal,
                            onClick = { showOriginal = false },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                        ) {
                            Text("Sansürlü")
                        }
                    }
                }

                if (isAnalyzing) {
                    LinearProgressIndicator(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    )
                }

                val (padX, padY) = remember(sourceBitmap) {
                    ImageRedactor.paddingFor(sourceBitmap.width, sourceBitmap.height)
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .onSizeChanged { containerSize = it }
                        .pointerInput(sourceBitmap, editorState.candidates) {
                            detectTapGestures { tapOffset ->
                                val point = CoordinateMapper.screenTapToBitmapPoint(
                                    tap = tapOffset,
                                    containerSize = containerSize,
                                    bitmapWidth = sourceBitmap.width,
                                    bitmapHeight = sourceBitmap.height
                                ) ?: return@detectTapGestures

                                val hit = editorState.candidates.firstOrNull { candidate ->
                                    val b = candidate.boundingBox
                                    point.x in (b.left - padX)..(b.right + padX) &&
                                        point.y in (b.top - padY)..(b.bottom + padY)
                                }
                                if (hit != null) {
                                    editorState.toggleCandidate(hit.id)
                                }
                            }
                        }
                        .pointerInput(sourceBitmap, showOriginal) {
                            if (showOriginal) return@pointerInput
                            detectDragGestures(
                                onDragStart = { offset ->
                                    dragStart = offset
                                    dragCurrent = offset
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    dragCurrent = change.position
                                },
                                onDragEnd = {
                                    val s = dragStart
                                    val e = dragCurrent
                                    if (s != null && e != null) {
                                        CoordinateMapper.screenDragToBitmapRect(
                                            start = s,
                                            end = e,
                                            containerSize = containerSize,
                                            bitmapWidth = sourceBitmap.width,
                                            bitmapHeight = sourceBitmap.height
                                        )?.let { editorState.addManualBox(it) }
                                    }
                                    dragStart = null
                                    dragCurrent = null
                                },
                                onDragCancel = {
                                    dragStart = null
                                    dragCurrent = null
                                }
                            )
                        }
                ) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = "Ekran görüntüsü önizleme",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )

                    val selectedBorderColor = MaterialTheme.colorScheme.primary
                    val unselectedBorderColor = Color(0xFFFF9800)
                    val dashedStroke = remember {
                        Stroke(
                            width = 3f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
                        )
                    }

                    // F05 + F06 + F07: Ana thread'de bitmap kopyalamadan akıcı Canvas önizleme
                    Canvas(Modifier.fillMaxSize()) {
                        for (candidate in editorState.candidates) {
                            val screenRect = CoordinateMapper.bitmapRectToScreenRect(
                                box = candidate.boundingBox,
                                containerSize = containerSize,
                                bitmapWidth = sourceBitmap.width,
                                bitmapHeight = sourceBitmap.height,
                                padX = padX,
                                padY = padY
                            ) ?: continue

                            if (showOriginal) {
                                // Orijinal görünümde riskli alanları kutucuklarla işaretle (F05)
                                val fillColor = if (candidate.isSelected) {
                                    selectedBorderColor.copy(alpha = 0.22f)
                                } else {
                                    unselectedBorderColor.copy(alpha = 0.14f)
                                }
                                drawRect(
                                    color = fillColor,
                                    topLeft = screenRect.topLeft,
                                    size = screenRect.size
                                )
                                drawRect(
                                    color = if (candidate.isSelected) selectedBorderColor else unselectedBorderColor,
                                    topLeft = screenRect.topLeft,
                                    size = screenRect.size,
                                    style = if (candidate.isSelected) Stroke(width = 3.5f) else dashedStroke
                                )
                            } else {
                                if (candidate.isSelected) {
                                    drawRect(
                                        color = Color.Black,
                                        topLeft = screenRect.topLeft,
                                        size = screenRect.size
                                    )
                                } else {
                                    // Seçimi kaldırılmış riskli alanı kesikli çerçeveyle görünür tut
                                    drawRect(
                                        color = unselectedBorderColor,
                                        topLeft = screenRect.topLeft,
                                        size = screenRect.size,
                                        style = dashedStroke
                                    )
                                }
                            }
                        }

                        for (manualBox in editorState.manualBoxes) {
                            val screenRect = CoordinateMapper.bitmapRectToScreenRect(
                                box = manualBox,
                                containerSize = containerSize,
                                bitmapWidth = sourceBitmap.width,
                                bitmapHeight = sourceBitmap.height,
                                padX = padX,
                                padY = padY
                            ) ?: continue
                            if (showOriginal) {
                                drawRect(
                                    color = selectedBorderColor.copy(alpha = 0.22f),
                                    topLeft = screenRect.topLeft,
                                    size = screenRect.size
                                )
                                drawRect(
                                    color = selectedBorderColor,
                                    topLeft = screenRect.topLeft,
                                    size = screenRect.size,
                                    style = Stroke(width = 3.5f)
                                )
                            } else {
                                drawRect(
                                    color = Color.Black,
                                    topLeft = screenRect.topLeft,
                                    size = screenRect.size
                                )
                            }
                        }

                        val s = dragStart
                        val e = dragCurrent
                        if (s != null && e != null) {
                            val topLeft = Offset(min(s.x, e.x), min(s.y, e.y))
                            val rectSize = Size(abs(e.x - s.x), abs(e.y - s.y))
                            drawRect(color = Color.Black.copy(alpha = 0.55f), topLeft = topLeft, size = rectSize)
                            drawRect(color = Color.White, topLeft = topLeft, size = rectSize, style = Stroke(width = 3f))
                        }
                    }
                }

                Text(
                    text = if (selectedCount > 0) {
                        "$selectedCount alan sansürleme için seçildi"
                    } else {
                        "Sansürlenecek alan seçilmedi — sürükleyerek elle ekleyebilirsin"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                )

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(editorState.candidates, key = { it.id }) { item ->
                        FilterChip(
                            selected = item.isSelected,
                            onClick = { editorState.toggleCandidate(item.id) },
                            label = { Text("${item.type.label}: ${item.previewText}") }
                        )
                    }
                }
            }
        }
    }
}
