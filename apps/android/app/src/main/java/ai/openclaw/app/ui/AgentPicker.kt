package ai.openclaw.app.ui

import ai.openclaw.app.GatewayAgentSummary
import ai.openclaw.app.selectableAgents
import ai.openclaw.app.ui.design.ClawAgentAvatar
import ai.openclaw.app.ui.design.ClawGlassMenuItem
import ai.openclaw.app.ui.design.ClawTheme
import ai.openclaw.app.ui.design.LocalClawMorphMenuHost
import ai.openclaw.app.ui.design.agentAvatarSource
import ai.openclaw.app.ui.design.clawMorphTrigger
import ai.openclaw.app.ui.design.clawPressDrag
import ai.openclaw.app.ui.design.drawClawSoftPillShadow
import androidx.compose.ui.draw.drawBehind
import ai.openclaw.app.ui.design.rememberClawHaptics
import ai.openclaw.app.ui.design.rememberClawPressDrag
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop

internal data class AgentPickerState(
  val agents: List<GatewayAgentSummary>,
  val selectedAgentId: String?,
) {
  val selected: GatewayAgentSummary?
    get() = agents.firstOrNull { it.id == selectedAgentId }
}

internal fun agentPickerState(
  agents: List<GatewayAgentSummary>,
  selectedAgentId: String?,
  fallbackToFirst: Boolean = true,
): AgentPickerState {
  val selectable = agents.selectableAgents().distinctBy(GatewayAgentSummary::id)
  val requestedAgentId = selectedAgentId?.trim()?.takeIf(String::isNotEmpty)
  val effectiveAgentId =
    selectable
      .firstOrNull { it.id == requestedAgentId }
      ?.id
      ?: if (fallbackToFirst) selectable.firstOrNull()?.id else requestedAgentId
  return AgentPickerState(
    agents = selectable,
    selectedAgentId = effectiveAgentId,
  )
}

internal fun agentPickerName(agent: GatewayAgentSummary): String = agent.name?.trim()?.takeIf(String::isNotEmpty) ?: agent.id

internal fun agentPickerLabel(state: AgentPickerState): String? = state.selected?.let(::agentPickerName) ?: state.selectedAgentId

@Composable
internal fun AgentPicker(
  state: AgentPickerState,
  onSelectAgent: (String) -> Unit,
  modifier: Modifier = Modifier,
  backdrop: Backdrop? = null,
  chromeAlpha: Float = 1f,
) {
  val selectedAgentId = state.selectedAgentId ?: return
  val label = agentPickerLabel(state) ?: return
  val morphTrigger = clawMorphTrigger(LocalClawMorphMenuHost.current)
  val haptics = rememberClawHaptics()
  val interaction = remember { MutableInteractionSource() }
  val colors = ClawTheme.colors
  val dark = colors.canvas.luminance() < 0.5f
  val pressDrag = rememberClawPressDrag(glow = dark)
  val capsule = remember { RoundedCornerShape(percent = 50) }

  Box(modifier = modifier) {
    Box(
      modifier =
        Modifier
          // The trigger must wrap the glass and press layer, not sit inside them.
          .then(morphTrigger.modifier)
          .then(if (backdrop != null) Modifier.clawPressDrag(pressDrag) else Modifier)
          // Cap the pill at about five characters of the agent name (see the
          // row paddings and icon widths below); shorter names keep a short pill.
          .widthIn(max = 156.dp)
          .height(SidebarControlHeight)
          .then(if (backdrop != null) Modifier.drawBehind { drawClawSoftPillShadow(chromeAlpha) } else Modifier)
          .clickable(
            interactionSource = interaction,
            indication = null,
            role = Role.Button,
          ) {
            haptics.tap()
            morphTrigger.open(
              origin = TransformOrigin(0f, 0f),
              panelWidth = 240.dp,
            ) {
              state.agents.forEach { agent ->
                ClawGlassMenuItem(
                  label = agentPickerName(agent),
                  leading = { AgentPickerAvatar(agent = agent, size = 26) },
                  selected = agent.id == selectedAgentId,
                  onClick = { onSelectAgent(agent.id) },
                )
              }
            }
          }.then(if (backdrop != null) pressDrag.modifier.then(pressDrag.gestureModifier) else Modifier),
    ) {
      if (backdrop != null) {
        Box(
          modifier =
            Modifier
              .matchParentSize()
              .graphicsLayer { alpha = chromeAlpha }
              .clip(capsule)
              .clawSidebarFrostedGlass(backdrop, dark, capsule),
        )
      }
      Row(
        // Leading inset centres the 28dp avatar on the 22dp row-icon column
        // below (14dp bar padding + 12dp row padding + 11dp icon centre).
        modifier = Modifier.fillMaxHeight().padding(start = 9.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        state.selected?.let { selected -> AgentPickerAvatar(agent = selected, size = 28) }
        Text(
          text = label,
          style = ClawTheme.type.body.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
          color = ClawTheme.colors.text,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Icon(
          imageVector = Icons.Default.UnfoldMore,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
          tint = ClawTheme.colors.textMuted,
        )
      }
    }
  }
}

@Composable
private fun AgentPickerAvatar(
  agent: GatewayAgentSummary,
  size: Int,
) {
  val avatarSize = size.dp
  ClawAgentAvatar(source = agentAvatarSource(agent), size = avatarSize) {
    Box(
      modifier = Modifier.size(avatarSize).clip(CircleShape).background(ClawTheme.colors.surfacePressed),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = agent.emoji?.trim()?.takeIf(String::isNotEmpty) ?: agentPickerName(agent).take(1).uppercase(),
        style = ClawTheme.type.caption,
      )
    }
  }
}
