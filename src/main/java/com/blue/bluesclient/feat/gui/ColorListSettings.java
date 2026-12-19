package com.blue.bluesclient.feat.gui;

import com.blue.bluesclient.config.BCConfig;
import fi.dy.masa.malilib.config.options.ConfigStringList;
import net.minecraft.util.text.TextFormatting;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

public final class ColorListSettings {
    public static final class Entry {
        public boolean active;
        public int color;

        public Entry(boolean active, int color) {
            this.active = active;
            this.color = color;
        }

        public String encode(String key) {
            return key + "|" + active + "|" + TextFormatting.fromColorIndex(color).name();
        }
    }

    private final Supplier<ConfigStringList> config;
    private final Supplier<? extends Iterable<String>> keys;
    private final Function<String, Entry> defaults;
    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private List<String> snapshot;

    public ColorListSettings(Supplier<ConfigStringList> config, Supplier<? extends Iterable<String>> keys,
                             Function<String, Entry> defaults) {
        this.config = config;
        this.keys = keys;
        this.defaults = defaults;
    }

    ConfigStringList config() { return config.get(); }
    Iterable<String> keys() { return entries.keySet(); }
    public Entry get(String key) { return entries.get(key); }

    public void refresh() {
        List<String> lines = config().getStrings();
        if (lines.equals(snapshot)) return;
        entries.clear();
        for (String key : keys.get()) entries.put(key, defaults.apply(key));
        for (String line : lines) {
            String[] fields = line.split("\\|");
            if (fields.length != 3 || !entries.containsKey(fields[0])) continue;
            TextFormatting color = TextFormatting.getValueByName(fields[2]);
            if (color != null && color.isColor()) {
                entries.put(fields[0], new Entry(Boolean.parseBoolean(fields[1]), color.getColorIndex()));
            }
        }
        snapshot = new ArrayList<>(lines);
    }

    void save() {
        List<String> lines = new ArrayList<>();
        entries.forEach((key, value) -> lines.add(value.encode(key)));
        config().setStrings(lines);
        snapshot = lines;
        BCConfig.getInstance().save();
    }
}
