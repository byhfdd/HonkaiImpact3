package indi.byhfdd.bh3rd.moon.world;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Map;

import indi.byhfdd.bh3rd.moon.MoonContent;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class MoonStructuresTest {

    private final Map<Long, Block[]> chunks = new HashMap<>();
    private MoonTerrain terrain;
    private MoonStructures structures;
    private Block[] originalBlocks;

    @Before
    public void setUp() {
        originalBlocks = new Block[] {MoonContent.moonRock, MoonContent.ruinBrick, MoonContent.ruinTile,
            MoonContent.ruinLight, MoonContent.souliumDeposit, MoonContent.mediumDeposit, MoonContent.relicCache,
            MoonContent.machine};
        MoonContent.moonRock = block();
        MoonContent.ruinBrick = block();
        MoonContent.ruinTile = block();
        MoonContent.ruinLight = block();
        MoonContent.souliumDeposit = block();
        MoonContent.mediumDeposit = block();
        MoonContent.relicCache = block();
        MoonContent.machine = block();
        terrain = new MoonTerrain(-91824L);
        structures = new MoonStructures(terrain);
    }

    @After
    public void restoreSharedContent() {
        MoonContent.moonRock = originalBlocks[0];
        MoonContent.ruinBrick = originalBlocks[1];
        MoonContent.ruinTile = originalBlocks[2];
        MoonContent.ruinLight = originalBlocks[3];
        MoonContent.souliumDeposit = originalBlocks[4];
        MoonContent.mediumDeposit = originalBlocks[5];
        MoonContent.relicCache = originalBlocks[6];
        MoonContent.machine = originalBlocks[7];
    }

    @Test
    public void shelterMachinesAndClearSpawnSurviveAllFourOriginChunks() {
        assertSame(MoonContent.ruinLight, at(0, 80, 0));
        for (int y = 81; y < 86; y++) {
            assertTrue(air(at(0, y, 0)));
        }
        for (int metadata = 0; metadata < 6; metadata++) {
            int x = -10 + metadata * 4;
            int z = -9;
            Block[] blocks = new Block[65536];
            byte[] metas = new byte[65536];
            structures.generate(Math.floorDiv(x, 16), Math.floorDiv(z, 16), blocks, metas);
            int index = (Math.floorMod(x, 16) << 12) | (Math.floorMod(z, 16) << 8) | 81;
            assertSame(MoonContent.machine, blocks[index]);
            assertEquals(metadata, metas[index]);
        }
    }

    @Test
    public void generatedAccessTrailHasTwoBlocksOfHeadroomAndClimbableSteps() {
        int last = 80;
        for (int x = 0; x < MoonTerrain.CRATER_X - 5; x++) {
            int floor = terrain.heightAt(x, 0);
            assertTrue("Trail gap at " + x, !air(at(x, floor, 0)));
            assertTrue("Blocked feet at " + x, air(at(x, floor + 1, 0)));
            assertTrue("Blocked head at " + x, air(at(x, floor + 2, 0)));
            assertTrue("Unclimbable trail at " + x, Math.abs(floor - last) <= 1);
            last = floor;
        }
    }

    @Test
    public void craterStairwayConnectsSurfaceToTheUndergroundRoom() {
        for (int step = 0; step <= 23; step++) {
            int x = MoonTerrain.CRATER_X - 38 + step;
            int floor = MoonTerrain.CRATER_FLOOR - step;
            assertSame("Missing stair " + step, MoonContent.ruinTile, at(x, floor, 7));
            assertTrue("Stair feet blocked " + step, air(at(x, floor + 1, 7)));
            assertTrue("Stair head blocked " + step, air(at(x, floor + 2, 7)));
        }
        assertSame(MoonContent.ruinTile, at(190, 39, 7));
        assertTrue(air(at(190, 40, 7)));
        assertTrue(air(at(190, 41, 7)));
        assertSame(MoonContent.machine, at(MoonTerrain.CRATER_X, 63, 0));
    }

    @Test
    public void diagonalTrailPassesThroughShelterAndReliquaryDoorways() {
        for (int x = -15; x > MoonTerrain.RELIQUARY_X + 3; x--) {
            int z = (int) Math.round(x * (2.0D / 3.0D));
            assertTrue("Diagonal trail gap at " + x, !air(at(x, 80, z)));
            assertTrue("Diagonal trail feet blocked at " + x, air(at(x, 81, z)));
            assertTrue("Diagonal trail head blocked at " + x, air(at(x, 82, z)));
        }
        assertSame(MoonContent.machine, at(MoonTerrain.RELIQUARY_X, 81, MoonTerrain.RELIQUARY_Z));
        assertTrue("Hollow interior", air(at(MoonTerrain.RELIQUARY_X + 3, 100, MoonTerrain.RELIQUARY_Z)));
        assertTrue("Broken crown opens to the sky", air(at(MoonTerrain.RELIQUARY_X, 134,
            MoonTerrain.RELIQUARY_Z)));
    }

    @Test
    public void structureWritesDoNotDependOnWhichNeighbourGeneratedFirst() {
        Block[] first = new Block[65536];
        byte[] firstMetadata = new byte[65536];
        structures.generate(11, 0, first, firstMetadata);
        structures.generate(12, 0, new Block[65536], new byte[65536]);
        structures.generate(10, 0, new Block[65536], new byte[65536]);
        Block[] second = new Block[65536];
        byte[] secondMetadata = new byte[65536];
        structures.generate(11, 0, second, secondMetadata);
        assertArrayEquals(first, second);
        assertArrayEquals(firstMetadata, secondMetadata);
    }

    private Block at(int x, int y, int z) {
        int cx = Math.floorDiv(x, 16);
        int cz = Math.floorDiv(z, 16);
        long key = (long) cx << 32 ^ (cz & 0xffffffffL);
        Block[] blocks = chunks.get(key);
        if (blocks == null) {
            blocks = new Block[65536];
            for (int lx = 0; lx < 16; lx++) {
                for (int lz = 0; lz < 16; lz++) {
                    int height = terrain.heightAt(cx * 16 + lx, cz * 16 + lz);
                    for (int by = 0; by <= height; by++) {
                        blocks[(lx << 12) | (lz << 8) | by] = MoonContent.moonRock;
                    }
                }
            }
            structures.generate(cx, cz, blocks, new byte[65536]);
            chunks.put(key, blocks);
        }
        return blocks[(Math.floorMod(x, 16) << 12) | (Math.floorMod(z, 16) << 8) | y];
    }

    private static boolean air(Block block) {
        return block == null || block == Blocks.air;
    }

    private static Block block() {
        return new Block(Material.rock) {};
    }
}
