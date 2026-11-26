package indi.byhfdd.bh3rd.loader;

import cpw.mods.fml.common.registry.GameRegistry;
import indi.byhfdd.bh3rd.ore.AncientGenerate;

public class OreLoader {

    public static void init() {
        GameRegistry.registerWorldGenerator(new AncientGenerate(), 0);
    }
}
