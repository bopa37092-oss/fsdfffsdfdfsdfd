package com.example.adaptivestalker.entity;

import java.util.List;

import com.example.adaptivestalker.AdaptiveStalkerMod;
import com.example.adaptivestalker.StalkerConfig;
import com.example.adaptivestalker.item.ItemHunterBlade;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackOnCollide;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAIOpenDoor;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.boss.IBossDisplayData;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/**
 * O Perseguidor Adaptativo.
 * - Te caça pelo mapa inteiro (atravessa paredes de vista, nao desiste).
 * - Aprende com cada tipo de dano, com a arma que voce usa, com o jeito que voce foge e com onde voce se esconde.
 */
public class EntityAdaptiveStalker extends EntityMob implements IBossDisplayData {

    // categorias de dano
    public static final int MELEE = 0, PROJECTILE = 1, FIRE = 2, EXPLOSION = 3, FALL = 4, DROWN = 5, MAGIC = 6, OTHER = 7;
    public static final int CATS = 8;
    public static final String[] CAT_NAMES = { "melee", "projectile", "fire", "explosion", "fall", "drown", "magic", "other" };
    private static final float[] PER_HIT = { 0.03F, 0.05F, 0.04F, 0.08F, 0.10F, 0.10F, 0.06F, 0.05F };

    // habilidades aprendidas (bitmask)
    public static final int A_GILLS = 1 << 0;
    public static final int A_FIREPROOF = 1 << 1;
    public static final int A_FEATHER = 1 << 2;
    public static final int A_BLASTPROOF = 1 << 3;
    public static final int A_RANGED = 1 << 4;
    public static final int A_DIG = 1 << 5;
    public static final int A_PILLAR = 1 << 6;
    public static final int A_TELEPORT = 1 << 7;
    public static final int A_LEAP = 1 << 8;
    public static final int A_WEBWALK = 1 << 9;
    public static final String[] ABILITY_NAMES = { "gills", "fireproof", "feather", "blastproof", "ranged", "dig", "pillar",
            "teleport", "leap", "webwalk" };

    public static final int MAX_STAGE = 6;
    private static final int HITS_PER_STAGE = 8;
    private static final int DW_STAGE = 20;
    private static final int DW_ABILITIES = 21;

    // memoria (so servidor)
    private int[] hits = new int[CATS];
    private String favWeapon = "";
    private int favCount = 0;
    private float chaseBoost = 0.0F;

    // estado temporario
    private int stuckTicks = 0;
    private int digCooldown = 0, placeCooldown = 0, shootCooldown = 0, leapCooldown = 0, teleCooldown = 0;
    private double lastX, lastY, lastZ, lastDist = -1.0D;

    public EntityAdaptiveStalker(World world) {
        super(world);
        setSize(0.65F, 1.95F);
        experienceValue = 60;
        getNavigator().setBreakDoors(true);
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, new EntityAIOpenDoor(this, false));
        tasks.addTask(2, new EntityAIAttackOnCollide(this, EntityPlayer.class, 1.2D, false));
        tasks.addTask(4, new EntityAIWander(this, 0.8D));
        tasks.addTask(5, new EntityAIWatchClosest(this, EntityPlayer.class, 32.0F));
        tasks.addTask(6, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
        // false = nao precisa ter linha de visao: ele sente voce
        targetTasks.addTask(2, new EntityAINearestAttackableTarget(this, EntityPlayer.class, 0, false));
    }

    // ------------------------------------------------------------------ setup

    @Override
    protected boolean isAIEnabled() {
        return true;
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataWatcher.addObject(DW_STAGE, Integer.valueOf(0));
        dataWatcher.addObject(DW_ABILITIES, Integer.valueOf(0));
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(StalkerConfig.baseHealth);
        getEntityAttribute(SharedMonsterAttributes.followRange).setBaseValue(StalkerConfig.huntRange);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(0.27D);
        getEntityAttribute(SharedMonsterAttributes.knockbackResistance).setBaseValue(0.5D);
        if (getEntityAttribute(SharedMonsterAttributes.attackDamage) == null) {
            getAttributeMap().registerAttribute(SharedMonsterAttributes.attackDamage);
        }
        getEntityAttribute(SharedMonsterAttributes.attackDamage).setBaseValue(StalkerConfig.baseDamage);
    }

    public int getStage() {
        return dataWatcher.getWatchableObjectInt(DW_STAGE);
    }

    public int getAbilities() {
        return dataWatcher.getWatchableObjectInt(DW_ABILITIES);
    }

    public boolean hasAbility(int flag) {
        return (getAbilities() & flag) != 0;
    }

    public int getHits(int cat) {
        return hits[cat];
    }

    private void applyStageAttributes() {
        int st = getStage();
        double speed = 0.27D + st * 0.012D + chaseBoost;
        if (getHealth() < getMaxHealth() * 0.25F) {
            speed *= 1.2D; // enraivecido com pouca vida
        }
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(StalkerConfig.baseHealth + st * 8.0D);
        getEntityAttribute(SharedMonsterAttributes.followRange).setBaseValue(Math.min(128.0D, StalkerConfig.huntRange + st * 8.0D));
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(Math.min(0.46D, speed));
        getEntityAttribute(SharedMonsterAttributes.attackDamage).setBaseValue(StalkerConfig.baseDamage + st * 1.5D);
        getEntityAttribute(SharedMonsterAttributes.knockbackResistance).setBaseValue(Math.min(1.0D, 0.5D + st * 0.08D));
    }

    // -------------------------------------------------------------- aprendizado

    private int classify(DamageSource s) {
        if (s.isExplosion()) return EXPLOSION;
        if (s.isFireDamage()) return FIRE;
        if (s == DamageSource.fall) return FALL;
        if (s == DamageSource.drown) return DROWN;
        if (s.isProjectile()) return PROJECTILE;
        if (s.isMagicDamage()) return MAGIC;
        if (s.getEntity() != null) return MELEE;
        return OTHER;
    }

    private boolean isImmuneTo(int cat, DamageSource src) {
        switch (cat) {
            case FALL: return hasAbility(A_FEATHER);
            case DROWN: return hasAbility(A_GILLS);
            case FIRE: return hasAbility(A_FIREPROOF);
            case EXPLOSION: return hasAbility(A_BLASTPROOF);
            case OTHER: return src == DamageSource.inWall && hasAbility(A_DIG);
            default: return false;
        }
    }

    private float getResistance(int cat, ItemStack weapon) {
        float r = hits[cat] * PER_HIT[cat];
        if (weapon != null && favWeapon.length() > 0 && favWeapon.equals(weapon.getUnlocalizedName())) {
            r += Math.min(0.25F, favCount * 0.01F);
        }
        return Math.min(r, (float) StalkerConfig.maxResistance);
    }

    @Override
    public boolean attackEntityFrom(DamageSource src, float amount) {
        if (worldObj.isRemote) return super.attackEntityFrom(src, amount);
        if (isEntityInvulnerable()) return false;
        if (src == DamageSource.outOfWorld) return super.attackEntityFrom(src, amount);

        int cat = classify(src);
        Entity attacker = src.getEntity();
        ItemStack weapon = null;
        if (attacker instanceof EntityLivingBase) {
            weapon = ((EntityLivingBase) attacker).getHeldItem();
        }
        boolean hunter = attacker instanceof EntityPlayer && weapon != null && weapon.getItem() instanceof ItemHunterBlade;

        if (src == DamageSource.inWall && !hasAbility(A_DIG)) {
            grant(A_DIG, true); // sufocou numa parede: aprende a cavar
        }
        if (isImmuneTo(cat, src)) {
            return false;
        }
        // desvio: depois de apanhar bastante no corpo a corpo, ele passa a esquivar
        if (cat == MELEE && !hunter && getStage() >= 3 && rand.nextFloat() < 0.12F) {
            worldObj.playSoundAtEntity(this, "mob.endermen.portal", 0.6F, 1.6F);
            return false;
        }

        float res = getResistance(cat, weapon);
        if (hunter) {
            res *= 0.35F;
            amount *= 1.25F;
        }
        float dmg = amount * (1.0F - res);
        if (getStage() >= 2) {
            dmg = Math.min(dmg, getMaxHealth() * 0.2F); // nenhuma arma mata em um golpe
        }
        boolean result = super.attackEntityFrom(src, dmg);
        if (result) {
            learn(cat, src, weapon, hunter);
        }
        return result;
    }

    private void learn(int cat, DamageSource src, ItemStack weapon, boolean hunter) {
        if (hunter && rand.nextBoolean()) {
            return; // a lamina do cacador ensina menos
        }
        hits[cat]++;

        if (!hunter && weapon != null && (cat == MELEE || cat == PROJECTILE)) {
            String key = weapon.getUnlocalizedName();
            if (key.equals(favWeapon)) {
                favCount = Math.min(50, favCount + 1);
            } else {
                favCount--;
                if (favCount <= 0) {
                    favWeapon = key;
                    favCount = 1;
                }
            }
        }

        switch (cat) {
            case FALL: if (hits[FALL] >= 2) grant(A_FEATHER, true); break;
            case DROWN: if (hits[DROWN] >= 2) grant(A_GILLS, true); break;
            case FIRE: if (hits[FIRE] >= 3) grant(A_FIREPROOF, true); break;
            case EXPLOSION: if (hits[EXPLOSION] >= 4) grant(A_BLASTPROOF, true); break;
            case PROJECTILE: grant(A_RANGED, true); break;
            case MELEE: if (hits[MELEE] >= 5) grant(A_LEAP, true); break;
            default: break;
        }

        // aprende com a posicao de quem bateu
        Entity attacker = src.getEntity();
        if (attacker != null) {
            if (getDistanceToEntity(attacker) > 7.0F) grant(A_RANGED, true);
            if (attacker.posY - posY >= 3.0D && StalkerConfig.canPlaceBlocks) grant(A_PILLAR, true);
            if (posY - attacker.posY >= 3.0D && StalkerConfig.canDig) grant(A_DIG, true);
        }

        if (hits[cat] > 0 && hits[cat] % 5 == 0) {
            IChatComponent c = new ChatComponentTranslation("msg.adaptivestalker.resist",
                    new ChatComponentTranslation("damage.adaptivestalker." + CAT_NAMES[cat]));
            c.getChatStyle().setColor(EnumChatFormatting.DARK_PURPLE);
            tell(c);
        }
        recomputeStage();
    }

    private void recomputeStage() {
        int total = 0;
        for (int h : hits) total += h;
        int ns = Math.min(MAX_STAGE, total / HITS_PER_STAGE);
        int old = getStage();
        if (ns != old) {
            dataWatcher.updateObject(DW_STAGE, Integer.valueOf(ns));
            applyStageAttributes();
            if (ns > old) onEvolve(ns);
        }
    }

    private void onEvolve(int st) {
        heal(getMaxHealth() * 0.25F);
        worldObj.playSoundAtEntity(this, "mob.endermen.scream", 1.0F, 0.5F);
        if (st >= 1) grant(A_WEBWALK, false);
        if (st >= 2) grant(A_LEAP, false);
        if (st >= 3 && StalkerConfig.canDig) grant(A_DIG, false);
        if (st >= 4 && StalkerConfig.canPlaceBlocks) grant(A_PILLAR, false);
        if (st >= 4 && StalkerConfig.canTeleport) grant(A_TELEPORT, false);
        if (st >= 5) grant(A_RANGED, false);
        IChatComponent c = new ChatComponentTranslation("msg.adaptivestalker.evolved", String.valueOf(st));
        c.getChatStyle().setColor(EnumChatFormatting.LIGHT_PURPLE);
        tell(c);
    }

    private void grant(int flag, boolean announce) {
        if (flag == A_TELEPORT && !StalkerConfig.canTeleport) return;
        int cur = getAbilities();
        if ((cur & flag) != 0) return;
        dataWatcher.updateObject(DW_ABILITIES, Integer.valueOf(cur | flag));
        if (flag == A_FIREPROOF) {
            isImmuneToFire = true;
            extinguish();
        }
        if (announce) {
            int idx = Integer.numberOfTrailingZeros(flag);
            IChatComponent c = new ChatComponentTranslation("msg.adaptivestalker.learned",
                    new ChatComponentTranslation("ability.adaptivestalker." + ABILITY_NAMES[idx]));
            c.getChatStyle().setColor(EnumChatFormatting.RED);
            tell(c);
            worldObj.playSoundAtEntity(this, "mob.endermen.stare", 1.0F, 0.6F);
        }
    }

    public void learnTeleport() {
        grant(A_TELEPORT, true);
    }

    public void resetAdaptation() {
        hits = new int[CATS];
        favWeapon = "";
        favCount = 0;
        chaseBoost = 0.0F;
        isImmuneToFire = false;
        dataWatcher.updateObject(DW_STAGE, Integer.valueOf(0));
        dataWatcher.updateObject(DW_ABILITIES, Integer.valueOf(0));
        applyStageAttributes();
    }

    @SuppressWarnings("rawtypes")
    private void tell(IChatComponent msg) {
        if (!StalkerConfig.showMessages) return;
        for (Object o : worldObj.playerEntities) {
            EntityPlayer p = (EntityPlayer) o;
            if (getDistanceSqToEntity(p) < 48.0D * 48.0D) {
                p.addChatMessage(msg);
            }
        }
    }

    // imunidades extras

    @Override
    public boolean isPotionApplicable(PotionEffect effect) {
        if (hits[MAGIC] >= 4) return false; // aprendeu a ignorar pocoes
        return super.isPotionApplicable(effect);
    }

    @Override
    public boolean canBreatheUnderwater() {
        return hasAbility(A_GILLS);
    }

    // --------------------------------------------------------------- comportamento

    @Override
    public void onLivingUpdate() {
        if (worldObj.isRemote) {
            clientFx();
            super.onLivingUpdate();
            return;
        }
        if (getStage() >= 1) {
            isInWeb = false; // teias nao o prendem
        }
        super.onLivingUpdate();
        serverBrain();
    }

    private void serverBrain() {
        if (leapCooldown > 0) leapCooldown--;
        if (shootCooldown > 0) shootCooldown--;
        if (teleCooldown > 0) teleCooldown--;
        if (placeCooldown > 0) placeCooldown--;
        if (digCooldown > 0) digCooldown--;

        int stage = getStage();
        EntityLivingBase target = getAttackTarget();
        if (target != null && (target.isDead || target.getHealth() <= 0.0F)) {
            setAttackTarget(null);
            target = null;
        }
        if (target == null && ticksExisted % 20 == 0) {
            EntityPlayer p = worldObj.getClosestVulnerablePlayerToEntity(this, StalkerConfig.huntRange * 1.5D);
            if (p != null) {
                setAttackTarget(p);
                target = p;
            }
        }

        if (ticksExisted % 40 == 0 && stage >= 2 && getHealth() < getMaxHealth() && hurtTime == 0) {
            heal(1.0F + stage / 3);
        }
        if (posY < -8.0D && target != null) {
            teleportNear(target);
        }
        if (target == null) {
            stuckTicks = 0;
            return;
        }

        double dx = target.posX - posX;
        double dz = target.posZ - posZ;
        double dy = target.posY - posY;
        double hdist = Math.sqrt(dx * dx + dz * dz);
        double dist = Math.sqrt(hdist * hdist + dy * dy);

        // detecta quando esta preso / sem progresso
        if (ticksExisted % 10 == 0) {
            double mx = posX - lastX, my = posY - lastY, mz = posZ - lastZ;
            double moved = Math.sqrt(mx * mx + my * my + mz * mz);
            if (dist > 2.5D && moved < 0.5D) {
                stuckTicks += 10;
            } else {
                stuckTicks = Math.max(0, stuckTicks - 10);
            }
            lastX = posX;
            lastY = posY;
            lastZ = posZ;
            if (stuckTicks >= 60) {
                if (StalkerConfig.canDig) grant(A_DIG, true);
                if (dy >= 2.5D && StalkerConfig.canPlaceBlocks) grant(A_PILLAR, true);
            }
            if (stuckTicks >= 200) grant(A_TELEPORT, true);
        }

        // aprende a correr mais que quem foge
        if (ticksExisted % 20 == 0) {
            if (lastDist > 0.0D && dist >= lastDist - 0.5D && dist > 5.0D && dist < 48.0D) {
                chaseBoost = Math.min(0.12F, chaseBoost + 0.004F);
            } else if (dist < 3.0D) {
                chaseBoost = Math.max(0.0F, chaseBoost - 0.002F);
            }
            lastDist = dist;
            applyStageAttributes();
        }

        // cavar
        if (StalkerConfig.canDig && hasAbility(A_DIG) && (stuckTicks >= 20 || (isCollidedHorizontally && dist > 2.0D))) {
            tryDig(dx, dy, dz);
        }
        // pilar para subir
        if (StalkerConfig.canPlaceBlocks && hasAbility(A_PILLAR) && dy >= 2.5D && (stuckTicks >= 20 || hdist < 3.0D)) {
            tryPillar();
        }
        // salto
        if (hasAbility(A_LEAP) && leapCooldown <= 0 && onGround && !isInWater() && hdist > 0.1D) {
            if (dist >= 3.5D && dist <= 10.0D && Math.abs(dy) < 3.0D && canEntityBeSeen(target)) {
                motionX = dx / hdist * 0.9D;
                motionZ = dz / hdist * 0.9D;
                motionY = 0.42D;
                isAirBorne = true;
                leapCooldown = 50 + rand.nextInt(30);
                worldObj.playSoundAtEntity(this, "mob.endermen.hit", 0.8F, 0.5F);
            }
        }
        // ataque a distancia
        if (hasAbility(A_RANGED) && shootCooldown <= 0 && dist >= 6.0D && dist <= 28.0D && canEntityBeSeen(target)) {
            shootAt(target);
            shootCooldown = Math.max(20, 60 - stage * 6);
        }
        // teleporte
        if (StalkerConfig.canTeleport && hasAbility(A_TELEPORT) && teleCooldown <= 0 && (dist > 24.0D || stuckTicks >= 80)) {
            if (teleportNear(target)) {
                teleCooldown = 160;
                stuckTicks = 0;
            }
        }
    }

    private void tryDig(double dx, double dy, double dz) {
        if (digCooldown > 0) return;
        int sx = 0, sz = 0;
        if (Math.abs(dx) >= Math.abs(dz)) {
            sx = dx > 0 ? 1 : -1;
        } else {
            sz = dz > 0 ? 1 : -1;
        }
        int bx = MathHelper.floor_double(posX);
        int by = MathHelper.floor_double(boundingBox.minY + 0.01D);
        int bz = MathHelper.floor_double(posZ);
        boolean broke = false;
        if (Math.abs(dx) + Math.abs(dz) > 1.2D) {
            broke |= breakBlock(bx + sx, by, bz + sz);
            broke |= breakBlock(bx + sx, by + 1, bz + sz);
        }
        if (dy > 2.5D) broke |= breakBlock(bx, by + 2, bz);
        if (dy < -2.5D) broke |= breakBlock(bx, by - 1, bz);
        if (broke) digCooldown = Math.max(4, 14 - getStage() * 2);
    }

    private boolean breakBlock(int x, int y, int z) {
        if (y < 1) return false;
        Block b = worldObj.getBlock(x, y, z);
        Material m = b.getMaterial();
        if (m == Material.air || m.isLiquid()) return false;
        float h = b.getBlockHardness(worldObj, x, y, z);
        if (h < 0.0F || h > 4.0F + getStage() * 9.0F) return false; // bedrock nunca; obsidiana so nos niveis altos
        if (worldObj.getTileEntity(x, y, z) != null) return false; // nao destroi baus, fornalhas etc.
        if (!worldObj.getGameRules().getGameRuleBooleanValue("mobGriefing")) return false;
        worldObj.func_147480_a(x, y, z, StalkerConfig.dropBrokenBlocks);
        return true;
    }

    private void tryPillar() {
        if (placeCooldown > 0) return;
        if (!worldObj.getGameRules().getGameRuleBooleanValue("mobGriefing")) return;
        if (onGround) {
            motionY = 0.42D;
            return;
        }
        int x = MathHelper.floor_double(posX);
        int y = MathHelper.floor_double(boundingBox.minY) - 1;
        int z = MathHelper.floor_double(posZ);
        if (motionY < 0.15D && worldObj.isAirBlock(x, y, z)) {
            worldObj.setBlock(x, y, z, Blocks.cobblestone);
            worldObj.playSoundAtEntity(this, "dig.stone", 1.0F, 0.8F);
            placeCooldown = 6;
        }
    }

    private void shootAt(EntityLivingBase target) {
        EntityArrow arrow = new EntityArrow(worldObj, this, target, 1.6F, (float) (14 - worldObj.difficultySetting.getDifficultyId() * 4));
        arrow.setDamage(2.0D + getStage() * 0.6D + rand.nextGaussian() * 0.25D);
        if (hasAbility(A_FIREPROOF)) arrow.setFire(100);
        arrow.canBePickedUp = 0;
        worldObj.playSoundAtEntity(this, "random.bow", 1.0F, 1.0F / (rand.nextFloat() * 0.4F + 0.8F));
        worldObj.spawnEntityInWorld(arrow);
    }

    private int findStandableY(int x, int y, int z) {
        for (int yy = y + 3; yy >= y - 4; yy--) {
            if (yy < 1) break;
            if (worldObj.getBlock(x, yy - 1, z).getMaterial().blocksMovement()
                    && worldObj.isAirBlock(x, yy, z) && worldObj.isAirBlock(x, yy + 1, z)) {
                return yy;
            }
        }
        return -1;
    }

    private boolean teleportNear(EntityLivingBase t) {
        double ox = posX, oy = posY, oz = posZ;
        for (int i = 0; i < 24; i++) {
            double ang = rand.nextDouble() * Math.PI * 2.0D;
            double r = 2.5D + rand.nextDouble() * 2.0D;
            int ix = MathHelper.floor_double(t.posX + Math.cos(ang) * r);
            int iz = MathHelper.floor_double(t.posZ + Math.sin(ang) * r);
            int iy = findStandableY(ix, MathHelper.floor_double(t.posY), iz);
            if (iy < 0) continue;
            setPositionAndUpdate(ix + 0.5D, iy, iz + 0.5D);
            if (worldObj.getCollidingBoundingBoxes(this, boundingBox).isEmpty()) {
                worldObj.playSoundEffect(ox, oy, oz, "mob.endermen.portal", 1.0F, 0.6F);
                worldObj.playSoundEffect(posX, posY, posZ, "mob.endermen.portal", 1.0F, 0.6F);
                if (worldObj instanceof WorldServer) {
                    ((WorldServer) worldObj).func_147487_a("portal", ox, oy + 1.0D, oz, 40, 0.3D, 0.8D, 0.3D, 0.5D);
                    ((WorldServer) worldObj).func_147487_a("portal", posX, posY + 1.0D, posZ, 40, 0.3D, 0.8D, 0.3D, 0.5D);
                }
                return true;
            }
            setPositionAndUpdate(ox, oy, oz);
        }
        return false;
    }

    @Override
    public boolean attackEntityAsMob(Entity victim) {
        float dmg = (float) getEntityAttribute(SharedMonsterAttributes.attackDamage).getAttributeValue();
        if (victim instanceof EntityPlayer) {
            // adapta o dano a armadura do jogador
            dmg *= 1.0F + 0.035F * ((EntityPlayer) victim).getTotalArmorValue();
        }
        boolean hit = victim.attackEntityFrom(DamageSource.causeMobDamage(this), dmg);
        if (hit) {
            float yawRad = rotationYaw * (float) Math.PI / 180.0F;
            victim.addVelocity(-MathHelper.sin(yawRad) * 0.4D, 0.1D, MathHelper.cos(yawRad) * 0.4D);
            if (getStage() >= 3) heal(dmg * 0.15F); // rouba vida
            if (victim instanceof EntityLivingBase && chaseBoost > 0.03F) {
                // quem fica fugindo leva lentidao
                ((EntityLivingBase) victim).addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 40, 0));
            }
        }
        return hit;
    }

    // ----------------------------------------------------------------- cliente

    private void clientFx() {
        int st = getStage();
        if (rand.nextInt(3) == 0) {
            worldObj.spawnParticle("portal", posX + (rand.nextDouble() - 0.5D) * width,
                    posY + rand.nextDouble() * height - 0.25D, posZ + (rand.nextDouble() - 0.5D) * width,
                    (rand.nextDouble() - 0.5D) * 0.5D, -0.2D, (rand.nextDouble() - 0.5D) * 0.5D);
        }
        if (st >= 3 && rand.nextInt(4) == 0) {
            worldObj.spawnParticle("smoke", posX + (rand.nextDouble() - 0.5D) * width, posY + rand.nextDouble() * height,
                    posZ + (rand.nextDouble() - 0.5D) * width, 0.0D, 0.02D, 0.0D);
        }
        if (hasAbility(A_FIREPROOF) && rand.nextInt(4) == 0) {
            worldObj.spawnParticle("flame", posX + (rand.nextDouble() - 0.5D) * width, posY + rand.nextDouble() * height,
                    posZ + (rand.nextDouble() - 0.5D) * width, 0.0D, 0.02D, 0.0D);
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getBrightnessForRender(float partialTicks) {
        return 15728880; // brilha no escuro
    }

    // ------------------------------------------------------------ sons, drops, spawn

    @Override
    protected String getLivingSound() {
        return "mob.endermen.idle";
    }

    @Override
    protected String getHurtSound() {
        return "mob.endermen.hit";
    }

    @Override
    protected String getDeathSound() {
        return "mob.endermen.death";
    }

    @Override
    protected float getSoundPitch() {
        return 0.55F;
    }

    @Override
    protected void dropFewItems(boolean recentlyHit, int looting) {
        int st = getStage();
        dropItem(AdaptiveStalkerMod.adaptiveCore, 1 + st / 2 + rand.nextInt(1 + looting));
        dropItem(Items.ender_pearl, 1 + rand.nextInt(3));
        if (st >= 2) dropItem(Items.diamond, 1 + rand.nextInt(1 + st));
        if (st >= MAX_STAGE) dropItem(Items.nether_star, 1);
    }

    @Override
    protected boolean canDespawn() {
        return getStage() == 0; // depois que aprende alguma coisa, nao some mais
    }

    @Override
    @SuppressWarnings("rawtypes")
    public boolean getCanSpawnHere() {
        if (!super.getCanSpawnHere()) return false;
        List l = worldObj.getEntitiesWithinAABB(EntityAdaptiveStalker.class, boundingBox.expand(160.0D, 160.0D, 160.0D));
        return l.isEmpty(); // so um por regiao
    }

    // ----------------------------------------------------------------------- NBT

    @Override
    public void writeEntityToNBT(NBTTagCompound t) {
        super.writeEntityToNBT(t);
        t.setIntArray("StalkerHits", hits);
        t.setInteger("StalkerAbilities", getAbilities());
        t.setInteger("StalkerStage", getStage());
        t.setString("StalkerFav", favWeapon);
        t.setInteger("StalkerFavCount", favCount);
        t.setFloat("StalkerBoost", chaseBoost);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound t) {
        super.readEntityFromNBT(t);
        int[] saved = t.getIntArray("StalkerHits");
        if (saved.length == CATS) hits = saved;
        dataWatcher.updateObject(DW_ABILITIES, Integer.valueOf(t.getInteger("StalkerAbilities")));
        dataWatcher.updateObject(DW_STAGE, Integer.valueOf(t.getInteger("StalkerStage")));
        favWeapon = t.getString("StalkerFav");
        favCount = t.getInteger("StalkerFavCount");
        chaseBoost = t.getFloat("StalkerBoost");
        if (hasAbility(A_FIREPROOF)) isImmuneToFire = true;
        applyStageAttributes();
    }
}
