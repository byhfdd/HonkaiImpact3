package indi.byhfdd.bh3rd.moon.world;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import java.util.Arrays;

import indi.byhfdd.bh3rd.moon.MoonContent;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class MoonChunkFloorTest {

    private Block[] originalBlocks;
    // Real vanilla blocks require the FML launcher. Inject a non-null, distinct floor block here;
    // production generation supplies Blocks.bedrock through the four-argument overload.
    private final Block bedrock = block();

    @Before
    public void setUp() {
        originalBlocks = new Block[] { MoonContent.regolith, MoonContent.moonRock, MoonContent.ruinBrick,
            MoonContent.ruinTile, MoonContent.ruinLight, MoonContent.souliumDeposit, MoonContent.mediumDeposit,
            MoonContent.relicCache, MoonContent.machine };
        MoonContent.regolith = block();
        MoonContent.moonRock = block();
        MoonContent.ruinBrick = block();
        MoonContent.ruinTile = block();
        MoonContent.ruinLight = block();
        MoonContent.souliumDeposit = block();
        MoonContent.mediumDeposit = block();
        MoonContent.relicCache = block();
        MoonContent.machine = block();
    }

    @After
    public void restoreSharedContent() {
        MoonContent.regolith = originalBlocks[0];
        MoonContent.moonRock = originalBlocks[1];
        MoonContent.ruinBrick = originalBlocks[2];
        MoonContent.ruinTile = originalBlocks[3];
        MoonContent.ruinLight = originalBlocks[4];
        MoonContent.souliumDeposit = originalBlocks[5];
        MoonContent.mediumDeposit = originalBlocks[6];
        MoonContent.relicCache = originalBlocks[7];
        MoonContent.machine = originalBlocks[8];
    }

    @Test
    public void everyGeneratedColumnHasThreeSolidBedrockLayersAfterAllDecoration() {
        int[][] chunks = { { 0, 0 }, { -1, -1 }, { 12, 0 }, { 11, -1 }, { -9, -6 }, { -10, -7 },
            { -6, 6 }, { 77, -139 } };
        for (long seed : new long[] { 0L, -91824L, Long.MIN_VALUE }) {
            MoonChunkProvider generator = new MoonChunkProvider(null, seed);
            for (int[] chunk : chunks) {
                Block[] blocks = new Block[65536];
                byte[] metadata = new byte[65536];
                Arrays.fill(metadata, (byte) 7);
                generator.fillBlocks(chunk[0], chunk[1], blocks, metadata, bedrock);
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        for (int y = 0; y <= 2; y++) {
                            int index = (x << 12) | (z << 8) | y;
                            String position = "seed=" + seed + " chunk=" + chunk[0] + "," + chunk[1]
                                + " local=" + x + "," + y + "," + z;
                            assertSame(position, bedrock, blocks[index]);
                            assertEquals("Bedrock metadata: " + position, 0, metadata[index]);
                        }
                    }
                }
            }
        }
    }

    private static Block block() {
        return new Block(Material.rock) {};
    }
}
