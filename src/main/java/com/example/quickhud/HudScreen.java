package com.example.quickhud;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;

import java.util.Locale;

public class HudScreen extends Screen {
    private static final String[] LABELS = {
            "Show coordinates", "Show facing direction", "Show FPS", "Show world time"};
    private static final String[] TIPS = {
            "Shows your block position", "Shows the direction you are facing",
            "Shows frames per second", "Shows the in-game time of day"};
    private static final boolean[] DEFAULTS = {true, true, true, false};

    private final ButtonWidget[] toggles = new ButtonWidget[LABELS.length];
    private final ButtonWidget[] resets = new ButtonWidget[LABELS.length];
    private TextFieldWidget search;
    private static final String[] TABS = {"General", "World Colors", "Hit Color"};
    private static int tab = 0;
    // 0 = saturation, 1-3 = R G B, 4 = spectrum, -1 = nothing
    private int dragging = -1;

    public HudScreen() {
        super(Text.literal("Quick HUD"));
    }

    @Override
    protected void init() {
        int tabWidth = Math.min(100, (width - 20) / TABS.length);
        for (int t = 0; t < TABS.length; t++) {
            final int target = t;
            ButtonWidget button = ButtonWidget.builder(Text.literal(TABS[t]), b -> {
                tab = target;
                clearAndInit();
            }).dimensions((width - tabWidth * TABS.length) / 2 + t * tabWidth, 6, tabWidth - 2, 20).build();
            button.active = t != tab;
            addDrawableChild(button);
        }
        if (tab == 1) {
            addDrawableChild(ButtonWidget.builder(Text.literal("Reset"), b -> {
                QuickHud.saturation = 100;
                QuickHud.save();
            }).dimensions(width / 2 - 40, 100, 80, 20).build());
        } else if (tab == 2) {
            addDrawableChild(ButtonWidget.builder(Text.literal("Reset"), b -> {
                setColor(100, 0, 0);
                QuickHud.save();
            }).dimensions(width / 2 - 40, height - 26, 80, 20).build());
        }
        if (tab != 0) return;
        String oldQuery = search == null ? "" : search.getText();
        int searchWidth = Math.min(300, width - 40);
        search = new TextFieldWidget(textRenderer, (width - searchWidth) / 2, 36, searchWidth, 18, Text.literal("Search"));
        search.setPlaceholder(Text.literal("Search...").formatted(Formatting.GRAY));
        search.setText(oldQuery);
        search.setChangedListener(query -> layoutRows());
        addDrawableChild(search);

        for (int i = 0; i < LABELS.length; i++) {
            final int index = i;
            toggles[i] = addDrawableChild(ButtonWidget.builder(Text.empty(), button -> set(index, !QuickHud.ENABLED[index]))
                    .dimensions(width - 154, 0, 90, 20).build());
            resets[i] = addDrawableChild(ButtonWidget.builder(Text.literal("Reset"), button -> set(index, DEFAULTS[index]))
                    .dimensions(width - 60, 0, 40, 20).build());
            refresh(i);
        }
        layoutRows();
    }

    private void set(int i, boolean value) {
        QuickHud.ENABLED[i] = value;
        QuickHud.save();
        refresh(i);
    }

    private void refresh(int i) {
        boolean on = QuickHud.ENABLED[i];
        toggles[i].setMessage(Text.literal(on ? "Yes" : "No").formatted(on ? Formatting.GREEN : Formatting.RED));
        resets[i].active = on != DEFAULTS[i];
    }

    private void layoutRows() {
        String query = search.getText().toLowerCase(Locale.ROOT);
        int y = 64;
        for (int i = 0; i < LABELS.length; i++) {
            boolean match = LABELS[i].toLowerCase(Locale.ROOT).contains(query);
            toggles[i].visible = match;
            resets[i].visible = match;
            if (match) {
                toggles[i].setY(y);
                resets[i].setY(y);
                y += 24;
            }
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.fill(0, 28, width, 29, 0xAA000000);

        if (tab == 1) {
            slider(context, 0, "Saturation", 64, QuickHud.saturation, 200);
            context.drawCenteredTextWithShadow(textRenderer, "0 = grey, 100 = normal, 200 = vivid",
                    width / 2, 84, 0xFFAAAAAA);
            return;
        }
        if (tab == 2) {
            slider(context, 1, "R", 40, QuickHud.red, 100);
            slider(context, 2, "G", 58, QuickHud.green, 100);
            slider(context, 3, "B", 76, QuickHud.blue, 100);
            for (int x = 0; x < barWidth(); x += 3) {
                for (int y = 0; y < spectrumHeight(); y += 3) {
                    context.fill(barX() + x, 98 + y, Math.min(barX() + x + 3, barX() + barWidth()),
                            Math.min(98 + y + 3, 98 + spectrumHeight()),
                            spectrum((float) x / barWidth(), (float) y / spectrumHeight()));
                }
            }
            return;
        }
        for (int i = 0; i < LABELS.length; i++) {
            if (!toggles[i].visible) continue;
            int y = toggles[i].getY() + 6;
            context.drawTextWithShadow(textRenderer, LABELS[i], 40, y, 0xFFCCCCCC);
            if (mouseX >= 40 && mouseX < 40 + textRenderer.getWidth(LABELS[i]) && mouseY >= y - 2 && mouseY < y + 11) {
                context.drawTooltip(textRenderer, Text.literal(TIPS[i]), mouseX, mouseY);
            }
        }
    }

    private int barX() {
        return width / 2 - barWidth() / 2;
    }

    private int barWidth() {
        return Math.min(240, width - 160);
    }

    private int spectrumHeight() {
        return Math.max(30, Math.min(90, height - 128));
    }

    private void slider(DrawContext context, int id, String label, int y, int value, int max) {
        int x = barX(), w = barWidth();
        context.drawTextWithShadow(textRenderer, label, x - textRenderer.getWidth(label) - 8, y + 3, 0xFFFFFFFF);
        for (int i = 0; i < w; i += 2) {
            context.fill(x + i, y + 3, x + Math.min(i + 2, w), y + 11, trackColor(id, (float) i / w));
        }
        int knob = x + value * (w - 1) / max;
        context.fill(knob - 3, y, knob + 3, y + 14, 0xFF333333);
        context.fill(knob - 2, y + 1, knob + 2, y + 13, 0xFFFFFFFF);
        context.fill(x + w + 8, y, x + w + 40, y + 14, 0xFF000000);
        context.drawCenteredTextWithShadow(textRenderer, String.valueOf(value), x + w + 24, y + 3, 0xFFFFFFFF);
    }

    private int trackColor(int id, float t) {
        if (id == 0) return 0xFF000000 | MathHelper.hsvToRgb(0.0f, t, 0.8f);
        int r = QuickHud.red * 255 / 100, g = QuickHud.green * 255 / 100, b = QuickHud.blue * 255 / 100;
        int v = (int) (t * 255);
        if (id == 1) r = v;
        if (id == 2) g = v;
        if (id == 3) b = v;
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    // Left to right is the hue; white at the top, black at the bottom
    private static int spectrum(float x, float y) {
        float saturation = Math.min(1.0f, y * 2);
        float value = Math.min(1.0f, (1 - y) * 2);
        return 0xFF000000 | MathHelper.hsvToRgb(MathHelper.clamp(x, 0.0f, 0.999f), saturation, value);
    }

    private void setColor(int r, int g, int b) {
        QuickHud.red = r;
        QuickHud.green = g;
        QuickHud.blue = b;
        QuickHud.hitColorChanged();
    }

    private void drag(double mouseX, double mouseY) {
        float t = MathHelper.clamp((float) (mouseX - barX()) / (barWidth() - 1), 0.0f, 1.0f);
        int percent = Math.round(t * 100);
        if (dragging == 0) QuickHud.saturation = Math.round(t * 20) * 10;
        if (dragging == 1) setColor(percent, QuickHud.green, QuickHud.blue);
        if (dragging == 2) setColor(QuickHud.red, percent, QuickHud.blue);
        if (dragging == 3) setColor(QuickHud.red, QuickHud.green, percent);
        if (dragging == 4) {
            int rgb = spectrum(t, MathHelper.clamp((float) (mouseY - 98) / spectrumHeight(), 0.0f, 1.0f));
            setColor((rgb >> 16 & 255) * 100 / 255, (rgb >> 8 & 255) * 100 / 255, (rgb & 255) * 100 / 255);
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double x = click.x(), y = click.y();
        if (click.button() == 0 && x >= barX() - 3 && x <= barX() + barWidth() + 3) {
            if (tab == 1 && y >= 64 && y < 78) dragging = 0;
            if (tab == 2) {
                for (int i = 0; i < 3; i++) {
                    if (y >= 40 + i * 18 && y < 54 + i * 18) dragging = i + 1;
                }
                if (y >= 98 && y < 98 + spectrumHeight()) dragging = 4;
            }
            if (dragging >= 0) {
                drag(x, y);
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (dragging >= 0) {
            drag(click.x(), click.y());
            return true;
        }
        return super.mouseDragged(click, offsetX, offsetY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (dragging >= 0) {
            dragging = -1;
            QuickHud.save();
        }
        return super.mouseReleased(click);
    }

    @Override
    public void removed() {
        QuickHud.save();
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (QuickHud.openKey.matchesKey(input)) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
