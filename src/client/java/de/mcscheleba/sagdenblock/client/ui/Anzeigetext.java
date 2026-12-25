package de.mcscheleba.sagdenblock.client.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * Bereitet erkannten Text für die Anzeige auf, ohne Minecraft-Abhängigkeit (testbar): gezogene Buchstaben kürzen
 * („Brooooooo“ → „Brooo“), höchstens die letzten Zeichen zeigen, auch einzelne lange Wörter umbrechen und höchstens
 * {@code maxZeilen} Zeilen ausgeben (die letzten, davor „…“).
 */
public final class Anzeigetext {
    static final int MAX_ZEICHEN = 120;

    private Anzeigetext() {}

    /** Gleiche Zeichen mehr als dreimal hintereinander auf drei kürzen, Leerraum vereinheitlichen. */
    public static String kuerzen(String text) {
        StringBuilder sb = new StringBuilder();
        int gleich = 0;
        char vor = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isWhitespace(c)) c = ' ';
            gleich = c == vor ? gleich + 1 : 1;
            vor = c;
            if (gleich <= 3 && !(c == ' ' && gleich > 1)) sb.append(c);
        }
        String t = sb.toString().trim();
        return t.length() > MAX_ZEICHEN ? "…" + t.substring(t.length() - MAX_ZEICHEN + 1).stripLeading() : t;
    }

    /** Umbruch nach Breite; zu lange Wörter werden zeichenweise geteilt. Gibt höchstens maxZeilen Zeilen zurück. */
    public static List<String> zeilen(String text, int maxBreite, int maxZeilen, ToIntFunction<String> breite) {
        List<String> alle = new ArrayList<>();
        StringBuilder z = new StringBuilder();
        for (String wort : text.split(" ")) {
            if (wort.isEmpty()) continue;
            String kandidat = z.length() == 0 ? wort : z + " " + wort;
            if (breite.applyAsInt(kandidat) <= maxBreite) {
                z.setLength(0);
                z.append(kandidat);
                continue;
            }
            if (z.length() > 0) { alle.add(z.toString()); z.setLength(0); }
            // Wort passt allein nicht: zeichenweise teilen
            String rest = wort;
            while (breite.applyAsInt(rest) > maxBreite && rest.length() > 1) {
                int n = rest.length();
                while (n > 1 && breite.applyAsInt(rest.substring(0, n)) > maxBreite) n--;
                alle.add(rest.substring(0, n));
                rest = rest.substring(n);
            }
            z.append(rest);
        }
        if (z.length() > 0) alle.add(z.toString());
        if (alle.size() <= maxZeilen) return alle;
        List<String> aus = new ArrayList<>(alle.subList(alle.size() - maxZeilen, alle.size()));
        aus.set(0, "…" + aus.get(0));
        return aus;
    }
}
