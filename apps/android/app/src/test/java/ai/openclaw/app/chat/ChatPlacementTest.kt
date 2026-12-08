package ai.openclaw.app.chat

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatPlacementTest {
  private fun environments() =
    buildJsonObject {
      put(
        "environments",
        buildJsonArray {
          add(
            buildJsonObject {
              put("id", JsonPrimitive("gateway"))
              put("type", JsonPrimitive("local"))
              put("status", JsonPrimitive("available"))
              put("platform", JsonPrimitive("linux"))
            },
          )
          add(
            buildJsonObject {
              put("id", JsonPrimitive("node:alpha"))
              put("type", JsonPrimitive("node"))
              put("label", JsonPrimitive("Alpha"))
              put("status", JsonPrimitive("available"))
              put("sessionHost", JsonPrimitive(true))
            },
          )
          add(
            buildJsonObject {
              put("id", JsonPrimitive("node:beta"))
              put("type", JsonPrimitive("node"))
              put("label", JsonPrimitive("Beta"))
              put("status", JsonPrimitive("available"))
              put("sessionHost", JsonPrimitive(false))
            },
          )
          add(
            buildJsonObject {
              put("id", JsonPrimitive("node:gamma"))
              put("type", JsonPrimitive("node"))
              put("label", JsonPrimitive("Gamma"))
              put("status", JsonPrimitive("unavailable"))
              put("sessionHost", JsonPrimitive(true))
            },
          )
        },
      )
    }

  @Test
  fun `environment projection keeps the host and gates nodes by hosting and status`() {
    val devices = parsePlacementEnvironments(environments())
    assertEquals(4, devices.size)
    assertEquals("", devices[0].id)
    assertFalse(devices[0].isNode)
    assertTrue(devices[0].enabled)

    val alpha = devices.first { it.id == "alpha" }
    assertEquals("Alpha", alpha.label)
    assertTrue(alpha.enabled)

    assertFalse(devices.first { it.id == "beta" }.enabled)
    assertFalse(devices.first { it.id == "gamma" }.enabled)
  }

  @Test
  fun `create params prefer a project and carry the worktree base`() {
    val params =
      placementCreateParams(
        ChatPlacementSelection(
          projectId = "workspace:main",
          workspaceFolder = "/home/node/.openclaw/workspace",
          worktree = true,
          worktreeBase = "release",
          worktreeName = "feature-a",
        ),
      )
    assertEquals("workspace:main", params["projectId"])
    assertEquals(null, params["cwd"])
    assertEquals("true", params["worktree"])
    assertEquals("release", params["worktreeBaseRef"])
    assertEquals("feature-a", params["worktreeName"])
  }

  @Test
  fun `create params fall back to the selected folder`() {
    val params =
      placementCreateParams(
        ChatPlacementSelection(workspaceFolder = "/home/node/.openclaw/workspace/share"),
      )
    assertEquals("/home/node/.openclaw/workspace/share", params["cwd"])
    assertEquals(null, params["projectId"])
    assertEquals(null, params["worktree"])
  }

  @Test
  fun `create params carry the selected category`() {
    val params =
      placementCreateParams(
        ChatPlacementSelection(workspaceFolder = "/home/node/.openclaw/workspace", category = " 工作 "),
      )
    assertEquals("工作", params["category"])

    assertEquals(null, placementCreateParams(ChatPlacementSelection())["category"])
  }

  @Test
  fun `category options keep gateway order and dedupe stored names case-insensitively`() {
    val merged =
      mergePlacementCategories(
        gatewayGroups = listOf("工作", "Ideas", " 工作 "),
        storedGroups = listOf("ideas", "本地", ""),
      )
    assertEquals(listOf("工作", "Ideas", "本地"), merged)
  }

  @Test
  fun `worktree names collapse to the gateway branch pattern`() {
    assertEquals("my-feature", placementWorktreeName("  My Feature! "))
    assertTrue(placementWorktreeNameValid("my-feature"))
    assertTrue(placementWorktreeNameValid(""))
    assertFalse(placementWorktreeNameValid("My Feature"))
  }

  @Test
  fun `folder labels take the last segment`() {
    assertEquals("share", placementFolderName("/home/node/.openclaw/workspace/share/"))
    assertEquals("", placementFolderName(""))
  }
}
