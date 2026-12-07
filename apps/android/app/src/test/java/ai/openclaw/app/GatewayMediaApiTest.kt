package ai.openclaw.app

import org.junit.Assert.assertEquals
import org.junit.Test

class GatewayMediaApiTest {
  @Test
  fun relativeMediaPathsAnchorOnTheAgentWorkspace() {
    assertEquals(
      "/home/node/.openclaw/workspace/测试文档.md",
      resolveAssistantMediaSource("测试文档.md", "/home/node/.openclaw/workspace"),
    )
    assertEquals(
      "/home/node/.openclaw/workspace/out/a.docx",
      resolveAssistantMediaSource("./out/a.docx", "/home/node/.openclaw/workspace/"),
    )
  }

  @Test
  fun absoluteMediaPathsStayUntouched() {
    val workspace = "/home/node/.openclaw/workspace"

    assertEquals("/tmp/a.md", resolveAssistantMediaSource("/tmp/a.md", workspace))
    assertEquals("~/a.md", resolveAssistantMediaSource("~/a.md", workspace))
    assertEquals("C:\\tmp\\a.md", resolveAssistantMediaSource("C:\\tmp\\a.md", workspace))
  }

  @Test
  fun unknownWorkspaceLeavesThePathAsIs() {
    assertEquals("a.md", resolveAssistantMediaSource("  a.md  ", null))
  }
}
