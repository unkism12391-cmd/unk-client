package com.unkclient.mods;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.List;

/** One setting of a mod. Each kind knows how to save itself; the settings screen builds a widget for it. */
public abstract class Option {
    public final String key;
    public final String label;

    protected Option(String key, String label) {
        this.key = key;
        this.label = label;
    }

    abstract JsonElement save();

    abstract void load(JsonElement e);

    /** On / off. */
    public static final class Bool extends Option {
        public boolean value;

        public Bool(String key, String label, boolean value) {
            super(key, label);
            this.value = value;
        }

        @Override
        JsonElement save() {
            return new JsonPrimitive(value);
        }

        @Override
        void load(JsonElement e) {
            value = e.getAsBoolean();
        }
    }

    /** A number on a slider. */
    public static final class Int extends Option {
        public final int min;
        public final int max;
        public final int step;
        public final String suffix;
        public int value;

        public Int(String key, String label, int value, int min, int max, int step, String suffix) {
            super(key, label);
            this.value = value;
            this.min = min;
            this.max = max;
            this.step = Math.max(1, step);
            this.suffix = suffix;
        }

        public void set(int v) {
            value = Math.max(min, Math.min(max, min + Math.round((v - min) / (float) step) * step));
        }

        @Override
        JsonElement save() {
            return new JsonPrimitive(value);
        }

        @Override
        void load(JsonElement e) {
            set(e.getAsInt());
        }
    }

    /** One of a few named choices. */
    public static final class Choice extends Option {
        public final String[] choices;
        public int value;

        public Choice(String key, String label, int value, String... choices) {
            super(key, label);
            this.choices = choices;
            this.value = value;
        }

        public String current() {
            return choices[value];
        }

        public void next() {
            value = (value + 1) % choices.length;
        }

        @Override
        JsonElement save() {
            return new JsonPrimitive(choices[value]);
        }

        @Override
        void load(JsonElement e) {
            String s = e.getAsString();
            for (int i = 0; i < choices.length; i++) {
                if (choices[i].equals(s)) {
                    value = i;
                }
            }
        }
    }

    /** A color, stored as 0xAARRGGBB. */
    public static final class Color extends Option {
        public final boolean alpha;
        public int value;

        public Color(String key, String label, int value, boolean alpha) {
            super(key, label);
            this.value = value;
            this.alpha = alpha;
        }

        @Override
        JsonElement save() {
            return new JsonPrimitive(String.format("#%08X", value));
        }

        @Override
        void load(JsonElement e) {
            String s = e.getAsString().replace("#", "");
            value = (int) Long.parseLong(s, 16);
            if (s.length() <= 6) {
                value |= 0xFF000000;
            }
        }
    }

    /** A short piece of text, like a nickname. */
    public static final class Str extends Option {
        public final int maxLength;
        public String value;

        public Str(String key, String label, String value, int maxLength) {
            super(key, label);
            this.value = value;
            this.maxLength = maxLength;
        }

        @Override
        JsonElement save() {
            return new JsonPrimitive(value);
        }

        @Override
        void load(JsonElement e) {
            value = e.getAsString();
        }
    }

    /** Not saved: a button that opens a screen of its own (like the crosshair editor). */
    public static final class Action extends Option {
        public final java.util.function.Function<net.minecraft.client.gui.screen.Screen, net.minecraft.client.gui.screen.Screen> open;

        public Action(String key, String label, java.util.function.Function<net.minecraft.client.gui.screen.Screen, net.minecraft.client.gui.screen.Screen> open) {
            super(key, label);
            this.open = open;
        }

        @Override
        JsonElement save() {
            return com.google.gson.JsonNull.INSTANCE;
        }

        @Override
        void load(JsonElement e) {
        }
    }

    /** A list of item ids, like "minecraft:golden_apple". */
    public static final class Items extends Option {
        public final List<String> value = new ArrayList<>();

        public Items(String key, String label, String... defaults) {
            super(key, label);
            value.addAll(List.of(defaults));
        }

        @Override
        JsonElement save() {
            JsonArray a = new JsonArray();
            value.forEach(a::add);
            return a;
        }

        @Override
        void load(JsonElement e) {
            value.clear();
            for (JsonElement i : e.getAsJsonArray()) {
                value.add(i.getAsString());
            }
        }
    }
}
