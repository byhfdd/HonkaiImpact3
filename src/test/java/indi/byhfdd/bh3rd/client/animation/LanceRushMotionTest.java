package indi.byhfdd.bh3rd.client.animation;

import org.junit.Test;
import static org.junit.Assert.*;

public class LanceRushMotionTest {

    @Test
    public void chargeAndRushKeepTheWeaponPointingForwardWithoutSweepingSideways() {
        MeleePose ready = LanceRushMotion.charge(LanceRushMotion.CHARGE_TICKS, MeleePose.ZERO);
        assertEquals(-83, ready.pitch, .001);
        for (int tick = 3; tick <= LanceRushMotion.RUSH_TICKS; tick++) {
            MeleePose pose = LanceRushMotion.rush(tick, ready, Double.POSITIVE_INFINITY);
            assertEquals(-90, pose.pitch, .001);
            assertTrue(Math.abs(pose.yaw) < 5);
            assertTrue(Math.abs(pose.roll) < 6);
        }
    }

    @Test
    public void onlyAConfirmedHitCreatesAVisibleForwardThrust() {
        MeleePose ready = LanceRushMotion.charge(12, MeleePose.ZERO);
        MeleePose held = LanceRushMotion.rush(10, ready, Double.POSITIVE_INFINITY);
        MeleePose striking = LanceRushMotion.rush(10, ready, 1.5);
        assertTrue(striking.z < held.z - .20);
        assertEquals(held.z, LanceRushMotion.rush(10, ready, 6).z, 0);
        assertEquals(0, LanceRushMotion.pulse(Double.NaN), 0);
        assertEquals(0, LanceRushMotion.pulse(-1), 0);
        assertSame(MeleeTrailFrame.EMPTY, LanceRushMotion.trail(10, ready, Double.POSITIVE_INFINITY));
        assertEquals(5, LanceRushMotion.trail(10, ready, 1.5).combo);
    }

    @Test
    public void windupAndRecoveryJoinTheirInputPosesContinuously() {
        MeleePose start = new MeleePose(.1f, .2f, .3f, 10, 15, 20);
        assertSame(start, LanceRushMotion.rush(0, start, 0));
        MeleePose chargeStart = LanceRushMotion.charge(0, start);
        assertEquals(start.pitch, chargeStart.pitch, 0);
        MeleePose before = LanceRushMotion.rush(2.5 - .00001, start, 1000);
        MeleePose after = LanceRushMotion.rush(2.5, start, 1000);
        assertEquals(before.pitch, after.pitch, .001);
        assertEquals(before.z, after.z, .001);
        MeleePose returned = LanceRushMotion.recover(6, start);
        assertEquals(0, returned.pitch, 0);
        assertEquals(0, returned.z, 0);
    }

    @Test
    public void cameraTurnsDoNotSteerTheReleasedWeaponAndLargeTurnsStayBounded() {
        MeleePose base = LanceRushMotion.rush(10, MeleePose.ZERO, 1000);
        assertEquals(base.yaw + 20, LanceRushMotion.aim(base, 30, 10, 10).yaw, .001);
        assertEquals(base.yaw - 20, LanceRushMotion.aim(base, 350, 10, 10).yaw, .001);
        assertEquals(base.yaw + 65, LanceRushMotion.aim(base, 150, 10, 10).yaw, .001);
        assertEquals(base.yaw, LanceRushMotion.aim(base, 150, 10, 0).yaw, 0);
        assertSame(base, LanceRushMotion.aim(base, Float.NaN, 10, 10));
    }
}
