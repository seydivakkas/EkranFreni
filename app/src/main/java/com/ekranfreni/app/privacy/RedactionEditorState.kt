package com.ekranfreni.app.privacy

import android.graphics.Rect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

private data class EditorSnapshot(
    val selectedAutoIds: Set<String>,
    val manualBoxes: List<Rect>
)

class RedactionEditorState {
    var candidates by mutableStateOf<List<RedactionCandidate>>(emptyList())
        private set

    var manualBoxes by mutableStateOf<List<Rect>>(emptyList())
        private set

    private val undoStack = ArrayDeque<EditorSnapshot>()
    private val redoStack = ArrayDeque<EditorSnapshot>()

    var canUndo by mutableStateOf(false)
        private set

    var canRedo by mutableStateOf(false)
        private set

    fun loadNewAnalysis(found: List<RedactionCandidate>) {
        candidates = found
        manualBoxes = emptyList()
        undoStack.clear()
        redoStack.clear()
        syncStackFlags()
    }

    fun toggleCandidate(id: String) {
        if (candidates.none { it.id == id }) return
        pushUndo()
        candidates = candidates.map {
            if (it.id == id) it.copy(isSelected = !it.isSelected) else it
        }
    }

    fun addManualBox(box: Rect) {
        if (box.width() < 12 || box.height() < 12) return
        pushUndo()
        manualBoxes = manualBoxes + box
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(currentSnapshot())
        restore(prev)
        syncStackFlags()
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(currentSnapshot())
        restore(next)
        syncStackFlags()
    }

    fun activeBoxes(): List<Rect> =
        candidates.filter { it.isSelected }.map { it.boundingBox } + manualBoxes

    private fun pushUndo() {
        undoStack.addLast(currentSnapshot())
        redoStack.clear()
        syncStackFlags()
    }

    private fun syncStackFlags() {
        canUndo = undoStack.isNotEmpty()
        canRedo = redoStack.isNotEmpty()
    }

    private fun currentSnapshot() = EditorSnapshot(
        selectedAutoIds = candidates.filter { it.isSelected }.map { it.id }.toSet(),
        manualBoxes = manualBoxes
    )

    private fun restore(snapshot: EditorSnapshot) {
        candidates = candidates.map { it.copy(isSelected = it.id in snapshot.selectedAutoIds) }
        manualBoxes = snapshot.manualBoxes
    }
}
