package com.clearchain.app.presentation.shared.requestdetail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.clearchain.app.R
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.domain.model.PickupRequest
import com.clearchain.app.domain.model.PickupRequestStatus
import com.clearchain.app.presentation.components.SectionCard
import com.clearchain.app.presentation.components.requestStatusText
import com.clearchain.app.ui.theme.BorderWidth
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.StatusColors
import com.clearchain.app.ui.theme.StepDiscSize
import com.clearchain.app.ui.theme.StepIconSize
import com.clearchain.app.ui.theme.StepLineWidth

/** A request's four steps, in order: their labels and icons. */
private val StepLabels = listOf(
    R.string.request_step_requested,
    R.string.request_step_approved,
    R.string.request_step_ready,
    R.string.request_step_picked_up
)
private val StepIcons = listOf(Icons.AutoMirrored.Filled.Send, Icons.Default.Check, Icons.Default.Inventory2, Icons.Default.TaskAlt)

/**
 * Where a request stands, worded for [viewer]: the headline and the line under it ([requestStatusText]), then the
 * four steps it moves through. A cancelled or rejected request shows a cancel mark instead of steps, which would
 * suggest progress that never happened.
 */
@Composable
fun RequestStatusCard(request: PickupRequest, viewer: OrganizationType, modifier: Modifier = Modifier) {
    val text = requestStatusText(request, viewer)
    val step = when (request.status) {
        PickupRequestStatus.PENDING -> 0
        PickupRequestStatus.APPROVED -> 1
        PickupRequestStatus.READY -> 2
        PickupRequestStatus.COMPLETED -> 3
        PickupRequestStatus.CANCELLED, PickupRequestStatus.REJECTED -> null
    }

    SectionCard(title = "") {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ListGap),
            verticalAlignment = Alignment.Top
        ) {
            if (step == null) {
                EndedDisc(rejected = request.status == PickupRequestStatus.REJECTED)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LabelGap)) {
                Text(
                    text = text.headline,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = text.line,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (step != null) RequestSteps(current = step)
    }
}

/** The mark before a cancelled or rejected request's headline, in the status-rejected pair. */
@Composable
private fun EndedDisc(rejected: Boolean) {
    Box(
        modifier = Modifier
            .size(StepDiscSize)
            .clip(CircleShape)
            .background(StatusColors.RejectedBg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (rejected) Icons.Default.Block else Icons.Default.Cancel,
            contentDescription = null,
            modifier = Modifier.size(StepIconSize),
            tint = StatusColors.RejectedOnBg
        )
    }
}

/**
 * The four steps as discs on a line, each labelled under its disc. Reached steps are filled in `primary`, and the
 * line is `primary` up to the [current] step. Labels wrap at large text while the discs stay in a line. Read as one:
 * "Step 3 of 4: Ready".
 */
@Composable
private fun RequestSteps(current: Int) {
    val currentLabel = stringResource(StepLabels[current])
    val description = stringResource(R.string.cd_request_step, current + 1, StepLabels.size, currentLabel)
    val reachedColor = MaterialTheme.colorScheme.primary
    val aheadColor = MaterialTheme.colorScheme.outlineVariant

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = description }
            .drawBehind {
                // Lines from each disc's centre to the next, behind the discs.
                val column = size.width / StepLabels.size
                val y = StepDiscSize.toPx() / 2
                for (index in 0 until StepLabels.lastIndex) {
                    drawLine(
                        color = if (index < current) reachedColor else aheadColor,
                        start = Offset(column * index + column / 2, y),
                        end = Offset(column * (index + 1) + column / 2, y),
                        strokeWidth = StepLineWidth.toPx()
                    )
                }
            },
        verticalAlignment = Alignment.Top
    ) {
        StepLabels.forEachIndexed { index, label ->
            val reached = index <= current
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(LabelGap)
            ) {
                Box(
                    modifier = Modifier
                        .size(StepDiscSize)
                        .clip(CircleShape)
                        .background(if (reached) reachedColor else MaterialTheme.colorScheme.surface)
                        .then(
                            if (reached) Modifier else Modifier.border(BorderWidth, aheadColor, CircleShape)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = StepIcons[index],
                        contentDescription = null,
                        modifier = Modifier.size(StepIconSize),
                        tint = if (reached) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = stringResource(label),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (index == current) FontWeight.Bold else null,
                    color = if (reached) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
