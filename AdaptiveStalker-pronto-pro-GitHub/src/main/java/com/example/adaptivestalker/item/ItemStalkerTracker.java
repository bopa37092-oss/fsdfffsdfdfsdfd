package com.example.adaptivestalker.item;

import java.util.List;

import com.example.adaptivestalker.entity.EntityAdaptiveStalker;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

public class ItemStalkerTracker extends Item {

    private static final String[] DIRS = { "E", "SE", "S", "SW", "W", "NW", "N", "NE" };

    public ItemStalkerTracker() {
        super();
        setMaxStackSize(1);
    }

    @Override
    @SuppressWarnings("rawtypes")
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (!world.isRemote) {
            EntityAdaptiveStalker nearest = null;
            double best = Double.MAX_VALUE;
            for (Object o : world.loadedEntityList) {
                if (o instanceof EntityAdaptiveStalker) {
                    EntityAdaptiveStalker s = (EntityAdaptiveStalker) o;
                    double d = player.getDistanceSqToEntity(s);
                    if (d < best) {
                        best = d;
                        nearest = s;
                    }
                }
            }
            if (nearest == null) {
                player.addChatMessage(new ChatComponentTranslation("msg.adaptivestalker.tracker.none"));
            } else {
                double ang = Math.toDegrees(Math.atan2(nearest.posZ - player.posZ, nearest.posX - player.posX));
                int idx = (((int) Math.round(ang / 45.0D)) % 8 + 8) % 8;
                player.addChatMessage(new ChatComponentTranslation("msg.adaptivestalker.tracker.found",
                        String.valueOf((int) Math.sqrt(best)), DIRS[idx], String.valueOf(nearest.getStage())));
            }
            world.playSoundAtEntity(player, "random.orb", 0.8F, 0.6F);
        }
        return stack;
    }

    @Override
    @SuppressWarnings({ "unchecked", "rawtypes" })
    public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean adv) {
        list.add(StatCollector.translateToLocal("tooltip.adaptivestalker.tracker"));
    }
}
