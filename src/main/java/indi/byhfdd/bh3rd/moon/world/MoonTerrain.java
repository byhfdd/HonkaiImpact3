package indi.byhfdd.bh3rd.moon.world;

/** Seeded, coordinate-only terrain: chunk generation order cannot change the moon. */
public final class MoonTerrain {

    public static final int SHELTER_FLOOR = 80;
    public static final int CRATER_X = 192;
    public static final int CRATER_Z = 0;
    public static final int CRATER_FLOOR = 62;
    public static final int RELIQUARY_X = -144;
    public static final int RELIQUARY_Z = -96;
    public static final int RELIQUARY_FLOOR = 80;
    private final long seed;

    public MoonTerrain(long seed) {
        this.seed = seed;
    }

    public int heightAt(int x, int z) {
        double height = 79.0D + noise(x, z, 210, 1) * 17.0D + noise(x, z, 63, 2) * 7.0D
            + noise(x, z, 19, 3) * 2.0D;
        // Stepped escarpments and narrow dry fissures break up the low plains.
        double ridge = noise(x, z, 145, 4);
        height += smooth(0.22D, 0.30D, ridge) * 24.0D;
        double fissure = Math.abs(noise(x, z, 112, 5));
        height -= (1.0D - smooth(0.018D, 0.09D, fissure)) * 23.0D;

        int cellX = Math.floorDiv(x, 96);
        int cellZ = Math.floorDiv(z, 96);
        for (int cx = cellX - 1; cx <= cellX + 1; cx++) {
            for (int cz = cellZ - 1; cz <= cellZ + 1; cz++) {
                long value = hash(cx, cz, 6);
                double centerX = cx * 96.0D + 20 + unsigned(value, 51);
                double centerZ = cz * 96.0D + 20 + unsigned(value >>> 16, 51);
                double radius = 19.0D + unsigned(value >>> 32, 17);
                double distance = Math.hypot(x - centerX, z - centerZ) / radius;
                if (distance < 1.22D) {
                    if (distance < 0.82D) {
                        height -= (1.0D - distance * distance / (0.82D * 0.82D)) * radius * 0.35D;
                    } else {
                        height += Math.sin((distance - 0.82D) / 0.40D * Math.PI) * 4.5D;
                    }
                }
            }
        }

        double craterDistance = Math.hypot((double) x - CRATER_X, (double) z - CRATER_Z);
        if (craterDistance < 100.0D) {
            double bowl;
            if (craterDistance < 35.0D) {
                bowl = CRATER_FLOOR - 1 + noise(x, z, 19, 7) * 1.5D;
            } else if (craterDistance < 74.0D) {
                bowl = 63.0D + Math.pow((craterDistance - 35.0D) / 39.0D, 1.5D) * 38.0D;
            } else {
                bowl = 101.0D;
            }
            height = lerp(bowl, height, smooth(75.0D, 100.0D, craterDistance));
        }

        // A continuous graded access trail connects the shelter to the crater.
        if (x >= 19 && x <= CRATER_X && Math.abs(z) <= 5) {
            double pathHeight = lerp(SHELTER_FLOOR, CRATER_FLOOR,
                Math.max(0.0D, (x - 34.0D) / (CRATER_X - 34.0D)));
            height = lerp(pathHeight, height, smooth(2.0D, 5.0D, Math.abs(z)));
        }
        double reliquaryDistance = Math.hypot((double) x - RELIQUARY_X, (double) z - RELIQUARY_Z);
        height = lerp(RELIQUARY_FLOOR, height, smooth(31.0D, 49.0D, reliquaryDistance));
        if (x >= RELIQUARY_X && x <= -19) {
            double distanceFromTrail = Math.abs(z - x * (2.0D / 3.0D));
            if (distanceFromTrail < 5.0D) {
                height = lerp(RELIQUARY_FLOOR, height, smooth(2.0D, 5.0D, distanceFromTrail));
            }
        }
        double spawnDistance = Math.hypot((double) x, (double) z);
        height = lerp(SHELTER_FLOOR, height, smooth(29.0D, 55.0D, spawnDistance));
        return clamp((int) Math.floor(height), 30, 145);
    }

    public boolean isCave(int x, int y, int z, int surface) {
        if (y < 16 || y > 44 || y > surface - 9) {
            return false;
        }
        int center = caveCenterAt(x, z);
        return center >= 0 && Math.abs(y - center) <= 3;
    }

    int caveCenterAt(int x, int z) {
        if (Math.hypot((double) x, (double) z) < 48.0D || Math.abs(noise(x, z, 35, 9)) >= 0.18D) {
            return -1;
        }
        return (int) Math.round(30.0D + noise(x, z, 55, 8) * 10.0D);
    }

    public long hash(int x, int z, int salt) {
        long value = seed ^ (long) x * 341873128712L ^ (long) z * 132897987541L ^ salt * 42317861L;
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }

    public static int unsigned(long value, int bound) {
        return (int) ((value & Long.MAX_VALUE) % bound);
    }

    private double noise(int x, int z, int scale, int salt) {
        int gridX = Math.floorDiv(x, scale);
        int gridZ = Math.floorDiv(z, scale);
        double tx = Math.floorMod(x, scale) / (double) scale;
        double tz = Math.floorMod(z, scale) / (double) scale;
        tx = tx * tx * (3.0D - 2.0D * tx);
        tz = tz * tz * (3.0D - 2.0D * tz);
        return lerp(
            lerp(sample(gridX, gridZ, salt), sample(gridX + 1, gridZ, salt), tx),
            lerp(sample(gridX, gridZ + 1, salt), sample(gridX + 1, gridZ + 1, salt), tx),
            tz);
    }

    private double sample(int x, int z, int salt) {
        return ((hash(x, z, salt) >>> 11) * 0x1.0p-53) * 2.0D - 1.0D;
    }

    private static double smooth(double min, double max, double value) {
        double t = Math.max(0.0D, Math.min(1.0D, (value - min) / (max - min)));
        return t * t * (3.0D - 2.0D * t);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
