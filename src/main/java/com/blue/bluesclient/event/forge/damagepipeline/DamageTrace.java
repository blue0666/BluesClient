package com.blue.bluesclient.event.forge.damagepipeline;

import com.blue.bluesclient.config.BCConfig;
import com.blue.bluesclient.event.forge.OutgoingDamageDisplayHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.text.TextComponentString;

import java.lang.ref.WeakReference;

public final class DamageTrace implements AutoCloseable {
    private static final ThreadLocal<DamageTrace> CURRENT = new ThreadLocal<>();
    private static WeakReference<Entity> lastTarget = new WeakReference<>(null);
    private static long targetStartTick;

    private final DamageTrace parent;
    private EntityPlayer viewer;
    private final Entity target;
    private final long firstTick;
    private final DamageReport report;
    private DamageSource primarySource, sweepSource;
    private float primaryAmount, sweepAmount;
    private int armorPasses;
    private Object listener;

    private DamageTrace(DamageTrace parent, EntityPlayer viewer, Entity target) {
        this.parent = parent;
        this.viewer = viewer;
        this.target = target;
        long now = target.world.getTotalWorldTime();
        if (parent != null) {
            firstTick = parent.firstTick;
        } else {
            if (lastTarget.get() != target) {
                lastTarget = new WeakReference<>(target);
                targetStartTick = now;
            }
            firstTick = targetStartTick;
        }
        report = new DamageReport(now - firstTick, target.getName());
        CURRENT.set(this);
    }

    public static DamageTrace begin(Entity actor, Entity target) {
        if (!BCConfig.DamageDisplayPipeline.getBooleanValue() || target == null || target.world == null
                || target.world.isRemote) return null;
        DamageTrace parent = CURRENT.get();
        EntityPlayer viewer = OutgoingDamageDisplayHandler.localAttacker(actor, target);
        // Keep a separate scope for reflected/environmental hits inside a player attack.
        // Otherwise their armor and absorption probes would write into the parent report.
        if (viewer == null && parent == null) return null;
        return new DamageTrace(parent, viewer, target);
    }

    // Capture the caller's value before a mob override can change it on the way to super.
    public static void outgoing(DamageSource source, float amount, boolean sweep) {
        DamageTrace trace = CURRENT.get();
        if (trace == null) return;
        if (sweep) {
            trace.sweepSource = source;
            trace.sweepAmount = amount;
        } else {
            // RLCombat can replace the damage source after the melee trace has begun.
            trace.viewer = source == null ? null : OutgoingDamageDisplayHandler.localAttacker(source.getTrueSource(), trace.target);
            trace.primarySource = source;
            trace.primaryAmount = amount;
        }
    }

    public static DamageTrace hit(Entity target, DamageSource source, float amount) {
        DamageTrace parent = CURRENT.get();
        if (parent != null && parent.listener == null && parent.target == target && parent.primarySource == source) {
            parent.primarySource = null;
            parent.report.attack(parent.primaryAmount);
            return null; // The melee scope owns this hit and will flush it.
        }
        DamageTrace trace = begin(source.getTrueSource(), target);
        if (trace != null) {
            boolean sweep = parent != null && parent.sweepSource == source && parent.listener == null;
            trace.report.attack(sweep ? parent.sweepAmount : amount);
        }
        return trace;
    }

    public static boolean active() { return CURRENT.get() != null; }

    public static boolean targets(Entity entity) {
        DamageTrace trace = CURRENT.get();
        return trace != null && trace.target == entity;
    }

    public static DamageReport report() { return CURRENT.get().report; }

    public static Object swapListener(Object next) {
        DamageTrace trace = CURRENT.get();
        Object previous = trace.listener;
        trace.listener = next;
        return previous;
    }

    public static void line(String text) { report().line(text); }

    public static boolean showReduction(double before, double after) {
        return active() && DamageReport.changed(before, after);
    }

    public static int armorPasses() {
        DamageTrace trace = CURRENT.get();
        return trace == null ? 0 : trace.armorPasses;
    }

    public static void armorReduction(double before, double after) {
        DamageTrace trace = CURRENT.get();
        if (trace == null) return;
        // Count unchanged armor calls too, so the SME fallback cannot log the same pass twice.
        trace.armorPasses++;
        trace.report.damageResult((float) Math.max(0, after));
        if (showReduction(before, after)) line("护甲减伤：" + number(before) + "->" + number(after));
    }

    public static String number(double value) { return DamageReport.number(value); }

    public static String level(int level) {
        String key = "enchantment.level." + level;
        return net.minecraft.client.resources.I18n.hasKey(key)
                ? net.minecraft.client.resources.I18n.format(key) : Integer.toString(level);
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

    @Override
    public void close() {
        if (parent == null) CURRENT.remove();
        else CURRENT.set(parent);
        if (viewer == null) return;

        DamageTrace caller = parent;
        while (caller != null && caller.viewer == null) caller = caller.parent;
        if (caller != null) {
            caller.report.nested(caller.listener == null ? null : label(caller.listener), report);
            return;
        }
        for (String line : report.render()) viewer.sendMessage(new TextComponentString(line));
    }
}
