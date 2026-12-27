package dev.nonlog.chromecctshare

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareLabelMatcherTest {

    @Test
    fun matchesStandardLocalizedShareLabels() {
        assertTrue(ShareLabelMatcher.isShareLabel("Share"))
        assertTrue(ShareLabelMatcher.isShareLabel("Share link"))
        assertTrue(ShareLabelMatcher.isShareLabel("Share file"))
        assertTrue(ShareLabelMatcher.isShareLabel("分享"))
        assertTrue(ShareLabelMatcher.isShareLabel("分享文件"))
        assertTrue(ShareLabelMatcher.isShareLabel("分享链接"))
        assertTrue(ShareLabelMatcher.isShareLabel("共有"))
        assertTrue(ShareLabelMatcher.isShareLabel("공유"))
        assertTrue(ShareLabelMatcher.isShareLabel("Teilen"))
        assertTrue(ShareLabelMatcher.isShareLabel("Partager"))
        assertTrue(ShareLabelMatcher.isShareLabel("Compartir"))
    }

    @Test
    fun rejectsNonShareToolbarButtons() {
        assertFalse(ShareLabelMatcher.isShareLabel(null))
        assertFalse(ShareLabelMatcher.isShareLabel(""))
        assertFalse(ShareLabelMatcher.isShareLabel("Bookmark"))
        assertFalse(ShareLabelMatcher.isShareLabel("Save"))
        assertFalse(ShareLabelMatcher.isShareLabel("Copy link"))
        assertFalse(ShareLabelMatcher.isShareLabel("收藏"))
        assertFalse(ShareLabelMatcher.isShareLabel("复制链接"))
        assertFalse(ShareLabelMatcher.isShareLabel("Screen share"))
        assertFalse(ShareLabelMatcher.isShareLabel("Screenshare"))
    }

    @Test
    fun supportsExtraKeywordsAndForceAll() {
        assertFalse(ShareLabelMatcher.isShareLabel("转发给好友"))
        assertTrue(ShareLabelMatcher.isShareLabel("转发给好友", extraKeywordsCsv = "转发, 传送"))
        assertTrue(ShareLabelMatcher.isShareLabel("CustomAction", hijackAllCustomToolbarButtons = true))
    }
}
