package com.cadence.tasks.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Controller for direction-aware ("enter always") collapsible headers.
 *
 * - Swiping upward (delta < 0) smoothly scrolls the header out of view.
 * - Swiping downward even slightly (delta > 0) immediately begins revealing the header
 *   without requiring the user to scroll all the way back to the top.
 */
@Stable
class DirectionAwareCollapsibleController {
    var headerHeightPx by mutableIntStateOf(0)
        private set

    var headerOffsetPx by mutableFloatStateOf(0f)
        private set

    fun updateHeaderHeight(heightPx: Int) {
        val safe = heightPx.coerceAtLeast(0)
        if (safe != headerHeightPx) {
            headerHeightPx = safe
        }
        headerOffsetPx = headerOffsetPx.coerceIn(-safe.toFloat(), 0f)
    }

    fun consumeDelta(deltaY: Float): Float {
        if (headerHeightPx <= 0 || deltaY == 0f) return 0f
        val newOffset = (headerOffsetPx + deltaY).coerceIn(-headerHeightPx.toFloat(), 0f)
        val consumed = newOffset - headerOffsetPx
        headerOffsetPx = newOffset
        return consumed
    }

    fun expand() {
        headerOffsetPx = 0f
    }

    val nestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (available.y == 0f) return Offset.Zero
            val consumedY = consumeDelta(available.y)
            return if (consumedY != 0f) Offset(0f, consumedY) else Offset.Zero
        }
    }
}

@Composable
fun rememberDirectionAwareCollapsibleController(): DirectionAwareCollapsibleController {
    return remember { DirectionAwareCollapsibleController() }
}

/**
 * Unified scroll-responsive container that pairs a direction-aware collapsible header
 * with a scrolling content container (such as a LazyColumn).
 *
 * Both dragging on the content AND dragging vertically on the header itself smoothly
 * collapse or immediately reveal the header with zero fixed/sticky chrome.
 */
@Composable
fun DirectionAwareCollapsibleLayout(
    controller: DirectionAwareCollapsibleController,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit,
    content: @Composable () -> Unit
) {
    val headerDragState = rememberDraggableState { delta ->
        val consumed = controller.consumeDelta(delta)
        val remaining = delta - consumed
        if (remaining != 0f) {
            listState.dispatchRawDelta(-remaining)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .nestedScroll(controller.nestedScrollConnection)
    ) {
        Layout(
            content = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clipToBounds()
                        .onSizeChanged { size ->
                            controller.updateHeaderHeight(size.height)
                        }
                        .draggable(
                            orientation = Orientation.Vertical,
                            state = headerDragState
                        )
                ) {
                    header()
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    content()
                }
            },
            modifier = Modifier.fillMaxSize()
        ) { measurables, constraints ->
            val headerPlaceable = measurables[0].measure(
                constraints.copy(
                    minWidth = constraints.maxWidth,
                    minHeight = 0,
                    maxHeight = Constraints.Infinity
                )
            )
            val fullHeaderHeight = headerPlaceable.height
            val clampedOffset = controller.headerOffsetPx.coerceIn(-fullHeaderHeight.toFloat(), 0f)
            val visibleHeaderHeight = (fullHeaderHeight + clampedOffset.roundToInt())
                .coerceIn(0, fullHeaderHeight)

            val remainingHeight = (constraints.maxHeight - visibleHeaderHeight).coerceAtLeast(0)
            val contentPlaceable = measurables[1].measure(
                constraints.copy(
                    minWidth = constraints.maxWidth,
                    minHeight = remainingHeight,
                    maxHeight = remainingHeight
                )
            )

            layout(constraints.maxWidth, constraints.maxHeight) {
                contentPlaceable.placeRelative(0, visibleHeaderHeight)
                if (visibleHeaderHeight > 0) {
                    headerPlaceable.placeRelative(0, clampedOffset.roundToInt())
                }
            }
        }
    }
}

/**
 * Compact quick-capture input field styled to match Tymora's Material 3 surfaces
 * in both Light and Dark modes while occupying significantly less vertical space
 * than a full-height OutlinedTextField.
 */
@Composable
fun CompactQuickInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    leadingIconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    trailingIcon: (@Composable () -> Unit)? = null,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 2,
    onSubmit: (() -> Unit)? = null,
    allowBlankSubmit: Boolean = false,
    focusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val borderColor = if (isFocused) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (isFocused) 1.5.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = if (trailingIcon != null) 4.dp else 10.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = leadingIconTint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    singleLine = singleLine,
                    maxLines = maxLines,
                    keyboardOptions = KeyboardOptions(
                        imeAction = if (onSubmit != null) ImeAction.Done else ImeAction.Default
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (onSubmit != null && (allowBlankSubmit || value.isNotBlank())) {
                                onSubmit()
                            }
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                        .onFocusChanged { isFocused = it.isFocused }
                )
            }
            if (trailingIcon != null) {
                trailingIcon()
            }
        }
    }
}

/**
 * Space-efficient expandable search input revealed when the user taps a compact search icon.
 */
@Composable
fun ExpandableCompactSearchBar(
    visible: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(visible) {
        if (visible) {
            runCatching { focusRequester.requestFocus() }
        } else {
            focusManager.clearFocus()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()
    ) {
        Box(modifier = modifier.fillMaxWidth()) {
            CompactQuickInputField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = placeholder,
                leadingIcon = Icons.Rounded.Search,
                leadingIconTint = MaterialTheme.colorScheme.primary,
                singleLine = true,
                onSubmit = { focusManager.clearFocus() },
                allowBlankSubmit = true,
                focusRequester = focusRequester,
                trailingIcon = {
                    IconButton(
                        onClick = {
                            onQueryChange("")
                            onClose()
                        },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close search",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            )
        }
    }
}
