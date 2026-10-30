package indi.byhfdd.bh3rd.moon.world;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.moon.MoonContent;
import net.minecraft.world.biome.BiomeGenBase;

public final class MoonBiome extends BiomeGenBase {

    public MoonBiome(int id) {
        super(id);
        setBiomeName("New Atra");
        setColor(0x52596e);
        setDisableRain();
        setTemperatureRainfall(0.5F, 0.0F);
        setHeight(new Height(0.1F, 0.2F));
        topBlock = MoonContent.regolith;
        fillerBlock = MoonContent.moonRock;
        spawnableMonsterList.clear();
        spawnableCreatureList.clear();
        spawnableWaterCreatureList.clear();
        spawnableCaveCreatureList.clear();
        theBiomeDecorator.treesPerChunk = -999;
        theBiomeDecorator.flowersPerChunk = 0;
        theBiomeDecorator.grassPerChunk = 0;
        waterColorMultiplier = 0x475c8b;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getSkyColorByTemp(float temperature) {
        return 0x060a22;
    }
}
