package com.unkclient.mods.social;

import com.unkclient.mods.Mod;
import com.unkclient.mods.Option;

/** UNK Phone settings: the phone that slides up when someone calls, and your ringtone. */
public class PhoneMod extends Mod {
    public static PhoneMod INSTANCE;

    public final Option.Bool popup = add(new Option.Bool("popup", "Pop-up Phone on Calls", true));
    public final Option.Bool sound = add(new Option.Bool("message_popups", "Message Pop-ups", true));
    private final Option.Action ringtone = add(new Option.Action("ringtone", "Ringtone", com.unkclient.ui.RingtoneScreen::new));

    public PhoneMod() {
        super("phone", "UNK Phone", Category.UTILITY,
            "Your phone in game. When someone calls, a phone slides up from the corner of your screen (turn that off here). "
                + "Pick a ringtone, or add your own sound files.", true);
        INSTANCE = this;
    }

    public boolean popupOn() {
        return enabled && popup.value;
    }

    public boolean messagePopupsOn() {
        return enabled && sound.value;
    }
}
