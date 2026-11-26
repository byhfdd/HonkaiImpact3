package indi.byhfdd.bh3rd.combat;

import static org.junit.Assert.*;

import org.junit.Test;

public class GreatswordSlamDamageTest {

    @Test
    public void forwardStrikeNeverBecomesAnOmnidirectionalExplosion() {
        assertTrue(hit(0, 0, 5));
        assertFalse(hit(0, 0, -1));
        assertFalse(hit(0, 3, 3));
        assertFalse(hit(0, 0, 7));
    }

    @Test
    public void footprintRotatesWithMinecraftYaw() {
        assertTrue(hit(90, -5, 0));
        assertFalse(hit(90, 5, 0));
        assertTrue(hit(-90, 5, 0));
        assertTrue(hit(180, 0, -5));
        assertTrue(hit(45, -3, 3));
        assertFalse(hit(45, 3, 3));
    }

    @Test
    public void wideTargetsAreJudgedByTheirBodyAndAllSeparatingAxes() {
        assertTrue(GreatswordSlamDamage.intersectsFootprint(0, 3.0D, 3.0D, 0.6D, 0.6D));
        assertFalse(GreatswordSlamDamage.intersectsFootprint(0, 3.2D, 3.0D, 0.6D, 0.6D));
        assertTrue(GreatswordSlamDamage.intersectsFootprint(0, 0.0D, 6.4D, 0.6D, 0.6D));
        // For a diagonal strike, overlap on only the strike axes is not enough at this corner.
        assertFalse(GreatswordSlamDamage.intersectsFootprint(45, -6.3D, 2.4D, 0.2D, 0.2D));
    }

    @Test
    public void malformedCoordinatesCannotSelectTargets() {
        assertFalse(hit(Double.NaN, 0, 3));
        assertFalse(hit(0, Double.POSITIVE_INFINITY, 3));
        assertFalse(GreatswordSlamDamage.intersectsFootprint(0, 0, 3, -1, 1));
    }

    private static boolean hit(double yaw, double x, double z) {
        return GreatswordSlamDamage.intersectsFootprint(yaw, x, z, 0, 0);
    }
}
