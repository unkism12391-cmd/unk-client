package com.unkclient.music;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.unkclient.UnkClient;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Music choices, saved in config/unkclient/music.json. */
public final class MusicSettings {
    public enum LyricsMode {
        OFF("Off"),
        BOX("Box"),
        SKY("Sky"),
        FOLLOW("Follow");

        public final String label;

        LyricsMode(String label) {
            this.label = label;
        }

        public LyricsMode next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("unkclient/music.json");

    private static Data data = new Data();

    /** Fonts that come with Minecraft. */
    public enum LyricsFont {
        MINECRAFT("Minecraft", null),
        SMOOTH("Smooth", "uniform"),
        ENCHANTING("Enchanting", "alt"),
        ILLAGER("Illager", "illageralt");

        public final String label;
        final String id;

        LyricsFont(String label, String id) {
            this.label = label;
            this.id = id;
        }

        public LyricsFont next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    private static final class Data {
        LyricsMode lyrics = LyricsMode.BOX;
        boolean nowPlaying = true;
        LyricsFont font = LyricsFont.MINECRAFT;
        String color = "#FFFFFF";
    }

    public static LyricsFont font() {
        return data.font == null ? LyricsFont.MINECRAFT : data.font;
    }

    public static void setFont(LyricsFont f) {
        data.font = f;
        save();
    }

    /** Lyrics color as 0xFFRRGGBB. */
    public static int lyricsColor() {
        try {
            return 0xFF000000 | Integer.parseInt(data.color.replace("#", ""), 16);
        } catch (RuntimeException e) {
            return 0xFFFFFFFF;
        }
    }

    public static void setLyricsColor(int argb) {
        data.color = String.format("#%06X", argb & 0xFFFFFF);
        save();
    }

    /** Text in the chosen lyrics font. */
    public static Text lyricsText(String s) {
        LyricsFont f = font();
        if (f.id == null) {
            return Text.literal(s);
        }
        return Text.literal(s).setStyle(Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.ofVanilla(f.id))));
    }

    private MusicSettings() {
    }

    public static void load() {
        try {
            if (Files.exists(FILE)) {
                Data loaded = GSON.fromJson(Files.readString(FILE), Data.class);
                if (loaded != null) {
                    data = loaded;
                    if (data.lyrics == null) {
                        data.lyrics = LyricsMode.BOX;
                    }
                }
            }
        } catch (Exception e) {
            UnkClient.LOGGER.warn("Could not read music.json, using defaults", e);
        }
    }

    private static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(data));
        } catch (Exception e) {
            UnkClient.LOGGER.warn("Could not save music.json", e);
        }
    }

    public static LyricsMode lyrics() {
        return data.lyrics;
    }

    public static void setLyrics(LyricsMode mode) {
        data.lyrics = mode;
        save();
    }

    public static boolean nowPlaying() {
        return data.nowPlaying;
    }

    public static void setNowPlaying(boolean on) {
        data.nowPlaying = on;
        save();
    }
}
