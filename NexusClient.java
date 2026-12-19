package dev.nexus;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.nexus.gui.ClickGuiScreen;
import dev.nexus.gui.TouchGuiScreen;
import dev.nexus.module.Module;
import dev.nexus.module.ModuleManager;
import dev.nexus.util.BlockEntityCache;
import dev.nexus.util.Hud;
import dev.nexus.util.PojavDetect;
import dev.nexus.util.Render3D;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class NexusClient implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("nexus");
    public static KeyBinding openKey;
    private static boolean openRequested;

    public static void requestGui() {
        openRequested = true;
    }

    /** Chooses the touch GUI on PojavLauncher (or when forced), the desktop ClickGUI otherwise. */
    public static Screen createGui() {
        boolean touch;
        switch (Config.guiMode) {
            case "TOUCH":
                touch = true;
                break;
            case "DESKTOP":
                touch = false;
                break;
            default:
                touch = PojavDetect.isPojav();
        }
        return touch ? new TouchGuiScreen() : new ClickGuiScreen();
    }

    @Override
    public void onInitializeClient() {
        ModuleManager.init();
        Config.load();

        openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.nexus.gui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.nexus"));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (openKey.wasPressed()) {
                if (mc.currentScreen == null) requestGui();
            }
            if (openRequested && mc.currentScreen == null) {
                openRequested = false;
                mc.setScreen(createGui());
            }
            if (mc.world != null && mc.player != null) {
                BlockEntityCache.tick(ModuleManager.needsBlockEntities());
                ModuleManager.tick();
            }
            ModuleManager.pollKeybinds(mc);
            Config.tick();
        });

        WorldRenderEvents.LAST.register(ctx -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.world == null || mc.player == null || ctx.matrixStack() == null) return;
            Render3D.begin(ctx);
            try {
                ModuleManager.render3D();
            } finally {
                Render3D.end();
            }
        });

        HudRenderCallback.EVENT.register((drawContext, tickCounter) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.world == null || mc.player == null || mc.options.hudHidden) return;
            Hud.begin();
            ModuleManager.renderHud(drawContext);
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ModuleManager.disconnect();
            BlockEntityCache.clear();
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            ModuleManager.shutdown();
            Config.save();
        });

        // A "Nexus" button on the pause menu: the easiest way to reach the GUI on touch devices.
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof GameMenuScreen) {
                Screens.getButtons(screen).add(ButtonWidget.builder(Text.literal("Nexus"),
                        b -> client.setScreen(createGui())).dimensions(6, 6, 70, 20).build());
            }
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("nexus")
                        .executes(c -> {
                            requestGui();
                            return 1;
                        })
                        .then(ClientCommandManager.literal("touch").executes(c -> {
                            Config.guiMode = "TOUCH";
                            Config.markDirty();
                            requestGui();
                            return 1;
                        }))
                        .then(ClientCommandManager.literal("desktop").executes(c -> {
                            Config.guiMode = "DESKTOP";
                            Config.markDirty();
                            requestGui();
                            return 1;
                        }))
                        .then(ClientCommandManager.literal("auto").executes(c -> {
                            Config.guiMode = "AUTO";
                            Config.markDirty();
                            c.getSource().sendFeedback(Text.literal("[Nexus] GUI mode: auto"));
                            return 1;
                        }))
                        .then(ClientCommandManager.literal("list").executes(c -> {
                            StringBuilder sb = new StringBuilder("[Nexus] ");
                            for (Module m : ModuleManager.all()) {
                                sb.append(m.isEnabled() ? "\u00A7a" : "\u00A77").append(m.name).append("\u00A7r, ");
                            }
                            c.getSource().sendFeedback(Text.literal(sb.toString()));
                            return 1;
                        }))
                        .then(ClientCommandManager.literal("toggle")
                                .then(ClientCommandManager.argument("module", StringArgumentType.greedyString())
                                        .executes(c -> {
                                            String name = StringArgumentType.getString(c, "module");
                                            Module m = ModuleManager.find(name);
                                            if (m == null) {
                                                c.getSource().sendFeedback(Text.literal("[Nexus] Unknown module: " + name));
                                                return 0;
                                            }
                                            m.toggle();
                                            c.getSource().sendFeedback(Text.literal("[Nexus] " + m.name + ": " + (m.isEnabled() ? "ON" : "OFF")));
                                            return 1;
                                        })))));

        LOG.info("Nexus Client loaded with {} modules (Pojav detected: {})", ModuleManager.all().size(), PojavDetect.isPojav());
    }
}
