package indi.byhfdd.bh3rd.combat;

import static org.junit.Assert.*;
import org.junit.Test;

public class LanceRushSequenceTest {

    @Test
    public void anEarlyReleaseNeverMovesOrStrikes() {
        LanceRushSequence action = new LanceRushSequence(100);
        assertFalse(action.release(111));
        assertTrue(action.ended());
        assertFalse(action.hasRushed());
        assertFalse(action.pollStrike(120, true));
    }

    @Test
    public void nativeCooldownDelaysTheNextHitWithoutCancelingTheRush() {
        LanceRushSequence action = charged();
        assertTrue(action.pollStrike(112, true));
        action.advance(113);
        assertEquals(LanceRushSequence.RUSHING, action.phase());
        assertFalse(action.pollStrike(122, false));
        assertFalse(action.ended());
        assertTrue(action.pollStrike(127, true));
        assertFalse(action.pollStrike(128, true));
    }

    @Test
    public void disablingNativeAttackSpeedStillCannotProduceOneHitPerTick() {
        LanceRushSequence action = charged();
        int strikes = 0;
        for (int tick = 112; tick < 142; tick++) {
            if (action.pollStrike(tick, true)) strikes++;
            assertFalse(action.pollStrike(tick, true));
        }
        assertEquals(3, strikes);
        action.advance(142);
        assertTrue(action.ended());
        assertEquals(LanceRushSequence.FINISHED, action.phase());
        assertFalse(action.pollStrike(142, true));
    }

    @Test
    public void repeatedReleasesCannotExtendTheRushOrResetItsAttackCadence() {
        LanceRushSequence action = charged();
        assertTrue(action.pollStrike(112, true));
        assertFalse(action.release(120));
        assertFalse(action.pollStrike(120, true));
        action.advance(142);
        assertTrue(action.ended());
    }

    @Test
    public void interruptionEndsMovementAndDamageWithoutForgettingOwnedMomentum() {
        LanceRushSequence action = charged();
        action.cancel();
        assertTrue(action.hasRushed());
        assertTrue(action.ended());
        assertFalse(action.pollStrike(122, true));
    }

    @Test
    public void abandonedChargesAndBackwardsTimeCannotLeaveAnActionRunning() {
        LanceRushSequence abandoned = new LanceRushSequence(100);
        abandoned.advance(200);
        assertTrue(abandoned.ended());
        assertFalse(abandoned.release(200));

        LanceRushSequence backwards = charged();
        backwards.advance(111);
        assertTrue(backwards.ended());
        assertFalse(backwards.pollStrike(120, true));
    }

    private static LanceRushSequence charged() {
        LanceRushSequence action = new LanceRushSequence(100);
        assertTrue(action.release(112));
        assertTrue(action.hasRushed());
        return action;
    }
}
