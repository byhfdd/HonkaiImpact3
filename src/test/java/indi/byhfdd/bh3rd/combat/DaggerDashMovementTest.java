package indi.byhfdd.bh3rd.combat;

import net.minecraft.util.AxisAlignedBB;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class DaggerDashMovementTest {

    @Test
    public void diagonalDashTestsBodyContactInsideItsBroadPhase() {
        AxisAlignedBB player = AxisAlignedBB.getBoundingBox(-.3, 0, -.3, .3, 1.8, .3);
        AxisAlignedBB inPath = AxisAlignedBB.getBoundingBox(1.2, 0, 1.2, 1.4, 1.5, 1.4);
        AxisAlignedBB offPath = AxisAlignedBB.getBoundingBox(1.2, 0, -.1, 1.4, 1.5, .1);
        AxisAlignedBB overhead = AxisAlignedBB.getBoundingBox(1.2, 1.8, 1.2, 1.4, 2.3, 1.4);

        assertEquals(.4505, DaggerDashMovement.hitFraction(player, 2, 2, inPath), 1.0E-8);
        assertEquals(-1, DaggerDashMovement.hitFraction(player, 2, 2, offPath), 0);
        assertEquals(-1, DaggerDashMovement.hitFraction(player, 2, 2, overhead), 0);
    }
}
