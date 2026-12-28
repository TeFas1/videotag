package videotag.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExplorerPathTest {

    @Test
    void acceptsNormalAbsolutePaths() {
        assertTrue(MainFrame.isSafeExplorerPath("D:\\videos\\demo.mp4"));
        assertTrue(MainFrame.isSafeExplorerPath("D:\\视频 素材\\a b.mp4"));
    }

    @Test
    void rejectsNullEmptyQuotesAndControlCharacters() {
        assertFalse(MainFrame.isSafeExplorerPath(null));
        assertFalse(MainFrame.isSafeExplorerPath(""));
        assertFalse(MainFrame.isSafeExplorerPath("D:\\a\"b.mp4"));
        assertFalse(MainFrame.isSafeExplorerPath("D:\\a\nb.mp4"));
        assertFalse(MainFrame.isSafeExplorerPath("D:\\a\tb.mp4"));
        assertFalse(MainFrame.isSafeExplorerPath("D:\\a\u007fb.mp4"));
    }
}
