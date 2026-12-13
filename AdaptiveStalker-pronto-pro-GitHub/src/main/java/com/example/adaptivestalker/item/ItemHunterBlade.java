package com.example.adaptivestalker.item;

import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.EnumHelper;

/** Arma feita dos nucleos do proprio perseguidor: ele nao consegue se adaptar bem a ela. */
public class ItemHunterBlade extends ItemSword {

    public static final ToolMaterial MATERIAL = EnumHelper.addToolMaterial("ADAPTIVE_HUNTER", 3, 2000, 8.0F, 4.0F, 20);

    public ItemHunterBlade() {
        super(MATERIAL);
    }

    @Override
    public boolean hasEffect(ItemStack stack) {
        return true;
    }

    @Override
    @SuppressWarnings({ "unchecked", "rawtypes" })
    public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean adv) {
        list.add(StatCollector.translateToLocal("tooltip.adaptivestalker.blade1"));
        list.add(StatCollector.translateToLocal("tooltip.adaptivestalker.blade2"));
    }
}
