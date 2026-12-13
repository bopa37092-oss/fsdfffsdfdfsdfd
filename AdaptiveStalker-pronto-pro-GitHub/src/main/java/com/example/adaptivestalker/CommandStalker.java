package com.example.adaptivestalker;

import java.util.ArrayList;
import java.util.List;

import com.example.adaptivestalker.entity.EntityAdaptiveStalker;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;

public class CommandStalker extends CommandBase {

    @Override
    public String getCommandName() {
        return "stalker";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/stalker <spawn|info|reset|kill>";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    @SuppressWarnings("rawtypes")
    public List addTabCompletionOptions(ICommandSender sender, String[] args) {
        return args.length == 1 ? getListOfStringsMatchingLastWord(args, "spawn", "info", "reset", "kill") : null;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (args.length == 0) throw new WrongUsageException(getCommandUsage(sender));
        World world = sender.getEntityWorld();
        String sub = args[0];

        if ("spawn".equals(sub)) {
            EntityPlayer p = getCommandSenderAsPlayer(sender);
            for (int i = 0; i < 20; i++) {
                double ang = world.rand.nextDouble() * Math.PI * 2.0D;
                double r = 18.0D + world.rand.nextDouble() * 12.0D;
                int x = (int) Math.floor(p.posX + Math.cos(ang) * r);
                int z = (int) Math.floor(p.posZ + Math.sin(ang) * r);
                int y = world.getTopSolidOrLiquidBlock(x, z);
                EntityAdaptiveStalker s = new EntityAdaptiveStalker(world);
                s.setLocationAndAngles(x + 0.5D, y, z + 0.5D, world.rand.nextFloat() * 360.0F, 0.0F);
                if (world.getCollidingBoundingBoxes(s, s.boundingBox).isEmpty()) {
                    world.spawnEntityInWorld(s);
                    s.setAttackTarget(p);
                    sender.addChatMessage(new ChatComponentTranslation("msg.adaptivestalker.cmd.spawned"));
                    return;
                }
            }
            sender.addChatMessage(new ChatComponentTranslation("msg.adaptivestalker.cmd.nospace"));
        } else if ("info".equals(sub)) {
            int n = 0;
            for (EntityAdaptiveStalker s : all(world)) {
                n++;
                StringBuilder sb = new StringBuilder();
                sb.append("Stalker #").append(s.getEntityId()).append(" | stage ").append(s.getStage())
                        .append(" | HP ").append((int) s.getHealth()).append("/").append((int) s.getMaxHealth())
                        .append(" | pos ").append((int) s.posX).append(" ").append((int) s.posY).append(" ").append((int) s.posZ);
                sender.addChatMessage(new ChatComponentText(sb.toString()));
                sb = new StringBuilder("  hits: ");
                for (int c = 0; c < EntityAdaptiveStalker.CATS; c++) {
                    sb.append(EntityAdaptiveStalker.CAT_NAMES[c]).append("=").append(s.getHits(c)).append(" ");
                }
                sender.addChatMessage(new ChatComponentText(sb.toString()));
                sb = new StringBuilder("  abilities: ");
                for (int a = 0; a < EntityAdaptiveStalker.ABILITY_NAMES.length; a++) {
                    if (s.hasAbility(1 << a)) sb.append(EntityAdaptiveStalker.ABILITY_NAMES[a]).append(" ");
                }
                sender.addChatMessage(new ChatComponentText(sb.toString()));
            }
            if (n == 0) sender.addChatMessage(new ChatComponentTranslation("msg.adaptivestalker.tracker.none"));
        } else if ("reset".equals(sub)) {
            int n = 0;
            for (EntityAdaptiveStalker s : all(world)) {
                s.resetAdaptation();
                n++;
            }
            sender.addChatMessage(new ChatComponentTranslation("msg.adaptivestalker.cmd.reset", String.valueOf(n)));
        } else if ("kill".equals(sub)) {
            int n = 0;
            for (EntityAdaptiveStalker s : all(world)) {
                s.setDead();
                n++;
            }
            sender.addChatMessage(new ChatComponentTranslation("msg.adaptivestalker.cmd.killed", String.valueOf(n)));
        } else {
            throw new WrongUsageException(getCommandUsage(sender));
        }
    }

    private List<EntityAdaptiveStalker> all(World world) {
        List<EntityAdaptiveStalker> out = new ArrayList<EntityAdaptiveStalker>();
        for (Object o : world.loadedEntityList) {
            if (o instanceof EntityAdaptiveStalker) out.add((EntityAdaptiveStalker) o);
        }
        return out;
    }
}
