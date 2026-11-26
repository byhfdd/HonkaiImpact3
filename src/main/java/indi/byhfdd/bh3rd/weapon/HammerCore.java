package indi.byhfdd.bh3rd.weapon;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import indi.byhfdd.bh3rd.combat.MeleeAttackRules;
import indi.byhfdd.bh3rd.combat.GreatswordSlam;
import indi.byhfdd.bh3rd.loader.CreativeTabsLoader;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import project.studio.manametalmod.Lapuda.ItemToolHammerLaputa;
import project.studio.manametalmod.utils.ToolCore;

import java.util.List;

public class HammerCore extends ItemToolHammerLaputa {

    public final String name;

    public HammerCore(String name, double attack, ToolMaterial ToolMaterial, int needLV) {
        super(name, attack, ToolMaterial);
        this.name = name;
        this.attack = attack;
        this.needLV = needLV;
        this.setCreativeTab(CreativeTabsLoader.tabFMLTutor);
        this.setUnlocalizedName(name);
        this.ToolMaterial = ToolMaterial;
        ToolCore.listAllHammer.remove(this);
        this.setTextureName("bh3rd:" + name);

    }

    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack item, EntityPlayer Player, List List, boolean par4) {
        List.add(EnumChatFormatting.YELLOW + StatCollector.translateToLocal("tips." + name));
        super.addInformation(item, Player, List, par4);
        List.add(EnumChatFormatting.AQUA + StatCollector.translateToLocal("skill.bh3rd.lance.tooltip"));
    }

    @Override
    public boolean onEntitySwing(EntityLivingBase entity, ItemStack stack) {
        return !MeleeAttackRules.canSwing(entity) || super.onEntitySwing(entity, stack);
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        return GreatswordSlam.isBusy(player) ? stack : super.onItemRightClick(stack, world, player);
    }

    @SideOnly(Side.CLIENT)
    public void registerIcons(IIconRegister register) {
        this.itemIcon = register.registerIcon(this.getIconString());
    }
}
