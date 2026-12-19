package com.blue.bluesclient.event.forge;

import net.minecraft.util.text.TextFormatting;

import java.util.Locale;

import static net.minecraft.util.text.TextFormatting.*;

/**标准输出格式*/
public final class DamageDisplayText {
    private DamageDisplayText() {}

    private static String tag(TextFormatting color, String name) {
        return color + "[" + name + "]" + RESET + DARK_GRAY;
    }

    private static String number(float value, boolean incoming) {
        TextFormatting color = incoming && value > 299F ? RED : GRAY;
        return color + String.format(Locale.ROOT, "%.2f", value) + DARK_GRAY;
    }

    static String outgoing(String label, int tick, float amount, String type, String target) {
        return tag(GREEN, label) + " tick" + GRAY + tick + DARK_GRAY
                + " | 数值:" + number(amount, false) + " | 类型:" + type
                + " | 目标:" + getTextWithoutFormattingCodes(target) + RESET;
    }

    static String raw(float amount, String type, String source) {
        return tag(RED, "原始伤害") + " 数值:" + number(amount, true)
                + " | 类型:" + type + " | 来源:" + getTextWithoutFormattingCodes(source) + RESET;
    }

    static String actual(float amount, String type, Float remaining, String parts, String source) {
        return tag(RED, "实际伤害") + " 数值:" + number(amount, true) + " | 类型:" + type
                + " | 未分摊:" + (remaining == null ? "-" : number(remaining, false))
                + " | 各部位:" + parts
                + (source == null ? "" : " | 来源:" + getTextWithoutFormattingCodes(source)) + RESET;
    }

    static String part(String name, float amount) {
        return name + ":" + GRAY + String.format(Locale.ROOT, "%.1f", amount) + DARK_GRAY;
    }

    public static String setHealth(float target, float original, float delta) {
        return tag(RED, "setHealth") + " 目标:" + number(target, false)
                + " | 原血:" + number(original, false) + " | 数值:" + number(delta, true) + RESET;
    }
}
