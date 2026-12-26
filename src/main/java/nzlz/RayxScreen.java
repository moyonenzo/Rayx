package nzlz;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleConsumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import static nzlz.RayxClient.*;

final class RayxScreen extends Screen {
    private static final int PANEL = 0xFB0C141F, ROW = 0xFF152333, HOVER = 0xFF233F52;
    private static final int CYAN = 0xFF54E5FA, WHITE = 0xFFF2F7FC, MUTED = 0xFFABC0D2;
    private static final int LINE = 0xFF2C4154, RED = 0xFFFF939E, INK = 0xFF071923;
    private static final int STRIDE = 29;
    private enum Page { SELECTION, ADD, DISPLAY }
    private Page page = Page.SELECTION;
    private record Row(String id, String name, String search, ItemStack icon, boolean missing) {}
    private final Map<String, Row> byId = new HashMap<>();
    private final List<Row> catalog = new ArrayList<>();
    private final List<AbstractWidget> rows = new ArrayList<>();
    private List<Row> results = List.of();
    private int x, y, w, h, top, visible, first;
    private String query = "", editing, draft;
    private EditBox field;
    private Button apply;

    RayxScreen() {
        super(Component.literal("Rayx"));
        for (Block block : BuiltInRegistries.BLOCK) {
            if (block.defaultBlockState().isAir()) continue;
            String id = BuiltInRegistries.BLOCK.getKey(block).toString();
            String name = block.getName().getString();
            ItemStack icon = block.asItem().getDefaultInstance();
            Row row = new Row(id, name, Preferences.fold(name + " " + id),
                icon.isEmpty() ? Items.BARRIER.getDefaultInstance() : icon, false);
            catalog.add(row);
            byId.put(id, row);
        }
        catalog.sort(Comparator.comparing(Row::search));
    }

    private Row entry(String id) {
        Row row = byId.get(id);
        return row != null ? row : new Row(id, tr("missing").getString(), id, Items.BARRIER.getDefaultInstance(), true);
    }

    @Override protected void init() {
        rows.clear();
        field = null;
        w = Math.min(484, width - 16);
        h = Math.min(372, height - 12);
        x = (width - w) / 2;
        y = (height - h) / 2;
        top = y + 81;
        visible = Math.max(1, (h - 112) / STRIDE);
        if (editing != null) {
            picker();
            return;
        }
        int tab = (w - 26) / 3;
        for (Page p : Page.values()) {
            int left = x + 10 + p.ordinal() * (tab + 3);
            var label = tr(switch (p) {
                case SELECTION -> "selection";
                case ADD -> "add";
                case DISPLAY -> "display";
            });
            button(left, y + 30, tab, 20, label, page == p, () -> go(p));
        }
        button(x + w - 80, y + h - 25, 70, 18, tr("done"), false, this::onClose);
        switch (page) {
            case SELECTION -> {
                if (config.blocks().isEmpty()) {
                    button(x + w/2 - 68, y + h/2 + 7, 136, 22, tr("add"), true, () -> go(Page.ADD));
                } else {
                    int half = (w - 24) / 2;
                    button(x + 10, y + 55, half, 20, tr("all_on"), false, () -> change(() -> config.all(true)));
                    button(x + 14 + half, y + 55, half, 20, tr("all_off"), false, () -> change(() -> config.all(false)));
                }
                list();
            }
            case ADD -> {
                field = addRenderableWidget(new EditBox(font, x + 11, y + 56, w - 22, 18, tr("search")));
                field.setMaxLength(128);
                field.setHint(tr("search"));
                field.setValue(query);
                field.setResponder(text -> {
                    query = text;
                    first = 0;
                    list();
                });
                list();
            }
            case DISPLAY -> display();
        }
    }

    @Override protected void setInitialFocus() {
        if (field != null) setInitialFocus(field);
        else super.setInitialFocus();
    }
    private void go(Page target) {
        first = 0;
        page = target;
        rebuildWidgets();
    }
    private void change(Runnable action) {
        action.run();
        refresh();
        save();
        if (page == Page.SELECTION && config.blocks().isEmpty()) rebuildWidgets();
        else list();
    }

    private void list() {
        String term = Preferences.fold(query.strip());
        results = page == Page.ADD
            ? catalog.stream().filter(r -> r.search.contains(term)).toList()
            : config.blocks().keySet().stream().map(this::entry).toList();
        show(first);
    }
    private void show(int start) {
        rows.forEach(this::removeWidget);
        rows.clear();
        first = Math.clamp(start, 0, Math.max(0, results.size() - visible));
        int right = x + w - 15;
        for (int i = first; i < Math.min(results.size(), first + visible); i++) {
            int line = top + (i - first) * STRIDE;
            Row row = results.get(i);
            String id = row.id;
            var selected = config.blocks().get(id);
            if (page == Page.ADD) {
                boolean added = selected != null;
                var cell = custom(x + 10, line, w - 25, 26, Component.literal(row.name),
                    () -> { if (!added) change(() -> config.add(id)); }, (g, high) -> {
                        background(g, x + 10, line, w - 25, 26, high, false);
                        details(g, row, line, right - 58);
                        String label = added ? tr("added").getString() : "+";
                        g.text(font, label, right - 8 - font.width(label), line + 9, added ? CYAN : WHITE, false);
                    });
                cell.setTooltip(Tooltip.create(Component.literal(id)));
                rows.add(cell);
            } else {
                var on = selected.enabled();
                rows.add(icon(right - 73, line + 3, 26, tr(on ? "disable" : "enable"), () -> {
                    change(() -> config.update(id, selected.enabled(!on)));
                }, (g, left) -> {
                    g.fill(left + 3, line + 8, left + 23, line + 18, on ? CYAN : 0xFF486076);
                    int knob = left + (on ? 14 : 4);
                    g.fill(knob, line + 9, knob + 8, line + 17, on ? INK : WHITE);
                }));
                rows.add(icon(right - 44, line + 3, 20, tr("color", Preferences.hex(selected.color())), () -> {
                    editing = id;
                    draft = Preferences.hex(selected.color());
                    rebuildWidgets();
                }, (g, left) -> g.fill(left + 4, line + 7, left + 16, line + 19, 0xFF000000 | selected.color())));
                rows.add(icon(right - 21, line + 3, 20, tr("remove"), () -> change(() -> config.remove(id)),
                    (g, left) -> g.centeredText(font, "×", left + 10, line + 9, RED)));
            }
        }
    }

    @Override public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (editing != null || page == Page.DISPLAY || dy == 0) return super.mouseScrolled(mx, my, dx, dy);
        show(first - (int)Math.copySign(Math.max(1, Math.round(Math.abs(dy))), dy));
        return true;
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if (editing == null && page != Page.DISPLAY) {
            if (event.key() == InputConstants.KEY_PAGEDOWN || event.key() == InputConstants.KEY_PAGEUP) {
                show(first + (event.key() == InputConstants.KEY_PAGEDOWN ? visible : -visible));
                return true;
            }
        }
        return super.keyPressed(event);
    }

    private void display() {
        int left = x + 22, size = w - 44;
        int spacing = Math.min(50, (h - 92) / 3);
        int start = y + 56 + Math.max(0, (h - 83 - spacing * 3) / 2);
        slider(left, start, size, (config.range() - 8) / 56d,
            () -> tr("range", config.range()), n -> config.range(8 + (int)Math.round(n * 56)));
        slider(left, start + spacing, size, (config.width() - 1) / 5,
            () -> tr("width", config.width()), n -> config.width(1 + Math.round(n * 10) / 2d));
        slider(left, start + 2 * spacing, size, config.glow() / 100d,
            () -> tr("glow", config.glow()), n -> config.glow((int)Math.round(n * 100)));
    }
    private void slider(int left, int line, int size, double initial, Supplier<Component> title, DoubleConsumer action) {
        addRenderableWidget(new AbstractSliderButton(left, line, size, 24, title.get(), initial) {
            @Override protected void applyValue() { action.accept(value); refresh(); }
            @Override protected void updateMessage() { setMessage(title.get()); }
            //? if >=26.4 {
            @Override public void extractWidgetRenderState(GuiGraphicsExtractor g) {
            //? } else {
            /*@Override public void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
            *///? }
                //? if >=26.4 {
                background(g, left, line, size, 24, isHighlighted(), false);
                //? } else {
                /*background(g, left, line, size, 24, isHoveredOrFocused(), false);
                *///? }
                int mark = left + 5 + (int)((size - 10) * value);
                g.fill(left + 4, line + 19, left + size - 4, line + 21, LINE);
                g.fill(left + 4, line + 19, mark, line + 21, CYAN);
                g.fill(mark - 2, line + 17, mark + 2, line + 23, WHITE);
                g.centeredText(font, getMessage(), left + size/2, line + 5, WHITE);
                handleCursor(g);
            }
        });
    }

    private void picker() {
        int left = width/2 - 112, line = height/2 - 87;
        field = addRenderableWidget(new EditBox(font, left + 12, line + 98, 102, 20, tr("hex")));
        field.setMaxLength(32);
        field.setValue(draft);
        field.setHint(Component.literal("#RRGGBB"));
        for (int i = 0; i < Preferences.PALETTE.length; i++) {
            int color = Preferences.PALETTE[i];
            int cx = left + 12 + i % 6 * 34, cy = line + 39 + i/6 * 25;
            String hex = Preferences.hex(color);
            Button swatch = custom(cx, cy, 30, 21, Component.literal(hex), () -> field.setValue(hex),
                (g, high) -> {
                    g.fill(cx + 2, cy + 2, cx + 28, cy + 19, 0xFF000000 | color);
                    if (high || draft.equalsIgnoreCase(hex)) g.outline(cx, cy, 30, 21, high ? CYAN : WHITE);
                });
            swatch.setTooltip(Tooltip.create(Component.literal(hex)));
        }
        button(left + 12, line + 143, 98, 20, tr("cancel"), false, this::closePicker);
        apply = button(left + 114, line + 143, 98, 20, tr("apply"), true, () ->
            Preferences.parse(draft).ifPresent(rgb -> {
                config.update(editing, config.blocks().get(editing).color(rgb));
                refresh();
                save();
                closePicker();
            }));
        field.setResponder(text -> {
            draft = text;
            apply.active = Preferences.parse(text).isPresent();
            field.setTextColor(apply.active ? WHITE : RED);
        });
        apply.active = Preferences.parse(draft).isPresent();
    }
    private void closePicker() {
        editing = null;
        rebuildWidgets();
    }
    @Override public void onClose() {
        if (editing != null) closePicker();
        else super.onClose();
    }
    @Override public void removed() { save(); }
    @Override public boolean isPauseScreen() { return false; }
    //? if >=26.4 {
    @Override public void extractBackground(GuiGraphicsExtractor g) {
    //? } else {
    /*@Override public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
    *///? }
        g.fill(0, 0, width, height, 0xA0020710);
    }
    //? if >=26.4 {
    @Override public void extractRenderState(GuiGraphicsExtractor g) {
        if (editing != null) drawPicker(g);
        else drawPanel(g, g.mouseX(), g.mouseY());
        super.extractRenderState(g);
    }
    //? } else {
    /*@Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        if (editing != null) drawPicker(g);
        else drawPanel(g, mouseX, mouseY);
        super.extractRenderState(g, mouseX, mouseY, delta);
    }
    *///? }

    private void drawPicker(GuiGraphicsExtractor g) {
        int left = width/2 - 112, line = height/2 - 87;
        g.fill(left, line, left + 224, line + 174, PANEL);
        g.outline(left, line, 224, 174, LINE);
        g.text(font, tr("pick"), left + 12, line + 9, CYAN, false);
        g.text(font, fit(entry(editing).name, 200), left + 12, line + 23, WHITE, false);
        g.fill(left + 121, line + 94, left + 212, line + 123, 0xFF040910);
        var parsed = Preferences.parse(draft);
        if (parsed.isPresent()) {
            int rgb = parsed.getAsInt();
            for (int i = 4; i > 0; i--) {
                int alpha = config.glow() * (5 - i) / 5;
                g.outline(left + 144 - i, line + 101 - i, 45 + 2*i, 15 + 2*i, alpha << 24 | rgb);
            }
            g.outline(left + 144, line + 101, 45, 15, 0xFF000000 | rgb);
            g.outline(left + 145, line + 102, 43, 13, 0xFF000000 | rgb);
        } else g.text(font, tr("invalid"), left + 12, line + 126, RED, false);
    }

    private void drawPanel(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.fill(x, y, x + w, y + h, PANEL);
        g.outline(x, y, w, h, LINE);
        g.fill(x + 10, y + 9, x + 13, y + 21, CYAN);
        g.pose().pushMatrix().translate(x + 18, y + 9).scale(1.45f);
        g.text(font, "Rayx", 0, 0, WHITE, false);
        g.pose().popMatrix();
        g.text(font, tr(enabled ? "enabled" : "disabled"), x + 63, y + 11, enabled ? CYAN : MUTED, false);
        String count = tr(INDEX.active() == 1 ? "one_active" : "count", INDEX.active(), config.blocks().size()).getString();
        g.text(font, count, x + w - 11 - font.width(count), y + 11, WHITE, false);
        if (page == Page.SELECTION && results.isEmpty()) {
            g.centeredText(font, tr("empty"), x + w/2, y + h/2 - 12, MUTED);
        } else if (page == Page.ADD && results.isEmpty()) {
            g.centeredText(font, tr("no_results"), x + w/2, y + h/2, MUTED);
        } else if (page != Page.DISPLAY) {
            if (page == Page.SELECTION) {
                for (int i = first; i < Math.min(first + visible, results.size()); i++) {
                    int line = top + STRIDE * (i - first);
                    boolean over = mouseX >= x + 10 && mouseX < x + w - 15 && mouseY >= line && mouseY < line + 26;
                    g.fill(x + 10, line, x + w - 15, line + 26, over ? HOVER : ROW);
                    Row row = results.get(i);
                    details(g, row, line, x + w - 94);
                    if (over && mouseX < x + w - 94) {
                        g.setTooltipForNextFrame(Component.literal(row.name + " • " + row.id), mouseX, mouseY);
                    }
                }
            }
            if (results.size() > visible) {
                int track = visible * STRIDE - 3;
                int thumb = Math.max(8, track * visible / results.size());
                int ty = top + (track - thumb) * first / (results.size() - visible);
                g.fill(x + w - 10, top, x + w - 8, top + track, LINE);
                g.fill(x + w - 10, ty, x + w - 8, ty + thumb, CYAN);
            }
        }
        g.fill(x + 10, y + h - 30, x + w - 10, y + h - 29, LINE);
        String keys = tr("keys", toggle.getTranslatedKeyMessage(), menu.getTranslatedKeyMessage()).getString();
        g.text(font, fit(keys, w - 98), x + 11, y + h - 20, MUTED, false);
    }

    private void details(GuiGraphicsExtractor g, Row row, int line, int right) {
        int left = x + 38;
        g.item(row.icon, x + 16, line + 5);
        g.text(font, fit(row.name, right - left), left, line + 3, row.missing ? RED : WHITE, false);
        g.text(font, fit(row.id, right - left), left, line + 15, MUTED, false);
    }
    private String fit(String text, int limit) {
        return font.width(text) <= limit ? text : font.plainSubstrByWidth(text, Math.max(0, limit - 8)) + "…";
    }

    private interface Painter { void draw(GuiGraphicsExtractor g, boolean high); }
    private interface Icon { void draw(GuiGraphicsExtractor g, int left); }
    private Button custom(int left, int line, int size, int height, Component label, Runnable action, Painter painter) {
        return addRenderableWidget(new Button(left, line, size, height, label, b -> action.run(), narration -> narration.get()) {
            //? if >=26.4 {
            @Override protected void extractContents(GuiGraphicsExtractor g) {
                painter.draw(g, isHighlighted());
            //? } else {
            /*@Override protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
                painter.draw(g, isHoveredOrFocused());
            *///? }
                if (isFocused()) g.outline(left, line, size, height, WHITE);
                if (!active) g.fill(left, line, left + size, line + height, 0x980C141F);
            }
            @Override public boolean shouldTakeFocusAfterInteraction() { return false; }
        });
    }
    private Button icon(int left, int line, int size, Component tooltip, Runnable action, Icon icon) {
        Button b = custom(left, line, size, 20, tooltip, action, (g, high) -> {
            background(g, left, line, size, 20, high, false);
            icon.draw(g, left);
        });
        b.setTooltip(Tooltip.create(tooltip));
        return b;
    }
    private Button button(int left, int line, int size, int height, Component label, boolean accent, Runnable action) {
        return custom(left, line, size, height, label, action, (g, high) -> {
            background(g, left, line, size, height, high, accent);
            String text = fit(label.getString(), size - 6);
            g.text(font, text, left + (size - font.width(text))/2, line + (height - 8)/2, accent ? INK : WHITE, false);
        });
    }
    private static void background(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean high, boolean accent) {
        int color = accent ? (high ? 0xFF96F3FF : CYAN) : (high ? HOVER : ROW);
        g.fill(x, y, x + w, y + h, color);
        if (high) g.outline(x, y, w, h, CYAN);
    }
}
