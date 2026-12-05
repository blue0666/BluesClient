package com.blue.bluesclient.feat.blockesp;

import fi.dy.masa.malilib.config.IConfigOptionListEntry;
import net.minecraft.client.resources.I18n;

public enum TileEntityEspMode implements IConfigOptionListEntry {
    OUTLINE("outline"),
    GLOW("glow");

    private final String id;

    TileEntityEspMode(String id) {
        this.id = id;
    }

    @Override
    public String getStringValue() {
        return id;
    }

    @Override
    public String getDisplayName() {
        return I18n.format("bluesclient.config.tileentityespmode." + id);
    }

    @Override
    public TileEntityEspMode cycle(boolean forward) {
        TileEntityEspMode[] modes = values();
        return modes[Math.floorMod(ordinal() + (forward ? 1 : -1), modes.length)];
    }

    @Override
    public TileEntityEspMode fromString(String value) {
        for (TileEntityEspMode mode : values()) {
            if (mode.id.equalsIgnoreCase(value)) return mode;
        }
        return OUTLINE;
    }
}
