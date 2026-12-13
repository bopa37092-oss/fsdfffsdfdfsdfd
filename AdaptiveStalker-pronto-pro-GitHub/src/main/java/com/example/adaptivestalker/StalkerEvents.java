package com.example.adaptivestalker;

import java.util.List;

import com.example.adaptivestalker.entity.EntityAdaptiveStalker;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.event.entity.living.EnderTeleportEvent;

public class StalkerEvents {

    /** Se o jogador usar ender pearl (ou qualquer teleporte), o perseguidor aprende a se teleportar. */
    @SubscribeEvent
    @SuppressWarnings("rawtypes")
    public void onEnderTeleport(EnderTeleportEvent e) {
        if (e.entityLiving instanceof EntityPlayer && !e.entityLiving.worldObj.isRemote) {
            List list = e.entityLiving.worldObj.getEntitiesWithinAABB(EntityAdaptiveStalker.class,
                    e.entityLiving.boundingBox.expand(96.0D, 96.0D, 96.0D));
            for (Object o : list) {
                ((EntityAdaptiveStalker) o).learnTeleport();
            }
        }
    }
}
