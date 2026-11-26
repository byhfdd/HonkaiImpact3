package indi.byhfdd.bh3rd.combat;

import static org.junit.Assert.*;
import org.junit.Test;

public class LanceRushStrikeTest {

    @Test
    public void thrustOnlyReachesTheNarrowForwardCorridor() {
        assertTrue(hit(0, 0, 3));
        assertFalse(hit(0, 0, -1));
        assertFalse(hit(0, 1.2, 2));
        assertFalse(hit(0, 0, 3.3));
        assertTrue(LanceRushStrike.intersectsFootprint(0, 1.3, 2, .4, .4));
    }

    @Test
    public void bodySelectionAndVelocityUseTheSameMinecraftHeading() {
        double[] motion = LanceRushStrike.horizontalMotion(90, .46);
        assertEquals(-.46, motion[0], .000001);
        assertEquals(0, motion[1], .000001);
        assertTrue(hit(90, -3, 0));
        assertFalse(hit(90, 3, 0));
        assertTrue(hit(-90, 3, 0));
        assertTrue(hit(180, 0, -3));
        assertTrue(hit(45, -1.5, 1.5));
    }

    @Test
    public void aGentleShoveNeverCompoundsIntoAnUnboundedLaunch() {
        double velocity = 0;
        for (int hit = 0; hit < 100; hit++) velocity += LanceRushStrike.pushImpulse(velocity);
        assertEquals(.28, velocity, .000001);
        assertEquals(0, LanceRushStrike.pushImpulse(.8), 0);
        assertTrue(LanceRushStrike.pushImpulse(-.2) <= .18);
        assertEquals(0, LanceRushStrike.pushImpulse(Double.NaN), 0);
    }

    @Test
    public void invalidHeadingSpeedAndTargetBoundsCannotMoveOrSelectAnything() {
        assertNull(LanceRushStrike.horizontalMotion(Float.NaN, .46));
        assertNull(LanceRushStrike.horizontalMotion(0, Double.POSITIVE_INFINITY));
        assertNull(LanceRushStrike.horizontalMotion(0, -.1));
        assertNull(LanceRushStrike.horizontalMotion(0, 2));
        assertFalse(hit(Double.NaN, 0, 2));
        assertFalse(LanceRushStrike.intersectsFootprint(0, 0, 2, -.2, .2));
    }

    private static boolean hit(double yaw, double x, double z) {
        return LanceRushStrike.intersectsFootprint(yaw, x, z, 0, 0);
    }
}
