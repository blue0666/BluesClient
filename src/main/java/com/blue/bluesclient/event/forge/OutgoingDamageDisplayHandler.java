package com.blue.bluesclient.event.forge;

import com.blue.bluesclient.config.BCConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

//原始输出：ForgeHooks.onLivingHurt 进入总线之前（Mixin HEAD）
//结算输出：ForgeHooks.onLivingDamage 整次总线之后（Mixin RETURN）
public abstract class OutgoingDamageDisplayHandler {

    private static int lastTargetId = -1;
    private static long tick0WorldTime = -1L;
    private static int lastTickLabel = 0;

    private static void resetCombo() {
        lastTargetId = -1;
        tick0WorldTime = -1L;
        lastTickLabel = 0;
    }

    private static boolean ensureDisplayEnabled() {
        if (!BCConfig.DamageDisplayAttack.getBooleanValue()) {
            resetCombo();
            return false;
        }
        return true;
    }

    @SideOnly(Side.CLIENT)
    private static boolean isLocalPlayer(EntityPlayer player) {
        Minecraft mc = Minecraft.getMinecraft();
        return mc.player != null && mc.player.getUniqueID().equals(player.getUniqueID());
    }

    public static EntityPlayer localAttacker(Entity actor, Entity target) {
        if (!(target instanceof EntityLivingBase) || target instanceof EntityPlayer) return null;
        if (target.world == null || target.world.isRemote || !(actor instanceof EntityPlayer)) return null;
        EntityPlayer player = (EntityPlayer) actor;
        return isLocalPlayer(player) ? player : null;
    }

    private static int worldTickLabel(EntityLivingBase target) {
        int id = target.getEntityId();
        long now = target.world.getTotalWorldTime();

        if (id != lastTargetId || tick0WorldTime < 0L) {
            lastTargetId = id;
            tick0WorldTime = now;
        }
        return (int) (now - tick0WorldTime);
    }

    public static void onRawOutgoing(EntityLivingBase target, DamageSource source, float amount) {
        if (!ensureDisplayEnabled()) return;
        if (source == null || amount <= 0.0F) return;
        EntityPlayer attacker = localAttacker(source.getTrueSource(), target);
        if (attacker == null) return;

        lastTickLabel = worldTickLabel(target);

        String msg = DamageDisplayText.outgoing("原始输出", lastTickLabel, amount, source.getDamageType(), target.getName());
        attacker.sendMessage(new TextComponentString(msg));
    }

    public static void onFinalOutgoing(EntityLivingBase target, DamageSource source, float finalAmount) {
        if (!ensureDisplayEnabled()) return;
        if (source == null) return;
        EntityPlayer attacker = localAttacker(source.getTrueSource(), target);
        if (attacker == null) return;
        if (target.getEntityId() != lastTargetId || tick0WorldTime < 0L) return;

        String msg = DamageDisplayText.outgoing("结算输出", lastTickLabel, finalAmount, source.getDamageType(), target.getName());
        attacker.sendMessage(new TextComponentString(msg));
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        EntityLivingBase e = event.getEntityLiving();
        if (e.getEntityId() == lastTargetId) {
            resetCombo();
            return;
        }
        if (e instanceof EntityPlayer && isLocalPlayer((EntityPlayer) e)) {
            resetCombo();
        }
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (isLocalPlayer(event.player)) {
            resetCombo();
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (isLocalPlayer(event.player)) {
            resetCombo();
        }
    }

}
