package com.blue.bluesclient.event.forge.damagepipeline;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static net.minecraft.util.text.TextFormatting.*;

public final class DamageReport {
    private final String header;
    private final Section root = new Section(null, null);
    private Section current = root;
    private Section weapon, enchantments;
    private Section protection;
    private float base, bonus, multiplier = 1F;
    private boolean criticalStarted;
    private Section attack, damage;
    private float attackInput, damageInput, damageOutput;
    private Float iframeInput;

    DamageReport(long tick, String targetName) {
        header = GOLD.toString() + BOLD + "<tick " + tick + "> 目标：" + targetName + RESET;
    }

    static String number(double value) {
        String formatted = String.format(Locale.ROOT, "%.2f", value);
        if ("-0.00".equals(formatted)) return "0";
        return formatted.endsWith(".00") ? formatted.substring(0, formatted.length() - 3) : formatted;
    }

    static boolean changed(double before, double after) {
        return Math.abs(after - before) >= 0.001D;
    }

    private static String change(double before, double after) {
        return number(before) + "->" + number(after);
    }

    public void line(String text) {
        current.step(text);
    }

    public void rejected(String eventName) {
        current.rows.add((out, visible) -> {
            if (visible) out.lines.add(out.indent + RED + eventName + "：false" + RESET);
        });
    }

    void panel(double value) {
        base = (float) value;
        Section panel = current.child(BOLD + "-ATTACK_DAMAGE-");
        weapon = panel.child("可暴击合计：" + GOLD + number(value));
        enchantments = panel.child(null);
        enchantments.visible = false;
    }

    public void panelLine(String text) {
        if (weapon != null) weapon.step(text);
    }

    public void bonusLine(String text) {
        if (enchantments != null) enchantments.step(text);
    }

    public void attackTotal(float base, float bonus) {
        if (weapon == null) panel(base);
        this.base = base;
        this.bonus = bonus;
        weapon.title = "可暴击合计：" + GOLD + number(base);
        enchantments.title = "不可暴击合计：" + GOLD + number(bonus);
        enchantments.visible = bonus != 0F;
        weapon = enchantments = null;
    }

    public void critical(String eventName) {
        criticalStarted = true;
        multiplier = 1F;
        current = current.child("-" + eventName + "-");
    }

    public void multiplier(float value) {
        multiplier = value;
    }

    public void criticalResult(float combined) {
        if (!criticalStarted) return;
        String factor = number(multiplier);
        if (factor.contains(".") && factor.endsWith("0")) factor = factor.substring(0, factor.length() - 1);
        current.total = "合计：" + GRAY + number(base) + WHITE + "*" + GRAY + factor
                + WHITE + "+" + GRAY + number(bonus) + WHITE + "=" + GRAY + number(combined)
                + WHITE + " (*" + GRAY + factor + WHITE + ")";
        current = current.parent;
        criticalStarted = false;
    }

    public void vanillaCritical(float factor) {
        multiplier(factor);
        criticalResult(base * factor + bonus);
    }

    public void attack(float input) {
        attackInput = input;
        iframeInput = null;
        current = attack = current.child(BOLD + "-attackEntityFrom-");
    }

    public void iframe(float before) {
        iframeInput = before;
    }

    public void accepted(float before, float after) {
        if (attack == null) return;
        iframe(before);
        closeAttack(after);
        damageInput = damageOutput = after;
        current = damage = current.child(BOLD + "-damageEntity-");
    }

    public void finishAttack(boolean success) {
        if (attack != null) closeAttack(success ? attackInput : 0F);
    }

    private void closeAttack(float output) {
        if (iframeInput != null && changed(iframeInput, output)) {
            attack.step("无敌帧减免：" + change(iframeInput, output));
        }
        attack.finish(attackInput, output);
        current = attack.parent;
        attack = null;
    }

    public void event(String name) {
        current = current.child("-" + name + "-");
    }

    public void endEvent(float before, float after) {
        current.visible = changed(before, after);
        current = current.parent;
        damageResult(after);
    }

    public void damageResult(float value) {
        if (damage != null) damageOutput = value;
    }

    public void protectionLine(String text) {
        if (damage == null) return;
        if (protection == null) {
            protection = current.child(null);
            protection.visible = false;
        }
        protection.step(text);
    }

    public void protectionResult(float before, float after, float points) {
        if (protection != null) {
            protection.visible = changed(before, after);
            protection = null;
        }
        if (changed(before, after)) line("保护附魔 " + number(points) + "：" + change(before, after));
    }

    public void finishDamage() {
        if (damage == null) return;
        damage.finish(damageInput, damageOutput);
        current = damage.parent;
        damage = null;
        protection = null;
    }

    void nested(String caller, DamageReport child) {
        current.rows.add((out, visible) -> {
            List<String> nested = child.render(out.indent + "    ", out.indent + "└─ ");
            if (nested.isEmpty()) return;
            if (caller != null) out.step(caller);
            out.lines.add("");
            out.lines.addAll(nested);
        });
    }

    List<String> render() {
        return render("", "");
    }

    private List<String> render(String indent, String prefix) {
        Output out = new Output(indent);
        root.append(out, true);
        if (!out.lines.isEmpty()) out.lines.add(0, prefix + header);
        return out.lines;
    }

    private interface Row {
        void append(Output out, boolean visible);
    }

    private static final class Section implements Row {
        final Section parent;
        final List<Row> rows = new ArrayList<>();
        String title, total;
        boolean visible = true;

        Section(Section parent, String title) {
            this.parent = parent;
            this.title = title;
        }

        Section child(String title) {
            Section child = new Section(this, title);
            rows.add(child);
            return child;
        }

        void step(String text) {
            rows.add((out, show) -> {
                if (show) out.step(text);
            });
        }

        void finish(float before, float after) {
            visible = changed(before, after);
            if (visible) total = "合计：" + GOLD + number(before) + WHITE + "->" + GOLD + number(after);
        }

        @Override
        public void append(Output out, boolean show) {
            show &= visible;
            if (show && title != null) out.summary(title);
            for (Row row : rows) row.append(out, show);
            if (show && total != null) out.summary(total);
        }
    }

    private static final class Output {
        private static final Pattern VALUE = Pattern.compile("->|-?\\d+(?:\\.\\d+)?");
        final List<String> lines = new ArrayList<>();
        final String indent;
        int step;

        Output(String indent) {
            this.indent = indent;
        }

        void step(String text) {
            StringBuilder row = new StringBuilder(indent).append(DARK_GRAY).append(++step).append(". ");
            int split = text.lastIndexOf('：');
            if (split < 0) split = Math.max(text.lastIndexOf(':'), text.lastIndexOf('='));
            int pos = 0;
            if (split >= 0) {
                Matcher token = VALUE.matcher(text).region(split + 1, text.length());
                while (token.find()) {
                    if (pos > 0 && pos < token.start()) row.append(DARK_GRAY);
                    row.append(text, pos, token.start());
                    row.append("->".equals(token.group()) ? WHITE : GRAY).append(token.group());
                    pos = token.end();
                }
            }
            if (pos > 0 && pos < text.length()) row.append(DARK_GRAY);
            lines.add(row.append(text, pos, text.length()).append(RESET).toString());
        }

        void summary(String text) {
            lines.add(indent + WHITE + text + RESET);
        }
    }
}
