package indi.byhfdd.bh3rd.music.client;

import org.junit.Test;

import static org.junit.Assert.assertTrue;

public class RecordPlayerLayoutTest {

    @Test
    public void largerViewportsGiveSpaceToBothTheCoverAndTheStory() {
        RecordPlayerLayout compact = new RecordPlayerLayout(320, 240, 9);
        RecordPlayerLayout normal = new RecordPlayerLayout(480, 270, 9);
        RecordPlayerLayout roomy = new RecordPlayerLayout(800, 450, 9);

        assertTrue(compact.coverSide - 4 > 54);
        assertTrue(compact.storyLines >= 4);
        assertTrue(normal.coverSide > compact.coverSide);
        assertTrue(normal.storyTextWidth > compact.storyTextWidth);
        assertTrue(normal.storyLines >= 5);
        assertTrue(roomy.coverSide > normal.coverSide);
        assertTrue(roomy.storyLines > normal.storyLines);
    }

    @Test
    public void panelsAndControlsFitWithinTheViewportAtDifferentGuiScales() {
        int[][] screens = { { 256, 192 }, { 320, 240 }, { 427, 240 }, { 480, 270 }, { 640, 360 }, { 1920, 1080 } };
        for (int[] screen : screens) {
            RecordPlayerLayout layout = new RecordPlayerLayout(screen[0], screen[1], 9);

            assertTrue(layout.width <= screen[0] - 16 && layout.width <= 448);
            assertTrue(layout.height <= screen[1] - 12 && layout.height <= 288);
            assertTrue(layout.visibleRows > 0);
            assertTrue(RecordPlayerLayout.FIRST_ROW + layout.visibleRows * RecordPlayerLayout.ROW_HEIGHT
                <= layout.bodyBottom);
            assertTrue(RecordPlayerLayout.COVER_TOP + layout.coverSide < layout.storyTop);
            assertTrue(layout.titleLeft() < layout.contentRight);
            assertTrue(layout.storyLines > 0);
            assertTrue(layout.storyTextTop + layout.storyLines * layout.lineHeight < layout.storyBottom);
            assertTrue(layout.storyBottom < layout.buttonTop);
            assertTrue(layout.buttonTop + RecordPlayerLayout.BUTTON_HEIGHT < layout.bodyBottom);
            assertTrue(layout.contentLeft + 2 * layout.buttonWidth() + RecordPlayerLayout.BUTTON_GAP
                <= layout.contentRight);
        }
    }
}
