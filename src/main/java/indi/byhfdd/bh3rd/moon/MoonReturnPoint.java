package indi.byhfdd.bh3rd.moon;

import net.minecraft.nbt.NBTTagCompound;

/** Serialized separately so invalid or missing return data never becomes a teleport to (0,0,0). */
public final class MoonReturnPoint {

    public final int dimension;
    public final double x, y, z;
    public final float yaw;

    private MoonReturnPoint(int dimension, double x, double y, double z, float yaw) {
        this.dimension = dimension;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
    }

    public static MoonReturnPoint capture(int dimension, double x, double y, double z, float yaw) {
        return new MoonReturnPoint(dimension, x, y, z, yaw);
    }

    public NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setBoolean("valid", true);
        tag.setInteger("dimension", dimension);
        tag.setDouble("x", x);
        tag.setDouble("y", y);
        tag.setDouble("z", z);
        tag.setFloat("yaw", yaw);
        return tag;
    }

    public static MoonReturnPoint read(NBTTagCompound tag) {
        if (!tag.getBoolean("valid") || !tag.hasKey("dimension") || !tag.hasKey("x") || !tag.hasKey("y") || !tag.hasKey("z")) return null;
        double x = tag.getDouble("x"), y = tag.getDouble("y"), z = tag.getDouble("z");
        float yaw = tag.getFloat("yaw");
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z) || !Float.isFinite(yaw)
            || Math.abs(x) > 29999856 || Math.abs(z) > 29999856 || y < 1 || y > 254) return null;
        return capture(tag.getInteger("dimension"), x, y, z, yaw);
    }
}
