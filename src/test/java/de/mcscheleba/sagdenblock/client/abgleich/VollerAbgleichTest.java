package de.mcscheleba.sagdenblock.client.abgleich;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Abgleich gegen alle Blocknamen des Spiels (Datei aus SDB_VOLL/bloecke.json: [id, englisch, deutsch]) mit den Sätzen
 * aus SDB_VOLL/saetze.txt. Gibt die Treffer aus, prüft nichts: zum Ansehen von Fehlalarmen.
 */
@EnabledIfEnvironmentVariable(named = "SDB_VOLL", matches = ".+")
class VollerAbgleichTest {
    @Test
    void ausgeben() throws Exception {
        Path ordner = Path.of(System.getenv("SDB_VOLL"));
        String[][] zeilen = new Gson().fromJson(Files.readString(ordner.resolve("bloecke.json")), String[][].class);
        List<Abgleich.Eintrag> en = new ArrayList<>(), de = new ArrayList<>();
        for (String[] z : zeilen) {
            en.add(new Abgleich.Eintrag(z[0], z[1]));
            de.add(new Abgleich.Eintrag(z[0], z[2]));
            for (String k : Blocknamen.kurzformen(z[0], z[1])) en.add(new Abgleich.Eintrag(z[0], k));
            for (String k : Blocknamen.kurzformen(z[0], z[2])) de.add(new Abgleich.Eintrag(z[0], k));
            for (String k : Blocknamen.ERSATZ.getOrDefault("minecraft:" + z[0], List.of())) { de.add(new Abgleich.Eintrag(z[0], k)); en.add(new Abgleich.Eintrag(z[0], k)); }
        }
        Abgleich aEn = new Abgleich(en, "en", Abgleich.Modus.GANZER_NAME), aDe = new Abgleich(de, "de", Abgleich.Modus.GANZER_NAME);
        // Tempo: alle Sätze 20-mal, Zeit je Satz (beide Sprachen, wie im Spiel)
        List<String> saetze = Files.readAllLines(ordner.resolve("saetze.txt"));
        long t0 = System.nanoTime();
        int runden = 20;
        long laengster = 0;
        for (int r = 0; r < runden; r++) for (String s : saetze) {
            long a = System.nanoTime();
            List<Abgleich.Kandidat> k = new ArrayList<>(aDe.kandidaten(s));
            k.addAll(aEn.kandidaten(s));
            Abgleich.waehlen(s, k);
            laengster = Math.max(laengster, System.nanoTime() - a);
        }
        System.out.printf("VOLL TEMPO %.2f ms je Satz im Schnitt, längster %.1f ms (%d Sätze, %d Namen)%n",
            (System.nanoTime() - t0) / 1e6 / (runden * saetze.size()), laengster / 1e6, saetze.size(), aDe.groesse() + aEn.groesse());
        for (String s : saetze) {
            String t = Abgleich.wiederholungenKuerzen(s);
            List<String> h = new ArrayList<>();
            List<Abgleich.Kandidat> k = new ArrayList<>(aDe.kandidaten(t));
            k.addAll(aEn.kandidaten(t));
            for (Abgleich.Treffer tr : Abgleich.waehlen(t, k)) h.add(tr.id() + "(" + tr.woerter() + "," + tr.abstand() + (tr.anzahl() > 1 ? ",x" + tr.anzahl() : "") + ")");
            System.out.println("VOLL " + (t.length() > 60 ? t.substring(0, 60) : t) + " -> " + h);
        }
    }
}
