package indi.byhfdd.bh3rd.client.effect;

import org.junit.Test;

import static org.junit.Assert.*;

public class SlamEffectMathTest {

    @Test
    public void cameraImpulseEndsExactlyAtItsLifetimeAndCannotLeakIntoLaterFrames() {
        assertEquals(1, SlamEffectMath.envelope(0, 10), 0);
        assertEquals(.25, SlamEffectMath.envelope(5, 10), .0001);
        assertEquals(0, SlamEffectMath.envelope(10, 10), 0);
        assertEquals(0, SlamEffectMath.shake(10, 1, 2.8, .8), 0);
        assertEquals(0, SlamEffectMath.shake(1000, 1, 2.8, .8), 0);
    }

    @Test
    public void nearbyObserversReceiveOnlyADistanceAttenuatedImpulse() {
        assertEquals(1, SlamEffectMath.distanceStrength(0, 12), 0);
        assertEquals(.25, SlamEffectMath.distanceStrength(36, 12), .0001);
        assertEquals(0, SlamEffectMath.distanceStrength(144, 12), 0);
        assertEquals(0, SlamEffectMath.distanceStrength(145, 12), 0);
    }

    @Test
    public void malformedNetworkOrClockValuesCannotMakeTheCameraNonFinite() {
        assertEquals(0, SlamEffectMath.envelope(Double.NaN, 10), 0);
        assertEquals(0, SlamEffectMath.envelope(-1, 10), 0);
        assertEquals(0, SlamEffectMath.distanceStrength(Double.POSITIVE_INFINITY, 12), 0);
        assertEquals(0, SlamEffectMath.shake(1, Float.NaN, 3, 1), 0);
        assertEquals(0, SlamEffectMath.shake(Double.NaN, 1, 3, 1), 0);
        for (int frame = 0; frame < 1000; frame++) {
            float offset = SlamEffectMath.shake(frame / 100.0, 50, 3, 1);
            assertTrue(Float.isFinite(offset));
            assertTrue(Math.abs(offset) <= 1);
        }
    }
}
