package com.clearchain.app.presentation.shared.requestdetail

import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.clearchain.app.R
import com.clearchain.app.data.remote.dto.MessageData
import com.clearchain.app.presentation.components.InlineSpinner
import com.clearchain.app.presentation.components.LoadingState
import com.clearchain.app.presentation.components.UpdatingBar
import com.clearchain.app.ui.theme.Alpha
import com.clearchain.app.ui.theme.BorderWidth
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.ChatBubbleMaxWidth
import com.clearchain.app.ui.theme.ChatBubbleMineShape
import com.clearchain.app.ui.theme.ChatBubbleTheirsShape
import com.clearchain.app.ui.theme.ChatMaxHeight
import com.clearchain.app.ui.theme.ControlHeight
import com.clearchain.app.ui.theme.ControlIconSize
import com.clearchain.app.ui.theme.ControlPadding
import com.clearchain.app.ui.theme.EmptyStatePadding
import com.clearchain.app.ui.theme.HeaderPadding
import com.clearchain.app.ui.theme.IconGap
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.ScreenHPadding
import com.clearchain.app.ui.theme.ShapeMedium
import com.clearchain.app.util.DateTimeUtils

/**
 * The messages between a request's two parties, in a bottom sheet: the thread (scrolled to the newest), then a
 * one-line input with a send button. While a send reloads the thread, a bar runs along its top.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatSheet(
    messages: List<MessageData>,
    currentUserId: String,
    messageInput: String,
    isSending: Boolean,
    isLoading: Boolean,
    onInputChanged: (String) -> Unit,
    onSend: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.padding(horizontal = ScreenHPadding).padding(bottom = HeaderPadding),
            verticalArrangement = Arrangement.spacedBy(ListGap)
        ) {
            Text(
                stringResource(R.string.label_messages_section),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            UpdatingBar(visible = isLoading && messages.isNotEmpty())
            when {
                messages.isEmpty() && isLoading ->
                    LoadingState(Modifier.fillMaxWidth().padding(vertical = EmptyStatePadding))
                messages.isEmpty() -> Box(
                    Modifier.fillMaxWidth().padding(vertical = EmptyStatePadding),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        stringResource(R.string.msg_no_messages),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                else -> MessageThread(messages, currentUserId)
            }
            MessageInput(messageInput, isSending, onInputChanged, onSend)
        }
    }
}

/** The thread, newest at the bottom, scrolled there whenever a message arrives. */
@Composable
private fun MessageThread(messages: List<MessageData>, currentUserId: String) {
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxWidth().heightIn(max = ChatMaxHeight),
        verticalArrangement = Arrangement.spacedBy(IconGap)
    ) {
        items(messages) { message -> ChatBubble(message = message, isMine = message.senderId == currentUserId) }
    }
}

/** One-line input and its send button; the button is a full touch target around a control-height circle. */
@Composable
private fun MessageInput(
    messageInput: String,
    isSending: Boolean,
    onInputChanged: (String) -> Unit,
    onSend: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val borderColor = if (focused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    val canSend = messageInput.isNotBlank() && !isSending

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ListGap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicTextField(
            value = messageInput,
            onValueChange = onInputChanged,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = ControlHeight)
                .border(BorderWidth, borderColor, ShapeMedium)
                .padding(horizontal = CardPadding),
            textStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurface),
            singleLine = true,
            interactionSource = interactionSource,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send, keyboardType = KeyboardType.Text),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
            enabled = !isSending,
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier.heightIn(min = ControlHeight),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (messageInput.isEmpty()) {
                        Text(
                            stringResource(R.string.hint_type_message),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = Alpha.Placeholder)
                        )
                    }
                    innerTextField()
                }
            }
        )
        // Surface(onClick) widens its touch area to the minimum interactive size around the circle.
        Surface(
            onClick = onSend,
            enabled = canSend,
            modifier = Modifier.size(ControlHeight),
            shape = CircleShape,
            color = if (canSend || isSending) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (isSending) {
                    InlineSpinner(color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        stringResource(R.string.cd_send),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(ControlIconSize)
                    )
                }
            }
        }
    }
}

/** One message: yours on the right in `primary`, theirs on the left under the sender's name; then when it was sent. */
@Composable
private fun ChatBubble(message: MessageData, isMine: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(LabelGap)
    ) {
        if (!isMine) {
            Text(
                message.senderName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = LabelGap)
            )
        }
        Surface(
            shape = if (isMine) ChatBubbleMineShape else ChatBubbleTheirsShape,
            color = if (isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.widthIn(max = ChatBubbleMaxWidth)
        ) {
            Text(
                message.content,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isMine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = CardPadding, vertical = ControlPadding)
            )
        }
        Text(
            DateTimeUtils.getTimeAgo(LocalContext.current, message.sentAt),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = ControlPadding)
        )
    }
}
