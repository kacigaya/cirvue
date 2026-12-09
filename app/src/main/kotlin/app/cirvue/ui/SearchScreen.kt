package app.cirvue.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cirvue.Panel
import app.cirvue.R
import app.cirvue.SearchState
import app.cirvue.Stage
import app.cirvue.Tool
import app.cirvue.camera.CameraScreen
import app.cirvue.capture.Source
import app.cirvue.search.Query
import app.cirvue.search.Seen
import app.cirvue.search.Vertical
import app.cirvue.select.Pixels
import app.cirvue.select.SelectionOverlay

@Composable
fun SearchScreen(
    state: SearchState,
    onCaptured: (Bitmap) -> Unit,
    onCamera: () -> Unit,
    onExternal: () -> Unit,
    onOpenApp: () -> Unit,
    onClose: () -> Unit,
) {
    when (val stage = state.stage) {
        Stage.Camera -> CameraScreen(onCaptured = onCaptured, onExternal = onExternal, onClose = onClose)
        Stage.Blocked -> Blocked(onCamera = onCamera, onClose = onClose)
        is Stage.Select -> {
            // Back first clears the selection, then returns to the camera for a photo, then closes.
            val selected = state.selection != null || !state.words.isEmpty() || state.panel is Panel.Color
            BackHandler(enabled = selected || stage.source == Source.Camera) {
                if (selected) state.pickTool(state.tool) else onCamera()
            }
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                SelectionOverlay(
                    image = stage.image,
                    tool = state.tool,
                    selection = state.selection,
                    subject = state.subject,
                    textBoxes = state.textBoxes,
                    layout = state.layout,
                    words = state.words,
                    styles = state.styles,
                    translations = if (state.translated) state.translations else emptyMap(),
                    description = stringResource(R.string.selection_description),
                    onSelect = state::select,
                    onSelectWords = state::selectWords,
                    onPickColor = state::pickColor,
                ) {
                    if (state.panel == Panel.Hidden) WordActions(state)
                }
                val status = state.tool == Tool.Text && (state.translating || state.translated || state.translateFailed)
                AnimatedVisibility(
                    visible = !selected || status,
                    modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 16.dp),
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    when {
                        state.tool == Tool.Text && state.translating -> HintPill(stringResource(R.string.translating))
                        state.tool == Tool.Text && state.translated -> HintPill(stringResource(R.string.action_show_original), state::showOriginal)
                        state.tool == Tool.Text && state.translateFailed -> HintPill(stringResource(R.string.translation_failed))
                        else -> HintPill(stringResource(hint(state)))
                    }
                }
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                        .widthIn(max = 640.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AnimatedVisibility(
                        visible = state.panel != Panel.Hidden,
                        enter = slideInVertically { it / 2 } + fadeIn(),
                        exit = slideOutVertically { it / 2 } + fadeOut(),
                    ) {
                        ResultPanel(state, onOpenApp, Modifier.padding(bottom = 12.dp))
                    }
                    SelectToolbar(
                        tool = state.tool,
                        onTool = state::pickTool,
                        onCamera = onCamera,
                        onClose = onClose,
                    )
                }
            }
        }
    }
}

private fun hint(state: SearchState): Int = when (state.tool) {
    Tool.Text -> if (state.reading) R.string.hint_reading else R.string.hint_text
    Tool.Color -> R.string.hint_color
    else -> R.string.hint_select
}

@Composable
private fun HintPill(text: String, onClick: (() -> Unit)? = null) {
    val content = @Composable {
        Text(
            text,
            Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            style = MaterialTheme.typography.labelLarge,
        )
    }
    if (onClick == null) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) { content() }
    } else {
        Surface(onClick = onClick, shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) { content() }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SelectToolbar(tool: Tool, onTool: (Tool) -> Unit, onCamera: () -> Unit, onClose: () -> Unit) {
    HorizontalFloatingToolbar(expanded = true, colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors()) {
        // Read inside the toolbar, so unchecked icons use the toolbar's content color.
        val toggleColors = IconButtonDefaults.iconToggleButtonColors(
            checkedContainerColor = MaterialTheme.colorScheme.primary,
            checkedContentColor = MaterialTheme.colorScheme.onPrimary,
        )
        listOf(
            Triple(Tool.Draw, R.drawable.ic_gesture, R.string.tool_draw),
            Triple(Tool.Box, R.drawable.ic_crop_free, R.string.tool_box),
            Triple(Tool.Text, R.drawable.ic_text, R.string.tool_text),
            Triple(Tool.Color, R.drawable.ic_colorize, R.string.tool_color),
        ).forEach { (item, icon, label) ->
            val checked = tool == item
            val width by animateDpAsState(if (checked) 64.dp else 48.dp, MaterialTheme.motionScheme.fastSpatialSpec())
            IconToggleButton(
                checked = checked,
                onCheckedChange = { onTool(item) },
                colors = toggleColors,
                shapes = IconButtonDefaults.toggleableShapes(),
                modifier = Modifier.width(width),
            ) {
                Icon(painterResource(icon), stringResource(label))
            }
        }
        VerticalDivider(Modifier.height(24.dp).padding(horizontal = 4.dp), color = LocalContentColor.current.copy(alpha = 0.3f))
        IconButton(onClick = onCamera) {
            Icon(painterResource(R.drawable.ic_photo_camera), stringResource(R.string.action_camera))
        }
        IconButton(onClick = onClose) {
            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.action_close))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WordActions(state: SearchState) {
    val label = stringResource(R.string.selected_text_actions)
    HorizontalFloatingToolbar(
        expanded = true,
        colors = FloatingToolbarDefaults.standardFloatingToolbarColors(),
        modifier = Modifier.semantics { contentDescription = label },
    ) {
        TextButton(onClick = state::copyWords, shapes = ButtonDefaults.shapes()) {
            Icon(painterResource(R.drawable.ic_copy), null, Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
            Text(stringResource(R.string.action_copy))
        }
        TextButton(onClick = state::selectAllWords, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(R.string.action_select_all))
        }
        if (state.canTranslate && !state.translating) {
            IconButton(onClick = state::translateWords) {
                Icon(painterResource(R.drawable.ic_translate), stringResource(R.string.action_translate))
            }
        }
        Button(onClick = state::searchWords, shapes = ButtonDefaults.shapes()) {
            Icon(painterResource(R.drawable.ic_search), null, Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
            Text(stringResource(R.string.action_search))
        }
    }
}

@Composable
private fun ColorResult(argb: Int, onCopy: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(64.dp)
                .background(Color(argb), MaterialTheme.shapes.large)
                .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.large),
        )
        Spacer(Modifier.size(16.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.color_title), style = MaterialTheme.typography.titleMediumEmphasized)
            Text(
                stringResource(R.string.color_copy_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Row(
        Modifier.padding(top = 12.dp).horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf(Pixels.hex(argb), Pixels.rgb(argb), Pixels.hsl(argb)).forEach { value ->
            AssistChip(
                onClick = { onCopy(value) },
                label = { Text(value, maxLines = 1) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_copy), null, Modifier.size(AssistChipDefaults.IconSize)) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ResultPanel(state: SearchState, onOpenApp: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        AnimatedContent(
            targetState = state.panel,
            contentKey = { it::class },
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "panel",
        ) { panel ->
            Column(Modifier.padding(20.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                when (panel) {
                    Panel.Hidden -> Unit
                    is Panel.Color -> ColorResult(panel.argb, state::copyValue)
                    Panel.Working -> Row(verticalAlignment = Alignment.CenterVertically) {
                        LoadingIndicator(Modifier.size(40.dp))
                        Spacer(Modifier.size(12.dp))
                        Text(stringResource(R.string.recognizing), style = MaterialTheme.typography.bodyLarge)
                    }
                    Panel.NoModels -> {
                        Text(stringResource(R.string.no_models_title), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.no_models_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = onOpenApp) { Text(stringResource(R.string.action_open_cirvue)) }
                        QueryField(state)
                    }
                    Panel.NothingFound, Panel.Failed -> {
                        Text(
                            stringResource(if (panel == Panel.Failed) R.string.recognition_failed else R.string.nothing_found),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        QueryField(state)
                    }
                    is Panel.Ready -> {
                        Recognized(panel.query, state::copyQuery)
                        QueryField(state)
                        if (panel.query.suggestions.isNotEmpty()) {
                            Row(
                                Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                panel.query.suggestions.forEach { s ->
                                    SuggestionChip(onClick = { state.pickSuggestion(s) }, label = { Text(s, maxLines = 1) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** What Cirvue found in the selection, and a notice when the user must check the query. */
@Composable
private fun Recognized(query: Query, onCopy: () -> Unit) {
    val seen = query.seen
    val textOnly = seen == null && !query.productCode
    val title = when {
        query.productCode -> stringResource(R.string.found_product_code)
        seen == null -> stringResource(R.string.found_text)
        seen.type.isEmpty() -> nameLabel(seen)
        else -> seen.type
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
            if (seen != null && seen.type.isNotEmpty() && seen.name.isNotEmpty()) {
                Text(
                    nameLabel(seen),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (textOnly) {
            FilledTonalButton(onClick = onCopy, shapes = ButtonDefaults.shapes()) {
                Icon(painterResource(R.drawable.ic_copy), null, Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.action_copy))
            }
        }
    }
    if (query.review) {
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painterResource(R.drawable.ic_shield),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.size(8.dp))
            Text(
                stringResource(R.string.review_notice),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Spacer(Modifier.height(12.dp))
}

/** A name that text in the image does not confirm is a guess, and the label says so. */
@Composable
private fun nameLabel(seen: Seen): String =
    if (seen.confirmed) seen.name else stringResource(R.string.found_maybe, seen.name)

/** The query field, the Search button, and the other places to search. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun QueryField(state: SearchState) {
    QueryRow(state)
    val places = listOf(
        Vertical.Web to R.string.place_web,
        Vertical.Images to R.string.action_images,
        Vertical.Shopping to R.string.action_shopping,
    )
    val searchIn = stringResource(R.string.search_in)
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp).semantics { contentDescription = searchIn },
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        places.forEachIndexed { index, (vertical, label) ->
            val checked = state.vertical == vertical
            ToggleButton(
                checked = checked,
                onCheckedChange = { state.vertical = vertical },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    places.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = ToggleButtonDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
            ) {
                if (checked) {
                    Icon(painterResource(R.drawable.ic_check), null, Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                }
                Text(stringResource(label), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    // Sends the image to an app the user picks. Nothing else in Cirvue does that.
    if (state.cropped != null) {
        AssistChip(
            onClick = state::shareImage,
            label = { Text(stringResource(R.string.action_share_image)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_image_search), null, Modifier.size(AssistChipDefaults.IconSize)) },
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun QueryRow(state: SearchState) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = state.query,
            onValueChange = { state.query = it },
            modifier = Modifier.weight(1f),
            label = { Text(stringResource(R.string.query_label)) },
            singleLine = true,
            leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
            trailingIcon = {
                if (state.query.isNotEmpty()) {
                    IconButton(onClick = { state.query = "" }) {
                        Icon(painterResource(R.drawable.ic_cancel), stringResource(R.string.action_clear))
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { state.submit() }),
            shape = CircleShape,
        )
        Spacer(Modifier.size(8.dp))
        Button(onClick = { state.submit() }, enabled = state.query.isNotBlank()) {
            Text(stringResource(R.string.action_search))
        }
    }
}

@Composable
private fun Blocked(onCamera: () -> Unit, onClose: () -> Unit) {
    // A Surface, not a background, so text gets the matching content color.
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Box(Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(max = 480.dp)) {
                Icon(
                    painterResource(R.drawable.ic_lock),
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(R.string.blocked_title),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.blocked_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onClose) { Text(stringResource(R.string.action_close)) }
                    Button(onClick = onCamera) { Text(stringResource(R.string.action_use_camera)) }
                }
            }
        }
    }
}
