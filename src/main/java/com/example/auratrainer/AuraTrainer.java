package com.example.auratrainer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;

import java.util.concurrent.ThreadLocalRandom;

public class AuraTrainer {
    private final Minecraft mc = Minecraft.getMinecraft();

    private volatile EntityLivingBase target;
    /** {yaw, pitch} для текущей попытки или null */
    private volatile float[] offset;
    private float attemptProgress;

    public EntityLivingBase getTarget() {
        return target;
    }

    public void toggle() {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }
        if (AuraConfig.enabled) {
            disable();
        } else if (mc.isSingleplayer()) {
            AuraConfig.enabled = true;
        } else {
            mc.thePlayer.addChatMessage(new ChatComponentText("Aura Trainer works only in singleplayer."));
        }
    }

    private void disable() {
        AuraConfig.enabled = false;
        reset();
    }

    private void reset() {
        target = null;
        offset = null;
        attemptProgress = 0.0F;
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        EntityPlayerSP player = mc.thePlayer;
        if (!AuraConfig.enabled || player == null || mc.theWorld == null || !mc.isSingleplayer()
                || player.isSpectator() || player.isDead || player.getHealth() <= 0.0F) {
            reset();
            return;
        }
        if (mc.currentScreen != null) {
            return;
        }

        EntityLivingBase closest = findTarget(player);
        if (closest != target) {
            reset();
            target = closest;
            attemptProgress = 1.0F;
        }
        if (closest == null) {
            return;
        }

        // Таймер попыток: CPS раз в секунду при 20 тиках
        attemptProgress += AuraConfig.CPS.get() / 20.0F;
        if (attemptProgress >= 1.0F) {
            attemptProgress -= 1.0F;
            applyRandomOffset();
        }
        aimAt(player, closest);
    }

    private EntityLivingBase findTarget(EntityPlayerSP player) {
        double range = AuraConfig.RANGE.get();
        double bestDistanceSq = range * range;
        EntityLivingBase best = null;
        for (Entity entity : mc.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase) || entity instanceof EntityPlayer) {
                continue;
            }
            EntityLivingBase living = (EntityLivingBase) entity;
            if (living.isDead || living.getHealth() <= 0.0F || FriendManager.contains(living.getName())) {
                continue;
            }
            double distanceSq = player.getDistanceSqToEntity(living);
            if (distanceSq <= bestDistanceSq) {
                bestDistanceSq = distanceSq;
                best = living;
            }
        }
        return best;
    }

    private void applyRandomOffset() {
        offset = null;
        float chance = AuraConfig.MISS_CHANCE.get();
        if (chance <= 0.0F) {
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (random.nextDouble() >= chance / 100.0D) {
            return;
        }
        float yaw = (float) (random.nextDouble() * 2.0D - 1.0D) * AuraConfig.YAW_OFFSET.get();
        float pitch = (float) (random.nextDouble() * 2.0D - 1.0D) * AuraConfig.PITCH_OFFSET.get();
        offset = new float[]{yaw, pitch};
    }

    private void aimAt(EntityPlayerSP player, EntityLivingBase entity) {
        Vec3 from = player.getPositionEyes(1.0F);
        Vec3 to = entity.getPositionEyes(1.0F);
        double dx = to.xCoord - from.xCoord;
        double dy = to.yCoord - from.yCoord;
        double dz = to.zCoord - from.zCoord;

        float targetYaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
        float targetPitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));

        float[] current = offset;
        if (current != null) {
            targetYaw += current[0];
            targetPitch += current[1];
        }
        targetPitch = MathHelper.clamp_float(targetPitch, -90.0F, 90.0F);

        float maxYaw = AuraConfig.MAX_YAW_STEP.get();
        float maxPitch = AuraConfig.MAX_PITCH_STEP.get();
        float deltaYaw = MathHelper.clamp_float(
                MathHelper.wrapAngleTo180_float(targetYaw - player.rotationYaw), -maxYaw, maxYaw);
        float deltaPitch = MathHelper.clamp_float(targetPitch - player.rotationPitch, -maxPitch, maxPitch);

        float smoothing = AuraConfig.SMOOTHING.get();
        player.rotationYaw += deltaYaw * smoothing;
        player.rotationPitch = MathHelper.clamp_float(
                player.rotationPitch + deltaPitch * smoothing, -90.0F, 90.0F);
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        // Только клиентский мир: сервер сам выгружает измерения во время игры
        if (event.world.isRemote) {
            disable();
        }
    }

    @SubscribeEvent
    public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        disable();
    }
}
