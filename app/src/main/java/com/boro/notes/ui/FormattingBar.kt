package com.boro.notes.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoFixNormal
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LineWeight
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.FormatColorReset
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.TextFormat
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material.icons.filled.ViewWeek
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.boro.notes.notes.Block
import com.boro.notes.notes.BoxFill
import com.boro.notes.notes.CheckBlock
import com.boro.notes.notes.ColumnsBlock
import com.boro.notes.notes.DividerBlock
import com.boro.notes.notes.DrawingBlock
import com.boro.notes.notes.ImageBlock
import com.boro.notes.notes.NoteDoc
import com.boro.notes.notes.Paper
import com.boro.notes.notes.PaperColor
import com.boro.notes.notes.PaperPattern
import com.boro.notes.notes.TableBlock
import com.boro.notes.notes.TextBlock
import com.boro.notes.notes.TextKind

private val TEXT_COLORS = listOf(
    "Red" to Color(0xFFE53935),
    "Orange" to Color(0xFFFB8C00),
    "Gold" to Color(0xFFC9A227),
    "Green" to Color(0xFF43A047),
    "Blue" to Color(0xFF1E88E5),
    "Indigo" to Color(0xFF3949AB),
    "Purple" to Color(0xFF8E24AA),
    "Brown" to Color(0xFF795548),
)

private val HIGHLIGHTS = listOf(
    "Yellow" to Color(0x66FFEB3B),
    "Green" to Color(0x6666BB6A),
    "Blue" to Color(0x6642A5F5),
    "Pink" to Color(0x66F06292),
    "Orange" to Color(0x66FFA726),
    "Purple" to Color(0x66AB47BC),
)

/**
 * The formatting toolbar: icon tools in colour-coded groups (text, lists, insert, page), plus a
 * second row for the selected table, columns or other block. Collapses to a small Format button.
 */
@Composable
internal fun FormattingBar(
    editor: DocEditor,
    /** On the inner screen the bar sits at the top and doubles as the app bar. */
    atTop: Boolean = false,
    /** App bar items around the tools when [atTop] (back button; full screen, delete). */
    start: @Composable () -> Unit = {},
    end: @Composable () -> Unit = {},
    /** Laid out as a block, wrapping onto more rows instead of scrolling sideways (the journal's book view). */
    block: Boolean = false,
    /** More choices at the end of the Page style menu. */
    pageExtras: @Composable () -> Unit = {},
) {
    val focusManager = LocalFocusManager.current
    var open by rememberSaveable { mutableStateOf(true) }
    val rich = editor.activeRich
    val span = rich?.currentSpanStyle
    val blockId = editor.focusedBlockId
    val focusedBlock = blockId?.let { id -> editor.doc.blocks.firstOrNull { it.id == id } }
    val cs = MaterialTheme.colorScheme

    fun insert(block: Block, focusKey: String = block.id) {
        focusManager.clearFocus()
        editor.insert(block, focusKey)
    }
    // Photos come from the system photo picker (no storage permission needed) and are copied in.
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            val files = uris.mapNotNull { importImage(context, it) }
            // Several at once come in small, so they lie side by side instead of filling pages.
            val width = if (files.size > 1) ImageBlock.SMALL else 1f
            focusManager.clearFocus()
            editor.insertPhotos(files.map { ImageBlock(NoteDoc.newId(), it, width = width) })
        }
    }

    val showPill: @Composable () -> Unit = {
        Row(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(cs.primaryContainer)
                .clickable { open = true }
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .testTag("format-show"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.TextFormat, contentDescription = null, tint = cs.onPrimaryContainer)
            Spacer(Modifier.width(6.dp))
            Text("Format", color = cs.onPrimaryContainer, style = MaterialTheme.typography.labelLarge)
        }
    }
    // The bar follows what you're working on: typing shows text tools, a selected table, photo,
    // drawing or divider shows only its own tools, and nothing selected shows insert and page.
    val objectSelected = focusedBlock is TableBlock || focusedBlock is ImageBlock || focusedBlock is DrawingBlock || focusedBlock is DividerBlock

    Surface(
        color = if (block) Color.Transparent else cs.surface,
        contentColor = cs.onSurface,
        tonalElevation = if (block) 0.dp else 3.dp,
        shadowElevation = if (block) 0.dp else if (atTop) 2.dp else 6.dp,
        modifier = Modifier.fillMaxWidth().testTag(TAG_FORMAT_BAR),
    ) {
      Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
          start()
          Box(Modifier.weight(1f)) {
            if (!open) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = if (atTop) Arrangement.Start else Arrangement.End,
                ) { showPill() }
            } else {
            // Undo comes first and is always there, whatever is selected.
            val undoTools: @Composable () -> Unit = {
              ToolGroup(cs.surfaceVariant, cs.onSurfaceVariant) {
                  ToolButton(Icons.AutoMirrored.Filled.Undo, "Undo", "format-undo", enabled = editor.canUndo) { editor.undo() }
                  ToolButton(Icons.AutoMirrored.Filled.Redo, "Redo", "format-redo", enabled = editor.canRedo) { editor.redo() }
              }
            }
            val textTools: @Composable () -> Unit = {
                // Text: paragraph style, B I U S, colour, highlight.
                ToolGroup(cs.primaryContainer, cs.onPrimaryContainer) {
                    ToolMenu(Icons.Filled.TextFields, "Text style", "format-style") { close ->
                        TextKind.entries.forEach { kind ->
                            DropdownMenuItem(
                                text = { Text(kind.label, style = richTextStyle(kind)) },
                                enabled = focusedBlock is TextBlock,
                                trailingIcon = { if ((focusedBlock as? TextBlock)?.kind == kind) Icon(Icons.Filled.Check, null) },
                                onClick = {
                                    editor.restyle(kind)
                                    close()
                                },
                            )
                        }
                    }
                    ToolButton(Icons.Filled.FormatBold, "Bold", "format-bold", enabled = rich != null, selected = span?.fontWeight == FontWeight.Bold) {
                        rich?.toggleSpanStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    }
                    ToolButton(Icons.Filled.FormatItalic, "Italic", "format-italic", enabled = rich != null, selected = span?.fontStyle == FontStyle.Italic) {
                        rich?.toggleSpanStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    }
                    ToolButton(
                        Icons.Filled.FormatUnderlined, "Underline", "format-underline", enabled = rich != null,
                        selected = span?.textDecoration?.contains(TextDecoration.Underline) == true,
                    ) { rich?.toggleSpanStyle(SpanStyle(textDecoration = TextDecoration.Underline)) }
                    ToolButton(
                        Icons.Filled.FormatStrikethrough, "Strikethrough", "format-strike", enabled = rich != null,
                        selected = span?.textDecoration?.contains(TextDecoration.LineThrough) == true,
                    ) { rich?.toggleSpanStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) }
                    val textColor = span?.color?.takeIf { it != Color.Unspecified }
                    ToolMenu(Icons.Filled.FormatColorText, "Text colour", "format-colour", enabled = rich != null, accent = textColor) { close ->
                        MenuLabel("Text colour")
                        SwatchGrid(
                            TEXT_COLORS.map { (name, c) -> Swatch(name, c, "colour-${name.lowercase()}", textColor == c) },
                        ) { rich?.addSpanStyle(SpanStyle(color = it.color)); close() }
                        DropdownMenuItem(
                            text = { Text("Default colour") },
                            leadingIcon = { Icon(Icons.Filled.FormatColorReset, null) },
                            onClick = { rich?.let { r -> r.removeSpanStyle(SpanStyle(color = r.currentSpanStyle.color)) }; close() },
                        )
                    }
                    val highlight = span?.background?.takeIf { it != Color.Unspecified && it != Color.Transparent }
                    ToolMenu(Icons.Filled.Highlight, "Highlight", "format-highlight", enabled = rich != null, accent = highlight) { close ->
                        MenuLabel("Highlight")
                        SwatchGrid(
                            HIGHLIGHTS.map { (name, c) -> Swatch(name, c, "highlight-${name.lowercase()}", highlight == c) },
                        ) { rich?.addSpanStyle(SpanStyle(background = it.color)); close() }
                        DropdownMenuItem(
                            text = { Text("No highlight") },
                            leadingIcon = { Icon(Icons.Filled.FormatColorReset, null) },
                            onClick = { rich?.let { r -> r.removeSpanStyle(SpanStyle(background = r.currentSpanStyle.background)) }; close() },
                        )
                    }
                }
            }
            // Laid out as a block, outdent and indent only take up room in a list.
            val indents = !block || rich?.isList == true
            val listTools: @Composable () -> Unit = {
                ToolGroup(cs.secondaryContainer, cs.onSecondaryContainer) {
                    ToolButton(Icons.AutoMirrored.Filled.FormatListBulleted, "Bullets", "format-bullets", enabled = rich != null, selected = rich?.isUnorderedList == true) {
                        rich?.toggleUnorderedList()
                    }
                    ToolButton(Icons.Filled.FormatListNumbered, "Numbers", "format-numbers", enabled = rich != null, selected = rich?.isOrderedList == true) {
                        rich?.toggleOrderedList()
                    }
                    if (indents) ToolButton(Icons.AutoMirrored.Filled.FormatIndentDecrease, "Outdent", "format-outdent", enabled = rich?.canDecreaseListLevel == true) {
                        rich?.decreaseListLevel()
                    }
                    if (indents) ToolButton(Icons.AutoMirrored.Filled.FormatIndentIncrease, "Indent", "format-indent", enabled = rich?.canIncreaseListLevel == true) {
                        rich?.increaseListLevel()
                    }
                }
            }
            val insertTools: @Composable () -> Unit = {
                ToolGroup(cs.tertiaryContainer, cs.onTertiaryContainer) {
                    ToolButton(Icons.Filled.CheckBox, "Checklist", "insert-check") { insert(CheckBlock(NoteDoc.newId())) }
                    ToolButton(Icons.Filled.TableChart, "Insert table", "insert-table") {
                        val t = TableBlock.blank(); insert(t, "${t.id}@0,0")
                    }
                    fun columns(n: Int) { val c = ColumnsBlock(NoteDoc.newId(), List(n) { "" }); insert(c, "${c.id}#0") }
                    if (block) ToolMenu(Icons.Filled.ViewColumn, "Insert columns", "insert-columns", backToTyping = false) { close ->
                        for (n in 2..3) DropdownMenuItem(
                            text = { Text("$n columns") },
                            leadingIcon = { Icon(if (n == 2) Icons.Filled.ViewColumn else Icons.Filled.ViewWeek, null) },
                            onClick = { columns(n); close() },
                            modifier = Modifier.testTag("insert-columns-$n"),
                        )
                    } else {
                        ToolButton(Icons.Filled.ViewColumn, "Insert 2 columns", "insert-columns") { columns(2) }
                        ToolButton(Icons.Filled.ViewWeek, "Insert 3 columns", "insert-columns-3") { columns(3) }
                    }
                    ToolButton(Icons.Filled.HorizontalRule, "Insert divider", "insert-divider") { insert(DividerBlock(NoteDoc.newId())) }
                    ToolButton(Icons.Filled.AddPhotoAlternate, "Insert photo", "insert-image") {
                        runCatching { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                    }
                    ToolButton(Icons.Filled.Draw, "Insert drawing", "insert-drawing") {
                        // Draw in the paint overlay first; the drawing goes into the note when confirmed.
                        focusManager.clearFocus()
                        editor.eraser = false
                        editor.sketching = DrawingBlock(NoteDoc.newId(), pattern = 1)
                    }
                }
            }
            val pageTools: @Composable () -> Unit = {
                ToolGroup(cs.surfaceVariant, cs.onSurfaceVariant) {
                    ToolMenu(Icons.Filled.Palette, "Page style", "format-page", accent = editor.doc.paper.color.argb?.let { Color(it) }) {
                        // Stays open, so colour, lines and margin can be tried together.
                        PageMenu(editor.doc.paper) { editor.update(editor.doc.copy(paper = it)) }
                        pageExtras()
                    }
                }
            }
            val blockTools: (@Composable () -> Unit)? = focusedBlock?.takeIf { it !is TextBlock }?.let { b -> { BlockTools(editor, b, label = objectSelected) } }
            val tools: @Composable () -> Unit = {
                undoTools()
                if (rich != null) { textTools(); listTools() }
                if (!objectSelected) { insertTools(); pageTools() }
                blockTools?.invoke()
                ToolButton(Icons.Filled.KeyboardArrowDown, "Hide formatting", "format-hide") { open = false }
            }
            if (block) {
                // Two rows that fill the width: the tools share it evenly, so there's no empty space.
                Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!objectSelected) {
                        if (rich != null) FilledRow(tools = 9, groups = 2) { undoTools(); textTools() }
                        FilledRow(tools = (if (rich != null && indents) 4 else 2) + 7, groups = 3) {
                            if (rich != null) listTools() else undoTools()
                            insertTools()
                            pageTools()
                        }
                    }
                    if (blockTools != null) @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class) androidx.compose.foundation.layout.FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (objectSelected) undoTools()
                        blockTools()
                    }
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) { tools() }
            }
            }
          }
          end()
        }
      }
    }
}

/** How wide a [ToolButton] is; rows that fill the width stretch or squeeze it. */
private val LocalToolWidth = androidx.compose.runtime.compositionLocalOf { 42.dp }

/** A row of [groups] tool groups holding [tools] buttons between them, sized to fill the width. */
@Composable
private fun FilledRow(tools: Int, groups: Int, content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val each = ((maxWidth - 4.dp * groups - 6.dp * (groups - 1)) / tools).coerceIn(30.dp, 64.dp)
        CompositionLocalProvider(LocalToolWidth provides each) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { content() }
        }
    }
}

/**
 * Colours for the see-through bar over a book's page, dyed to match the book's cover ([cloth]):
 * the colour of [paper] with a hint of cloth, or [dark] cloth with light icons. Tools sit on nearly
 * solid patches, so writing on the page doesn't run through them; menus are solid.
 */
@Composable
internal fun SeeThroughTheme(paper: Paper, cloth: Color, dark: Boolean, content: @Composable () -> Unit) {
    // Book pages on the default paper are cream whatever the app theme.
    val under = when {
        dark -> paper.copy(color = PaperColor.CHARCOAL)
        paper.color.argb == null -> paper.copy(color = PaperColor.CREAM)
        else -> paper
    }
    PaperTheme(under) {
        val cs = MaterialTheme.colorScheme
        val ink = cs.onSurface
        // Pale cloth is dyed deeper under light icons, so they always stand out.
        val dye = if (under.color.dark && cloth.luminance() > 0.12f) lerp(cloth, Color.Black, 0.5f) else cloth
        val base = lerp(cs.surface, dye, if (dark) 0.3f else 0.08f)
        fun patch(strength: Float) = lerp(base, dye, strength).copy(alpha = 0.9f)
        val soft = ink.copy(alpha = 0.08f).compositeOver(base).copy(alpha = 0.9f)
        val delete = Color(0xFFD32F2F).copy(alpha = 0.3f).compositeOver(base).copy(alpha = 0.9f)
        MaterialTheme(
            colorScheme = cs.copy(
                surface = base, background = base, surfaceContainer = base, surfaceContainerLow = base,
                primaryContainer = soft, onPrimaryContainer = ink,
                secondaryContainer = patch(if (dark) 0.5f else 0.18f), onSecondaryContainer = ink,
                tertiaryContainer = patch(if (dark) 0.85f else 0.34f), onTertiaryContainer = ink,
                errorContainer = delete, onErrorContainer = ink,
                surfaceVariant = soft, onSurfaceVariant = ink,
            ),
            content = content,
        )
    }
}

/** Tools for the selected table, columns, checklist item, photo, drawing or divider, shown in the bar. */
@Composable
private fun BlockTools(editor: DocEditor, block: Block, label: Boolean) {
    val cs = MaterialTheme.colorScheme
    val (name, icon) = when (block) {
        is TableBlock -> "Table" to Icons.Filled.TableChart
        is ColumnsBlock -> "Columns" to Icons.Filled.ViewColumn
        is DividerBlock -> "Divider" to Icons.Filled.HorizontalRule
        is CheckBlock -> "Checklist" to Icons.Filled.CheckBox
        is TextBlock -> "Text" to Icons.Filled.TextFields
        is ImageBlock -> "Photo" to Icons.Filled.Image
        is DrawingBlock -> "Drawing" to Icons.Filled.Brush
    }
    run {
        if (label) Row(
            Modifier.height(46.dp).clip(RoundedCornerShape(14.dp)).background(cs.inverseSurface).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, tint = cs.inverseOnSurface, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(name, color = cs.inverseOnSurface, style = MaterialTheme.typography.labelLarge)
        }
        if (block is TableBlock || block is ColumnsBlock) {
            val current = (block as? TableBlock)?.fill ?: (block as? ColumnsBlock)?.fill
            ToolGroup(cs.tertiaryContainer, cs.onTertiaryContainer) {
                ToolMenu(Icons.Filled.FormatColorFill, "Fill colour", "format-fill", accent = current?.let { it.argb?.let { Color(it) } ?: cs.surface }) { close ->
                    MenuLabel("Fill (hides the page lines)")
                    val swatches = listOf(Swatch("No fill", Color.Transparent, "fill-none", current == null)) +
                        BoxFill.entries.map { f -> Swatch(f.label, f.argb?.let { Color(it) } ?: cs.surface, "fill-${f.name.lowercase()}", current == f) }
                    SwatchGrid(swatches) { s ->
                        val fill = BoxFill.entries.firstOrNull { "fill-${it.name.lowercase()}" == s.tag }
                        val b = editor.latest(block)
                        editor.update(editor.doc.replace(if (b is TableBlock) b.copy(fill = fill) else (b as ColumnsBlock).copy(fill = fill)))
                        close()
                    }
                }
            }
        }
        if (block is ImageBlock) {
            val img = { editor.latest(block) }
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            var turning by remember { mutableStateOf(false) }
            ToolGroup(cs.tertiaryContainer, cs.onTertiaryContainer) {
                listOf("Small" to 0.4f, "Half" to 0.6f, "Full" to 1f).forEach { (name, w) ->
                    ChipTool(name, "image-${name.lowercase()}", selected = img().width == w) {
                        editor.update(editor.doc.replace(img().copy(width = w)))
                    }
                }
            }
            ToolGroup(cs.primaryContainer, cs.onPrimaryContainer) {
                ToolButton(Icons.Filled.Crop, "Crop", "image-crop", selected = img().crop != null) { editor.cropping = block.id }
                ToolButton(Icons.AutoMirrored.Filled.RotateRight, "Turn", "image-turn", enabled = !turning) {
                    turning = true
                    scope.launch {
                        rotateStoredImage(context, img().file, clockwise = true)?.let { editor.update(editor.doc.replace(img().turned(it))) }
                        turning = false
                    }
                }
            }
        }
        if (block is DrawingBlock) DrawingTools(editor, block)
        if (block is TableBlock) {
            val (r, c) = editor.focused?.substringAfter('@', "")?.split(',')?.map { it.toIntOrNull() ?: 0 }
                ?.let { it.getOrElse(0) { 0 } to it.getOrElse(1) { 0 } } ?: (0 to 0)
            val t = { editor.latest(block) }
            ToolGroup(cs.secondaryContainer, cs.onSecondaryContainer) {
                LabeledTool(Icons.Filled.Add, "Row", "table-add-row") { editor.update(editor.doc.replace(t().addRow(r))) }
                LabeledTool(Icons.Filled.Add, "Column", "table-add-column") { editor.update(editor.doc.replace(t().addColumn(c))) }
                LabeledTool(Icons.Filled.Remove, "Row", "table-remove-row") { editor.update(editor.doc.replace(t().removeRow(r))) }
                LabeledTool(Icons.Filled.Remove, "Column", "table-remove-column") { editor.update(editor.doc.replace(t().removeColumn(c))) }
            }
        }
        ToolGroup(cs.surfaceVariant, cs.onSurfaceVariant) {
            ToolButton(Icons.Filled.ArrowUpward, "Move up", "block-up") { editor.step(block.id, down = false) }
            ToolButton(Icons.Filled.ArrowDownward, "Move down", "block-down") { editor.step(block.id, down = true) }
        }
        ToolGroup(cs.errorContainer, cs.onErrorContainer) {
            ToolButton(Icons.Filled.Delete, "Delete $name", "block-delete") {
                editor.delete(block.id)
            }
        }
    }
}

/** A placed drawing is locked: it only changes in the paint overlay. */
@Composable
private fun DrawingTools(editor: DocEditor, block: DrawingBlock) {
    val cs = MaterialTheme.colorScheme
    ToolGroup(cs.primary, cs.onPrimary) {
        LabeledTool(Icons.Filled.Brush, "Edit drawing", "drawing-edit") {
            editor.eraser = false
            editor.sketching = editor.latest(block)
        }
    }
}

/** A word-only tool, e.g. a photo size. */
@Composable
private fun ChipTool(label: String, tag: String, selected: Boolean, onClick: () -> Unit) {
    val tint = LocalContentColor.current
    Box(
        Modifier
            .height(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) tint.copy(alpha = 0.18f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = MaterialTheme.typography.labelLarge, color = tint) }
}

/** Paper colour swatches, line pattern previews and the margin switch. */
@Composable
internal fun PageMenu(paper: Paper, onChange: (Paper) -> Unit) {
    val cs = MaterialTheme.colorScheme
    MenuLabel("Paper")
    SwatchGrid(
        PaperColor.entries.map { c -> Swatch(c.label, c.argb?.let { Color(it) } ?: cs.surface, "paper-${c.name.lowercase()}", paper.color == c) },
    ) { s -> PaperColor.entries.firstOrNull { "paper-${it.name.lowercase()}" == s.tag }?.let { onChange(paper.copy(color = it)) } }
    HorizontalDivider(Modifier.padding(vertical = 4.dp))
    MenuLabel("Lines")
    Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PaperPattern.entries.forEach { pt ->
            val selected = paper.pattern == pt
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                PatternPreview(
                    pt,
                    selected,
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onChange(paper.copy(pattern = pt)) }
                        .testTag("pattern-${pt.name.lowercase()}")
                        .semantics { contentDescription = pt.label },
                )
                Text(pt.label.substringBefore(' '), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            }
        }
    }
    HorizontalDivider(Modifier.padding(vertical = 4.dp))
    DropdownMenuItem(
        text = { Text("Margin line") },
        trailingIcon = { Switch(checked = paper.margin, onCheckedChange = null) },
        onClick = { onChange(paper.copy(margin = !paper.margin)) },
        modifier = Modifier.testTag("paper-margin"),
    )
}

@Composable
private fun PatternPreview(pattern: PaperPattern, selected: Boolean, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    val ink = cs.onSurface
    Canvas(
        modifier
            .size(44.dp)
            .background(cs.surface)
            .border(if (selected) 2.dp else 1.dp, if (selected) cs.primary else cs.outlineVariant, RoundedCornerShape(8.dp))
    ) {
        val step = size.width / 4
        val line = ink.copy(alpha = 0.35f)
        val w = 1.dp.toPx()
        when (pattern) {
            PaperPattern.PLAIN -> Unit
            PaperPattern.RULED -> for (i in 1..3) drawLine(line, Offset(4f, i * step), Offset(size.width - 4f, i * step), w)
            PaperPattern.GRID -> for (i in 1..3) {
                drawLine(line, Offset(0f, i * step), Offset(size.width, i * step), w)
                drawLine(line, Offset(i * step, 0f), Offset(i * step, size.height), w)
            }
            PaperPattern.GRAPH -> for (i in 1..7) {
                val a = if (i % 2 == 0) line else ink.copy(alpha = 0.15f)
                drawLine(a, Offset(0f, i * step / 2), Offset(size.width, i * step / 2), w)
                drawLine(a, Offset(i * step / 2, 0f), Offset(i * step / 2, size.height), w)
            }
            PaperPattern.DOTS -> for (x in 1..3) for (y in 1..3) drawCircle(ink.copy(alpha = 0.5f), 1.6.dp.toPx(), Offset(x * step, y * step))
        }
    }
}

/** Colour choices open as a spiralling paint wheel (see [PaletteWheel]). */
@Composable
internal fun SwatchGrid(swatches: List<Swatch>, onPick: (Swatch) -> Unit) = PaletteWheel(swatches, onPick)

@Composable
internal fun MenuLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/** A rounded tinted group of tools, so related tools read as one at a glance. */
@Composable
internal fun ToolGroup(container: Color, content: Color, tools: @Composable () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(14.dp)).background(container).padding(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides content) { tools() }
    }
}

/** An icon tool. [selected] shows it's on (e.g. bold); [accent] draws a colour bar under it. */
@Composable
internal fun ToolButton(
    icon: ImageVector,
    description: String,
    tag: String,
    enabled: Boolean = true,
    selected: Boolean = false,
    accent: Color? = null,
    onClick: () -> Unit,
) {
    val tint = LocalContentColor.current
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier
            .size(LocalToolWidth.current, 42.dp)
            .bounce(source)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) tint.copy(alpha = 0.18f) else Color.Transparent)
            .clickable(interactionSource = source, indication = LocalIndication.current, enabled = enabled, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = tint.copy(alpha = if (enabled) 1f else 0.35f))
        if (accent != null) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 5.dp)
                    .size(width = 18.dp, height = 3.dp)
                    .background(accent, RoundedCornerShape(2.dp))
            )
        }
    }
}

/** A small tool with an icon and a word, for actions an icon alone can't say (add row vs column). */
@Composable
internal fun LabeledTool(icon: ImageVector, label: String, tag: String, onClick: () -> Unit) {
    Row(
        Modifier
            .height(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(18.dp))
        Spacer(Modifier.width(2.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = LocalContentColor.current)
    }
}

/** An icon tool that opens a menu. */
@Composable
internal fun ToolMenu(
    icon: ImageVector,
    description: String,
    tag: String,
    enabled: Boolean = true,
    accent: Color? = null,
    /** Bring the keyboard back when it closes, if it was up. */
    backToTyping: Boolean = true,
    content: @Composable (close: () -> Unit) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    // While typing, the keyboard leaves a menu so little room that it opens cut off and has to be
    // scrolled. So the keyboard goes down first, the menu opens whole, and closing it brings the
    // keyboard back.
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val keyboardHeight = rememberKeyboardHeight()
    var typing by remember { mutableStateOf(false) }
    fun close() {
        open = false
        if (!typing) return
        typing = false
        if (!backToTyping) return
        scope.launch {
            delay(120) // the menu's window has to be gone before the page can ask for the keyboard
            keyboard?.show()
        }
    }
    Box {
        ToolButton(icon, description, tag, enabled = enabled, selected = open, accent = accent) {
            if (keyboardHeight() == 0) open = true
            else scope.launch {
                typing = true
                keyboard?.hide()
                withTimeoutOrNull(600) { snapshotFlow { keyboardHeight() }.first { it == 0 } }
                open = true
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = ::close) { content(::close) }
    }
}
