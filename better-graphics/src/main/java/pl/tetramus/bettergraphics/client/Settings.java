package pl.tetramus.bettergraphics.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import net.minecraftforge.fml.loading.FMLPaths;
import pl.tetramus.bettergraphics.core.Atmosphere;
import pl.tetramus.bettergraphics.core.EnchantStyle;

/** User settings, stored in config/bettergraphics.json. */
public final class Settings {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Settings instance;

    public boolean sleep = true, atmosphere = true, cinematic = true, contrails = true, enchants = true, blasts = true;
    public double sleepSeconds = 5, glideSeconds = 0.8;
    public boolean burst = true, hands = true, backpack = true, sounds = true;
    public EnchantStyle enchantStyle = EnchantStyle.CHERRY;
    /** Rim in item pixels, glow as opacity. */
    public double enchantWidth = 0.55, enchantGlow = 1;
    public boolean enchantSparks = true, enchantSlash = true;
    public double trailLength = 1, trailWidth = 1;
    public boolean trailElytra = true, trailArrows = true, trailXp = true, trailAllays = true;
    public double blastDebris = 1;
    public boolean blastShake = true;
    public boolean clouds = true, cloudSoft = true;
    public int cloudLayers = 3;
    /** In blocks: height of a cloud and distance between layers. */
    public double cloudThickness = 7, cloudSpacing = 28;
    public boolean coloredLight = true, rays = true;
    public double lightStrength = 1, rayStrength = 1;
    public Map<String, Atmosphere> biomes = defaults();

    public static Settings get() {
        if (instance == null) instance = load();
        return instance;
    }

    private static Path file() { return FMLPaths.CONFIGDIR.get().resolve("bettergraphics.json"); }

    private static Settings load() {
        try {
            if (Files.exists(file())) {
                Settings s = GSON.fromJson(Files.readString(file()), Settings.class);
                if (s != null) {
                    if (s.biomes == null) s.biomes = defaults();
                    s.sleepSeconds = clamp(s.sleepSeconds, 0.5, 30);
                    s.glideSeconds = clamp(s.glideSeconds, 0.1, 5);
                    s.enchantWidth = clamp(s.enchantWidth, 0.2, 1);
                    s.enchantGlow = clamp(s.enchantGlow, 0, 1.5);
                    s.trailLength = clamp(s.trailLength, 0.4, 2);
                    s.trailWidth = clamp(s.trailWidth, 0.4, 3);
                    s.blastDebris = clamp(s.blastDebris, 0, 2);
                    s.cloudLayers = (int) clamp(s.cloudLayers, 1, Clouds.MAX_LAYERS);
                    s.cloudThickness = clamp(s.cloudThickness, 4, 14);
                    s.cloudSpacing = clamp(s.cloudSpacing, 12, 64);
                    s.lightStrength = clamp(s.lightStrength, 0.2, 1.5);
                    s.rayStrength = clamp(s.rayStrength, 0.2, 2);
                    if (s.enchantStyle == null) s.enchantStyle = EnchantStyle.CHERRY;
                    return s;
                }
            }
        } catch (Exception e) {
            LogUtils.getLogger().warn("Better Graphics: could not read settings, using defaults", e);
        }
        return new Settings();
    }

    private static double clamp(double v, double min, double max) { return Math.max(min, Math.min(max, v)); }

    public void save() {
        try {
            Files.writeString(file(), GSON.toJson(this));
        } catch (Exception e) {
            LogUtils.getLogger().warn("Better Graphics: could not save settings", e);
        }
    }

    public static Map<String, Atmosphere> defaults() {
        Map<String, Atmosphere> m = new TreeMap<>();
        m.put("minecraft:cherry_grove", new Atmosphere(0xF3C6E8, 0x7FD8F0, 0xFFE3F4, 0.15, 1, 0.6, 0.8));
        m.put("minecraft:swamp", new Atmosphere(0x6E8F62, 0x7F9C86, 0xB9C7A8, 0.02, 0.55, 0.2, 0.8));
        m.put("minecraft:mangrove_swamp", new Atmosphere(0x7FA07A, 0x86B8A8, 0xD0DCC0, 0.05, 0.65, 0.3, 0.7));
        m.put("minecraft:desert", new Atmosphere(0xF0D9A8, 0x8CC4EA, 0xFFF3DA, 0.2, 1, 0.9, 0.7));
        m.put("minecraft:badlands", new Atmosphere(0xE8A878, 0x90BCE0, 0xFFE0C8, 0.15, 1, 0.9, 0.7));
        m.put("minecraft:jungle", new Atmosphere(0xA9D8B0, 0x6CC4E8, 0xF2FFF2, 0.1, 0.85, 0.5, 0.7));
        m.put("minecraft:dark_forest", new Atmosphere(0x7A8C8A, 0x7FA0C0, 0xC8CED6, 0.05, 0.7, 0.4, 0.7));
        m.put("minecraft:pale_garden", new Atmosphere(0xB8BCBC, 0xAEB6BC, 0xDADDDD, 0, 0.45, 0.1, 0.9));
        m.put("minecraft:snowy_plains", new Atmosphere(0xDCEBF8, 0x9CC8F0, 0xFFFFFF, 0.1, 0.85, 0.9, 0.7));
        return m;
    }
}
