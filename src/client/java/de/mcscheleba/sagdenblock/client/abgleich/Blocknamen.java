package de.mcscheleba.sagdenblock.client.abgleich;

import de.mcscheleba.sagdenblock.SagDenBlock;
import de.mcscheleba.sagdenblock.client.Einstellungen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Baut aus den Blöcken des Spiels und den Übersetzungen die Abgleiche und die Hinweisliste für die eingestellte
 * Sprache. Muss auf dem Render-Thread laufen (Ressourcen des Spiels).
 */
public final class Blocknamen {
    /** Fertiger Stand für den Erkennungs-Thread. */
    public record Stand(String whisperSprache, List<Abgleich> abgleiche, String hinweis, String beschreibung) {}

    private Blocknamen() {}

    public static Stand bauen(Einstellungen e) {
        Minecraft mc = Minecraft.getInstance();
        String spiel = mc.getLanguageManager().getSelected();          // z. B. "de_de", "en_us"
        String spielKurz = spiel.contains("_") ? spiel.substring(0, spiel.indexOf('_')) : spiel;
        List<String> codes = switch (e.sprache) {
            case SPIEL -> List.of(spiel);
            case DE -> List.of(spielKurz.equals("de") ? spiel : "de_de");
            case EN -> List.of(spielKurz.equals("en") ? spiel : "en_us");
            case BEIDE -> List.of(spielKurz.equals("de") ? spiel : "de_de", spielKurz.equals("en") ? spiel : "en_us");
        };
        List<Abgleich> abgleiche = new ArrayList<>();
        Set<String> hinweise = new LinkedHashSet<>();
        for (String code : codes) {
            ClientLanguage sprache = ClientLanguage.loadFrom(mc.getResourceManager(), List.of("en_us", code), false);
            List<Abgleich.Eintrag> eintraege = new ArrayList<>();
            for (Block b : BuiltInRegistries.BLOCK) {
                if (b == Blocks.AIR || b == Blocks.CAVE_AIR || b == Blocks.VOID_AIR || b == Blocks.TEST_BLOCK || b == Blocks.TEST_INSTANCE_BLOCK) continue;
                String name = sprache.getOrDefault(b.getDescriptionId());
                if (name == null || name.isBlank() || name.equals(b.getDescriptionId())) continue;
                String id = BuiltInRegistries.BLOCK.getKey(b).toString();
                eintraege.add(new Abgleich.Eintrag(id, name));
                if (e.erzKurzform) for (String k : kurzformen(id, name)) eintraege.add(new Abgleich.Eintrag(id, k));
                for (String k : ERSATZ.getOrDefault(id, List.of())) eintraege.add(new Abgleich.Eintrag(id, k));
            }
            String kurz = code.substring(0, code.indexOf('_') > 0 ? code.indexOf('_') : code.length());
            abgleiche.add(new Abgleich(eintraege, kurz, e.modus, e.empfindlichkeit));
            hinweise.addAll(hinweisliste(kurz));
        }
        for (String h : e.eigeneHinweise.split(",")) if (!h.isBlank()) hinweise.add(h.trim());
        // Bei beiden Sprachen hört Whisper auf Deutsch: Englische Wörter in deutscher Rede schreibt es dann trotzdem
        // richtig („Stone“, „Dirt“, „Deepslate“), umgekehrt nicht: Mit Englisch wurden deutsche Wörter verballhornt
        // („Wassah“ statt Wasser, Test 25.12.). Die automatische Spracherkennung ist bei kurzen Stücken unzuverlässig.
        String whisper = codes.size() > 1
            ? "de"
            : codes.get(0).substring(0, codes.get(0).indexOf('_') > 0 ? codes.get(0).indexOf('_') : codes.get(0).length());
        String hinweis = hinweise.isEmpty() ? null : "Minecraft: " + String.join(", ", hinweise) + ".";
        String beschreibung = String.join(" + ", codes) + ", " + abgleiche.stream().mapToInt(Abgleich::groesse).sum() + " Namen";
        SagDenBlock.LOG.info("Blocknamen: {}, Whisper-Sprache {}", beschreibung, whisper);
        return new Stand(whisper, List.copyOf(abgleiche), hinweis, beschreibung);
    }

    /**
     * Kurzformen für Erze: „Kohle“/„Coal“ trifft Steinkohle und Tiefenschiefer-Steinkohle, „Gold“ auch Nethergolderz,
     * „Lapis“ Lapislazulierz. Aus dem Namen abgeleitet: ohne Tiefenschiefer/Deepslate/Nether/Erz/Ore.
     */
    static List<String> kurzformen(String id, String name) {
        List<String> aus = new ArrayList<>();
        if (!id.endsWith("_ore")) return aus;
        List<String> teile = new ArrayList<>();
        for (String w : Abgleich.normal(name).split(" ")) {
            if (List.of("tiefenschiefer", "deepslate", "ore", "erz", "nether").contains(w)) continue;
            if (w.startsWith("nether") && w.length() > 8) w = w.substring(6);
            if (w.endsWith("erz") && w.length() > 5) w = w.substring(0, w.length() - 3);
            teile.add(w);
        }
        if (teile.isEmpty()) return aus;
        String kurz = String.join(" ", teile);
        if (!kurz.equals(Abgleich.normal(name))) aus.add(kurz);
        if (kurz.endsWith("kohle") && !kurz.equals("kohle")) aus.add("kohle");
        if (kurz.startsWith("lapis") && !kurz.equals("lapis")) aus.add("lapis");
        return aus;
    }

    /** Feste Ersatzwörter aus hinweise/ersatz.txt (Block-ID → Wörter). */
    static final java.util.Map<String, List<String>> ERSATZ = ersatzLaden();

    static java.util.Map<String, List<String>> ersatzLaden() {
        java.util.Map<String, List<String>> m = new java.util.HashMap<>();
        try (InputStream in = Blocknamen.class.getResourceAsStream("/assets/sagdenblock/hinweise/ersatz.txt")) {
            if (in == null) return m;
            for (String z : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                z = z.trim();
                int gleich = z.indexOf('=');
                if (z.isEmpty() || z.startsWith("#") || gleich < 0) continue;
                m.computeIfAbsent(z.substring(0, gleich).trim(), k -> new ArrayList<>()).add(z.substring(gleich + 1).trim());
            }
        } catch (Exception ex) {
            SagDenBlock.LOG.warn("ersatz.txt nicht lesbar: {}", ex.toString());
        }
        return m;
    }

    private static List<String> hinweisliste(String sprache) {
        List<String> liste = new ArrayList<>();
        String pfad = "/assets/sagdenblock/hinweise/" + sprache.toLowerCase(Locale.ROOT) + ".txt";
        try (InputStream in = Blocknamen.class.getResourceAsStream(pfad)) {
            if (in == null) return liste;
            for (String z : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                z = z.trim();
                if (!z.isEmpty() && !z.startsWith("#")) liste.add(z);
            }
        } catch (Exception ex) {
            SagDenBlock.LOG.warn("Hinweisliste {} nicht lesbar: {}", pfad, ex.toString());
        }
        return liste;
    }
}
