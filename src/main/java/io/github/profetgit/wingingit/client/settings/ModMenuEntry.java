package io.github.profetgit.wingingit.client.settings;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import io.github.profetgit.profetsettings.ProfetSettings;
import io.github.profetgit.wingingit.WingingIt;

/** Mod Menu's settings button (only loaded when Mod Menu is installed). */
public final class ModMenuEntry implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> ProfetSettings.screen(parent, WingingIt.ID);
    }
}
