package indi.byhfdd.bh3rd.moon.world;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MoonTerrainTest {

    @Test
    public void shelterIsFlatAndSolidAcrossNegativeChunkBoundariesForEverySeed() {
        for (long seed : new long[] {0L, 1L, -1L, Long.MIN_VALUE, 8713629129L}) {
            MoonTerrain terrain = new MoonTerrain(seed);
            for (int x = -19; x <= 19; x++) {
                for (int z = -17; z <= 17; z++) {
                    assertEquals(MoonTerrain.SHELTER_FLOOR, terrain.heightAt(x, z));
                    for (int y = 12; y <= MoonTerrain.SHELTER_FLOOR; y++) {
                        assertFalse(terrain.isCave(x, y, z, MoonTerrain.SHELTER_FLOOR));
                    }
                }
            }
        }
    }

    @Test
    public void centerTrailReachesCraterWithoutUnclimbableSteps() {
        for (long seed : new long[] {0L, -91824L, Long.MAX_VALUE}) {
            MoonTerrain terrain = new MoonTerrain(seed);
            int last = MoonTerrain.SHELTER_FLOOR;
            for (int x = 0; x <= MoonTerrain.CRATER_X; x++) {
                int current = terrain.heightAt(x, 0);
                assertTrue("Trail step at " + x, Math.abs(current - last) <= 1);
                last = current;
            }
            assertEquals(MoonTerrain.CRATER_FLOOR, last);
        }
    }

    @Test
    public void allCoordinatesStayWithinSafeBuildBoundsAndSeedsChangeDistantTerrain() {
        MoonTerrain terrain = new MoonTerrain(37L);
        MoonTerrain other = new MoonTerrain(-53L);
        boolean differs = false;
        int min = 255;
        int max = 0;
        for (int x = -1800; x <= 1800; x += 17) {
            for (int z = -1800; z <= 1800; z += 29) {
                int height = terrain.heightAt(x, z);
                assertTrue(height >= 30 && height <= 145);
                assertEquals(height, new MoonTerrain(37L).heightAt(x, z));
                differs |= height != other.heightAt(x, z);
                min = Math.min(min, height);
                max = Math.max(max, height);
            }
        }
        assertTrue(differs);
        assertTrue("The landscape includes genuine relief", max - min >= 35);
    }

    @Test
    public void cavesNeverCutTheSurfaceOrTheBedrock() {
        MoonTerrain terrain = new MoonTerrain(13L);
        boolean caveExists = false;
        for (int x = -256; x <= 256; x += 7) {
            for (int z = -256; z <= 256; z += 11) {
                int surface = terrain.heightAt(x, z);
                assertFalse(terrain.isCave(x, 1, z, surface));
                assertFalse(terrain.isCave(x, surface, z, surface));
                for (int y = 18; y <= 42; y += 3) {
                    caveExists |= terrain.isCave(x, y, z, surface);
                }
            }
        }
        assertTrue(caveExists);
    }
}
