package com.unkclient.mods.social;

import com.unkclient.mods.Mod;
import com.unkclient.mods.Option;
import com.unkclient.social.Tiers;
import com.unkclient.ui.TierSearchScreen;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;

/** Shows players' PvP tiers above their heads, from the tier list you pick. */
public class TierTagsMod extends Mod {
    public static TierTagsMod INSTANCE;

    private static final String[] MODES = {"Best", "sword", "axe", "pot", "neth_pot", "uhc", "smp", "crystal", "mace", "vanilla",
        "dia_smp", "dia_crystal", "og_vanilla", "bed", "bow", "speed", "debuff", "creeper", "trident", "minecart", "manhunt"};

    public final Option.Action search = add(new Option.Action("search", "Search Player Tiers", TierSearchScreen::new));
    private final Option.Choice system = add(new Option.Choice("system", "Tier List", 0, "MCTiers", "PvPTiers", "SubTiers"));
    private final Option.Choice mode = add(new Option.Choice("mode", "Mode", 0, MODES));
    private final Option.Bool retired = add(new Option.Bool("retired", "Count Retired Tiers", true));
    private final Option.Bool showMode = add(new Option.Bool("show_mode", "Show Mode Name", false));
    private final Option.Choice side = add(new Option.Choice("side", "Put Tier", 0, "Before Name", "After Name"));

    public TierTagsMod() {
        super("tier_tags", "Tier Tagger", Category.UTILITY,
            "Shows PvP tiers (HT1, LT3...) above players' heads from MCTiers, PvPTiers or SubTiers. Pick the list and the mode, "
                + "or search any player to see their tiers on every list.", false);
        INSTANCE = this;
    }

    private Tiers.System chosen() {
        return Tiers.System.values()[system.value];
    }

    /** The player's name with their tier added, or the name unchanged if they have none (or it's still loading). */
    public Text decorate(String playerName, Text name) {
        if (!enabled || playerName == null || playerName.isEmpty()) {
            return name;
        }
        Tiers.Result r = Tiers.get(chosen(), playerName);
        if (r == null || !r.found) {
            return name;
        }
        Tiers.Rank rank;
        if (mode.value == 0) {
            rank = r.best(retired.value);
        } else {
            rank = r.ranks.get(MODES[mode.value]);
            if (rank != null && rank.retired() && !retired.value) {
                rank = null;
            }
        }
        if (rank == null) {
            return name;
        }
        String text = rank.label() + (showMode.value ? " " + Tiers.modeName(rank.mode()) : "");
        MutableText tag = Text.literal(text).setStyle(Style.EMPTY.withColor(TextColor.fromRgb(rank.color() & 0xFFFFFF)));
        MutableText sep = Text.literal(" | ").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(0x707070)));
        return side.value == 0
            ? Text.empty().append(tag).append(sep).append(name)
            : Text.empty().append(name).append(sep).append(tag);
    }
}
