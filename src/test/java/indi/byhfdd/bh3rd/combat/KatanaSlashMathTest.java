package indi.byhfdd.bh3rd.combat;

import org.junit.Test;
import static org.junit.Assert.*;

public class KatanaSlashMathTest {

    @Test
    public void projectileVelocityFollowsTheFourHorizontalLookDirections() {
        assertVelocity(0, 0, 1, 0, 0, 1.1);
        assertVelocity(-1, 0, 0, -1.1, 0, 0);
        assertVelocity(0, 0, -1, 0, 0, -1.1);
        assertVelocity(1, 0, 0, 1.1, 0, 0);
    }

    @Test
    public void aimingAboveOrBelowNeverFlipsTheTravelDirection() {
        assertVelocity(0, 1, 0, 0, 1.1, 0);
        assertVelocity(0, -1, 0, 0, -1.1, 0);
        double[] velocity = KatanaSlashMath.forwardVelocity(-2, 3, 4, 1.1);
        assertTrue(velocity[0] < 0);
        assertTrue(velocity[1] > 0);
        assertTrue(velocity[2] > 0);
        assertEquals(1.1, Math.hypot(Math.hypot(velocity[0], velocity[1]), velocity[2]), .0000001);
        assertEquals(-2.0 / 4, velocity[0] / velocity[2], .0000001);
        assertEquals(3.0 / 4, velocity[1] / velocity[2], .0000001);
    }

    @Test
    public void invalidOrEmptyLookVectorsCannotCreateAProjectileVelocity() {
        assertNull(KatanaSlashMath.forwardVelocity(0, 0, 0, 1.1));
        assertNull(KatanaSlashMath.forwardVelocity(Double.NaN, 0, 1, 1.1));
        assertNull(KatanaSlashMath.forwardVelocity(0, Double.POSITIVE_INFINITY, 1, 1.1));
        assertNull(KatanaSlashMath.forwardVelocity(0, 0, 1, -1));
        assertNull(KatanaSlashMath.forwardVelocity(0, 0, 1, Double.NaN));
    }

    private static void assertVelocity(double x, double y, double z, double expectedX, double expectedY,
        double expectedZ) {
        double[] velocity = KatanaSlashMath.forwardVelocity(x, y, z, 1.1);
        assertNotNull(velocity);
        assertEquals(expectedX, velocity[0], .0000001);
        assertEquals(expectedY, velocity[1], .0000001);
        assertEquals(expectedZ, velocity[2], .0000001);
    }

    @Test
    public void aFastSlashCannotTunnelThroughAThinTargetBetweenTicks() {
        assertEquals(.45, KatanaSlashMath.hitFraction(0, 1, 0, 2, 1, 0, .9, .5, -.2, 1, 1.5, .2), .000001);
        assertEquals(-1, KatanaSlashMath.hitFraction(0, 1, 0, 2, 1, 0, .9, 2, -.2, 1, 3, .2), 0);
    }

    @Test
    public void nearestTargetAndWallOrderingUseTheSameBoundedSegmentFraction() {
        double close = KatanaSlashMath.hitFraction(0, 0, 0, 0, 0, 2, -.2, -.2, .5, .2, .2, .7);
        double far = KatanaSlashMath.hitFraction(0, 0, 0, 0, 0, 2, -.2, -.2, 1.5, .2, .2, 1.7);
        assertEquals(.25, close, .000001);
        assertEquals(.75, far, .000001);
        assertTrue(close < .5); // A wall at .5 permits this target.
        assertFalse(far < .5); // The same wall occludes the farther target.
        assertEquals(0, KatanaSlashMath.hitFraction(0, 0, 0, 0, 0, 2, -.2, -.2, -.2, .2, .2, .2), 0);
    }

    @Test
    public void rangeExpiresExactlyWithoutOneAdditionalFullSpeedDamageStep() {
        assertEquals(1.1, KatanaSlashMath.step(0, 1.1, 24), 0);
        assertEquals(.2, KatanaSlashMath.step(23.8, 1.1, 24), .000001);
        assertEquals(0, KatanaSlashMath.step(24, 1.1, 24), 0);
        assertEquals(0, KatanaSlashMath.step(Double.NaN, 1.1, 24), 0);
    }

    @Test
    public void reverseDirectionsAndMalformedBoundsNeverSelectAnInvalidContact() {
        assertEquals(.25, KatanaSlashMath.hitFraction(2, 1, 0, 0, 1, 0, .5, .5, -.2, 1.5, 1.5, .2), .000001);
        assertEquals(-1, KatanaSlashMath.hitFraction(0, 1, 0, Double.NaN, 1, 0, .5, .5, -.2, 1.5, 1.5, .2), 0);
        assertEquals(-1, KatanaSlashMath.hitFraction(0, 1, 0, 2, 1, 0, 2, .5, -.2, 1, 1.5, .2), 0);
    }
}
