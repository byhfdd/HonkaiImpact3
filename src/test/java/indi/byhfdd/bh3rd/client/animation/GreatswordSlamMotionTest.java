package indi.byhfdd.bh3rd.client.animation;

import static org.junit.Assert.*;

import org.junit.Test;

public class GreatswordSlamMotionTest {

    @Test
    public void chargingAndReleasingBlendFromTheCurrentPoseAtEveryTransition() {
        MeleePose previousAttack = new MeleePose(-.3f, .25f, -.1f, -85, 45, 12);
        assertPoseEquals(previousAttack, GreatswordSlamMotion.charge(0, previousAttack), 0);
        MeleePose held = GreatswordSlamMotion.charge(GreatswordSlamMotion.CHARGE_TICKS + 12.37, previousAttack);
        assertPoseEquals(held, GreatswordSlamMotion.release(0, held), 0);
        assertPoseEquals(held, GreatswordSlamMotion.release(.00001, held), .0001f);

        double[] chargeBoundaries = { 5, GreatswordSlamMotion.CHARGE_TICKS };
        for (double boundary : chargeBoundaries) {
            MeleePose exact = GreatswordSlamMotion.charge(boundary, previousAttack);
            assertPoseEquals(exact, GreatswordSlamMotion.charge(boundary - .00001, previousAttack), .0001f);
            assertPoseEquals(exact, GreatswordSlamMotion.charge(boundary + .00001, previousAttack), .0001f);
        }
        double[] releaseBoundaries = { 2.25, GreatswordSlamMotion.IMPACT_TICKS, 10, 13,
            GreatswordSlamMotion.ACTION_TICKS };
        for (double boundary : releaseBoundaries) {
            MeleePose exact = GreatswordSlamMotion.release(boundary, held);
            assertPoseEquals(exact, GreatswordSlamMotion.release(boundary - .000001, held), .001f);
            assertPoseEquals(exact, GreatswordSlamMotion.release(boundary + .000001, held), .001f);
        }
    }

    @Test
    public void theAcceleratingVerticalDropStopsAtTheDamageTickAndHasAVisibleContactHold() {
        MeleePose held = GreatswordSlamMotion.charge(GreatswordSlamMotion.CHARGE_TICKS, MeleePose.ZERO);
        MeleePose ready = GreatswordSlamMotion.release(2.25, held);
        MeleePose impact = GreatswordSlamMotion.release(GreatswordSlamMotion.IMPACT_TICKS, held);
        assertTrue(ready.pitch - impact.pitch > 170);
        assertTrue(ready.y - impact.y > 1.0f);
        assertTrue(ready.z - impact.z > .6f);
        assertTrue(Math.abs(ready.yaw - impact.yaw) < 10);

        float earlyTravel = Math.abs(GreatswordSlamMotion.release(4, held).pitch
            - GreatswordSlamMotion.release(3, held).pitch);
        float lateTravel = Math.abs(GreatswordSlamMotion.release(7, held).pitch
            - GreatswordSlamMotion.release(6, held).pitch);
        assertTrue(lateTravel > earlyTravel * 4);
        assertPoseEquals(impact, GreatswordSlamMotion.release(8.5, held), 0);
        assertPoseEquals(impact, GreatswordSlamMotion.release(9.99, held), 0);
        assertPoseEquals(MeleePose.ZERO, GreatswordSlamMotion.release(GreatswordSlamMotion.ACTION_TICKS, held), 0);
        assertPoseEquals(MeleePose.ZERO, GreatswordSlamMotion.release(10000, held), 0);
    }

    @Test
    public void theGoldenTrailExistsOnlyForTheDropAndItsShortContactFade() {
        MeleePose held = GreatswordSlamMotion.charge(GreatswordSlamMotion.CHARGE_TICKS, MeleePose.ZERO);
        assertSame(MeleeTrailFrame.EMPTY, GreatswordSlamMotion.trail(0, held));
        assertSame(MeleeTrailFrame.EMPTY, GreatswordSlamMotion.trail(2.25, held));
        assertSame(MeleeTrailFrame.EMPTY, GreatswordSlamMotion.trail(9, held));
        MeleeTrailFrame stroke = GreatswordSlamMotion.trail(6.5, held);
        assertEquals(12, stroke.poses.length);
        assertEquals(4, stroke.combo);
        assertTrue(stroke.strength > .9f);
        assertTrue(stroke.poses[0].pitch > stroke.poses[11].pitch);
        assertPoseEquals(GreatswordSlamMotion.release(6.5, held), stroke.poses[11], 0);
        assertTrue(GreatswordSlamMotion.trail(8.5, held).strength < stroke.strength);
        // Sampling the past or future cannot mutate an earlier frame.
        MeleePose before = stroke.poses[11];
        GreatswordSlamMotion.trail(3, held);
        GreatswordSlamMotion.trail(1000, held);
        assertPoseEquals(before, GreatswordSlamMotion.trail(6.5, held).poses[11], 0);
    }

    @Test
    public void cancellationAndInvalidOrLongHeldClocksRemainBounded() {
        MeleePose pose = GreatswordSlamMotion.release(5, MeleePose.ZERO);
        assertPoseEquals(pose, GreatswordSlamMotion.cancel(0, pose), 0);
        assertPoseEquals(MeleePose.ZERO, GreatswordSlamMotion.cancel(GreatswordSlamMotion.CANCEL_TICKS, pose), 0);
        assertPoseEquals(MeleePose.ZERO, GreatswordSlamMotion.charge(Double.NaN, pose), 0);
        assertPoseEquals(MeleePose.ZERO, GreatswordSlamMotion.release(Double.POSITIVE_INFINITY, pose), 0);
        assertPoseEquals(MeleePose.ZERO, GreatswordSlamMotion.cancel(Double.NEGATIVE_INFINITY, pose), 0);
        assertSame(MeleeTrailFrame.EMPTY, GreatswordSlamMotion.trail(Double.NaN, pose));
        for (int index = 0; index < 1000; index++) {
            for (float value : components(GreatswordSlamMotion.charge(index * 1000000.17, MeleePose.ZERO))) {
                assertTrue(Float.isFinite(value));
                assertTrue(Math.abs(value) < 60);
            }
        }
    }

    private static void assertPoseEquals(MeleePose expected, MeleePose actual, float tolerance) {
        float[] a = components(expected);
        float[] b = components(actual);
        for (int index = 0; index < a.length; index++) assertEquals(a[index], b[index], tolerance);
    }

    private static float[] components(MeleePose pose) {
        return new float[] { pose.x, pose.y, pose.z, pose.pitch, pose.yaw, pose.roll };
    }
}
