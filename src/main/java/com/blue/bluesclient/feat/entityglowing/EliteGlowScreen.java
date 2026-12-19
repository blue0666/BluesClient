package com.blue.bluesclient.feat.entityglowing;

import com.blue.bluesclient.feat.gui.ColorListScreen;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;

public final class EliteGlowScreen extends ColorListScreen {
    public EliteGlowScreen(GuiScreen parent) {
        super(parent, EliteSettings.LIST);
    }

    @Override
    protected String name(String key) {
        String translationKey = "translation.infernalmobs:mod." + key;
        return I18n.hasKey(translationKey) ? I18n.format(translationKey) : key;
    }
}
