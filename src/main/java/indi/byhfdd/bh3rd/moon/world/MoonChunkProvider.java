package indi.byhfdd.bh3rd.moon.world;

import java.util.Collections;
import java.util.List;

import indi.byhfdd.bh3rd.loader.BlockLoader;
import indi.byhfdd.bh3rd.moon.MoonContent;
import net.minecraft.block.Block;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.init.Blocks;
import net.minecraft.util.IProgressUpdate;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;

public final class MoonChunkProvider implements IChunkProvider {

    private final World world;
    private final MoonTerrain terrain;
    private final MoonStructures structures;
    private final MoonOreGenerator ores;

    public MoonChunkProvider(World world, long seed) {
        this.world = world;
        terrain = new MoonTerrain(seed);
        structures = new MoonStructures(terrain);
        ores = new MoonOreGenerator(seed);
    }

    @Override
    public boolean chunkExists(int chunkX, int chunkZ) {
        return true;
    }

    @Override
    public Chunk provideChunk(int chunkX, int chunkZ) {
        Block[] blocks = new Block[65536];
        byte[] metadata = new byte[65536];
        fillBlocks(chunkX, chunkZ, blocks, metadata);
        Chunk chunk = new Chunk(world, blocks, metadata, chunkX, chunkZ);
        byte[] biomes = chunk.getBiomeArray();
        for (int i = 0; i < biomes.length; i++) {
            biomes[i] = (byte) MoonContent.biome.biomeID;
        }
        chunk.generateSkylightMap();
        return chunk;
    }

    void fillBlocks(int chunkX, int chunkZ, Block[] blocks, byte[] metadata) {
        fillBlocks(chunkX, chunkZ, blocks, metadata, Blocks.bedrock);
    }

    void fillBlocks(int chunkX, int chunkZ, Block[] blocks, byte[] metadata, Block bedrock) {
        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                int x = chunkX * 16 + localX;
                int z = chunkZ * 16 + localZ;
                int height = terrain.heightAt(x, z);
                int caveCenter = terrain.caveCenterAt(x, z);
                for (int y = 0; y <= height; y++) {
                    Block block;
                    if (y <= 2) {
                        block = bedrock;
                    } else if (caveCenter >= 0 && y <= height - 9 && Math.abs(y - caveCenter) <= 3) {
                        block = Blocks.air;
                    } else {
                        block = y >= height - 2 ? MoonContent.regolith : MoonContent.moonRock;
                    }
                    blocks[(localX << 12) | (localZ << 8) | y] = block;
                }
            }
        }
        ores.generate(chunkX, chunkZ, blocks, MoonContent.moonRock, BlockLoader.EtherPhlogistonore01);
        structures.generate(chunkX, chunkZ, blocks, metadata);
        // Apply the floor last so caves, ore veins and structures cannot open a hole into the void.
        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                for (int y = 0; y <= 2; y++) {
                    int index = (localX << 12) | (localZ << 8) | y;
                    blocks[index] = bedrock;
                    metadata[index] = 0;
                }
            }
        }
    }

    @Override
    public Chunk loadChunk(int chunkX, int chunkZ) {
        return provideChunk(chunkX, chunkZ);
    }

    @Override
    public void populate(IChunkProvider provider, int chunkX, int chunkZ) {
        // Terrain, resources and structures were written only into this chunk's arrays above.
        // The server chunk provider marks this chunk populated and owns disk persistence.
    }

    @Override
    public boolean saveChunks(boolean saveAll, IProgressUpdate progress) {
        return true;
    }

    @Override
    public boolean unloadQueuedChunks() {
        return false;
    }

    @Override
    public boolean canSave() {
        return true;
    }

    @Override
    public String makeString() {
        return "NewAtraChunkProvider";
    }

    @Override
    public List<BiomeGenBase.SpawnListEntry> getPossibleCreatures(EnumCreatureType type, int x, int y, int z) {
        return Collections.emptyList();
    }

    @Override
    public ChunkPosition func_147416_a(World queryWorld, String name, int x, int y, int z) {
        if ("NewAtra".equals(name)) {
            return new ChunkPosition(0, MoonTerrain.SHELTER_FLOOR + 1, 0);
        }
        if ("FinalCrater".equals(name)) {
            return new ChunkPosition(MoonTerrain.CRATER_X, MoonTerrain.CRATER_FLOOR + 1, 0);
        }
        if ("LunarReliquary".equals(name)) {
            return new ChunkPosition(MoonTerrain.RELIQUARY_X, MoonTerrain.RELIQUARY_FLOOR + 1,
                MoonTerrain.RELIQUARY_Z);
        }
        return null;
    }

    @Override
    public int getLoadedChunkCount() {
        return 0;
    }

    @Override
    public void recreateStructures(int chunkX, int chunkZ) {}

    @Override
    public void saveExtraData() {}
}
