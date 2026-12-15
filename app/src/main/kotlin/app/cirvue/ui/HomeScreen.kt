package app.cirvue.ui

import android.text.format.Formatter
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import app.cirvue.R
import app.cirvue.models.FailReason
import app.cirvue.models.ModelPack
import app.cirvue.models.ModelStore
import app.cirvue.models.PackState
import app.cirvue.settings.Settings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    isAssistant: Boolean,
    fullVisionSupported: Boolean,
    settings: Settings,
    models: ModelStore,
    onAssistantSettings: () -> Unit,
    onCamera: () -> Unit,
    onChooseImage: () -> Unit,
    onDownload: (ModelPack) -> Unit,
    onRemove: (ModelPack) -> Unit,
    onAbout: () -> Unit,
) {
    val states by models.states.collectAsStateWithLifecycle()
    val review by settings.reviewQuery.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                models.refresh()
                delay(if (models.anyActive) 500 else 5_000)
            }
        }
    }

    val stateOf = { pack: ModelPack -> states[pack] ?: PackState.Missing }
    val textState = stateOf(ModelPack.Text)
    val textReady = textState == PackState.Installed
    val hasVision = stateOf(ModelPack.VisionLite) == PackState.Installed || stateOf(ModelPack.VisionFull) == PackState.Installed
    val setupRows = if (hasVision) 2 else 3
    val done = listOf(isAssistant, textReady).count { it }

    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                subtitle = { Text(stringResource(R.string.home_subtitle)) },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            state = list,
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                Column(Modifier.readable(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val height = ButtonDefaults.MediumContainerHeight
                    Button(
                        onClick = onCamera,
                        modifier = Modifier.fillMaxWidth().heightIn(min = height),
                        shapes = ButtonDefaults.shapesFor(height),
                        contentPadding = ButtonDefaults.contentPaddingFor(height, hasStartIcon = true),
                    ) {
                        Icon(painterResource(R.drawable.ic_photo_camera), null, Modifier.size(ButtonDefaults.iconSizeFor(height)))
                        Spacer(Modifier.size(ButtonDefaults.iconSpacingFor(height)))
                        Text(stringResource(R.string.search_with_camera), style = ButtonDefaults.textStyleFor(height))
                    }
                    FilledTonalButton(
                        onClick = onChooseImage,
                        modifier = Modifier.fillMaxWidth(),
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Icon(painterResource(R.drawable.ic_image), null, Modifier.size(ButtonDefaults.IconSize))
                        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                        Text(stringResource(R.string.choose_image))
                    }
                }
            }
            if (done < 2) {
                item { SectionTitle(stringResource(R.string.section_setup), stringResource(R.string.setup_progress, done, 2)) }
                item {
                    SegmentedListItem(
                        onClick = onAssistantSettings,
                        shapes = ListItemDefaults.segmentedShapes(0, setupRows),
                        colors = rowColors(),
                        modifier = Modifier.readable(),
                        leadingContent = { StepBadge(if (isAssistant) null else R.drawable.ic_phone) },
                        supportingContent = {
                            Text(stringResource(if (isAssistant) R.string.assistant_ready_detail else R.string.assistant_setup_detail))
                        },
                        trailingContent = {
                            if (!isAssistant) Icon(painterResource(R.drawable.ic_chevron_right), null)
                        },
                    ) {
                        Text(stringResource(if (isAssistant) R.string.assistant_ready_title else R.string.assistant_setup_title))
                    }
                }
                item {
                    val canStart = textState == PackState.Missing || textState is PackState.Failed
                    SegmentedListItem(
                        onClick = { if (canStart) onDownload(ModelPack.Text) },
                        shapes = ListItemDefaults.segmentedShapes(1, setupRows),
                        colors = rowColors(),
                        modifier = Modifier.readable(),
                        leadingContent = { StepBadge(if (textReady) null else R.drawable.ic_text) },
                        supportingContent = {
                            Column {
                                Text(
                                    packStatus(ModelPack.Text, textState, blocked = false, setup = true),
                                    color = if (textState is PackState.Failed) MaterialTheme.colorScheme.error else Color.Unspecified,
                                )
                                PackProgress(textState)
                            }
                        },
                        trailingContent = {
                            when {
                                canStart -> FilledIconButton(onClick = { onDownload(ModelPack.Text) }, shapes = IconButtonDefaults.shapes()) {
                                    Icon(painterResource(R.drawable.ic_download), stringResource(R.string.action_download))
                                }
                                !textReady -> IconButton(onClick = { onRemove(ModelPack.Text) }) {
                                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.action_cancel))
                                }
                            }
                        },
                    ) {
                        Text(stringResource(if (textReady) R.string.setup_text_ready else R.string.setup_text_title))
                    }
                }
                if (!hasVision) {
                    item {
                        SegmentedListItem(
                            onClick = { scope.launch { list.animateScrollToItem(2 + setupRows) } },
                            shapes = ListItemDefaults.segmentedShapes(2, setupRows),
                            colors = rowColors(),
                            modifier = Modifier.readable(),
                            leadingContent = {
                                IconBadge(R.drawable.ic_visibility, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                            },
                            supportingContent = { Text(stringResource(R.string.setup_vision_detail)) },
                            trailingContent = { Icon(painterResource(R.drawable.ic_chevron_right), null) },
                        ) { Text(stringResource(R.string.setup_vision_title)) }
                    }
                }
            } else {
                item { ReadyCard(Modifier.readable().padding(top = 12.dp)) }
            }
            item { SectionTitle(stringResource(R.string.section_models)) }
            ModelPack.entries.forEachIndexed { index, pack ->
                item {
                    val supported = pack != ModelPack.VisionFull || fullVisionSupported
                    ModelRow(pack, stateOf(pack), supported, index, ModelPack.entries.size, onDownload, onRemove)
                }
            }
            item { SectionTitle(stringResource(R.string.section_settings)) }
            item {
                SegmentedListItem(
                    checked = review,
                    onCheckedChange = settings::setReviewQuery,
                    shapes = ListItemDefaults.segmentedShapes(0, 3),
                    colors = rowColors(),
                    modifier = Modifier.readable(),
                    supportingContent = { Text(stringResource(R.string.setting_review_detail)) },
                    trailingContent = { Switch(checked = review, onCheckedChange = null) },
                ) { Text(stringResource(R.string.setting_review)) }
            }
            item {
                SegmentedListItem(
                    shapes = ListItemDefaults.segmentedShapes(1, 3),
                    colors = rowColors(),
                    modifier = Modifier.readable(),
                    leadingContent = {
                        IconBadge(R.drawable.ic_lightbulb, MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurface)
                    },
                ) { Text(stringResource(R.string.tip_camera_shortcut), style = MaterialTheme.typography.bodyMedium) }
            }
            item {
                SegmentedListItem(
                    onClick = onAbout,
                    shapes = ListItemDefaults.segmentedShapes(2, 3),
                    colors = rowColors(),
                    modifier = Modifier.readable(),
                    supportingContent = { Text(stringResource(R.string.setting_about_detail)) },
                    trailingContent = { Icon(painterResource(R.drawable.ic_chevron_right), null) },
                ) { Text(stringResource(R.string.setting_about)) }
            }
            item {
                Row(Modifier.readable().padding(top = 16.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painterResource(R.drawable.ic_shield),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.size(12.dp))
                    Text(
                        stringResource(R.string.privacy_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Keeps lines readable on tablets and in landscape. */
private fun Modifier.readable() = widthIn(max = 640.dp).fillMaxWidth()

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun rowColors() = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)

@Composable
private fun SectionTitle(text: String, trailing: String? = null) {
    Row(Modifier.readable().padding(start = 4.dp, end = 4.dp, top = 16.dp, bottom = 8.dp)) {
        Text(
            text,
            Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun IconBadge(@DrawableRes icon: Int, container: Color, content: Color) {
    Box(
        Modifier.size(40.dp).clip(MaterialTheme.shapes.medium).background(container),
        contentAlignment = Alignment.Center,
    ) { Icon(painterResource(icon), null, Modifier.size(22.dp), tint = content) }
}

@Composable
private fun StepBadge(@DrawableRes pending: Int?) {
    val colors = MaterialTheme.colorScheme
    if (pending != null) {
        IconBadge(pending, colors.primaryContainer, colors.onPrimaryContainer)
    } else {
        Box(Modifier.size(40.dp).clip(CircleShape).background(colors.primary), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_check), null, Modifier.size(22.dp), tint = colors.onPrimary)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReadyCard(modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier, shape = MaterialTheme.shapes.extraLarge, color = colors.primaryContainer) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(64.dp).rotate(-8f).clip(MaterialShapes.Cookie9Sided.toShape()).background(colors.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_check), null, Modifier.size(32.dp).rotate(8f), tint = colors.onPrimary)
            }
            Spacer(Modifier.size(16.dp))
            Column {
                Text(
                    stringResource(R.string.ready_title),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
                Text(stringResource(R.string.assistant_ready_body), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun packStatus(pack: ModelPack, state: PackState, blocked: Boolean, setup: Boolean = false): String {
    val size = Formatter.formatShortFileSize(LocalContext.current, pack.size)
    return when (state) {
        PackState.Installed -> if (setup) stringResource(R.string.model_text_detail) else stringResource(R.string.model_installed, size)
        PackState.Missing -> when {
            blocked -> stringResource(R.string.model_needs_memory)
            setup -> stringResource(R.string.setup_text_detail, size)
            else -> stringResource(R.string.model_missing, size)
        }
        is PackState.Downloading -> state.progress?.let { stringResource(R.string.model_downloading, (it * 100).toInt()) }
            ?: stringResource(R.string.model_downloading_unknown)
        PackState.Verifying -> stringResource(R.string.model_verifying)
        is PackState.Failed -> stringResource(
            when (state.reason) {
                FailReason.Network -> R.string.model_failed_network
                FailReason.Storage -> R.string.model_failed_storage
                FailReason.Checksum -> R.string.model_failed_checksum
            },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PackProgress(state: PackState) {
    if (state is PackState.Downloading || state is PackState.Verifying) {
        val progress = (state as? PackState.Downloading)?.progress
        if (progress != null) {
            LinearWavyProgressIndicator(progress = { progress }, Modifier.fillMaxWidth().padding(top = 8.dp))
        } else {
            LinearWavyProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ModelRow(
    pack: ModelPack,
    state: PackState,
    supported: Boolean,
    index: Int,
    count: Int,
    onDownload: (ModelPack) -> Unit,
    onRemove: (ModelPack) -> Unit,
) {
    val (title, detail) = when (pack) {
        ModelPack.Text -> R.string.model_text to R.string.model_text_detail
        ModelPack.VisionLite -> R.string.model_vision_lite to R.string.model_vision_lite_detail
        ModelPack.VisionFull -> R.string.model_vision_full to R.string.model_vision_full_detail
    }
    // A phone with too little memory gets no download button. An installed pack can still go.
    val blocked = !supported && (state == PackState.Missing || state is PackState.Failed)
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index, count),
        colors = rowColors(),
        modifier = Modifier.readable(),
        supportingContent = {
            Column {
                Text(stringResource(detail))
                Text(
                    packStatus(pack, state, blocked),
                    color = if (state is PackState.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMediumEmphasized,
                )
                PackProgress(state)
            }
        },
        trailingContent = {
            when (state) {
                PackState.Installed -> IconButton(onClick = { onRemove(pack) }) {
                    Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.action_delete))
                }
                is PackState.Downloading, PackState.Verifying -> IconButton(onClick = { onRemove(pack) }) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.action_cancel))
                }
                PackState.Missing, is PackState.Failed -> if (!blocked) {
                    FilledTonalButton(onClick = { onDownload(pack) }, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(R.string.action_download))
                    }
                }
            }
        },
    ) { Text(stringResource(title)) }
}
