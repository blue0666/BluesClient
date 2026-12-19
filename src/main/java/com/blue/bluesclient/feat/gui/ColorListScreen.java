package com.blue.bluesclient.feat.gui;

import fi.dy.masa.malilib.config.options.ConfigBoolean;
import fi.dy.masa.malilib.gui.button.ButtonGeneric;
import fi.dy.masa.malilib.gui.GuiBase;
import fi.dy.masa.malilib.util.HorizontalAlignment;
import fi.dy.masa.malilib.MaLiLibIcons;
import fi.dy.masa.malilib.gui.button.ConfigButtonBoolean;
import fi.dy.masa.malilib.gui.widgets.WidgetSearchBar;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.text.TextFormatting;

import fi.dy.masa.malilib.render.RenderUtils;
import java.util.Collections;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public abstract class ColorListScreen extends GuiBase {
    private static final int ROW_HEIGHT = 22;
    private final List<String> visible = new ArrayList<>();
    private WidgetSearchBar searchBar;
    private String filter = "";
    private int scroll;
    private int top;
    private int rows;

    private final ColorListSettings settings;

    protected ColorListScreen(GuiScreen parent, ColorListSettings settings) {
        this.settings = settings;
        setTitle(settings.config().getPrettyName());
        setParent(parent);
    }

    protected abstract String name(String key);

    protected String nameTooltip(String key) {
        return "";
    }

    @Override protected void drawButtonHoverTexts(int x, int y, float delta) {
        super.drawButtonHoverTexts(x, y, delta);
        if (x < 12 || y < top) return;
        int row = (y - top) / ROW_HEIGHT;
        if (row >= rows || scroll + row >= visible.size()) return;
        String key = visible.get(scroll + row);
        if (x >= 12 + fontRenderer.getStringWidth(name(key))) return;
        String tooltip = nameTooltip(key);
        if (!tooltip.isEmpty()) RenderUtils.drawHoverText(x, y, Collections.singletonList(tooltip));
    }

    @Override public void initGui() {
        super.initGui();
        settings.refresh();
        filter = "";
        top = 58;
        rows = Math.max(1, (height - top - 18) / ROW_HEIGHT);
        searchBar = addWidget(new WidgetSearchBar(10, 32, Math.min(width - 20, 250), 18,
                0, MaLiLibIcons.SEARCH, HorizontalAlignment.LEFT));
        refresh();
    }

    private void syncFilter() {
        String next = searchBar.getFilter();
        if (!next.equals(filter)) { filter = next; scroll = 0; refresh(); }
    }

    @Override public boolean onMouseClicked(int x, int y, int button) {
        boolean handled = super.onMouseClicked(x, y, button);
        syncFilter();
        return handled;
    }

    @Override public boolean onKeyTyped(char c, int key) {
        boolean handled = super.onKeyTyped(c, key);
        syncFilter();
        return handled;
    }

    private void refresh() {
        String query = filter.toLowerCase(Locale.ROOT);
        visible.clear();
        int longest = 0;
        for (String key : settings.keys()) {
            String label = name(key);
            longest = Math.max(longest, fontRenderer.getStringWidth(label));
            if (label.toLowerCase(Locale.ROOT).contains(query) || key.toLowerCase(Locale.ROOT).contains(query)
                    || nameTooltip(key).toLowerCase(Locale.ROOT).contains(query)) visible.add(key);
        }
        scroll = Math.min(scroll, Math.max(0, visible.size() - rows));
        clearButtons();
        int booleanX = Math.min(12 + longest + 16, width - 165);
        int colorX = booleanX + 86;
        int colorWidth = Math.max(70, Math.min(120, width - colorX - 12));
        int count = Math.min(rows, visible.size() - scroll);
        for (int i = 0; i < count; i++) {
            String key = visible.get(scroll + i);
            ColorListSettings.Entry setting = settings.get(key);
            int y = top + i * ROW_HEIGHT;
            ConfigBoolean enabled = new ConfigBoolean(key, setting.active, "");
            addButton(new ConfigButtonBoolean(booleanX, y, 80, 20, enabled), (button, mouseButton) -> {
                settings.get(key).active = enabled.getBooleanValue();
                settings.save();
                refresh();
            });
            TextFormatting color = TextFormatting.fromColorIndex(setting.color);
            String colorLabel = color + color.name();
            addButton(new ButtonGeneric(colorX, y, colorWidth, 20, colorLabel), (button, mouseButton) -> {
                ColorListSettings.Entry current = settings.get(key);
                current.color = Math.floorMod(current.color + (mouseButton == 1 ? -1 : 1), 16);
                settings.save();
                refresh();
            });
        }
    }

    @Override public boolean onMouseScrolled(int x, int y, double amount) {
        if (visible.size() <= rows) return super.onMouseScrolled(x, y, amount);
        int next = Math.max(0, Math.min(visible.size() - rows, scroll - (int) Math.signum(amount)));
        if (next != scroll) { scroll = next; refresh(); return true; }
        return super.onMouseScrolled(x, y, amount);
    }

    @Override protected void drawContents(int x, int y, float delta) {
        super.drawContents(x, y, delta);
        int count = Math.min(rows, visible.size() - scroll);
        for (int i = 0; i < count; i++) {
            fontRenderer.drawStringWithShadow(name(visible.get(scroll + i)), 12, top + i * ROW_HEIGHT + 5, 0xFFFFFF);
        }
    }
}
