package ai.openclaw.app.ui

import ai.openclaw.app.GatewayProfileAvatarImage
import ai.openclaw.app.gateway.GatewayPresencePerson
import ai.openclaw.app.gateway.GatewayPresenceSummary
import ai.openclaw.app.ui.chat.PlacementSheetFrame
import ai.openclaw.app.ui.design.AgentAvatarSource
import ai.openclaw.app.ui.design.ClawAgentAvatar
import ai.openclaw.app.ui.design.ClawTheme
import ai.openclaw.app.ui.image.decodeRemoteImageBitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Online roster from Gateway presence: avatar, name, and the number of sessions
 * the person is watching. Same card stack as the Inbox.
 */
@Composable
internal fun PresenceSheetHost(
  presence: GatewayPresenceSummary,
  sessionCounts: Map<String, Int>,
  onDismiss: () -> Unit,
  loadAvatar: suspend (String) -> GatewayProfileAvatarImage?,
) {
  PlacementSheetFrame(
    contentKey = "people",
    title = "在线",
    canGoBack = false,
    onBack = onDismiss,
    onDismiss = onDismiss,
    dismissSignal = 0,
    actionIcon = null,
    actionDescription = null,
    onAction = null,
  ) {
    if (presence.people.isEmpty()) {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(smoothCardShape(28.dp))
            .background(ClawTheme.colors.surface)
            .padding(horizontal = 16.dp, vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Text(
          text = "当前没有其他人在线。",
          style = ClawTheme.type.body,
          color = ClawTheme.colors.textMuted,
        )
      }
    } else {
      presence.people.forEach { person ->
        PresencePersonCard(
          person = person,
          sessionCount =
            sessionCounts[person.id]
              ?: if (sessionCounts.isEmpty()) person.sessionCount else 0,
          loadAvatar = loadAvatar,
        )
      }
    }
  }
}

@Composable
private fun PresencePersonCard(
  person: GatewayPresencePerson,
  sessionCount: Int,
  loadAvatar: suspend (String) -> GatewayProfileAvatarImage?,
) {
  val colors = ClawTheme.colors
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(smoothCardShape(28.dp))
        .background(colors.surface)
        .padding(horizontal = 14.dp, vertical = 12.dp)
        .semantics { contentDescription = person.label },
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    PresenceAvatar(person = person, loadAvatar = loadAvatar)
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = person.label,
        style = ClawTheme.type.body.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
        color = colors.text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = "$sessionCount 个会话",
        style = ClawTheme.type.caption.copy(fontSize = 12.5.sp),
        color = colors.textMuted,
      )
    }
  }
}

@Composable
private fun PresenceAvatar(
  person: GatewayPresencePerson,
  loadAvatar: suspend (String) -> GatewayProfileAvatarImage?,
) {
  val colors = ClawTheme.colors
  val remoteUrl =
    remember(person.avatarUrl) {
      val url = person.avatarUrl?.trim().orEmpty()
      url.takeIf { it.startsWith("https://") || it.startsWith("http://") }
    }
  var fetched by remember(person.id) { mutableStateOf<android.graphics.Bitmap?>(null) }
  LaunchedEffect(person.id, remoteUrl) {
    if (remoteUrl != null) return@LaunchedEffect
    val image = runCatching { loadAvatar(person.id) }.getOrNull() ?: return@LaunchedEffect
    val bitmap =
      withContext(Dispatchers.Default) {
        decodeRemoteImageBitmap(
          bytes = image.bytes,
          maxDimension = 256,
          expectedContentType = image.mimeType,
        )
      }
    if (bitmap != null) fetched = bitmap
  }
  val bitmap = fetched
  when {
    remoteUrl != null ->
      ClawAgentAvatar(
        source = AgentAvatarSource.Remote(remoteUrl),
        size = 44.dp,
        shape = CircleShape,
      ) {
        PresenceAvatarInitial(person)
      }

    bitmap != null ->
      Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        modifier = Modifier.size(44.dp).clip(CircleShape),
        contentScale = ContentScale.Crop,
      )

    else -> PresenceAvatarInitial(person)
  }
}

@Composable
private fun PresenceAvatarInitial(person: GatewayPresencePerson) {
  val colors = ClawTheme.colors
  Box(
    modifier =
      Modifier
        .size(44.dp)
        .clip(CircleShape)
        .background(colors.surfacePressed),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = person.label.take(1).uppercase(),
      style = ClawTheme.type.body.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
      color = colors.textMuted,
    )
  }
}