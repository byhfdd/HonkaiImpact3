package indi.byhfdd.bh3rd.moon.world;

import indi.byhfdd.bh3rd.moon.MoonContent;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

/** All writes are clipped to the current chunk: no neighbour loading or cascading worldgen. */
final class MoonStructures {

    private final MoonTerrain terrain;

    MoonStructures(MoonTerrain terrain) {
        this.terrain = terrain;
    }

    void generate(int chunkX, int chunkZ, Block[] blocks, byte[] metadata) {
        Canvas canvas = new Canvas(chunkX, chunkZ, blocks, metadata);
        shelter(canvas);
        accessTrail(canvas);
        reliquaryTrail(canvas);
        crater(canvas);
        reliquary(canvas);
        salvage(canvas, 32, 18, true);
        salvage(canvas, -31, 22, false);
        outpost(canvas, -96, 96, 2);

        int gridX = Math.floorDiv(chunkX * 16, 176);
        int gridZ = Math.floorDiv(chunkZ * 16, 176);
        for (int gx = gridX - 1; gx <= gridX + 1; gx++) {
            for (int gz = gridZ - 1; gz <= gridZ + 1; gz++) {
                long hash = terrain.hash(gx, gz, 20);
                int centerX = gx * 176 + 34 + MoonTerrain.unsigned(hash, 108);
                int centerZ = gz * 176 + 34 + MoonTerrain.unsigned(hash >>> 17, 108);
                if (Math.hypot((double) centerX, (double) centerZ) < 90.0D
                    || Math.hypot(centerX - MoonTerrain.CRATER_X, (double) centerZ) < 118.0D
                    || Math.hypot(centerX - MoonTerrain.RELIQUARY_X, centerZ - MoonTerrain.RELIQUARY_Z) < 72.0D
                    || (centerX >= MoonTerrain.RELIQUARY_X - 22 && centerX <= 0
                        && Math.abs(centerZ - centerX * (2.0D / 3.0D)) < 28.0D)
                    || Math.hypot(centerX + 96.0D, centerZ - 96.0D) < 60.0D) {
                    continue;
                }
                outpost(canvas, centerX, centerZ, MoonTerrain.unsigned(hash >>> 34, 3));
            }
        }
    }

    private void shelter(Canvas c) {
        if (!c.intersects(-20, -17, 20, 17)) {
            return;
        }
        int y = MoonTerrain.SHELTER_FLOOR;
        c.box(-18, y - 3, -14, 18, y - 1, 14, MoonContent.moonRock);
        c.box(-18, y, -14, 18, y, 14, MoonContent.ruinTile);
        c.box(-17, y + 1, -13, 17, y + 11, 13, Blocks.air);
        // Shelter remains open to the sky; only the equipment bay has a roof.
        c.box(-18, y + 1, -14, 18, y + 4, -14, MoonContent.ruinBrick);
        c.box(-18, y + 1, -13, -18, y + 3, 14, MoonContent.ruinBrick);
        c.box(18, y + 1, -13, 18, y + 3, 14, MoonContent.ruinBrick);
        c.box(-18, y + 1, 14, -5, y + 3, 14, MoonContent.ruinBrick);
        c.box(5, y + 1, 14, 18, y + 3, 14, MoonContent.ruinBrick);
        c.box(-18, y + 7, -14, 18, y + 7, -7, MoonContent.ruinBrick);
        for (int x = -16; x <= 16; x += 8) {
            c.box(x, y + 1, -7, x, y + 6, -7, MoonContent.ruinBrick);
            c.put(x, y + 6, -7, MoonContent.ruinLight);
            c.put(x, y, 12, MoonContent.ruinLight);
        }
        for (int i = 0; i < 6; i++) {
            c.put(-10 + i * 4, y + 1, -9, MoonContent.machine, i);
            c.put(-10 + i * 4, y, -10, MoonContent.ruinLight);
        }
        c.put(-10, y + 1, 9, MoonContent.machine, 6);
        c.box(-3, y, -3, 3, y, 3, MoonContent.ruinBrick);
        c.put(0, y, 0, MoonContent.ruinLight);
        // Small pieces of recoverable technology teach the salvage interaction.
        c.put(13, y + 1, 9, MoonContent.relicCache);
        c.put(14, y + 1, 10, MoonContent.souliumDeposit);
        c.put(13, y + 1, 11, MoonContent.mediumDeposit);
        c.box(-19, y + 1, -2, -18, y + 2, 2, Blocks.air);
        c.box(-18, y + 1, -14, -18, y + 3, -10, Blocks.air);
        c.box(18, y + 1, -2, 19, y + 2, 2, Blocks.air);
    }

    private void accessTrail(Canvas c) {
        if (!c.intersects(19, -3, MoonTerrain.CRATER_X, 3)) {
            return;
        }
        for (int x = Math.max(19, c.minX); x <= Math.min(MoonTerrain.CRATER_X, c.maxX); x++) {
            int y = terrain.heightAt(x, 0);
            c.box(x, y, -1, x, y, 1, MoonContent.ruinTile);
            c.box(x, y + 1, -1, x, y + 3, 1, Blocks.air);
            if (x % 16 == 0) {
                c.put(x, y + 1, -3, MoonContent.ruinLight);
                c.put(x, y + 1, 3, MoonContent.ruinLight);
            }
        }
    }

    private void salvage(Canvas c, int centerX, int centerZ, boolean medium) {
        if (!c.intersects(centerX - 5, centerZ - 4, centerX + 5, centerZ + 4)) {
            return;
        }
        int y = terrain.heightAt(centerX, centerZ) + 1;
        c.box(centerX - 4, y - 2, centerZ - 3, centerX + 4, y - 1, centerZ + 3, MoonContent.moonRock);
        c.box(centerX - 4, y, centerZ - 2, centerX + 3, y, centerZ + 2, MoonContent.ruinTile);
        c.box(centerX - 4, y + 1, centerZ - 2, centerX - 4, y + 3, centerZ + 2, MoonContent.ruinBrick);
        c.put(centerX - 4, y + 3, centerZ, MoonContent.ruinLight);
        c.put(centerX, y + 1, centerZ, MoonContent.relicCache);
        c.put(centerX + 2, y + 1, centerZ + 1, MoonContent.souliumDeposit);
        c.put(centerX + 1, y + 1, centerZ + 1, MoonContent.souliumDeposit);
        c.put(centerX + 2, y + 1, centerZ, medium ? MoonContent.mediumDeposit : MoonContent.souliumDeposit);
    }

    private void reliquaryTrail(Canvas c) {
        int floor = MoonTerrain.RELIQUARY_FLOOR;
        if (!c.intersects(MoonTerrain.RELIQUARY_X, MoonTerrain.RELIQUARY_Z - 3, -15, -7)) {
            return;
        }
        for (int x = Math.max(c.minX, MoonTerrain.RELIQUARY_X); x <= Math.min(c.maxX, -15); x++) {
            int z = (int) Math.round(x * (2.0D / 3.0D));
            c.box(x, floor - 1, z - 1, x, floor, z + 1, MoonContent.ruinTile);
            c.box(x, floor + 1, z - 1, x, floor + 3, z + 1, Blocks.air);
            if (Math.floorMod(x, 16) == 0) {
                c.put(x, floor + 1, z - 3, MoonContent.ruinLight);
                c.put(x, floor + 1, z + 3, MoonContent.ruinLight);
            }
        }
    }

    private void reliquary(Canvas c) {
        int centerX = MoonTerrain.RELIQUARY_X;
        int centerZ = MoonTerrain.RELIQUARY_Z;
        int floor = MoonTerrain.RELIQUARY_FLOOR;
        if (!c.intersects(centerX - 26, centerZ - 21, centerX + 26, centerZ + 21)) {
            return;
        }
        for (int x = Math.max(c.minX, centerX - 26); x <= Math.min(c.maxX, centerX + 26); x++) {
            for (int z = Math.max(c.minZ, centerZ - 21); z <= Math.min(c.maxZ, centerZ + 21); z++) {
                double dx = (x - centerX) / 24.0D;
                double dz = (z - centerZ) / 19.0D;
                double radial = dx * dx + dz * dz;
                if (radial < 1.02D) {
                    c.box(x, floor - 3, z, x, floor - 1, z, MoonContent.moonRock);
                    c.put(x, floor, z, radial > 0.87D ? MoonContent.ruinBrick : MoonContent.ruinTile);
                }
                double angle = Math.atan2(dz, dx);
                double ribDistance = Math.abs(Math.sin(angle * 4.0D));
                for (int y = floor + 1; y <= floor + 52; y++) {
                    double dy = (y - floor - 16.0D) / 36.0D;
                    double shell = radial + dy * dy;
                    if (shell < 0.91D) {
                        c.put(x, y, z, Blocks.air);
                    }
                    boolean tier = Math.abs(y - (floor + 4)) <= 1 || Math.abs(y - (floor + 18)) <= 1
                        || Math.abs(y - (floor + 31)) <= 1 || Math.abs(y - (floor + 43)) <= 1;
                    boolean brokenCrown = y > floor + 35 && x > centerX + 4 && z > centerZ + 2;
                    boolean entrance = y < floor + 14
                        && ((z < centerZ - 10 && Math.abs(x - centerX) < 6)
                            || (x > centerX + 10 && z > centerZ + 4
                                && Math.abs((z - centerZ) - (x - centerX) * (2.0D / 3.0D)) < 5.0D));
                    if (shell >= 0.91D && shell <= 1.09D && (ribDistance < 0.13D || tier)
                        && !brokenCrown && !entrance) {
                        c.put(x, y, z, tier ? MoonContent.ruinTile : MoonContent.ruinBrick);
                    }
                }
            }
        }
        for (int dx : new int[] {-10, 10}) {
            for (int dz : new int[] {-8, 8}) {
                c.box(centerX + dx, floor + 1, centerZ + dz, centerX + dx, floor + 7, centerZ + dz,
                    MoonContent.ruinBrick);
                c.put(centerX + dx, floor + 8, centerZ + dz, MoonContent.ruinLight);
            }
        }
        c.put(centerX - 4, floor + 1, centerZ - 6, MoonContent.relicCache);
        c.put(centerX + 4, floor + 1, centerZ - 6, MoonContent.relicCache);
        c.put(centerX + 5, floor + 1, centerZ - 6, MoonContent.mediumDeposit);
        c.put(centerX, floor + 1, centerZ, MoonContent.machine, 7);
        c.put(centerX - 3, floor, centerZ, MoonContent.ruinLight);
        c.put(centerX + 3, floor, centerZ, MoonContent.ruinLight);
    }

    private void outpost(Canvas c, int centerX, int centerZ, int type) {
        if (!c.intersects(centerX - 22, centerZ - 22, centerX + 22, centerZ + 22)) {
            return;
        }
        int floor = terrain.heightAt(centerX, centerZ) + 1;
        if (type == 0) {
            c.box(centerX - 10, floor - 4, centerZ - 8, centerX + 10, floor - 1, centerZ + 8,
                MoonContent.moonRock);
            c.box(centerX - 10, floor, centerZ - 8, centerX + 10, floor, centerZ + 8, MoonContent.ruinTile);
            c.box(centerX - 9, floor + 1, centerZ - 7, centerX + 9, floor + 13, centerZ + 7, Blocks.air);
            for (int dx : new int[] {-9, 9}) {
                for (int dz : new int[] {-7, 7}) {
                    int height = 8 + MoonTerrain.unsigned(terrain.hash(centerX + dx, centerZ + dz, 21), 8);
                    c.box(centerX + dx, floor + 1, centerZ + dz, centerX + dx + 1, floor + height,
                        centerZ + dz + 1, MoonContent.ruinBrick);
                    c.put(centerX + dx, floor + height, centerZ + dz, MoonContent.ruinLight);
                }
            }
            c.box(centerX - 10, floor + 1, centerZ - 8, centerX + 10, floor + 4, centerZ - 8,
                MoonContent.ruinBrick);
            c.box(centerX - 10, floor + 1, centerZ + 8, centerX - 3, floor + 5, centerZ + 8,
                MoonContent.ruinBrick);
            c.box(centerX - 10, floor + 11, centerZ - 8, centerX - 2, floor + 11, centerZ - 1,
                MoonContent.ruinTile);
            c.box(centerX - 2, floor + 3, centerZ + 2, centerX + 2, floor + 3, centerZ + 2,
                MoonContent.ruinBrick);
            c.put(centerX + 5, floor + 1, centerZ - 5, MoonContent.machine, 5);
        } else if (type == 1) {
            // An elevated broken ring with several walkable fragments.
            ring(c, centerX, floor + 12, centerZ, 13, true);
            c.box(centerX - 16, floor - 1, centerZ - 2, centerX - 5, floor, centerZ + 2,
                MoonContent.ruinTile);
            c.box(centerX + 2, floor - 1, centerZ - 2, centerX + 16, floor, centerZ + 2,
                MoonContent.ruinTile);
            c.box(centerX - 15, floor - 8, centerZ - 1, centerX - 13, floor - 2, centerZ + 1,
                MoonContent.ruinBrick);
            c.box(centerX + 13, floor - 8, centerZ - 1, centerX + 15, floor - 2, centerZ + 1,
                MoonContent.ruinBrick);
            c.put(centerX - 8, floor + 1, centerZ, MoonContent.ruinLight);
            c.put(centerX + 6, floor + 1, centerZ, MoonContent.machine, 6);
        } else {
            c.box(centerX - 8, floor - 3, centerZ - 8, centerX + 8, floor - 1, centerZ + 8,
                MoonContent.moonRock);
            c.box(centerX - 8, floor, centerZ - 8, centerX + 8, floor, centerZ + 8, MoonContent.ruinTile);
            c.box(centerX - 7, floor + 1, centerZ - 7, centerX + 7, floor + 5, centerZ + 7, Blocks.air);
            c.box(centerX - 8, floor + 1, centerZ - 8, centerX + 8, floor + 3, centerZ - 8,
                MoonContent.ruinBrick);
            c.box(centerX + 8, floor + 1, centerZ - 8, centerX + 8, floor + 5, centerZ + 8,
                MoonContent.ruinBrick);
            c.put(centerX + 5, floor + 1, centerZ - 5, MoonContent.machine, 5);
            c.put(centerX - 5, floor + 1, centerZ - 5, MoonContent.machine, 6);
            c.put(centerX + 8, floor + 5, centerZ - 8, MoonContent.ruinLight);
            c.put(centerX + 8, floor + 5, centerZ + 8, MoonContent.ruinLight);
        }
        c.put(centerX - 3, floor + 1, centerZ - 3, MoonContent.relicCache);
        c.put(centerX - 2, floor + 1, centerZ - 3, MoonContent.souliumDeposit);
        c.put(centerX - 2, floor + 1, centerZ - 4, MoonContent.souliumDeposit);
        c.put(centerX - 1, floor + 1, centerZ - 3, MoonContent.mediumDeposit);
        c.put(centerX + 3, floor + 1, centerZ + 4, MoonContent.relicCache);
    }

    private void crater(Canvas c) {
        int x = MoonTerrain.CRATER_X;
        int floor = MoonTerrain.CRATER_FLOOR;
        if (!c.intersects(x - 45, -43, x + 43, 43)) {
            return;
        }
        for (int wx = Math.max(c.minX, x - 30); wx <= Math.min(c.maxX, x + 30); wx++) {
            for (int wz = Math.max(c.minZ, -30); wz <= Math.min(c.maxZ, 30); wz++) {
                double distance = Math.hypot(wx - x, (double) wz);
                if (distance <= 30) {
                    int surface = Math.abs(wz) <= 1 && wx < x - 5 ? terrain.heightAt(wx, 0) : floor;
                    c.box(wx, floor - 4, wz, wx, surface - 1, wz, MoonContent.ruinBrick);
                    c.put(wx, surface, wz, distance > 27 ? MoonContent.ruinBrick : MoonContent.ruinTile);
                    c.box(wx, surface + 1, wz, wx, floor + 13, wz, Blocks.air);
                    if (distance > 28 && Math.abs(wz) > 3) {
                        c.put(wx, floor + 1, wz, MoonContent.ruinBrick);
                    }
                    if (distance < 23) {
                        c.put(wx, 39, wz, MoonContent.ruinTile);
                        c.box(wx, 40, wz, wx, 55, wz, Blocks.air);
                    }
                }
            }
        }
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4.0D;
            int px = x + (int) Math.round(Math.cos(angle) * 27);
            int pz = (int) Math.round(Math.sin(angle) * 27);
            if (pz != 0) {
                int height = i % 3 == 0 ? 19 : 11;
                c.box(px - 1, floor + 1, pz - 1, px + 1, floor + height, pz + 1, MoonContent.ruinBrick);
                c.put(px, floor + height + 1, pz, MoonContent.ruinLight);
            }
        }
        ring(c, x, floor + 19, 19, 19, false);
        c.box(x - 2, floor, -2, x + 2, floor, 2, MoonContent.ruinBrick);
        c.put(x, floor + 1, 0, MoonContent.machine, 7);
        c.put(x - 3, floor, 0, MoonContent.ruinLight);
        c.put(x + 3, floor, 0, MoonContent.ruinLight);
        c.put(x, floor, -3, MoonContent.ruinLight);
        c.put(x, floor, 3, MoonContent.ruinLight);
        // Lit substructure beneath the crater and a physical stairway from the western approach.
        for (int dx : new int[] {-15, 15}) {
            for (int dz : new int[] {-12, 12}) {
                c.box(x + dx, 40, dz, x + dx + 1, 55, dz + 1, MoonContent.ruinBrick);
                c.put(x + dx, 47, dz - 1, MoonContent.ruinLight);
            }
        }
        for (int step = 0; step <= 23; step++) {
            int sx = x - 38 + step;
            int sy = floor - step;
            c.box(sx, sy, 6, sx, sy, 9, MoonContent.ruinTile);
            c.box(sx, sy + 1, 6, sx, step < 5 ? floor + 8 : sy + 4, 9, Blocks.air);
            if (step % 5 == 0) {
                c.put(sx, sy + 1, 10, MoonContent.ruinLight);
            }
        }
        c.put(x + 7, 40, -8, MoonContent.relicCache);
        c.put(x - 7, 40, -8, MoonContent.relicCache);
        c.put(x + 8, 40, -7, MoonContent.mediumDeposit);
        c.put(x - 8, 40, -7, MoonContent.souliumDeposit);
        c.put(x, 40, 14, MoonContent.machine, 5);
        // Floating remnants are visibly detached, never broad floating terrain sheets.
        c.box(x - 33, floor + 19, -14, x - 30, floor + 21, -11, MoonContent.ruinBrick);
        c.put(x - 32, floor + 22, -12, MoonContent.ruinLight);
        c.box(x + 30, floor + 28, 11, x + 34, floor + 29, 14, MoonContent.ruinTile);
    }

    private void ring(Canvas c, int centerX, int centerY, int centerZ, int radius, boolean broken) {
        if (!c.intersects(centerX - radius - 2, centerZ - 1, centerX + radius + 2, centerZ + 1)) {
            return;
        }
        for (int x = Math.max(c.minX, centerX - radius - 2); x <= Math.min(c.maxX, centerX + radius + 2); x++) {
            for (int y = centerY - radius; y <= centerY + radius + 1; y++) {
                double distance = Math.hypot(x - centerX, y - centerY);
                if (distance >= radius - 1.5D && distance <= radius + 1.0D
                    && !(broken && x > centerX + 2 && y > centerY + 5)) {
                    c.box(x, y, centerZ - 1, x, y, centerZ + 1, MoonContent.ruinBrick);
                    if ((x + y) % 11 == 0) {
                        c.put(x, y, centerZ - 2, MoonContent.ruinLight);
                    }
                }
            }
        }
    }

    private static final class Canvas {

        private final int minX;
        private final int minZ;
        private final int maxX;
        private final int maxZ;
        private final Block[] blocks;
        private final byte[] metadata;

        private Canvas(int chunkX, int chunkZ, Block[] blocks, byte[] metadata) {
            minX = chunkX * 16;
            minZ = chunkZ * 16;
            maxX = minX + 15;
            maxZ = minZ + 15;
            this.blocks = blocks;
            this.metadata = metadata;
        }

        private boolean intersects(int x1, int z1, int x2, int z2) {
            return x1 <= maxX && x2 >= minX && z1 <= maxZ && z2 >= minZ;
        }

        private void put(int x, int y, int z, Block block) {
            put(x, y, z, block, 0);
        }

        private void put(int x, int y, int z, Block block, int meta) {
            if (x < minX || x > maxX || z < minZ || z > maxZ || y < 0 || y > 255) {
                return;
            }
            int index = ((x - minX) << 12) | ((z - minZ) << 8) | y;
            blocks[index] = block;
            metadata[index] = (byte) meta;
        }

        private void box(int x1, int y1, int z1, int x2, int y2, int z2, Block block) {
            if (!intersects(x1, z1, x2, z2)) {
                return;
            }
            int bottom = Math.max(0, y1);
            int top = Math.min(255, y2);
            for (int x = Math.max(minX, x1); x <= Math.min(maxX, x2); x++) {
                for (int z = Math.max(minZ, z1); z <= Math.min(maxZ, z2); z++) {
                    for (int y = bottom; y <= top; y++) {
                        put(x, y, z, block);
                    }
                }
            }
        }
    }
}
