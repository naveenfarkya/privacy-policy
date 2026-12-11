package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Man
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Woman
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.StudentGender
import com.example.domain.SeatCellState
import com.example.domain.SeatMapSummary
import com.example.domain.SeatOccupancyStatus
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.StatusSuccess

private val SeatMaleRed = Color(0xFFDC2626)
private val SeatFemaleRose = Color(0xFFE11D48)
private val SeatOtherAmber = Color(0xFFD97706)

/**
 * Reusable Gender selector with clear Male / Female / Other chips and icons.
 */
@Composable
fun GenderSelectionRow(
    selectedGender: StudentGender?,
    onSelectGender: (StudentGender) -> Unit,
    label: String? = null,
    testTagPrefix: String = "gender",
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label ?: lang.pick("Gender *", "जेंडर *", "Gender *"),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                Triple(StudentGender.MALE, lang.pick("Male", "पुरुष", "Male"), Icons.Rounded.Man),
                Triple(StudentGender.FEMALE, lang.pick("Female", "महिला", "Female"), Icons.Rounded.Woman),
                Triple(StudentGender.OTHER, lang.pick("Other", "अन्य", "Other"), Icons.Rounded.Person)
            ).forEach { (gender, text, icon) ->
                val isSelected = selectedGender == gender
                val accent = when (gender) {
                    StudentGender.MALE -> IndigoPrimary
                    StudentGender.FEMALE -> SeatFemaleRose
                    StudentGender.OTHER -> SeatOtherAmber
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectGender(gender) }
                        .testTag("${testTagPrefix}_${gender.name.lowercase()}"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(
                        width = if (isSelected) 1.6.dp else 1.dp,
                        color = if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = text,
                            tint = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = text,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Bus / Flight-Style Interactive Library Seat Map.
 * - Green = Available (tappable when `selectable = true`)
 * - Indigo = Currently Selected
 * - Red + Man icon = Occupied by Male student
 * - Rose-Red + Woman icon = Occupied by Female student
 */
@Composable
fun LibrarySeatMapGrid(
    summary: SeatMapSummary,
    selectedSeatNumber: Int? = null,
    selectable: Boolean = false,
    initialVisibleSeats: Int = 24,
    onSeatSelected: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    var showAllSeats by remember(summary.totalSeats) { mutableStateOf(summary.totalSeats <= initialVisibleSeats) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("library_seat_map_grid"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (summary.totalSeats <= 0) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = lang.pick(
                        "Seat layout will appear once total seats are configured.",
                        "कुल सीटें सेट होने के बाद लाइव सीट मैप यहाँ दिखेगा।",
                        "Total seats set hone ke baad live seat map yahan dikhega."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
            return
        }

        // Live Availability & Male/Female Occupancy Summary Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SeatStatBadge(
                label = lang.pick("${summary.availableCount} Free", "${summary.availableCount} खाली", "${summary.availableCount} Free"),
                color = StatusSuccess,
                modifier = Modifier.weight(1f)
            )
            SeatStatBadge(
                label = lang.pick("${summary.maleCount} Male", "${summary.maleCount} पुरुष", "${summary.maleCount} Male"),
                color = SeatMaleRed,
                modifier = Modifier.weight(1f)
            )
            SeatStatBadge(
                label = lang.pick("${summary.femaleCount} Female", "${summary.femaleCount} महिला", "${summary.femaleCount} Female"),
                color = SeatFemaleRose,
                modifier = Modifier.weight(1f)
            )
        }

        // Visual Legend Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SeatLegendItem(color = StatusSuccess, icon = Icons.Rounded.EventSeat, label = lang.pick("Available", "खाली", "Available"))
            if (selectable) {
                SeatLegendItem(color = IndigoPrimary, icon = Icons.Rounded.CheckCircle, label = lang.pick("Selected", "चुनी हुई", "Selected"))
            }
            SeatLegendItem(color = SeatMaleRed, icon = Icons.Rounded.Man, label = lang.pick("Male", "पुरुष", "Male"))
            SeatLegendItem(color = SeatFemaleRose, icon = Icons.Rounded.Woman, label = lang.pick("Female", "महिला", "Female"))
        }

        // Bus / Flight Study Hall Floor Container
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Study Hall Entrance / Front Desk indicator (like Bus Driver / Flight Front)
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = IndigoPrimary.copy(alpha = 0.12f),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(
                        text = lang.pick(
                            "ENTRANCE  •  SILENT READING ZONE",
                            "प्रवेश द्वार  •  शांत अध्ययन क्षेत्र",
                            "ENTRANCE  •  SILENT READING ZONE"
                        ),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = IndigoPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )
                }

                val visibleSeats = if (showAllSeats) summary.seats else summary.seats.take(initialVisibleSeats)
                val rows = remember(visibleSeats) { visibleSeats.chunked(4) }

                rows.forEach { rowSeats ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left pair (2 seats)
                        SeatCellBox(
                            cell = rowSeats.getOrNull(0),
                            isSelected = rowSeats.getOrNull(0)?.seatNumber == selectedSeatNumber,
                            selectable = selectable,
                            onSelect = onSeatSelected,
                            modifier = Modifier.weight(1f)
                        )
                        SeatCellBox(
                            cell = rowSeats.getOrNull(1),
                            isSelected = rowSeats.getOrNull(1)?.seatNumber == selectedSeatNumber,
                            selectable = selectable,
                            onSelect = onSeatSelected,
                            modifier = Modifier.weight(1f)
                        )

                        // Center Walking Aisle (Bus / Flight style)
                        Box(
                            modifier = Modifier.width(18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .height(22.dp)
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            )
                        }

                        // Right pair (2 seats)
                        SeatCellBox(
                            cell = rowSeats.getOrNull(2),
                            isSelected = rowSeats.getOrNull(2)?.seatNumber == selectedSeatNumber,
                            selectable = selectable,
                            onSelect = onSeatSelected,
                            modifier = Modifier.weight(1f)
                        )
                        SeatCellBox(
                            cell = rowSeats.getOrNull(3),
                            isSelected = rowSeats.getOrNull(3)?.seatNumber == selectedSeatNumber,
                            selectable = selectable,
                            onSelect = onSeatSelected,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (summary.totalSeats > initialVisibleSeats) {
                    OutlinedButton(
                        onClick = { showAllSeats = !showAllSeats },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("seat_map_toggle_all_button")
                    ) {
                        Icon(
                            imageVector = if (showAllSeats) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (showAllSeats) {
                                lang.pick("Show Fewer Seats", "कम सीटें दिखाएं", "Show Fewer Seats")
                            } else {
                                lang.pick(
                                    "Show All ${summary.totalSeats} Seats",
                                    "सभी ${summary.totalSeats} सीटें देखें",
                                    "Show All ${summary.totalSeats} Seats"
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeatCellBox(
    cell: SeatCellState?,
    isSelected: Boolean,
    selectable: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (cell == null) {
        Spacer(modifier = modifier.height(54.dp))
        return
    }

    val (bgColor, borderColor, fgColor, icon, statusTag) = when {
        isSelected -> SeatVisualStyle(
            bg = IndigoPrimary,
            border = IndigoPrimary,
            fg = Color.White,
            icon = Icons.Rounded.CheckCircle,
            shortTag = "YOURS"
        )
        cell.status == SeatOccupancyStatus.AVAILABLE -> SeatVisualStyle(
            bg = StatusSuccess.copy(alpha = 0.14f),
            border = StatusSuccess.copy(alpha = 0.70f),
            fg = StatusSuccess,
            icon = Icons.Rounded.EventSeat,
            shortTag = "FREE"
        )
        cell.status == SeatOccupancyStatus.OCCUPIED_FEMALE -> SeatVisualStyle(
            bg = SeatFemaleRose.copy(alpha = 0.16f),
            border = SeatFemaleRose.copy(alpha = 0.72f),
            fg = SeatFemaleRose,
            icon = Icons.Rounded.Woman,
            shortTag = "F"
        )
        cell.status == SeatOccupancyStatus.OCCUPIED_OTHER -> SeatVisualStyle(
            bg = SeatOtherAmber.copy(alpha = 0.16f),
            border = SeatOtherAmber.copy(alpha = 0.72f),
            fg = SeatOtherAmber,
            icon = Icons.Rounded.Person,
            shortTag = "BOOKED"
        )
        else -> SeatVisualStyle(
            bg = SeatMaleRed.copy(alpha = 0.16f),
            border = SeatMaleRed.copy(alpha = 0.72f),
            fg = SeatMaleRed,
            icon = Icons.Rounded.Man,
            shortTag = "M"
        )
    }

    val canTap = selectable && cell.isAvailable

    Surface(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(11.dp))
            .then(
                if (canTap) {
                    Modifier.clickable { onSelect(cell.seatNumber) }
                } else {
                    Modifier
                }
            )
            .testTag("seat_cell_${cell.seatNumber}"),
        shape = RoundedCornerShape(11.dp),
        color = bgColor,
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 4.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "${cell.label} $statusTag",
                tint = fgColor,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = cell.label,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = fgColor,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

private data class SeatVisualStyle(
    val bg: Color,
    val border: Color,
    val fg: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val shortTag: String
)

@Composable
private fun SeatStatBadge(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun SeatLegendItem(
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(12.dp)
            )
        }
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
