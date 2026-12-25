package de.mcscheleba.sagdenblock.client;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import de.mcscheleba.sagdenblock.client.ui.EinstellungsBildschirm;

/** Knopf „Konfigurieren“ in Mod Menu (nur, wenn Mod Menu installiert ist). */
public final class ModMenuEinbindung implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return EinstellungsBildschirm::new;
    }
}
