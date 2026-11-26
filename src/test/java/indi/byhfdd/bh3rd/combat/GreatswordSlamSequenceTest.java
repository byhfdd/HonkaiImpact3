package indi.byhfdd.bh3rd.combat;

import static org.junit.Assert.*;
import org.junit.Test;

public class GreatswordSlamSequenceTest {

    @Test
    public void earlyReleaseCancelsWithoutAnyDamageWindow() {
        GreatswordSlamSequence action = new GreatswordSlamSequence(100);
        assertFalse(action.release(115));
        assertTrue(action.ended());
        assertFalse(action.advance(122));
        assertFalse(action.release(130));
    }

    @Test
    public void chargedStrikeHasOneImpactAtTheAnimatedContactAndThenRecovery() {
        GreatswordSlamSequence action = new GreatswordSlamSequence(100);
        assertTrue(action.release(116));
        assertFalse(action.advance(122));
        assertTrue(action.advance(123));
        assertFalse(action.advance(123));
        assertFalse(action.advance(124));
        assertFalse(action.ended());
        assertFalse(action.advance(140));
        assertTrue(action.ended());
        assertEquals(GreatswordSlamSequence.FINISHED, action.phase());
    }

    @Test
    public void repeatedReleaseCannotResetTheStrikeOrCreateAnotherImpact() {
        GreatswordSlamSequence action = new GreatswordSlamSequence(0);
        assertTrue(action.release(16));
        assertFalse(action.release(20));
        assertTrue(action.advance(23));
        assertFalse(action.release(40));
        assertFalse(action.advance(41));
    }

    @Test
    public void switchingEquipmentBeforeImpactCancelsThePendingDamage() {
        GreatswordSlamSequence action = new GreatswordSlamSequence(0);
        assertTrue(action.release(16));
        action.cancel();
        assertFalse(action.advance(23));
        assertTrue(action.ended());
    }

    @Test
    public void abandonedChargesAndBackwardsClocksCannotKeepAnActionAlive() {
        GreatswordSlamSequence abandoned = new GreatswordSlamSequence(100);
        assertFalse(abandoned.advance(200));
        assertTrue(abandoned.ended());
        assertFalse(abandoned.release(200));
        GreatswordSlamSequence backwards = new GreatswordSlamSequence(100);
        assertFalse(backwards.advance(99));
        assertTrue(backwards.ended());
    }

    @Test
    public void anExpiredActionNeverAppliesDelayedDamageAfterItsAnimation() {
        GreatswordSlamSequence action = new GreatswordSlamSequence(0);
        assertTrue(action.release(16));
        assertFalse(action.advance(100));
        assertTrue(action.ended());
    }
}
