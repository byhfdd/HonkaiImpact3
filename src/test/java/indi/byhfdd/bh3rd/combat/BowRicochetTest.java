package indi.byhfdd.bh3rd.combat;

import net.minecraft.util.Vec3;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class BowRicochetTest {

    @Test
    public void downwardImpactScattersSeparateArrowsAboveTheGround() {
        Vec3 incoming = Vec3.createVectorHelper(0, -1, 0);
        Vec3 normal = EntityBowRicochet.outwardNormal(1, incoming);
        Vec3 first = EntityBowRicochet.direction(incoming, normal, 0);
        for (int index = 0; index < EntityBowRicochet.COUNT; index++) {
            Vec3 direction = EntityBowRicochet.direction(incoming, normal, index);
            assertEquals(1, direction.lengthVector(), 1.0E-8);
            assertTrue(direction.yCoord > 0);
            assertTrue(Math.hypot(direction.xCoord, direction.zCoord) > .4);
            if (index > 0) assertTrue(first.dotProduct(direction) < .95);
        }
    }

    @Test
    public void grazingImpactKeepsTheWholeVolleyOutsideTheWall() {
        Vec3 incoming = Vec3.createVectorHelper(.02, -.12, 1).normalize();
        Vec3 normal = EntityBowRicochet.outwardNormal(4, incoming);
        for (int index = 0; index < EntityBowRicochet.COUNT; index++) {
            Vec3 direction = EntityBowRicochet.direction(incoming, normal, index);
            assertTrue(direction.xCoord < 0);
            assertTrue(direction.zCoord > 0);
        }
    }
}
