package indi.byhfdd.bh3rd.moon.world;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.moon.MoonContent;
import net.minecraft.entity.Entity;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.Vec3;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.biome.WorldChunkManagerHell;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;

/** Common-side provider; the client installs its sky renderer separately. */
public final class MoonWorldProvider extends WorldProvider {

    @Override
    public void registerWorldChunkManager() {
        worldChunkMgr = new WorldChunkManagerHell(MoonContent.biome, 0.0F);
        dimensionId = MoonContent.dimensionId;
        hasNoSky = false;
    }

    @Override
    public IChunkProvider createChunkGenerator() {
        return new MoonChunkProvider(worldObj, worldObj.getSeed());
    }

    @Override
    protected void generateLightBrightnessTable() {
        for (int level = 0; level <= 15; level++) {
            float darkness = 1.0F - level / 15.0F;
            lightBrightnessTable[level] = (1.0F - darkness) / (darkness * 3.0F + 1.0F) * 0.82F + 0.18F;
        }
    }

    @Override
    public float calculateCelestialAngle(long worldTime, float partialTicks) {
        return 0.0F;
    }

    @Override
    public boolean isSurfaceWorld() {
        return false;
    }

    @Override
    public boolean canRespawnHere() {
        return false;
    }

    @Override
    public boolean canCoordinateBeSpawn(int x, int z) {
        return Math.abs(x) < 14 && Math.abs(z) < 12;
    }

    @Override
    public String getDimensionName() {
        return "New Atra";
    }

    @Override
    public String getSaveFolder() {
        return "DIM" + dimensionId;
    }

    @Override
    public ChunkCoordinates getEntrancePortalLocation() {
        return new ChunkCoordinates(0, MoonTerrain.SHELTER_FLOOR + 1, 0);
    }

    @Override
    public int getAverageGroundLevel() {
        return MoonTerrain.SHELTER_FLOOR;
    }

    @Override
    public double getMovementFactor() {
        return 1.0D;
    }

    @Override
    public void updateWeather() {
        worldObj.getWorldInfo().setRaining(false);
        worldObj.getWorldInfo().setThundering(false);
        // Forge strips the weather strength setters from dedicated servers.
        worldObj.prevRainingStrength = worldObj.rainingStrength = 0.0F;
        worldObj.prevThunderingStrength = worldObj.thunderingStrength = 0.0F;
    }

    @Override
    public boolean canDoLightning(Chunk chunk) {
        return false;
    }

    @Override
    public boolean canDoRainSnowIce(Chunk chunk) {
        return false;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public float[] calcSunriseSunsetColors(float celestialAngle, float partialTicks) {
        return null;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public Vec3 getFogColor(float celestialAngle, float partialTicks) {
        return Vec3.createVectorHelper(0.035D, 0.045D, 0.09D);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public Vec3 getSkyColor(Entity cameraEntity, float partialTicks) {
        return Vec3.createVectorHelper(0.015D, 0.025D, 0.075D);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean isSkyColored() {
        return false;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public float getCloudHeight() {
        return 300.0F;
    }

    @Override
    public double getHorizon() {
        return 0.0D;
    }
}
