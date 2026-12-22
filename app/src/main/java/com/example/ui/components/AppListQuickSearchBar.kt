package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.engine.FuzzyAppSearchEngine

/**
 * Windows 10 Mobile styled top quick search bar for the alphabetical App List drawer.
 *
 * Features a sharp zero-radius outline that illuminates with the system accent on focus,
 * an integrated clear control with a full 48dp touch target, an optional Jump List shortcut,
 * and a compact live result count strip while filtering.
 */
@Composable
fun AppListQuickSearchBar(
    query: String,
    matchCount: Int,
    accent: Color,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onClear: () -> Unit,
    onOpenJumpList: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val isActive = isFocused || query.isNotEmpty()

    val borderColor by animateColorAsState(
        targetValue = if (isActive) accent else MaterialTheme.colorScheme.outline,
        animationSpec = tween(durationMillis = 160),
        label = "appSearchBorder"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isActive) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = 160),
        label = "appSearchIcon"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("all_apps_quick_search_container")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Sharp flat Metro search input box
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .background(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(
                            alpha = if (isFocused) 0.92f else 0.58f
                        ),
                        shape = RectangleShape
                    )
                    .border(
                        width = if (isActive) 1.5.dp else 1.dp,
                        color = borderColor,
                        shape = RectangleShape
                    )
                    .padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_apps_hint),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp
                        ),
                        cursorBrush = SolidColor(accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSubmitSearch() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { isFocused = it.isFocused }
                            .testTag("all_apps_search_input")
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier.testTag("all_apps_search_clear")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.clear_search),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    Spacer(Modifier.width(12.dp))
                }
            }

            // Signature Windows 10 Mobile Jump List quick launcher button ("#A")
            val jumpDesc = stringResource(R.string.jump_list_open)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f),
                        shape = RectangleShape
                    )
                    .border(1.dp, accent, RectangleShape)
                    .semantics { contentDescription = jumpDesc }
                    .clickable(role = Role.Button, onClick = onOpenJumpList)
                    .testTag("all_apps_jump_list_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "#A",
                    color = accent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }

        // Compact live filtering status bar shown while a query is active
        AnimatedVisibility(
            visible = query.isNotBlank(),
            enter = expandVertically(tween(150)) + fadeIn(tween(150)),
            exit = shrinkVertically(tween(120)) + fadeOut(tween(120))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = pluralStringResource(R.plurals.search_results_count, matchCount, matchCount),
                    color = accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("all_apps_search_count")
                )
                if (matchCount > 0) {
                    Text(
                        text = stringResource(R.string.search_press_enter_hint),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

/**
 * Computes matched character indices inside [label] for [query], preferring contiguous
 * substring matches and falling back to ordered fuzzy subsequence characters.
 * Safely handles Latin diacritics and Persian/Arabic normalization.
 */
fun findAppLabelMatchIndices(label: String, query: String): Set<Int> {
    val normQuery = FuzzyAppSearchEngine.normalize(query)
    if (normQuery.isEmpty() || label.isEmpty()) return emptySet()

    // Build normalized character list mapped back to original label indices
    val normChars = ArrayList<Char>(label.length)
    val origIndices = ArrayList<Int>(label.length)
    for (i in label.indices) {
        val normChar = FuzzyAppSearchEngine.normalize(label[i].toString())
        if (normChar.isEmpty()) continue
        for (c in normChar) {
            normChars.add(c)
            origIndices.add(i)
        }
    }
    if (normChars.isEmpty()) return emptySet()

    val normLabel = String(normChars.toCharArray())

    // 1. Prefer contiguous substring match
    val subStart = normLabel.indexOf(normQuery)
    if (subStart >= 0) {
        val end = (subStart + normQuery.length).coerceAtMost(origIndices.size)
        return (subStart until end).mapTo(linkedSetOf()) { origIndices[it] }
    }

    // 2. Prefer first-char + contiguous remainder (e.g. "wapp" -> "W" + "App" in "WhatsApp")
    if (normQuery.length > 1 && normLabel.startsWith(normQuery[0])) {
        val restIdx = normLabel.indexOf(normQuery.substring(1), startIndex = 1)
        if (restIdx > 0) {
            val end = (restIdx + normQuery.length - 1).coerceAtMost(origIndices.size)
            return buildSet {
                add(origIndices[0])
                for (i in restIdx until end) add(origIndices[i])
            }
        }
    }

    // 3. Fallback: in-order fuzzy subsequence characters
    val matched = linkedSetOf<Int>()
    var qIdx = 0
    for (i in normChars.indices) {
        if (qIdx < normQuery.length && normChars[i] == normQuery[qIdx]) {
            matched.add(origIndices[i])
            qIdx++
        }
    }
    return if (qIdx == normQuery.length) matched else emptySet()
}

/**
 * Builds an [AnnotatedString] highlighting matched characters of [label] in [accent] color.
 */
fun buildHighlightedAppLabel(
    label: String,
    query: String,
    accent: Color
): AnnotatedString {
    val indices = findAppLabelMatchIndices(label, query)
    if (indices.isEmpty()) return AnnotatedString(label)
    return buildAnnotatedString {
        append(label)
        val style = SpanStyle(color = accent, fontWeight = FontWeight.SemiBold)
        for (idx in indices) {
            if (idx in label.indices) {
                addStyle(style, idx, idx + 1)
            }
        }
    }
}
