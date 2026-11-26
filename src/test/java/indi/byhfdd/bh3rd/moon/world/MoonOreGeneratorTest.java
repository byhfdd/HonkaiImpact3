package indi.byhfdd.bh3rd.moon.world;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import org.junit.Test;

public class MoonOreGeneratorTest {

    private final Block rock = new Block(Material.rock) {};
    private final Block ore = new Block(Material.rock) {};
    private final Block floor = new Block(Material.rock) {};
    private final Block air = new Block(Material.air) {};
    private final Block structure = new Block(Material.iron) {};

    @Test
    public void veinsOnlyReplaceHostRockWithinTheUndergroundBand() {
        Block[] blocks = rockChunk();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = 0; y < 3; y++) blocks[index(x, y, z)] = floor;
                for (int y = 20; y < 24; y++) blocks[index(x, y, z)] = air;
                for (int y = 40; y < 44; y++) blocks[index(x, y, z)] = structure;
            }
        }
        Block[] before = blocks.clone();
        new MoonOreGenerator(1337L).generate(-17, 29, blocks, rock, ore);
        int count = 0;
        for (int i = 0; i < blocks.length; i++) {
            if (blocks[i] == ore) {
                assertSame(rock, before[i]);
                assertTrue((i & 255) >= MoonOreGenerator.MIN_Y);
                assertTrue((i & 255) <= MoonOreGenerator.MAX_Y);
                count++;
            } else assertSame(before[i], blocks[i]);
        }
        assertTrue("The moon must actually contain Ether Phlogiston veins", count > 0);
    }

    @Test
    public void mineralLayoutIsDeterministicAndIndependentOfOtherChunkGeneration() {
        MoonOreGenerator generator = new MoonOreGenerator(9127L);
        Block[] first = rockChunk();
        generator.generate(5, -4, first, rock, ore);
        generator.generate(-50, 21, rockChunk(), rock, ore);
        Block[] repeated = rockChunk();
        generator.generate(5, -4, repeated, rock, ore);
        assertArrayEquals(first, repeated);
        Block[] otherSeed = rockChunk();
        new MoonOreGenerator(9128L).generate(5, -4, otherSeed, rock, ore);
        assertFalse(Arrays.equals(first, otherSeed));
    }

    private Block[] rockChunk() {
        Block[] blocks = new Block[65536];
        Arrays.fill(blocks, rock);
        return blocks;
    }

    private static int index(int x, int y, int z) {
        return (x << 12) | (z << 8) | y;
    }
}
