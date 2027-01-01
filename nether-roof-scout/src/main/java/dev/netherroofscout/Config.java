package dev.netherroofscout;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

public final class Config {
    /** Co zrobić, gdy autopilot zobaczy innego gracza. */
    public enum Reaction {LOGOUT, TURN_BACK}

    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.EnumValue<Reaction> REACTION = BUILDER
            .comment("Reakcja na gracza: LOGOUT = wyloguj, TURN_BACK = zawroc i idz w druga strone")
            .defineEnum("reaction", Reaction.LOGOUT);
    public static final ForgeConfigSpec.IntValue DETECTION_CHUNKS = BUILDER
            .comment("Z ilu chunkow reagowac na gracza")
            .defineInRange("detectionChunks", 3, 1, 32);
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> IGNORED_PLAYERS = BUILDER
            .comment("Nicki graczy, na ktorych autopilot nie reaguje (np. znajomi)")
            .defineListAllowEmpty("ignoredPlayers", List.of(), o -> o instanceof String);
    public static final ForgeConfigSpec.BooleanValue SPRINT = BUILDER
            .comment("Czy autopilot ma biec (szybciej, ale zuzywa glod)")
            .define("sprint", true);
    public static final ForgeConfigSpec.IntValue MIN_BLOCKS = BUILDER
            .comment("Ile postawionych blokow w chunku wystarczy, zeby zaznaczyc go na mapie")
            .defineInRange("minBlocks", 8, 1, 4096);
    public static final ForgeConfigSpec.BooleanValue CHAT_ALERTS = BUILDER
            .comment("Czy pisac na czacie (tylko do ciebie) o nowo znalezionych bazach")
            .define("chatAlerts", true);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private Config() {}

    public static boolean isIgnored(String name) {
        return IGNORED_PLAYERS.get().stream().anyMatch(name::equalsIgnoreCase);
    }
}
