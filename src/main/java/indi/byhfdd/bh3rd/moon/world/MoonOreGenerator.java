package indi.byhfdd.bh3rd.moon.world;

import java.util.Random;

import net.minecraft.block.Block;

/** Chunk-local mineral veins: only replace moon rock and never request neighbouring chunks. */
final class MoonOreGenerator {

    static final int MIN_Y = 4;
    static final int MAX_Y = 60;
    private final long seed;

    MoonOreGenerator(long seed) {
        this.seed = seed;
    }

    void generate(int chunkX, int chunkZ, Block[] blocks, Block host, Block ore) {
        if (host == null || ore == null) return;
        Random random = new Random(seed ^ chunkX * 341873128712L ^ chunkZ * 132897987541L ^ 0x45544845524CL);
        for (int vein = 0; vein < 8; vein++) {
            int x = random.nextInt(16);
            int y = MIN_Y + random.nextInt(MAX_Y - MIN_Y + 1);
            int z = random.nextInt(16);
            int size = 12 + random.nextInt(9);
            for (int step = 0; step < size; step++) {
                int index = (x << 12) | (z << 8) | y;
                if (blocks[index] == host) blocks[index] = ore;
                switch (random.nextInt(6)) {
                    case 0:
                        x = Math.max(0, x - 1);
                        break;
                    case 1:
                        x = Math.min(15, x + 1);
                        break;
                    case 2:
                        y = Math.max(MIN_Y, y - 1);
                        break;
                    case 3:
                        y = Math.min(MAX_Y, y + 1);
                        break;
                    case 4:
                        z = Math.max(0, z - 1);
                        break;
                    default:
                        z = Math.min(15, z + 1);
                        break;
                }
            }
        }
    }
}
