package com.example.adaptivestalker;

import java.util.ArrayList;
import java.util.List;

import com.example.adaptivestalker.entity.EntityAdaptiveStalker;
import com.example.adaptivestalker.item.ItemAdaptiveCore;
import com.example.adaptivestalker.item.ItemHunterBlade;
import com.example.adaptivestalker.item.ItemStalkerTracker;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.registry.EntityRegistry;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.MinecraftForge;

@Mod(modid = AdaptiveStalkerMod.MODID, name = "Adaptive Stalker", version = AdaptiveStalkerMod.VERSION)
public class AdaptiveStalkerMod {

    public static final String MODID = "adaptivestalker";
    public static final String VERSION = "1.0.0";

    @Mod.Instance(MODID)
    public static AdaptiveStalkerMod instance;

    @SidedProxy(clientSide = "com.example.adaptivestalker.ClientProxy", serverSide = "com.example.adaptivestalker.CommonProxy")
    public static CommonProxy proxy;

    public static Item adaptiveCore;
    public static Item tracker;
    public static Item hunterBlade;

    public static final CreativeTabs TAB = new CreativeTabs(MODID) {
        @Override
        @SideOnly(Side.CLIENT)
        public Item getTabIconItem() {
            return adaptiveCore;
        }
    };

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent e) {
        StalkerConfig.load(e.getSuggestedConfigurationFile());

        adaptiveCore = new ItemAdaptiveCore().setUnlocalizedName("adaptiveCore")
                .setTextureName(MODID + ":adaptive_core").setCreativeTab(TAB);
        tracker = new ItemStalkerTracker().setUnlocalizedName("adaptiveTracker")
                .setTextureName(MODID + ":adaptive_tracker").setCreativeTab(TAB);
        hunterBlade = new ItemHunterBlade().setUnlocalizedName("hunterBlade")
                .setTextureName(MODID + ":hunter_blade").setCreativeTab(TAB);
        GameRegistry.registerItem(adaptiveCore, "adaptiveCore");
        GameRegistry.registerItem(tracker, "adaptiveTracker");
        GameRegistry.registerItem(hunterBlade, "hunterBlade");

        int id = EntityRegistry.findGlobalUniqueEntityId();
        EntityRegistry.registerGlobalEntityID(EntityAdaptiveStalker.class, "AdaptiveStalker", id, 0x0B0614, 0xB100FF);
        EntityRegistry.registerModEntity(EntityAdaptiveStalker.class, "AdaptiveStalker", 0, this, 128, 1, true);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent e) {
        proxy.registerRenderers();
        MinecraftForge.EVENT_BUS.register(new StalkerEvents());

        // Lamina do Cacador: 2 nucleos + vara de blaze
        GameRegistry.addRecipe(new ItemStack(hunterBlade), " C ", " C ", " B ", 'C', adaptiveCore, 'B', Items.blaze_rod);
        // Rastreador: 2 nucleos + 2 ferro + olho de ender
        GameRegistry.addRecipe(new ItemStack(tracker), " I ", "CEC", " I ", 'C', adaptiveCore, 'I', Items.iron_ingot, 'E', Items.ender_eye);
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent e) {
        if (StalkerConfig.spawnWeight > 0) {
            List<BiomeGenBase> biomes = new ArrayList<BiomeGenBase>();
            for (BiomeGenBase b : BiomeGenBase.getBiomeGenArray()) {
                if (b != null && b != BiomeGenBase.hell && b != BiomeGenBase.sky) {
                    biomes.add(b);
                }
            }
            EntityRegistry.addSpawn(EntityAdaptiveStalker.class, StalkerConfig.spawnWeight, 1, 1,
                    EnumCreatureType.monster, biomes.toArray(new BiomeGenBase[biomes.size()]));
        }
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent e) {
        e.registerServerCommand(new CommandStalker());
    }
}
