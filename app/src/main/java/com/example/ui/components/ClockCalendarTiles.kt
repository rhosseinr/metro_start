package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.LauncherSettings
import com.example.domain.model.LiveTilePayload
import com.example.domain.model.TileItem
import com.example.domain.model.TileSize
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val TABULAR_NUMERALS = "tnum"

private data class CalendarSnapshot(
    val dayNumber: Int,
    val dayNumberText: String,
    val weekdayFull: String,
    val weekdayShort: String,
    val monthFull: String,
    val monthShort: String,
    val year: Int,
    val monthYearLabel: String,
    val fullDateShort: String,
    val weekDays: List<WeekDaySlot>,
    val monthWeeks: List<List<Int?>>,
    val weekdayInitials: List<String>
)

private data class WeekDaySlot(
    val dayNumber: Int,
    val initial: String,
    val isToday: Boolean
)

private fun buildCalendarSnapshot(timestampMillis: Long): CalendarSnapshot {
    val locale = Locale.getDefault()
    val date = Date(timestampMillis)
    val cal = Calendar.getInstance(locale).apply { timeInMillis = timestampMillis }

    val dayNumber = cal.get(Calendar.DAY_OF_MONTH)
    val dayNumberText = SimpleDateFormat("d", locale).format(date)
    val weekdayFull = SimpleDateFormat("EEEE", locale).format(date)
    val weekdayShort = SimpleDateFormat("EEE", locale).format(date).uppercase(locale)
    val monthFull = SimpleDateFormat("MMMM", locale).format(date)
    val monthShort = SimpleDateFormat("MMM", locale).format(date).uppercase(locale)
    val year = cal.get(Calendar.YEAR)
    val monthYearLabel = SimpleDateFormat("MMMM yyyy", locale).format(date)
    val fullDateShort = SimpleDateFormat("EEE, MMM d", locale).format(date)

    val firstDayOfWeek = cal.firstDayOfWeek

    // 7-day strip starting from locale's firstDayOfWeek containing today
    val weekStart = (cal.clone() as Calendar).apply {
        val diff = (get(Calendar.DAY_OF_WEEK) - firstDayOfWeek + 7) % 7
        add(Calendar.DAY_OF_YEAR, -diff)
    }
    val initialFmt = SimpleDateFormat("EEEEE", locale)
    val weekDays = (0 until 7).map { offset ->
        val slotCal = (weekStart.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
        val slotDay = slotCal.get(Calendar.DAY_OF_MONTH)
        val isToday = slotCal.get(Calendar.YEAR) == cal.get(Calendar.YEAR) &&
            slotCal.get(Calendar.DAY_OF_YEAR) == cal.get(Calendar.DAY_OF_YEAR)
        WeekDaySlot(
            dayNumber = slotDay,
            initial = initialFmt.format(slotCal.time).take(1).uppercase(locale),
            isToday = isToday
        )
    }
    val weekdayInitials = weekDays.map { it.initial }

    // Month matrix aligned to firstDayOfWeek
    val monthStart = (cal.clone() as Calendar).apply {
        set(Calendar.DAY_OF_MONTH, 1)
    }
    val leadingBlanks = (monthStart.get(Calendar.DAY_OF_WEEK) - firstDayOfWeek + 7) % 7
    val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val cells = mutableListOf<Int?>()
    repeat(leadingBlanks) { cells.add(null) }
    for (d in 1..maxDay) {
        cells.add(d)
    }
    while (cells.size % 7 != 0) {
        cells.add(null)
    }
    val monthWeeks = cells.chunked(7)

    return CalendarSnapshot(
        dayNumber = dayNumber,
        dayNumberText = dayNumberText,
        weekdayFull = weekdayFull,
        weekdayShort = weekdayShort,
        monthFull = monthFull,
        monthShort = monthShort,
        year = year,
        monthYearLabel = monthYearLabel,
        fullDateShort = fullDateShort,
        weekDays = weekDays,
        monthWeeks = monthWeeks,
        weekdayInitials = weekdayInitials
    )
}

private fun formatTimezoneOffsetLabel(timestampMillis: Long): String {
    val tz = TimeZone.getDefault()
    val offsetMs = tz.getOffset(timestampMillis)
    val totalMinutes = offsetMs / 60_000
    val sign = if (totalMinutes >= 0) "+" else "-"
    val absMin = abs(totalMinutes)
    val hours = absMin / 60
    val mins = absMin % 60
    return if (mins == 0) {
        "UTC$sign$hours"
    } else {
        String.format(Locale.US, "UTC%s%d:%02d", sign, hours, mins)
    }
}

private fun Modifier.subtleMetroTileSheen(): Modifier = this.drawBehind {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.08f),
                Color.Transparent,
                Color.Black.copy(alpha = 0.14f)
            )
        )
    )
}

// =============================================================================================
// CALENDAR LIVE TILE
// =============================================================================================

@Composable
fun CalendarFrontFace(
    tile: TileItem,
    payload: LiveTilePayload,
    settings: LauncherSettings
) {
    val snap = remember(payload.timestampMillis) { buildCalendarSnapshot(payload.timestampMillis) }
    val hasEvent = remember(payload.body, snap.weekdayFull) {
        payload.body.isNotBlank() && !payload.body.equals(snap.weekdayFull, ignoreCase = true)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .subtleMetroTileSheen()
    ) {
        val isCompact = maxWidth < 100.dp || maxHeight < 100.dp
        val isVeryCompact = maxWidth < 52.dp || maxHeight < 52.dp
        val isWideCompact = maxWidth < 210.dp || maxHeight < 104.dp

        when (tile.size) {
            TileSize.SMALL -> CalendarSmallFace(
                snap = snap,
                hasEvent = hasEvent,
                isVeryCompact = isVeryCompact,
                showLabel = !settings.hideLabelsOnSmallTiles && !isVeryCompact,
                label = tile.label
            )

            TileSize.MEDIUM -> CalendarMediumFace(
                snap = snap,
                payload = payload,
                hasEvent = hasEvent,
                isCompact = isCompact,
                label = tile.label
            )

            TileSize.WIDE, TileSize.FULL_WIDE -> CalendarWideFace(
                snap = snap,
                payload = payload,
                hasEvent = hasEvent,
                isCompact = isWideCompact
            )

            TileSize.LARGE, TileSize.FULL_LARGE -> CalendarLargeFace(
                snap = snap,
                payload = payload,
                hasEvent = hasEvent,
                isCompact = isWideCompact
            )
        }
    }
}

@Composable
private fun CalendarSmallFace(
    snap: CalendarSnapshot,
    hasEvent: Boolean,
    isVeryCompact: Boolean,
    showLabel: Boolean,
    label: String
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isVeryCompact) 2.dp else 3.dp, vertical = if (isVeryCompact) 1.5.dp else 2.dp)
        ) {
            // Subtle top weekday bar matching a refined Metro date leaf
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (isVeryCompact) 1.5.dp else 4.dp)
                    .fillMaxWidth()
                    .background(Color.White.copy(alpha = 0.14f))
                    .padding(vertical = if (isVeryCompact) 0.5.dp else 1.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = snap.weekdayShort.take(3),
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = if (isVeryCompact) 6.5.sp else 9.sp,
                    lineHeight = if (isVeryCompact) 8.sp else 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp,
                    maxLines = 1
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = if (isVeryCompact) 10.dp else 11.dp, bottom = if (showLabel) 10.dp else 0.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = snap.dayNumberText,
                    color = Color.White,
                    style = TextStyle(
                        fontSize = if (isVeryCompact) 16.sp else 23.sp,
                        lineHeight = if (isVeryCompact) 16.sp else 24.sp,
                        fontWeight = FontWeight.Light,
                        fontFeatureSettings = TABULAR_NUMERALS
                    ),
                    maxLines = 1
                )
                if (hasEvent) {
                    Box(
                        modifier = Modifier
                            .size(if (isVeryCompact) 3.dp else 4.dp)
                            .background(Color.White, CircleShape)
                    )
                }
            }
        }

        if (showLabel) {
            UnifiedTileBottomLabel(
                text = label,
                tileSize = TileSize.SMALL,
                isCompact = isVeryCompact,
                reserveForBadge = false
            )
        }
    }
}

@Composable
private fun CalendarMediumFace(
    snap: CalendarSnapshot,
    payload: LiveTilePayload,
    hasEvent: Boolean,
    isCompact: Boolean,
    label: String
) {
    val pad = if (isCompact) 6.dp else 10.dp
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = pad,
                    end = pad,
                    top = pad,
                    bottom = if (hasEvent) pad else if (isCompact) 16.dp else 20.dp
                ),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top header bar: short weekday + subtle month chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isCompact) snap.weekdayShort else snap.weekdayFull,
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = if (isCompact) 9.sp else 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = if (isCompact) 0.4.sp else 0.2.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .background(Color.White.copy(alpha = 0.16f))
                        .padding(horizontal = if (isCompact) 3.5.dp else 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = snap.monthShort,
                        color = Color.White,
                        fontSize = if (isCompact) 7.5.sp else 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp,
                        maxLines = 1
                    )
                }
            }

            // Center hero day number + crisp accent rule
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = snap.dayNumberText,
                    color = Color.White,
                    style = TextStyle(
                        fontSize = if (isCompact) 28.sp else 44.sp,
                        lineHeight = if (isCompact) 28.sp else 44.sp,
                        fontWeight = FontWeight.Light,
                        fontFeatureSettings = TABULAR_NUMERALS
                    ),
                    maxLines = 1
                )
            }

            // Bottom: next event preview if available
            if (hasEvent) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isCompact) 4.5.dp else 5.5.dp)
                            .background(Color.White, CircleShape)
                    )
                    Text(
                        text = payload.body,
                        color = Color.White.copy(alpha = 0.94f),
                        fontSize = if (isCompact) 9.5.sp else 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Spacer(Modifier.height(1.dp))
            }
        }

        if (!hasEvent) {
            UnifiedTileBottomLabel(
                text = label,
                tileSize = TileSize.MEDIUM,
                isCompact = isCompact,
                reserveForBadge = true
            )
            Text(
                text = snap.year.toString(),
                color = Color.White.copy(alpha = 0.60f),
                style = TextStyle(
                    fontSize = if (isCompact) 9.sp else 10.sp,
                    fontFeatureSettings = TABULAR_NUMERALS
                ),
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        end = TileLabelMetrics.startInset(false, isCompact),
                        bottom = TileLabelMetrics.bottomInset(false, isCompact)
                    )
            )
        }
    }
}

@Composable
private fun CalendarWideFace(
    snap: CalendarSnapshot,
    payload: LiveTilePayload,
    hasEvent: Boolean,
    isCompact: Boolean
) {
    val pad = if (isCompact) 6.dp else 12.dp
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(pad),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left date pedestal
        Column(
            modifier = Modifier
                .width(if (isCompact) 46.dp else 78.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = snap.weekdayShort,
                color = Color.White.copy(alpha = 0.84f),
                fontSize = if (isCompact) 8.sp else 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.7.sp,
                maxLines = 1
            )
            Text(
                text = snap.dayNumberText,
                color = Color.White,
                style = TextStyle(
                    fontSize = if (isCompact) 28.sp else 46.sp,
                    lineHeight = if (isCompact) 28.sp else 46.sp,
                    fontWeight = FontWeight.Light,
                    fontFeatureSettings = TABULAR_NUMERALS
                ),
                maxLines = 1
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = if (isCompact) snap.monthShort else "${snap.monthShort} ${snap.year}",
                color = Color.White.copy(alpha = 0.70f),
                style = TextStyle(
                    fontSize = if (isCompact) 7.5.sp else 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.3.sp,
                    fontFeatureSettings = TABULAR_NUMERALS
                ),
                maxLines = 1
            )
        }

        // Crisp vertical architectural divider
        Box(
            modifier = Modifier
                .padding(horizontal = if (isCompact) 5.dp else 10.dp, vertical = 3.dp)
                .width(1.dp)
                .fillMaxHeight()
                .background(Color.White.copy(alpha = 0.22f))
        )

        // Right panel: Next event OR live 7-day week strip
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            if (hasEvent) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Event,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.82f),
                        modifier = Modifier.size(if (isCompact) 11.dp else 13.dp)
                    )
                    Text(
                        text = stringResource(R.string.calendar_tile_next_label),
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = if (isCompact) 8.5.sp else 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.7.sp,
                        maxLines = 1
                    )
                }
                Text(
                    text = payload.body,
                    color = Color.White,
                    fontSize = if (isCompact) 12.sp else 14.5.sp,
                    lineHeight = if (isCompact) 15.sp else 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (payload.subtitle.isNotBlank()) {
                    Text(
                        text = payload.subtitle,
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = if (isCompact) 9.5.sp else 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = snap.weekdayFull,
                        color = Color.White,
                        fontSize = if (isCompact) 12.5.sp else 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = snap.monthFull,
                        color = Color.White.copy(alpha = 0.76f),
                        fontSize = if (isCompact) 10.sp else 12.sp,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Minimalist real 7-day strip highlighting today (weight-distributed so it never clips in 4-col mode)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    snap.weekDays.forEach { slot ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(1.5.dp)
                        ) {
                            Text(
                                text = slot.initial,
                                color = Color.White.copy(alpha = if (slot.isToday) 1f else 0.56f),
                                fontSize = if (isCompact) 7.sp else 8.5.sp,
                                fontWeight = if (slot.isToday) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                            Box(
                                modifier = Modifier
                                    .size(if (isCompact) 11.dp else 16.dp)
                                    .then(
                                        if (slot.isToday) {
                                            Modifier.background(Color.White)
                                        } else {
                                            Modifier
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = slot.dayNumber.toString(),
                                    color = if (slot.isToday) Color(0xFF141414) else Color.White.copy(alpha = 0.85f),
                                    style = TextStyle(
                                        fontSize = if (isCompact) 7.sp else 9.sp,
                                        fontWeight = if (slot.isToday) FontWeight.Bold else FontWeight.Normal,
                                        fontFeatureSettings = TABULAR_NUMERALS
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarLargeFace(
    snap: CalendarSnapshot,
    payload: LiveTilePayload,
    hasEvent: Boolean,
    isCompact: Boolean
) {
    val pad = if (isCompact) 8.dp else 12.dp
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(pad),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Executive month header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = snap.weekdayFull,
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = if (isCompact) 9.5.sp else 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = snap.monthYearLabel,
                    color = Color.White,
                    fontSize = if (isCompact) 12.5.sp else 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .background(Color.White.copy(alpha = 0.16f))
                    .padding(horizontal = if (isCompact) 6.dp else 8.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = snap.dayNumberText,
                    color = Color.White,
                    style = TextStyle(
                        fontSize = if (isCompact) 18.sp else 24.sp,
                        lineHeight = if (isCompact) 20.sp else 26.sp,
                        fontWeight = FontWeight.Light,
                        fontFeatureSettings = TABULAR_NUMERALS
                    ),
                    maxLines = 1
                )
            }
        }

        // Hairline rule
        Box(
            modifier = Modifier
                .padding(vertical = if (isCompact) 3.dp else 5.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.20f))
        )

        // Full real monthly calendar grid
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            // Weekday initial headers
            Row(modifier = Modifier.fillMaxWidth()) {
                snap.weekdayInitials.forEach { initial ->
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initial,
                            color = Color.White.copy(alpha = 0.58f),
                            fontSize = if (isCompact) 8.sp else 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }

            // Weeks (weight-distributed rows so 6-week months never clip vertically in 4-col mode)
            snap.monthWeeks.forEach { week ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    week.forEach { day ->
                        val isToday = day == snap.dayNumber
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            if (day != null) {
                                Box(
                                    modifier = Modifier
                                        .size(if (isCompact) 12.5.dp else 17.dp)
                                        .then(
                                            if (isToday) Modifier.background(Color.White) else Modifier
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = day.toString(),
                                        color = if (isToday) Color(0xFF141414) else Color.White.copy(alpha = 0.90f),
                                        style = TextStyle(
                                            fontSize = if (isCompact) 7.5.sp else 10.sp,
                                            lineHeight = if (isCompact) 8.sp else 11.sp,
                                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                            fontFeatureSettings = TABULAR_NUMERALS
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom agenda strip (shows real next event if granted, otherwise clean subtle label bar)
        if (hasEvent) {
            Spacer(Modifier.height(if (isCompact) 2.dp else 4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White.copy(alpha = 0.14f))
                    .padding(horizontal = 6.dp, vertical = if (isCompact) 2.dp else 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .background(Color.White, CircleShape)
                )
                Text(
                    text = payload.body,
                    color = Color.White,
                    fontSize = if (isCompact) 9.sp else 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!isCompact && payload.subtitle.isNotBlank()) {
                    Text(
                        text = payload.subtitle,
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 9.5.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun CalendarAgendaBackFace(
    tile: TileItem,
    payload: LiveTilePayload,
    settings: LauncherSettings
) {
    val snap = remember(payload.timestampMillis) { buildCalendarSnapshot(payload.timestampMillis) }
    val hasEvent = remember(payload.body, snap.weekdayFull) {
        payload.body.isNotBlank() && !payload.body.equals(snap.weekdayFull, ignoreCase = true)
    }

    if (tile.size == TileSize.SMALL) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .subtleMetroTileSheen()
                .padding(4.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = snap.monthShort,
                    color = Color.White.copy(alpha = 0.80f),
                    fontSize = 8.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp,
                    maxLines = 1
                )
                Text(
                    text = snap.year.toString(),
                    color = Color.White,
                    style = TextStyle(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = TABULAR_NUMERALS
                    ),
                    maxLines = 1
                )
            }
        }
        return
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .subtleMetroTileSheen()
    ) {
        val isCompact = maxWidth < 100.dp || maxHeight < 100.dp
        val pad = if (isCompact) 6.dp else 12.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = pad, end = pad, top = pad, bottom = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarToday,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.86f),
                    modifier = Modifier.size(if (isCompact) 11.dp else 13.dp)
                )
                Text(
                    text = snap.fullDateShort,
                    color = Color.White.copy(alpha = 0.86f),
                    fontSize = if (isCompact) 9.5.sp else 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.22f))
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (hasEvent) {
                        stringResource(R.string.calendar_tile_next_label)
                    } else {
                        stringResource(R.string.calendar_tile_today_label)
                    },
                    color = Color.White.copy(alpha = 0.70f),
                    fontSize = if (isCompact) 8.sp else 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp,
                    maxLines = 1
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = payload.body.ifBlank { snap.weekdayFull },
                    color = Color.White,
                    fontSize = if (isCompact) 12.sp else if (tile.size == TileSize.LARGE) 20.sp else 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = if (tile.size == TileSize.LARGE) 4 else 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (payload.subtitle.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = payload.subtitle,
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = if (isCompact) 9.5.sp else 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        UnifiedTileBottomLabel(
            text = tile.label,
            tileSize = tile.size,
            isCompact = isCompact,
            color = Color.White.copy(alpha = 0.90f),
            reserveForBadge = false
        )
    }
}

// =============================================================================================
// CLOCK LIVE TILE (DIGITAL FRONT + PRECISION ANALOG BACK)
// =============================================================================================

@Composable
fun ClockLiveTileContent(
    tile: TileItem,
    payload: LiveTilePayload,
    settings: LauncherSettings
) {
    val snap = remember(payload.timestampMillis) { buildCalendarSnapshot(payload.timestampMillis) }
    val tzLabel = remember(payload.timestampMillis) { formatTimezoneOffsetLabel(payload.timestampMillis) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .subtleMetroTileSheen()
    ) {
        val isCompact = maxWidth < 100.dp || maxHeight < 100.dp
        val isVeryCompact = maxWidth < 52.dp || maxHeight < 52.dp
        val isWideCompact = maxWidth < 210.dp || maxHeight < 104.dp

        val style = settings.clockTileStyle
        when (tile.size) {
            TileSize.SMALL -> ClockSmallDigitalFace(
                payload = payload,
                snap = snap,
                isVeryCompact = isVeryCompact,
                showLabel = !settings.hideLabelsOnSmallTiles && !isVeryCompact,
                label = tile.label
            )

            TileSize.MEDIUM -> if (style == com.example.domain.model.ClockTileStyle.DUAL) {
                ClockMediumDualFace(
                    payload = payload,
                    snap = snap,
                    isCompact = isCompact
                )
            } else {
                ClockMediumDigitalFace(
                    payload = payload,
                    snap = snap,
                    isCompact = isCompact,
                    label = tile.label
                )
            }

            TileSize.WIDE, TileSize.FULL_WIDE -> if (style == com.example.domain.model.ClockTileStyle.DIGITAL) {
                ClockWideDigitalOnlyFace(
                    payload = payload,
                    snap = snap,
                    tzLabel = tzLabel,
                    isCompact = isWideCompact
                )
            } else {
                ClockWideHybridFace(
                    payload = payload,
                    snap = snap,
                    tzLabel = tzLabel,
                    isCompact = isWideCompact
                )
            }

            TileSize.LARGE, TileSize.FULL_LARGE -> if (style == com.example.domain.model.ClockTileStyle.DIGITAL) {
                ClockLargeDigitalOnlyFace(
                    payload = payload,
                    snap = snap,
                    tzLabel = tzLabel,
                    isCompact = isWideCompact
                )
            } else {
                ClockLargeDualFace(
                    payload = payload,
                    snap = snap,
                    tzLabel = tzLabel,
                    isCompact = isWideCompact
                )
            }
        }
    }
}

@Composable
private fun ClockMediumDualFace(
    payload: LiveTilePayload,
    snap: CalendarSnapshot,
    isCompact: Boolean
) {
    val pad = if (isCompact) 6.dp else 9.dp
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(pad),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        PrecisionAnalogDial(
            timestampMillis = payload.timestampMillis,
            showMinuteTicks = !isCompact,
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 2.dp)
                .aspectRatio(1f)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = payload.title,
                color = Color.White,
                style = TextStyle(
                    fontSize = if (isCompact) 12.sp else 16.sp,
                    lineHeight = if (isCompact) 13.sp else 17.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = TABULAR_NUMERALS
                ),
                maxLines = 1
            )
            Text(
                text = "${snap.weekdayShort.take(3)} ${snap.dayNumberText}",
                color = Color.White.copy(alpha = 0.78f),
                style = TextStyle(
                    fontSize = if (isCompact) 7.5.sp else 9.5.sp,
                    fontFeatureSettings = TABULAR_NUMERALS
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ClockWideDigitalOnlyFace(
    payload: LiveTilePayload,
    snap: CalendarSnapshot,
    tzLabel: String,
    isCompact: Boolean
) {
    val pad = if (isCompact) 8.dp else 14.dp
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(pad),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isCompact) snap.weekdayShort else snap.weekdayFull,
                color = Color.White.copy(alpha = 0.84f),
                fontSize = if (isCompact) 9.5.sp else 12.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
            Text(
                text = tzLabel,
                color = Color.White.copy(alpha = 0.65f),
                style = TextStyle(
                    fontSize = if (isCompact) 8.sp else 10.5.sp,
                    fontFeatureSettings = TABULAR_NUMERALS
                ),
                maxLines = 1
            )
        }
        Text(
            text = payload.title,
            color = Color.White,
            style = TextStyle(
                fontSize = if (isCompact) 30.sp else 54.sp,
                lineHeight = if (isCompact) 31.sp else 54.sp,
                fontWeight = FontWeight.Light,
                fontFeatureSettings = TABULAR_NUMERALS,
                letterSpacing = (-1.4).sp
            ),
            maxLines = 1
        )
        Text(
            text = payload.subtitle.ifBlank { snap.fullDateShort },
            color = Color.White.copy(alpha = 0.86f),
            style = TextStyle(
                fontSize = if (isCompact) 9.sp else 12.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = TABULAR_NUMERALS
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ClockLargeDigitalOnlyFace(
    payload: LiveTilePayload,
    snap: CalendarSnapshot,
    tzLabel: String,
    isCompact: Boolean
) {
    val pad = if (isCompact) 10.dp else 16.dp
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(pad),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = snap.weekdayFull,
                color = Color.White,
                fontSize = if (isCompact) 12.sp else 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .background(Color.White.copy(alpha = 0.14f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = tzLabel,
                    color = Color.White.copy(alpha = 0.88f),
                    style = TextStyle(
                        fontSize = if (isCompact) 8.sp else 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = TABULAR_NUMERALS
                    ),
                    maxLines = 1
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = payload.title,
                color = Color.White,
                style = TextStyle(
                    fontSize = if (isCompact) 36.sp else 62.sp,
                    lineHeight = if (isCompact) 38.sp else 64.sp,
                    fontWeight = FontWeight.Thin,
                    fontFeatureSettings = TABULAR_NUMERALS,
                    letterSpacing = (-1.6).sp
                ),
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .width(if (isCompact) 28.dp else 40.dp)
                    .height(2.dp)
                    .background(Color.White.copy(alpha = 0.5f))
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = payload.subtitle.ifBlank { snap.fullDateShort },
                color = Color.White.copy(alpha = 0.86f),
                style = TextStyle(
                    fontSize = if (isCompact) 10.sp else 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = TABULAR_NUMERALS
                ),
                maxLines = 1
            )
            Icon(
                imageVector = Icons.Default.Schedule,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.65f),
                modifier = Modifier.size(if (isCompact) 16.dp else 20.dp)
            )
        }
    }
}

@Composable
private fun ClockSmallDigitalFace(
    payload: LiveTilePayload,
    snap: CalendarSnapshot,
    isVeryCompact: Boolean,
    showLabel: Boolean,
    label: String
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 2.dp, vertical = 3.dp)
                .padding(bottom = if (showLabel) 9.dp else 0.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = snap.weekdayShort.take(3),
                color = Color.White.copy(alpha = 0.72f),
                fontSize = if (isVeryCompact) 7.sp else 8.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.5.sp,
                maxLines = 1
            )
            Text(
                text = payload.title,
                color = Color.White,
                style = TextStyle(
                    fontSize = if (isVeryCompact) 12.sp else 16.sp,
                    lineHeight = if (isVeryCompact) 13.sp else 17.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = TABULAR_NUMERALS,
                    letterSpacing = (-0.4).sp
                ),
                maxLines = 1
            )
        }

        if (showLabel) {
            UnifiedTileBottomLabel(
                text = label,
                tileSize = TileSize.SMALL,
                isCompact = isVeryCompact,
                reserveForBadge = false
            )
        }
    }
}

@Composable
private fun ClockMediumDigitalFace(
    payload: LiveTilePayload,
    snap: CalendarSnapshot,
    isCompact: Boolean,
    label: String
) {
    val pad = if (isCompact) 7.dp else 10.dp
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = pad,
                    end = pad,
                    top = pad,
                    bottom = if (isCompact) 16.dp else 20.dp
                ),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Eyebrow with subtle clock icon + short weekday
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = snap.weekdayShort,
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = if (isCompact) 9.sp else 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.9.sp,
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.70f),
                    modifier = Modifier.size(if (isCompact) 11.dp else 13.dp)
                )
            }

            // Monumental crisp digital readout
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = payload.title,
                    color = Color.White,
                    style = TextStyle(
                        fontSize = if (isCompact) 21.sp else 33.sp,
                        lineHeight = if (isCompact) 22.sp else 34.sp,
                        fontWeight = FontWeight.Light,
                        fontFeatureSettings = TABULAR_NUMERALS,
                        letterSpacing = (-0.8).sp
                    ),
                    maxLines = 1
                )
                Spacer(Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .width(if (isCompact) 18.dp else 24.dp)
                        .height(1.5.dp)
                        .background(Color.White.copy(alpha = 0.48f))
                )
            }
            Spacer(Modifier.height(1.dp))
        }

        // Bottom: crisp aligned label & date on the shared tile baseline
        UnifiedTileBottomLabel(
            text = label,
            tileSize = TileSize.MEDIUM,
            isCompact = isCompact,
            reserveForBadge = true
        )
        Text(
            text = payload.subtitle.ifBlank { "${snap.monthShort} ${snap.dayNumberText}" },
            color = Color.White.copy(alpha = 0.82f),
            style = TextStyle(
                fontSize = if (isCompact) 9.sp else 10.5.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = TABULAR_NUMERALS
            ),
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = TileLabelMetrics.startInset(false, isCompact),
                    bottom = TileLabelMetrics.bottomInset(false, isCompact)
                )
        )
    }
}

@Composable
private fun ClockWideHybridFace(
    payload: LiveTilePayload,
    snap: CalendarSnapshot,
    tzLabel: String,
    isCompact: Boolean
) {
    val pad = if (isCompact) 7.dp else 12.dp
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(pad),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: Monumental digital readout + date + timezone
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (isCompact) snap.weekdayShort else snap.weekdayFull,
                color = Color.White.copy(alpha = 0.84f),
                fontSize = if (isCompact) 9.sp else 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = payload.title,
                color = Color.White,
                style = TextStyle(
                    fontSize = if (isCompact) 23.sp else 44.sp,
                    lineHeight = if (isCompact) 24.sp else 44.sp,
                    fontWeight = FontWeight.Light,
                    fontFeatureSettings = TABULAR_NUMERALS,
                    letterSpacing = if (isCompact) (-0.8).sp else (-1.2).sp
                ),
                maxLines = 1
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 4.dp else 6.dp)
            ) {
                Text(
                    text = payload.subtitle.ifBlank { "${snap.monthShort} ${snap.dayNumberText}" },
                    color = Color.White.copy(alpha = 0.86f),
                    style = TextStyle(
                        fontSize = if (isCompact) 8.5.sp else 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = TABULAR_NUMERALS
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!isCompact) {
                    Box(
                        modifier = Modifier
                            .size(3.dp)
                            .background(Color.White.copy(alpha = 0.45f), CircleShape)
                    )
                    Text(
                        text = tzLabel,
                        color = Color.White.copy(alpha = 0.65f),
                        style = TextStyle(
                            fontSize = 10.sp,
                            fontFeatureSettings = TABULAR_NUMERALS
                        ),
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.width(if (isCompact) 5.dp else 10.dp))

        // Right: Precision live analog companion dial
        PrecisionAnalogDial(
            timestampMillis = payload.timestampMillis,
            showMinuteTicks = true,
            modifier = Modifier
                .fillMaxHeight(if (isCompact) 0.90f else 1f)
                .padding(vertical = 2.dp)
                .aspectRatio(1f)
        )
    }
}

@Composable
private fun ClockLargeDualFace(
    payload: LiveTilePayload,
    snap: CalendarSnapshot,
    tzLabel: String,
    isCompact: Boolean
) {
    val pad = if (isCompact) 9.dp else 12.dp
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(pad),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = snap.weekdayFull,
                color = Color.White,
                fontSize = if (isCompact) 11.sp else 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${snap.monthShort} ${snap.dayNumberText}",
                color = Color.White.copy(alpha = 0.78f),
                style = TextStyle(
                    fontSize = if (isCompact) 10.sp else 12.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = TABULAR_NUMERALS
                ),
                maxLines = 1
            )
        }

        PrecisionAnalogDial(
            timestampMillis = payload.timestampMillis,
            showMinuteTicks = true,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = if (isCompact) 4.dp else 6.dp)
                .aspectRatio(1f)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.18f))
        )

        Spacer(Modifier.height(if (isCompact) 3.dp else 5.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = payload.title,
                color = Color.White,
                style = TextStyle(
                    fontSize = if (isCompact) 19.sp else 32.sp,
                    lineHeight = if (isCompact) 20.sp else 32.sp,
                    fontWeight = FontWeight.Light,
                    fontFeatureSettings = TABULAR_NUMERALS,
                    letterSpacing = (-0.8).sp
                ),
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .background(Color.White.copy(alpha = 0.14f))
                    .padding(horizontal = if (isCompact) 4.dp else 6.dp, vertical = 1.5.dp)
            ) {
                Text(
                    text = tzLabel,
                    color = Color.White.copy(alpha = 0.88f),
                    style = TextStyle(
                        fontSize = if (isCompact) 7.5.sp else 10.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = TABULAR_NUMERALS
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Refined Swiss/Bauhaus minimalist analog watch face drawn on Canvas.
 * Shown on the back face of the Clock Live Tile and integrated into Wide/Large digital tiles.
 */
@Composable
fun ClockAnalogBackFace(
    tile: TileItem,
    payload: LiveTilePayload,
    settings: LauncherSettings
) {
    val snap = remember(payload.timestampMillis) { buildCalendarSnapshot(payload.timestampMillis) }
    val tzLabel = remember(payload.timestampMillis) { formatTimezoneOffsetLabel(payload.timestampMillis) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .subtleMetroTileSheen()
    ) {
        val isCompact = maxWidth < 100.dp || maxHeight < 100.dp
        val isWideCompact = maxWidth < 210.dp || maxHeight < 104.dp
        val pad = if (tile.size == TileSize.SMALL) 4.dp else if (isCompact || isWideCompact) 6.dp else 10.dp

        when (tile.size) {
            TileSize.SMALL -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(pad),
                    contentAlignment = Alignment.Center
                ) {
                    PrecisionAnalogDial(
                        timestampMillis = payload.timestampMillis,
                        showMinuteTicks = false,
                        modifier = Modifier
                            .fillMaxSize()
                            .aspectRatio(1f)
                    )
                }
            }

            TileSize.MEDIUM -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(pad),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    PrecisionAnalogDial(
                        timestampMillis = payload.timestampMillis,
                        showMinuteTicks = true,
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = if (isCompact) 2.dp else 4.dp)
                            .aspectRatio(1f)
                    )
                    Text(
                        text = if (isCompact) "${snap.weekdayShort} ${snap.dayNumberText}" else "${snap.weekdayShort} · ${snap.monthShort} ${snap.dayNumberText}",
                        color = Color.White.copy(alpha = 0.88f),
                        style = TextStyle(
                            fontSize = if (isCompact) 8.sp else 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.3.sp,
                            fontFeatureSettings = TABULAR_NUMERALS
                        ),
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }

            TileSize.WIDE, TileSize.FULL_WIDE -> {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(pad),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    PrecisionAnalogDial(
                        timestampMillis = payload.timestampMillis,
                        showMinuteTicks = true,
                        modifier = Modifier
                            .fillMaxHeight(if (isWideCompact) 0.90f else 1f)
                            .padding(vertical = 2.dp)
                            .aspectRatio(1f)
                    )
                    Spacer(Modifier.width(if (isWideCompact) 6.dp else 12.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = payload.title,
                            color = Color.White,
                            style = TextStyle(
                                fontSize = if (isWideCompact) 21.sp else 36.sp,
                                lineHeight = if (isWideCompact) 22.sp else 37.sp,
                                fontWeight = FontWeight.Light,
                                fontFeatureSettings = TABULAR_NUMERALS
                            ),
                            maxLines = 1
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = snap.fullDateShort,
                            color = Color.White.copy(alpha = 0.86f),
                            fontSize = if (isWideCompact) 9.sp else 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = tzLabel,
                            color = Color.White.copy(alpha = 0.65f),
                            style = TextStyle(
                                fontSize = if (isWideCompact) 7.5.sp else 10.sp,
                                fontFeatureSettings = TABULAR_NUMERALS
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            TileSize.LARGE, TileSize.FULL_LARGE -> {
                ClockLargeDualFace(
                    payload = payload,
                    snap = snap,
                    tzLabel = tzLabel,
                    isCompact = isWideCompact
                )
            }
        }
    }
}

@Composable
private fun PrecisionAnalogDial(
    timestampMillis: Long,
    showMinuteTicks: Boolean,
    modifier: Modifier = Modifier
) {
    val calendar = remember(timestampMillis) {
        Calendar.getInstance().apply { timeInMillis = timestampMillis }
    }
    val hour = calendar.get(Calendar.HOUR)
    val minute = calendar.get(Calendar.MINUTE)
    val dialCd = stringResource(R.string.clock_tile_analog_cd)

    Canvas(
        modifier = modifier.semantics { contentDescription = dialCd }
    ) {
        val minDim = size.minDimension
        val radius = (minDim * 0.47f).coerceAtLeast(10f)
        val center = Offset(size.width / 2f, size.height / 2f)
        val isMini = minDim < 50.dp.toPx()

        // Translucent dial surface tint for depth on both glass and solid tiles
        drawCircle(
            color = Color.White.copy(alpha = 0.08f),
            radius = radius,
            center = center
        )

        // Outer machined watch bezel
        drawCircle(
            color = Color.White.copy(alpha = 0.42f),
            radius = radius,
            center = center,
            style = Stroke(width = if (isMini) 1.dp.toPx() else 1.5.dp.toPx())
        )

        // Precision 60-minute or 12-hour markers
        val tickCount = if (showMinuteTicks && !isMini) 60 else 12
        for (i in 0 until tickCount) {
            val isHour = !showMinuteTicks || isMini || i % 5 == 0
            val hourIndex = if (showMinuteTicks && !isMini) i / 5 else i
            val isCardinal = isHour && hourIndex % 3 == 0
            val stepDeg = if (showMinuteTicks && !isMini) 6.0 else 30.0
            val angleRad = (i * stepDeg - 90.0) * (PI / 180.0)

            val outerR = radius * 0.94f
            val innerR = when {
                isCardinal -> radius * 0.74f
                isHour -> radius * 0.82f
                else -> radius * 0.89f
            }
            val tickAlpha = when {
                isCardinal -> 0.98f
                isHour -> 0.68f
                else -> 0.24f
            }
            val tickWidth = when {
                isCardinal -> if (isMini) 1.3.dp.toPx() else 2.2.dp.toPx()
                isHour -> if (isMini) 0.9.dp.toPx() else 1.3.dp.toPx()
                else -> 0.75.dp.toPx()
            }

            drawLine(
                color = Color.White.copy(alpha = tickAlpha),
                start = Offset(
                    center.x + (innerR * cos(angleRad)).toFloat(),
                    center.y + (innerR * sin(angleRad)).toFloat()
                ),
                end = Offset(
                    center.x + (outerR * cos(angleRad)).toFloat(),
                    center.y + (outerR * sin(angleRad)).toFloat()
                ),
                strokeWidth = tickWidth,
                cap = StrokeCap.Round
            )
        }

        // Angles
        val hourAngle = ((hour + minute / 60f) * 30f - 90f) * (PI / 180.0)
        val minAngle = (minute * 6f - 90f) * (PI / 180.0)

        val hourTip = Offset(
            center.x + (radius * 0.50f * cos(hourAngle)).toFloat(),
            center.y + (radius * 0.50f * sin(hourAngle)).toFloat()
        )
        val hourTail = Offset(
            center.x - (radius * 0.12f * cos(hourAngle)).toFloat(),
            center.y - (radius * 0.12f * sin(hourAngle)).toFloat()
        )
        val minTip = Offset(
            center.x + (radius * 0.74f * cos(minAngle)).toFloat(),
            center.y + (radius * 0.74f * sin(minAngle)).toFloat()
        )
        val minTail = Offset(
            center.x - (radius * 0.15f * cos(minAngle)).toFloat(),
            center.y - (radius * 0.15f * sin(minAngle)).toFloat()
        )

        // Subtle dark hand shadows for separation
        val shadowOffset = Offset(0.dp.toPx(), 1.dp.toPx())
        if (!isMini) {
            drawLine(
                color = Color.Black.copy(alpha = 0.24f),
                start = hourTail + shadowOffset,
                end = hourTip + shadowOffset,
                strokeWidth = 3.2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.Black.copy(alpha = 0.22f),
                start = minTail + shadowOffset,
                end = minTip + shadowOffset,
                strokeWidth = 2.1.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Hour hand (with counterweight tail)
        drawLine(
            color = Color.White,
            start = hourTail,
            end = hourTip,
            strokeWidth = if (isMini) 1.8.dp.toPx() else 2.9.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Minute hand (with counterweight tail)
        drawLine(
            color = Color.White.copy(alpha = 0.94f),
            start = minTail,
            end = minTip,
            strokeWidth = if (isMini) 1.2.dp.toPx() else 1.85.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Machined center pivot cap
        drawCircle(
            color = Color.White,
            radius = if (isMini) 1.8.dp.toPx() else 3.2.dp.toPx(),
            center = center
        )
        if (!isMini) {
            drawCircle(
                color = Color(0xFF1A1A1A).copy(alpha = 0.72f),
                radius = 1.2.dp.toPx(),
                center = center
            )
        }
    }
}
