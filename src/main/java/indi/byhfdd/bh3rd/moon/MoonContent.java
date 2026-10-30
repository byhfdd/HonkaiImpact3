package indi.byhfdd.bh3rd.moon;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.common.registry.EntityRegistry;
import indi.byhfdd.bh3rd.Main;
import indi.byhfdd.bh3rd.moon.machine.BlockMoonMachine;
import indi.byhfdd.bh3rd.moon.machine.ItemBlockMoonMachine;
import indi.byhfdd.bh3rd.moon.machine.TileMoonMachine;
import indi.byhfdd.bh3rd.moon.machine.EntityMarkTwo;
import indi.byhfdd.bh3rd.moon.machine.MoonMachineEvents;
import indi.byhfdd.bh3rd.moon.world.MoonBiome;
import indi.byhfdd.bh3rd.moon.world.MoonWorldProvider;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.config.Configuration;

/** Common-side lunar registrations. IDs remain stable across restarts and are configurable for modpacks. */
public final class MoonContent {

    public static int dimensionId;
    public static MoonBiome biome;
    public static boolean lowGravity;
    public static Item moonDust, souliumFragment, souliumMedium, souliumVariant, souliumBlank;
    public static Item relicFragment, salvageCircuit, lunarTerminal;
    public static Block regolith, moonRock, ruinBrick, ruinTile, ruinLight;
    public static Block souliumDeposit, mediumDeposit, variantDeposit, relicCache, machine;

    private MoonContent() {}

    public static void preInit(FMLPreInitializationEvent event) {
        Configuration config = new Configuration(new java.io.File(event.getModConfigurationDirectory(), "bh3rd-moon.cfg"));
        config.load();
        dimensionId = config.getInt("dimensionId", "moon", 173, 2, 32767, "New Atra dimension ID. Never change for an existing world.");
        int biomeId = config.getInt("biomeId", "moon", 173, 40, 255, "Unused biome ID for the lunar surface. Keep stable for existing worlds.");
        lowGravity = config.getBoolean("lowGravity", "moon", true, "Enable reduced gravity and reduced fall damage on the Moon.");
        if (config.hasChanged()) config.save();
        if (DimensionManager.isDimensionRegistered(dimensionId)) {
            throw new IllegalStateException("New Atra dimension ID " + dimensionId + " is occupied. Set an unused dimensionId in config/bh3rd-moon.cfg before creating a world.");
        }
        if (BiomeGenBase.getBiomeGenArray()[biomeId] != null) {
            throw new IllegalStateException("New Atra biome ID " + biomeId + " is occupied. Set an unused biomeId in config/bh3rd-moon.cfg.");
        }

        moonDust = material("moon_dust");
        souliumFragment = material("soulium_fragment");
        souliumMedium = material("soulium_medium");
        souliumVariant = material("soulium_variant");
        souliumBlank = material("soulium_blank");
        relicFragment = material("lunar_relic_fragment");
        salvageCircuit = material("lunar_salvage_circuit");
        lunarTerminal = new ItemLunarTerminal();
        GameRegistry.registerItem(lunarTerminal, "lunar_terminal");

        regolith = register(new MoonBlock(Material.sand, "moon_regolith", 0.7F, 2.0F, moonDust), "moon_regolith");
        regolith.setStepSound(Block.soundTypeGravel).setHarvestLevel("shovel", 0);
        moonRock = register(new MoonBlock(Material.rock, "moon_rock", 2.5F, 12.0F, null), "moon_rock");
        ruinBrick = register(new MoonBlock(Material.rock, "moon_ruin_brick", 3.0F, 25.0F, null), "moon_ruin_brick");
        ruinTile = register(new MoonBlock(Material.iron, "moon_ruin_tile", 3.0F, 25.0F, null), "moon_ruin_tile");
        ruinLight = register(new MoonBlock(Material.glass, "moon_ruin_light", 1.0F, 10.0F, null).setLightLevel(0.9F), "moon_ruin_light");
        souliumDeposit = register(new MoonBlock(Material.rock, "soulium_deposit", 3.0F, 12.0F, souliumFragment), "soulium_deposit");
        mediumDeposit = register(new MoonBlock(Material.rock, "soulium_medium_deposit", 4.0F, 15.0F, souliumMedium), "soulium_medium_deposit");
        variantDeposit = register(new MoonBlock(Material.rock, "soulium_variant_deposit", 5.0F, 20.0F, souliumVariant), "soulium_variant_deposit");
        relicCache = register(new MoonBlock(Material.iron, "lunar_relic_cache", 2.0F, 12.0F, relicFragment), "lunar_relic_cache");
        machine = new BlockMoonMachine();
        GameRegistry.registerBlock(machine, ItemBlockMoonMachine.class, "moon_machine");
        GameRegistry.registerTileEntity(TileMoonMachine.class, "bh3rd:moon_machine");
        EntityRegistry.registerModEntity(EntityMarkTwo.class, "MarkTwo", 71, Main.instance, 64, 3, true);
        biome = new MoonBiome(biomeId);
        if (!DimensionManager.registerProviderType(dimensionId, MoonWorldProvider.class, false)) {
            throw new IllegalStateException("New Atra provider ID " + dimensionId + " is occupied; change dimensionId in bh3rd-moon.cfg.");
        }
        DimensionManager.registerDimension(dimensionId, dimensionId);
        MoonEvents events = new MoonEvents();
        MinecraftForge.EVENT_BUS.register(events);
        MinecraftForge.EVENT_BUS.register(new MoonMachineEvents());
        FMLCommonHandler.instance().bus().register(events);
    }

    private static Item material(String name) {
        Item item = new ItemMoonMaterial(name);
        GameRegistry.registerItem(item, name);
        return item;
    }

    private static Block register(Block block, String name) {
        GameRegistry.registerBlock(block, name);
        return block;
    }

    public static void init() {
        GameRegistry.addShapedRecipe(new ItemStack(lunarTerminal), "IGI", "RCR", "IPI", 'I', Items.iron_ingot,
            'G', Blocks.glass, 'R', Items.redstone, 'C', Items.compass, 'P', Items.ender_pearl);
        GameRegistry.addShapedRecipe(new ItemStack(regolith, 4), "DD", "DD", 'D', moonDust);
        GameRegistry.addShapedRecipe(new ItemStack(ruinBrick, 4), "RR", "RR", 'R', moonRock);
        GameRegistry.addShapedRecipe(new ItemStack(ruinTile, 4), "RR", "II", 'R', ruinBrick, 'I', Items.iron_ingot);
        GameRegistry.addShapedRecipe(new ItemStack(ruinLight, 4), " G ", "GBG", " G ", 'G', Blocks.glass, 'B', souliumBlank);
        GameRegistry.addShapelessRecipe(new ItemStack(salvageCircuit), relicFragment, Items.redstone);
        Object[] catalysts = { Items.compass, Items.paper, Blocks.furnace, Items.repeater, Blocks.chest,
            Items.iron_pickaxe, Items.ender_pearl, souliumVariant };
        for (int metadata = 0; metadata < 8; metadata++) {
            Object special = catalysts[metadata];
            GameRegistry.addShapedRecipe(new ItemStack(machine, 1, metadata), "IRI", "CSC", "IBI", 'I', Items.iron_ingot,
                'R', Items.redstone, 'C', salvageCircuit, 'S', special, 'B', souliumBlank);
        }
    }
}
