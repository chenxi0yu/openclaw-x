package ai.openclaw.app.ui.chat

import ai.openclaw.app.chat.ChatMessageContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatDocumentLinksTest {
  @Test
  fun mediaLinesBecomeCardsInPlace() {
    val chunks =
      splitChatMediaLinks(
        "报告写好了：\n\nMEDIA:/home/node/.openclaw/workspace/out/report.docx\n\n结尾一句",
      )

    assertEquals(3, chunks.size)
    assertEquals("报告写好了：", (chunks[0] as ChatTextChunk.Markdown).text)
    val document = chunks[1] as ChatTextChunk.Document
    assertEquals("report.docx", document.link.displayName)
    assertEquals("docx", document.link.extension)
    assertEquals("/home/node/.openclaw/workspace/out/report.docx", document.link.sourcePath)
    assertEquals("结尾一句", (chunks[2] as ChatTextChunk.Markdown).text)
  }

  @Test
  fun remoteOrInboundMediaStaysText() {
    val text = "MEDIA:https://example.com/a.png\nMEDIA:media://inbound/abc"
    val chunks = splitChatMediaLinks(text)

    assertEquals(1, chunks.size)
    assertTrue(chunks.single() is ChatTextChunk.Markdown)
  }

  @Test
  fun backtickedPathIsAccepted() {
    val chunks = splitChatMediaLinks("MEDIA:`/home/node/.openclaw/workspace/notes.md`")

    val link = (chunks.single() as ChatTextChunk.Document).link
    assertEquals("/home/node/.openclaw/workspace/notes.md", link.sourcePath)
    assertEquals("notes.md", link.displayName)
  }

  @Test
  fun plainReplyKeepsTheMarkdownPath() {
    val chunks = splitChatMediaLinks("没有附件的普通回复。")

    assertEquals(listOf("没有附件的普通回复。"), chunks.map { (it as ChatTextChunk.Markdown).text })
  }

  @Test
  fun attachmentPartsBecomeCardsThatKeepTheirGatewayUrl() {
    val link =
      attachmentDocumentLink(
        ChatMessageContent(
          type = "file",
          fileName = "测试文档.md",
          url = "/__openclaw__/assistant-media?source=/home/node/.openclaw/workspace/测试文档.md",
        ),
      )

    assertNotNull(link)
    assertEquals("测试文档.md", link!!.displayName)
    assertEquals("md", link.extension)
    assertEquals("/__openclaw__/assistant-media?source=/home/node/.openclaw/workspace/测试文档.md", link.url)
  }

  @Test
  fun attachmentWithoutAFetchableUrlFallsBackToTheWorkspaceLabel() {
    val link =
      attachmentDocumentLink(
        ChatMessageContent(type = "file", fileName = "report.docx", url = "media://outgoing/abc"),
      )

    assertNotNull(link)
    assertNull(link!!.url)
    assertEquals("report.docx", link.sourcePath)
  }

  @Test
  fun formatsTheViewerCannotRenderKeepThePlainAttachmentRow() {
    assertNull(attachmentDocumentLink(ChatMessageContent(type = "file", fileName = "bundle.zip", url = "/x")))
    assertNull(attachmentDocumentLink(ChatMessageContent(type = "file", fileName = null, url = "/x")))
  }
}
