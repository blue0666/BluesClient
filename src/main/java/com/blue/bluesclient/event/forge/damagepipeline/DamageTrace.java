package com.blue.bluesclient.event.forge.damagepipeline;

import com.blue.bluesclient.config.BCConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.text.TextComponentString;
import java.util.Locale;
import net.minecraft.util.text.TextFormatting;

public final class DamageTrace implements AutoCloseable {
    private static final ThreadLocal<DamageTrace> CURRENT = new ThreadLocal<>();
    private final DamageTrace parent;
    private final EntityPlayerMP viewer;
    private final String indent;
    private final long firstTick;
    private static java.lang.ref.WeakReference<Entity> lastTarget = new java.lang.ref.WeakReference<>(null);
    private static long targetStartTick;
    private float criticalBase;
    private float criticalBonus;
    private Float criticalMultiplier;
    private final Entity target;
    private boolean awaitingPrimary;
    private int step;
    private Object listener;

    public static String level(int level) {
        String key = "enchantment.level." + level;
        return net.minecraft.client.resources.I18n.hasKey(key)
                ? net.minecraft.client.resources.I18n.format(key) : Integer.toString(level);
    }

    public static Object swapListener(Object next) {
        DamageTrace trace = CURRENT.get();
        Object previous = trace.listener;
        trace.listener = next;
        return previous;
    }

    private DamageTrace(DamageTrace parent, EntityPlayerMP viewer, Entity target, String type) {
        this.parent = parent;
        this.viewer = viewer;
        this.target = target;
        awaitingPrimary = "melee".equals(type);
        indent = parent == null ? "" : parent.indent + "    ";
        if (parent != null) {
            firstTick = parent.firstTick;
        } else {
            if (lastTarget.get() != target) {
                lastTarget = new java.lang.ref.WeakReference<>(target);
                targetStartTick = target.world.getTotalWorldTime();
            }
            firstTick = targetStartTick;
        }
    }

    public static DamageTrace begin(Entity actor, Entity target, String type) {
        if (target.world.isRemote || !BCConfig.DamageDisplayPipeline.getBooleanValue()) return null;
        DamageTrace parent = CURRENT.get();
        EntityPlayerMP viewer = parent == null ? local(actor) : parent.viewer;
        if (viewer == null) viewer = local(target);
        if (viewer == null) return null;
        if (parent != null && parent.awaitingPrimary && parent.listener == null
                && parent.target == target && "player".equals(type)) {
            parent.awaitingPrimary = false;
            return null;
        }
        DamageTrace trace = new DamageTrace(parent, viewer, target, type);
        if (parent != null && parent.listener != null) line(label(parent.listener));
        CURRENT.set(trace);
        if (parent != null) trace.send("");
        trace.send((parent == null ? "" : parent.indent + "└─ ") + TextFormatting.GOLD + TextFormatting.BOLD + "<tick "
                + (target.world.getTotalWorldTime() - trace.firstTick) + "> 目标：" + target.getName()
                + TextFormatting.RESET);
        return trace;
    }

    private static EntityPlayerMP local(Entity entity) {
        return entity instanceof EntityPlayerMP && entity.getUniqueID().equals(
                Minecraft.getMinecraft().getSession().getProfile().getId()) ? (EntityPlayerMP) entity : null;
    }

    public static boolean active() { return CURRENT.get() != null; }

    public static void line(String text) {
        DamageTrace trace = CURRENT.get();
        if (trace != null) trace.send(trace.indent + (++trace.step) + ". " + text);
    }

    private void send(String text) { viewer.sendMessage(new TextComponentString(text)); }

    public static boolean showReduction(double before, double after) {
        return active() && Math.abs(after - before) >= 0.001D;
    }

    public static String number(double value) {
        String formatted = String.format(Locale.ROOT, "%.2f", value);
        if ("-0.00".equals(formatted)) return "0";
        return formatted.endsWith(".00") ? formatted.substring(0, formatted.length() - 3) : formatted;
    }

    public static void attackTotal(float base, float bonus) {
        DamageTrace trace = CURRENT.get();
        trace.criticalBase = base;
        trace.criticalBonus = bonus;
        trace.criticalMultiplier = null;
        summary("合计：" + number(bonus));
        summary("总计：" + number(base) + "+" + number(bonus) + "=" + number(base + bonus));
    }

    public static void usedCriticalMultiplier(float multiplier) {
        CURRENT.get().criticalMultiplier = multiplier;
    }

    public static void criticalResult(float combined) {
        DamageTrace trace = CURRENT.get();
        String formula = trace.criticalMultiplier == null ? "" :
                number(trace.criticalBase) + "*" + Float.toString(trace.criticalMultiplier)
                        + "+" + number(trace.criticalBonus) + "=";
        summary("合计：" + formula + number(combined));
    }

    public static void rejected() {
        DamageTrace trace = CURRENT.get();
        if (trace != null) trace.send(trace.indent + TextFormatting.RED + "LivingAttackEvent：false" + TextFormatting.RESET);
    }

    public static void section(String name) {
        summary("-" + name + "-");
    }

    public static void summary(String text) {
        DamageTrace trace = CURRENT.get();
        if (trace != null) trace.send(trace.indent + TextFormatting.GREEN + text + TextFormatting.RESET);
    }

    public static String label(Object listener) {
        String raw = listener.toString();
        int descriptor = raw.indexOf('(');
        if (!raw.startsWith("ASM: ") || descriptor < 0) return raw;
        String[] words = raw.substring(5, descriptor).trim().split(" +");
        if (words.length < 2) return raw;
        String owner = words[words.length - 2].split("@", 2)[0];
        return owner.substring(owner.lastIndexOf('.') + 1) + "." + words[words.length - 1];
    }

    public void close() {
        if (parent == null) CURRENT.remove();
        else CURRENT.set(parent);
    }
}
