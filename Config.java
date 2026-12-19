package dev.nexus;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.nexus.module.Category;
import dev.nexus.module.Module;
import dev.nexus.module.ModuleManager;
import dev.nexus.setting.Setting;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;

/** Persistent JSON configuration stored at config/nexus.json. */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nexus.json");

    /** AUTO (touch GUI on PojavLauncher, desktop GUI otherwise), DESKTOP or TOUCH. */
    public static String guiMode = "AUTO";
    /** Desktop ClickGUI panel layout: category name -> {x, y, open(0/1)}. */
    public static final Map<String, int[]> panels = new HashMap<>();

    private static boolean dirty;
    private static boolean loading;
    private static long nextSave;

    private Config() {
    }

    public static void markDirty() {
        if (loading) return;
        if (!dirty) nextSave = System.currentTimeMillis() + 2500L;
        dirty = true;
    }

    public static void tick() {
        if (dirty && System.currentTimeMillis() >= nextSave) save();
    }

    public static void load() {
        if (!Files.exists(FILE)) return;
        loading = true;
        try (Reader r = Files.newBufferedReader(FILE)) {
            JsonElement parsed = JsonParser.parseReader(r);
            if (!parsed.isJsonObject()) return;
            JsonObject root = parsed.getAsJsonObject();
            if (root.has("guiMode") && root.get("guiMode").isJsonPrimitive()) {
                String g = root.get("guiMode").getAsString();
                if (g.equals("AUTO") || g.equals("DESKTOP") || g.equals("TOUCH")) guiMode = g;
            }
            if (root.has("panels") && root.get("panels").isJsonObject()) {
                for (Category c : Category.values()) {
                    JsonElement pe = root.getAsJsonObject("panels").get(c.name());
                    if (pe != null && pe.isJsonObject()) {
                        JsonObject po = pe.getAsJsonObject();
                        panels.put(c.name(), new int[]{
                                po.has("x") ? po.get("x").getAsInt() : 10,
                                po.has("y") ? po.get("y").getAsInt() : 24,
                                po.has("open") && po.get("open").getAsBoolean() ? 1 : 0});
                    }
                }
            }
            JsonObject mods = root.has("modules") && root.get("modules").isJsonObject() ? root.getAsJsonObject("modules") : new JsonObject();
            for (Module m : ModuleManager.all()) {
                JsonElement me = mods.get(m.name);
                if (me == null || !me.isJsonObject()) continue;
                JsonObject mo = me.getAsJsonObject();
                if (mo.has("enabled") && mo.get("enabled").isJsonPrimitive()) m.restoreEnabled(mo.get("enabled").getAsBoolean());
                if (mo.has("key") && mo.get("key").isJsonPrimitive()) m.setKey(mo.get("key").getAsInt());
                if (mo.has("expanded") && mo.get("expanded").isJsonPrimitive()) m.expanded = mo.get("expanded").getAsBoolean();
                JsonObject so = mo.has("settings") && mo.get("settings").isJsonObject() ? mo.getAsJsonObject("settings") : new JsonObject();
                for (Setting<?> s : m.settings()) {
                    if (so.has(s.name)) {
                        try {
                            s.fromJson(so.get(s.name));
                        } catch (Exception e) {
                            NexusClient.LOG.warn("Bad config value for {}.{}", m.name, s.name);
                        }
                    }
                }
            }
        } catch (Exception e) {
            NexusClient.LOG.error("Failed to read {}", FILE, e);
        } finally {
            loading = false;
        }
        dirty = false;
    }

    public static void save() {
        dirty = false;
        try {
            JsonObject root = new JsonObject();
            root.addProperty("guiMode", guiMode);
            JsonObject po = new JsonObject();
            for (Map.Entry<String, int[]> e : panels.entrySet()) {
                JsonObject p = new JsonObject();
                p.addProperty("x", e.getValue()[0]);
                p.addProperty("y", e.getValue()[1]);
                p.addProperty("open", e.getValue()[2] == 1);
                po.add(e.getKey(), p);
            }
            root.add("panels", po);
            JsonObject mods = new JsonObject();
            for (Module m : ModuleManager.all()) {
                JsonObject mo = new JsonObject();
                mo.addProperty("enabled", m.isEnabled());
                mo.addProperty("key", m.key());
                mo.addProperty("expanded", m.expanded);
                JsonObject so = new JsonObject();
                for (Setting<?> s : m.settings()) so.add(s.name, s.toJson());
                mo.add("settings", so);
                mods.add(m.name, mo);
            }
            root.add("modules", mods);
            Files.createDirectories(FILE.getParent());
            Path tmp = FILE.resolveSibling("nexus.json.tmp");
            Files.writeString(tmp, GSON.toJson(root));
            Files.move(tmp, FILE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            NexusClient.LOG.error("Failed to write {}", FILE, e);
        }
    }
}
