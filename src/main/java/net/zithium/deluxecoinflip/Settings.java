package net.zithium.deluxecoinflip;

import net.leonemc.neon.spigot.features.settings.SettingsRegistry;
import net.leonemc.neon.spigot.features.settings.model.SettingDefinition;

public class Settings {

    public static final SettingDefinition.BooleanDefinition COINFLIP_BROADCASTS =
            net.leonemc.neon.spigot.features.settings.Settings.INSTANCE.getCOINFLIP_BROADCASTS();

    public static void register() {
        SettingsRegistry.INSTANCE.register(COINFLIP_BROADCASTS);
    }

}
