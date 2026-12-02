package com.download.manager.padm

import com.download.manager.padm.download.engine.DownloadContentInspector
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadContentInspectorTest {

    @Test
    fun htmlContentTypeIsDetectedWithParametersAndCase() {
        assertTrue(DownloadContentInspector.isHtmlContentType("text/html; charset=utf-8"))
        assertTrue(DownloadContentInspector.isHtmlContentType("APPLICATION/XHTML+XML"))
        assertFalse(DownloadContentInspector.isHtmlContentType("application/octet-stream"))
        assertFalse(DownloadContentInspector.isHtmlContentType(null))
    }

    @Test
    fun htmlBodyIsDetectedEvenWhenMislabeled() {
        val doctype = "<!DOCTYPE html><html><body>blocked</body></html>".encodeToByteArray()
        val whitespace = "\n\t  <html lang=\"en\">".encodeToByteArray()
        val xml = "<?xml version=\"1.0\"?><html xmlns=\"http://www.w3.org/1999/xhtml\">"
            .encodeToByteArray()

        assertTrue(DownloadContentInspector.looksLikeHtml(doctype, doctype.size))
        assertTrue(DownloadContentInspector.looksLikeHtml(whitespace, whitespace.size))
        assertTrue(DownloadContentInspector.looksLikeHtml(xml, xml.size))
    }

    @Test
    fun binaryPayloadsAreNotMistakenForHtml() {
        val apkMagic = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00)
        val pdfMagic = "%PDF-1.7".encodeToByteArray()

        assertFalse(DownloadContentInspector.looksLikeHtml(apkMagic, apkMagic.size))
        assertFalse(DownloadContentInspector.looksLikeHtml(pdfMagic, pdfMagic.size))
        assertFalse(DownloadContentInspector.looksLikeHtml(ByteArray(0), 0))
    }

    @Test
    fun textTargetsMayKeepHtml() {
        assertTrue(DownloadContentInspector.allowsHtmlBody("page.html"))
        assertTrue(DownloadContentInspector.allowsHtmlBody("notes.TXT"))
        assertFalse(DownloadContentInspector.allowsHtmlBody("app.apk"))
        assertFalse(DownloadContentInspector.allowsHtmlBody("video.mp4"))
    }
}
