package indi.byhfdd.bh3rd.client.effect;

import static org.junit.Assert.*;
import org.junit.Test;

public class KatanaSlashGeometryTest {

    @Test
    public void everyStyleKeepsItsWakeBehindTheSameFlightDirection() {
        for (int style = 0; style < 4; style++) {
            KatanaSlashGeometry.Frame frame = KatanaSlashGeometry.frame(-1, .3, 2, 0, 0, style);
            double norm = Math.sqrt(5.09);
            assertEquals(-1 / norm, frame.x(0, 0, 1), 1.0E-8);
            assertEquals(.3 / norm, frame.y(0, 0, 1), 1.0E-8);
            assertEquals(2 / norm, frame.z(0, 0, 1), 1.0E-8);
            assertEquals(-.3 / norm, frame.y(0, 0, -1), 1.0E-8);
        }
    }

    @Test
    public void horizontalVerticalAndOppositeDiagonalsReallyHaveDifferentPlanes() {
        KatanaSlashGeometry.Frame horizontal = frame(0);
        KatanaSlashGeometry.Frame vertical = frame(1);
        KatanaSlashGeometry.Frame rising = frame(2);
        KatanaSlashGeometry.Frame falling = frame(3);
        assertEquals(1, horizontal.x(1, 0, 0), 1.0E-8);
        assertEquals(0, horizontal.y(1, 0, 0), 1.0E-8);
        assertEquals(0, vertical.x(1, 0, 0), 1.0E-8);
        assertEquals(1, vertical.y(1, 0, 0), 1.0E-8);
        assertTrue(rising.y(1, 0, 0) > .7);
        assertTrue(falling.y(1, 0, 0) < -.7);
    }

    @Test
    public void verticalShotsAndMissingSpawnVelocityStillProduceAFiniteOrthonormalFrame() {
        for (int style = 0; style < 4; style++) {
            KatanaSlashGeometry.Frame frame = KatanaSlashGeometry.frame(0, 1, 0, 0, 0, style);
            double rightLength = squared(frame.x(1, 0, 0), frame.y(1, 0, 0), frame.z(1, 0, 0));
            double upLength = squared(frame.x(0, 1, 0), frame.y(0, 1, 0), frame.z(0, 1, 0));
            assertEquals(1, rightLength, 1.0E-8);
            assertEquals(1, upLength, 1.0E-8);
            assertEquals(0, frame.x(1, 0, 0) * frame.x(0, 1, 0)
                + frame.y(1, 0, 0) * frame.y(0, 1, 0) + frame.z(1, 0, 0) * frame.z(0, 1, 0), 1.0E-8);
        }
        KatanaSlashGeometry.Frame noVelocity = KatanaSlashGeometry.frame(0, 0, 0, 90, 0, 0);
        assertEquals(-1, noVelocity.x(0, 0, 1), 1.0E-8);
        assertEquals(0, noVelocity.z(0, 0, 1), 1.0E-8);
    }

    @Test
    public void nearCameraAndSpawnFadeStayBoundedAndRejectNonFiniteValues() {
        assertTrue(KatanaSlashGeometry.opacity(0, .01) < .1f);
        assertTrue(KatanaSlashGeometry.opacity(2, 9) <= .82f);
        assertEquals(0, KatanaSlashGeometry.opacity(Double.NaN, 9), 0);
        assertEquals(0, KatanaSlashGeometry.opacity(2, Double.NaN), 0);
        assertNull(KatanaSlashGeometry.frame(0, 0, 0, Float.NaN, 0, 0));
    }

    @Test
    public void theCrescentNoseLeadsBothWingsAndEveryWakeForAllAimsAndStyles() {
        double[][] directions = {
            { 0, 0, 1 }, { 0, 0, -1 }, { 1, 0, 0 }, { -1, 0, 0 },
            { 0, 1, 0 }, { 0, -1, 0 }, { -.8, .4, 1.2 }, { .5, -.7, -.2 } };
        for (double[] aim : directions) {
            for (int style = 0; style < 4; style++) {
                KatanaSlashGeometry.Frame frame = KatanaSlashGeometry.frame(aim[0], aim[1], aim[2], 0, 0, style);
                KatanaSlashGeometry.EdgePoint nose = KatanaSlashGeometry.edge(.5, 1, 0);
                KatanaSlashGeometry.EdgePoint left = KatanaSlashGeometry.edge(0, 1, 0);
                KatanaSlashGeometry.EdgePoint right = KatanaSlashGeometry.edge(1, 1, 0);
                assertEquals(0, forwardProjection(frame, nose, aim), 1.0E-8);
                assertTrue(forwardProjection(frame, left, aim) < -.6);
                assertTrue(forwardProjection(frame, right, aim) < -.6);
                assertEquals(-left.across, right.across, 1.0E-8);
                for (int sample = 0; sample <= 32; sample++) {
                    double fraction = sample / 32.0;
                    KatanaSlashGeometry.EdgePoint edge = KatanaSlashGeometry.edge(fraction, 1, 0);
                    KatanaSlashGeometry.EdgePoint wake = KatanaSlashGeometry.edge(fraction, 1, -.9);
                    double front = forwardProjection(frame, edge, aim);
                    assertTrue(front <= 1.0E-8);
                    assertEquals(front - .9, forwardProjection(frame, wake, aim), 1.0E-8);
                }
            }
        }
    }

    @Test
    public void zeroVelocityUsesMinecraftLookDirectionAndRollCannotReverseIt() {
        float[][] looks = { { 0, 0 }, { 90, 0 }, { -90, 0 }, { 180, 0 }, { 32, -45 }, { -60, 35 }, { 0, 90 } };
        for (float[] look : looks) {
            double yaw = Math.toRadians(look[0]), pitch = Math.toRadians(look[1]);
            for (int style = 0; style < 4; style++) {
                KatanaSlashGeometry.Frame frame = KatanaSlashGeometry.frame(0, 0, 0, look[0], look[1], style);
                assertEquals(-Math.sin(yaw) * Math.cos(pitch), frame.x(0, 0, 1), 1.0E-8);
                assertEquals(-Math.sin(pitch), frame.y(0, 0, 1), 1.0E-8);
                assertEquals(Math.cos(yaw) * Math.cos(pitch), frame.z(0, 0, 1), 1.0E-8);
                assertEquals(0, frame.x(1, 0, 0) * frame.x(0, 0, 1)
                    + frame.y(1, 0, 0) * frame.y(0, 0, 1) + frame.z(1, 0, 0) * frame.z(0, 0, 1), 1.0E-8);
            }
        }
    }

    @Test
    public void malformedGeometryCannotProduceAForwardFlyingWakeOrNonFiniteVertices() {
        assertNull(KatanaSlashGeometry.frame(Double.NaN, 0, 1, 0, 0, 0));
        assertNull(KatanaSlashGeometry.frame(0, Double.POSITIVE_INFINITY, 1, 0, 0, 0));
        assertNull(KatanaSlashGeometry.edge(Double.NaN, 1, 0));
        assertNull(KatanaSlashGeometry.edge(.5, 0, 0));
        assertNull(KatanaSlashGeometry.edge(0, Double.MAX_VALUE, 0));
        assertNull(KatanaSlashGeometry.edge(.5, 1, Double.POSITIVE_INFINITY));
        // A positive offset must never place a future caller's decorative wake ahead of the actual hit location.
        assertEquals(0, KatanaSlashGeometry.edge(.5, 1, 4).forward, 0);
        KatanaSlashGeometry.Frame pole = KatanaSlashGeometry.frame(5.0E-8, 1, 0, 0, 0, 3);
        assertEquals(0, pole.x(1, 0, 0) * pole.x(0, 0, 1)
            + pole.y(1, 0, 0) * pole.y(0, 0, 1) + pole.z(1, 0, 0) * pole.z(0, 0, 1), 1.0E-8);
    }

    private static KatanaSlashGeometry.Frame frame(int style) {
        return KatanaSlashGeometry.frame(0, 0, 1, 0, 0, style);
    }

    private static double squared(double x, double y, double z) { return x * x + y * y + z * z; }

    private static double forwardProjection(KatanaSlashGeometry.Frame frame, KatanaSlashGeometry.EdgePoint point,
        double[] direction) {
        double length = Math.sqrt(squared(direction[0], direction[1], direction[2]));
        return (frame.x(point.across, 0, point.forward) * direction[0]
            + frame.y(point.across, 0, point.forward) * direction[1]
            + frame.z(point.across, 0, point.forward) * direction[2]) / length;
    }
}
