package indi.byhfdd.bh3rd.combat;

import static org.junit.Assert.*;
import org.junit.Test;

public class KatanaEnchantStyleTest {

    @Test
    public void consecutiveClicksVisitHorizontalVerticalAndBothDiagonalStyles() {
        boolean[] visited = new boolean[4];
        int previous = -1;
        for (int click = 0; click < 16; click++) {
            int style = KatanaEnchant.styleForShot(click);
            assertTrue(style >= 0 && style < 4);
            assertNotEquals(previous, style);
            visited[style] = true;
            previous = style;
        }
        for (boolean sawStyle : visited) assertTrue(sawStyle);
    }

    @Test
    public void theStyleSequenceSurvivesAnIntegerCounterWrapping() {
        assertTrue(KatanaEnchant.styleForShot(Integer.MAX_VALUE) >= 0);
        assertTrue(KatanaEnchant.styleForShot(Integer.MIN_VALUE) >= 0);
        assertEquals(KatanaEnchant.styleForShot(0), KatanaEnchant.styleForShot(4));
    }
}
