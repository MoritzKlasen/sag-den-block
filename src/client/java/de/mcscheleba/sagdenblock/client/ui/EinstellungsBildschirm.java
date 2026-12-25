package de.mcscheleba.sagdenblock.client.ui;

import de.mcscheleba.sagdenblock.client.Einstellungen;
import de.mcscheleba.sagdenblock.client.SagDenBlockClient;
import de.mcscheleba.sagdenblock.client.abgleich.Abgleich;
import de.mcscheleba.sagdenblock.client.erkennung.Erkenner;
import de.mcscheleba.sagdenblock.client.erkennung.Mikrofon;
import de.mcscheleba.sagdenblock.client.erkennung.ModellKatalog;
import de.mcscheleba.sagdenblock.client.erkennung.WhisperNativ;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Alle Einstellungen der Mod. Übernommen wird mit „Fertig“; dann lädt die Erkennung neu. */
public final class EinstellungsBildschirm extends Screen {
    private final Screen zurueck;
    private final Einstellungen e = Einstellungen.get();
    private EditBox hinweise;

    public EinstellungsBildschirm(Screen zurueck) {
        super(Component.translatable("sagdenblock.einstellungen.titel"));
        this.zurueck = zurueck;
    }

    private static Component t(String key, Object... args) { return Component.translatable("sagdenblock.einstellungen." + key, args); }

    @Override
    protected void init() {
        int w = 150, h = 20, abstand = 22;
        int links = width / 2 - w - 5, rechts = width / 2 + 5;
        int y = 42;

        addRenderableWidget(CycleButton.<Einstellungen.Rechenweg>builder(r -> t("rechenweg." + r.name().toLowerCase(Locale.ROOT)), e.rechenweg)
            .withValues(List.of(Einstellungen.Rechenweg.values()))
            .create(links, y, w, h, t("rechenweg"), (b, v) -> e.rechenweg = v));
        List<WhisperNativ.Geraet> gpus = WhisperNativ.gpus();
        List<Integer> gpuIdx = new ArrayList<>();
        for (int i = 0; i < Math.max(1, gpus.size()); i++) gpuIdx.add(i);
        CycleButton<Integer> gpuKnopf = addRenderableWidget(CycleButton.<Integer>builder(
                i -> gpus.isEmpty() ? t("gpu.keine") : Component.literal(kurz(gpus.get(i).beschreibung(), 18)), Math.min(e.gpu, gpuIdx.size() - 1))
            .withValues(gpuIdx)
            .create(rechts, y, w, h, t("gpu"), (b, v) -> e.gpu = v));
        gpuKnopf.active = gpus.size() > 1;
        y += abstand;

        List<String> modelle = new ArrayList<>(ModellKatalog.vorhanden(Erkenner.modellordner(SagDenBlockClient.spielordner())));
        if (modelle.isEmpty()) modelle.add("");
        if (!e.modell.isEmpty() && !modelle.contains(e.modell)) modelle.add(0, e.modell);
        String startModell = modelle.contains(e.modell) ? e.modell : modelle.get(0);
        e.modell = startModell;
        CycleButton<String> modellKnopf = addRenderableWidget(CycleButton.<String>builder(
                m -> m.isEmpty() ? t("modell.keins") : Component.literal(m.replace("ggml-", "").replace(".bin", "")), startModell)
            .withValues(modelle)
            .create(links, y, w, h, t("modell"), (b, v) -> e.modell = v));
        modellKnopf.active = modelle.size() > 1;
        addRenderableWidget(Button.builder(t("herunterladen"), b -> minecraft.setScreen(new ModellBildschirm(this)))
            .bounds(rechts, y, w, h).build());
        y += abstand;

        List<String> mikros = new ArrayList<>();
        mikros.add("");
        mikros.addAll(Mikrofon.geraete());
        if (!mikros.contains(e.mikrofon)) mikros.add(e.mikrofon);
        addRenderableWidget(CycleButton.<String>builder(m -> m.isEmpty() ? t("mikrofon.standard") : Component.literal(kurz(m, 18)), e.mikrofon)
            .withValues(mikros)
            .create(links, y, w, h, t("mikrofon"), (b, v) -> e.mikrofon = v));
        addRenderableWidget(CycleButton.<Einstellungen.Sprache>builder(s -> t("sprache." + s.name().toLowerCase(Locale.ROOT)), e.sprache)
            .withValues(List.of(Einstellungen.Sprache.values()))
            .create(rechts, y, w, h, t("sprache"), (b, v) -> e.sprache = v));
        y += abstand;

        addRenderableWidget(CycleButton.<Abgleich.Modus>builder(m -> t("modus." + m.name().toLowerCase(Locale.ROOT)), e.modus)
            .withValues(List.of(Abgleich.Modus.values()))
            .create(links, y, w, h, t("modus"), (b, v) -> e.modus = v));
        addRenderableWidget(CycleButton.onOffBuilder(e.sprechtaste).create(rechts, y, w, h, t("sprechtaste"), (b, v) -> e.sprechtaste = v));
        y += abstand;

        addRenderableWidget(CycleButton.<Abgleich.Empfindlichkeit>builder(m -> t("empf." + m.name().toLowerCase(Locale.ROOT)), e.empfindlichkeit)
            .withValues(List.of(Abgleich.Empfindlichkeit.values()))
            .create(links, y, w, h, t("empf"), (b, v) -> e.empfindlichkeit = v));
        addRenderableWidget(CycleButton.onOffBuilder(e.erzKurzform).create(rechts, y, w, h, t("erze"), (b, v) -> e.erzKurzform = v));
        y += abstand;

        addRenderableWidget(CycleButton.onOffBuilder(e.anzeige).create(links, y, w, h, t("anzeige"), (b, v) -> e.anzeige = v));
        addRenderableWidget(CycleButton.onOffBuilder(e.stumm).create(rechts, y, w, h, t("stumm"), (b, v) -> e.stumm = v));
        y += abstand;

        addRenderableWidget(new Regler(links, y, w, h, 0.002, 0.08, e.schwelle,
            v -> t("schwelle", String.format(Locale.ROOT, "%.3f", v)), v -> e.schwelle = (float) v));
        addRenderableWidget(new Regler(rechts, y, w, h, 300, 2000, e.schrittMs,
            v -> t("schritt", Math.round(v / 50) * 50), v -> e.schrittMs = (int) (Math.round(v / 50) * 50)));
        y += abstand;

        int kerne = Runtime.getRuntime().availableProcessors();
        addRenderableWidget(new Regler(links, y, w, h, 0, kerne, e.threads,
            v -> (int) Math.round(v) == 0 ? t("threads.auto", e.threadsWirklich()) : t("threads", (int) Math.round(v)),
            v -> e.threads = (int) Math.round(v)));
        hinweise = new EditBox(font, rechts, y, w, h, t("hinweise"));
        hinweise.setMaxLength(500);
        hinweise.setValue(e.eigeneHinweise);
        hinweise.setHint(t("hinweise"));
        addRenderableWidget(hinweise);
        y += abstand;

        addRenderableWidget(CycleButton.onOffBuilder(e.allesProtokollieren).create(links, y, w, h, t("protokoll"), (b, v) -> e.allesProtokollieren = v));
        addRenderableWidget(CycleButton.onOffBuilder(e.schnellAufCpu).create(rechts, y, w, h, t("schnellcpu"), (b, v) -> e.schnellAufCpu = v));
        y += abstand + 8;

        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(width / 2 - 100, y, 200, h).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        g.drawCenteredString(font, title, width / 2, 12, 0xFFFFFFFF);
        Erkenner erk = SagDenBlockClient.erkenner();
        String geraete = WhisperNativ.geladen()
            ? String.join(", ", WhisperNativ.geraete().stream().map(d -> d.typ().toUpperCase(Locale.ROOT) + ": " + kurz(d.beschreibung(), 30)).toList())
            : "Whisper noch nicht geladen";
        g.drawCenteredString(font, Component.literal(geraete), width / 2, 24, 0xFFAAAAAA);
        if (erk != null) g.drawCenteredString(font, Component.literal(kurz(erk.zustandText(), 90)), width / 2, 34, 0xFFAAAAAA);
    }

    @Override
    public void onClose() {
        e.eigeneHinweise = hinweise.getValue();
        e.speichern();
        SagDenBlockClient.einstellungenGeaendert();
        minecraft.setScreen(zurueck);
    }

    /** Für den Modellbildschirm: wohin es nach den Einstellungen zurückgeht. */
    Screen zurueckFuerModell() { return zurueck; }

    static String kurz(String s, int n) {
        return s.length() <= n ? s : s.substring(0, n - 1) + "…";
    }
}
