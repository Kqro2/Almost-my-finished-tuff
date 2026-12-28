package com.example.quickhud;

import com.example.quickhud.mixin.GameRendererAccessor;
import com.example.quickhud.mixin.OverlayTextureAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

public class QuickHud implements ClientModInitializer {
    public static final String[] NAMES = {"Coordinates", "Direction", "FPS", "World time"};
    public static final boolean[] ENABLED = {true, true, true, false};
    public static KeyBinding openKey;
    public static int saturation = 100;
    public static int red = 100, green = 0, blue = 0;
    private static boolean tintDirty = true;
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("quickhud.properties");

    @Override
    public void onInitializeClient() {
        load();
        openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Open Quick HUD", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_ALT,
                KeyBinding.Category.create(Identifier.of("quickhud", "main"))));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            applyColors(client);
            while (openKey.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new HudScreen());
            }
        });
        HudElementRegistry.addLast(Identifier.of("quickhud", "hud"), (context, tickCounter) -> render(context));
    }

    public static void hitColorChanged() {
        tintDirty = true;
    }

    public static void applyColors(MinecraftClient client) {
        if (tintDirty && client.gameRenderer != null) {
            var overlay = ((GameRendererAccessor) client.gameRenderer).quickhud$getOverlay();
            var texture = ((OverlayTextureAccessor) overlay).quickhud$getTexture();
            int argb = 0xB2000000 | (red * 255 / 100) << 16 | (green * 255 / 100) << 8 | (blue * 255 / 100);
            for (int y = 0; y < 8; y++) {
                for (int x = 0; x < 16; x++) texture.getImage().setColorArgb(x, y, argb);
            }
            texture.upload();
            tintDirty = false;
        }
        if (client.world == null) return;
        Identifier current = client.gameRenderer.getPostProcessorId();
        if (saturation != 100) {
            Identifier wanted = Identifier.of("quickhud", "sat_" + saturation);
            if (!wanted.equals(current)) ((GameRendererAccessor) client.gameRenderer).quickhud$setPostProcessor(wanted);
        } else if (current != null && current.getNamespace().equals("quickhud")) {
            client.gameRenderer.clearPostProcessor();
        }
    }

    private static void render(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null || client.options.hudHidden
                || client.getDebugHud().shouldShowDebugHud()) return;

        List<String> lines = new ArrayList<>();
        if (ENABLED[0]) lines.add("XYZ: " + client.player.getBlockX() + " " + client.player.getBlockY() + " " + client.player.getBlockZ());
        if (ENABLED[1]) lines.add("Facing: " + client.player.getHorizontalFacing().asString());
        if (ENABLED[2]) lines.add("FPS: " + client.getCurrentFps());
        if (ENABLED[3]) {
            long t = (client.world.getTimeOfDay() + 6000) % 24000;
            lines.add(String.format("Time: %02d:%02d", t / 1000, (t % 1000) * 60 / 1000));
        }
        int y = 5;
        for (String line : lines) {
            context.drawTextWithShadow(client.textRenderer, line, 5, y, 0xFFFFFFFF);
            y += 11;
        }
    }

    private static void load() {
        if (!Files.exists(FILE)) return;
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(FILE)) {
            p.load(r);
            for (int i = 0; i < NAMES.length; i++) {
                ENABLED[i] = Boolean.parseBoolean(p.getProperty(NAMES[i], String.valueOf(ENABLED[i])));
            }
            saturation = number(p, "saturation", saturation, 200) / 10 * 10;
            red = number(p, "red", red, 100);
            green = number(p, "green", green, 100);
            blue = number(p, "blue", blue, 100);
        } catch (IOException e) {
            System.err.println("Quick HUD could not load settings: " + e);
        }
    }

    private static int number(Properties p, String key, int fallback, int max) {
        try {
            return Math.max(0, Math.min(max, Integer.parseInt(p.getProperty(key, String.valueOf(fallback)))));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static void save() {
        Properties p = new Properties();
        for (int i = 0; i < NAMES.length; i++) p.setProperty(NAMES[i], String.valueOf(ENABLED[i]));
        p.setProperty("saturation", String.valueOf(saturation));
        p.setProperty("red", String.valueOf(red));
        p.setProperty("green", String.valueOf(green));
        p.setProperty("blue", String.valueOf(blue));
        try (Writer w = Files.newBufferedWriter(FILE)) {
            p.store(w, "Quick HUD");
        } catch (IOException e) {
            System.err.println("Quick HUD could not save settings: " + e);
        }
    }
}
