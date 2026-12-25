package de.mcscheleba.sagdenblock.client.abgleich;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Findet Blocknamen in erkanntem Text (Java-Fassung von werkzeuge/abgleich.py). Ohne Minecraft-Abhängigkeit, damit
 * es sich als Unit-Test prüfen lässt.
 *
 * Modus GANZER_NAME: Der ganze Blockname muss als Wortfolge vorkommen. Deutsche bzw. englische Endungen zählen mit
 * („Steine“, „Kürbisse“, „blocks“). Ab 6 Buchstaben ist 1 Fehler erlaubt, ab 12 Buchstaben 2 (Damerau-Levenshtein,
 * Leerzeichen zählen nicht), kürzere Namen nur exakt. Anders getrennte Wörter zählen („deep slate“, „tief in
 * schiefer“), aber nicht mit einem Füllwort am Rand („und steine“ ist nicht „Endstein“).
 *
 * Zusätzlich zählt der Klang: Beide Seiten werden auf ein Lautgerüst gebracht (Vokalfolgen zu einem Vokal, stimmhaft
 * gleich stimmlos, c/k, z/s, v/w/f …, stummes End-e weg). So treffen Verhörer wie „Kressblocks“ (Grasblock),
 * „Deepslide“ oder „Diep Sleit“ (Deepslate). Erst ab 5 Zeichen Lautgerüst, ab 7 Zeichen mit 1 Abweichung, damit kurze
 * Alltagswörter nie zufällig passen (Gerüst ab 6 Zeichen gleich, ab 8 mit einer Abweichung). Je Wortstelle gewinnt
 * der beste Block. Ein angehängtes „block“/„blocks“/„blöcke“ wird ignoriert
 * („Dirtblock“ = Dirt).
 *
 * Modus JEDES_WORT (wie die Original-Mod): Ein einzelnes Wort aus dem Blocknamen genügt („dirt“ trifft auch „Coarse
 * Dirt“). Füllwörter und Wörter unter 3 Buchstaben zählen nie.
 */
public final class Abgleich {
    public enum Modus { GANZER_NAME, JEDES_WORT }

    /**
     * Wie großzügig unscharf verglichen wird. Buchstaben: ab wie vielen Buchstaben 1 bzw. 2 Fehler erlaubt sind.
     * Klang: ab wie vielen Zeichen Lautgerüst ein gleicher Klang bzw. einer mit 1 Abweichung zählt (0 = nie).
     */
    public enum Empfindlichkeit {
        STRENG(8, 99, 0, 0), NORMAL(6, 12, 6, 8), LOCKER(5, 9, 5, 7);
        final int einFehler, zweiFehler, klangGleich, klangEinFehler;
        Empfindlichkeit(int einFehler, int zweiFehler, int klangGleich, int klangEinFehler) {
            this.einFehler = einFehler; this.zweiFehler = zweiFehler; this.klangGleich = klangGleich; this.klangEinFehler = klangEinFehler;
        }
    }

    public record Eintrag(String id, String name) {}

    /** anzahl: an wie vielen Stellen im Text der Block genannt wurde (für wiederholte Nennungen). */
    public record Treffer(String id, String woerter, int abstand, int anzahl) {
        public Treffer(String id, String woerter, int abstand) { this(id, woerter, abstand, 1); }
    }

    private static final Pattern NICHT_WORT = Pattern.compile("[^\\p{L}\\p{Nd} ]+");
    private static final Pattern LEER = Pattern.compile("\\s+");

    static final Set<String> FUELL_DE = Set.of("und", "oder", "der", "die", "das", "den", "dem", "des", "ein", "eine",
        "einen", "einem", "einer", "in", "im", "ist", "zu", "zum", "zur", "mit", "auf", "an", "am", "aus", "von", "vom",
        "so", "da", "ja", "nein", "nicht", "noch", "mal", "ich", "du", "er", "es", "wir", "ihr", "sie", "für", "bei");
    static final Set<String> FUELL_EN = Set.of("and", "or", "the", "a", "an", "of", "in", "is", "to", "on", "at", "it",
        "so", "i", "you", "we", "he", "she", "they", "some", "my", "your", "this", "that", "for", "with", "by");
    private static final List<String> END_DE = List.of("", "e", "en", "n", "s", "es", "er", "em");
    private static final List<String> END_EN = List.of("", "s", "es");

    private record Name(String id, String[] woerter, String schluessel, int maxAbstand, String laut, Set<String> wortMenge) {}

    private static final List<String> BLOCK_ANHANG = List.of("blocks", "block", "blöcke", "blocke");

    private final List<Name> namen = new ArrayList<>();
    private int maxWoerter = 1;
    private final Set<String> fuell;
    private final List<String> endungen;
    private final Modus modus;
    private final Empfindlichkeit empf;
    /** JEDES_WORT: Wort → Blöcke, die es enthalten. */
    private final Map<String, List<String>> wortIndex = new LinkedHashMap<>();

    public Abgleich(List<Eintrag> eintraege, String sprache, Modus modus) {
        this(eintraege, sprache, modus, Empfindlichkeit.NORMAL);
    }

    public Abgleich(List<Eintrag> eintraege, String sprache, Modus modus, Empfindlichkeit empf) {
        boolean de = sprache.startsWith("de");
        this.fuell = de ? FUELL_DE : FUELL_EN;
        this.endungen = de ? END_DE : END_EN;
        this.modus = modus;
        this.empf = empf;
        for (Eintrag e : eintraege) {
            String[] w = woerter(e.name());
            if (w.length == 0) continue;
            String key = String.join("", w);
            int max = key.length() >= empf.zweiFehler ? 2 : key.length() >= empf.einFehler ? 1 : 0;
            namen.add(new Name(e.id(), w, key, max, laut(key), Set.of(new java.util.LinkedHashSet<>(Arrays.asList(w)).toArray(new String[0]))));
            maxWoerter = Math.max(maxWoerter, w.length);
            for (String wort : w) {
                if (wort.length() < 3 || fuell.contains(wort)) continue;
                wortIndex.computeIfAbsent(wort, k -> new ArrayList<>()).add(e.id());
            }
        }
    }

    public static String normal(String text) {
        String t = text.toLowerCase(Locale.ROOT).replace("’", "").replace("'", "");
        t = NICHT_WORT.matcher(t).replaceAll(" ");
        return LEER.matcher(t).replaceAll(" ").trim();
    }

    static String[] woerter(String text) {
        String n = normal(text);
        return n.isEmpty() ? new String[0] : n.split(" ");
    }

    /** Ein möglicher Treffer: Block, Wortstelle im normalisierten Text (von, Länge), Rang (0 exakt … 6 nur nach Klang). */
    public record Kandidat(String id, int von, int laenge, int rang, String schluessel) {}

    /** Alle Blöcke, deren Name im Text vorkommt, je Block der beste Treffer (nur dieser Abgleich, eine Sprache). */
    public List<Treffer> finden(String text) {
        return waehlen(text, kandidaten(text));
    }

    /**
     * Wählt aus den Kandidaten eines oder mehrerer Abgleiche (z. B. Deutsch und Englisch zusammen): Je Wortstelle gewinnt
     * der beste Block. Exakte Treffer zählen immer; unscharfe nur, wenn sich ihre Wörter nicht mit einem besseren
     * Treffer überschneiden („Grasblock“ ist Grasblock, nicht auch Quarzblock; „und Stein“ ist Stein, nicht End Stone).
     * Gleich gute Treffer mit demselben Namen zählen alle („Diamant“: Diamanterz und Tiefenschiefer-Diamanterz).
     */
    public static List<Treffer> waehlen(String text, List<Kandidat> alle) {
        String[] w = woerter(text);
        List<Kandidat> sortiert = new ArrayList<>(alle);
        // Bei gleichem Rang gewinnt die Stelle mit weniger Wörtern: „sag griesblock“ ist eher Grasblock (ein Wort) als
        // Seegras („sag gries“, zwei zusammengezogene Wörter)
        sortiert.sort((a, b) -> a.rang != b.rang ? Integer.compare(a.rang, b.rang) : Integer.compare(a.laenge, b.laenge));
        List<Kandidat> angenommen = new ArrayList<>();
        Map<String, Treffer> treffer = new LinkedHashMap<>();
        for (Kandidat c : sortiert) {
            boolean frei = c.rang == 0 || angenommen.stream().noneMatch(a -> a.von < c.von + c.laenge && c.von < a.von + a.laenge
                && !(a.rang == c.rang && a.schluessel.equals(c.schluessel)));
            if (!frei) continue;
            angenommen.add(c);
            String woerter = c.von + c.laenge <= w.length ? String.join(" ", Arrays.copyOfRange(w, c.von, c.von + c.laenge)) : "";
            Treffer alt = treffer.get(c.id);
            if (alt == null) {
                treffer.put(c.id, new Treffer(c.id, woerter, c.rang, 1));
            } else if (angenommen.stream().filter(a -> a != c && a.id.equals(c.id))
                           .noneMatch(a -> a.von < c.von + c.laenge && c.von < a.von + a.laenge)) {
                // eine weitere, getrennte Stelle mit demselben Block
                treffer.put(c.id, new Treffer(alt.id(), alt.woerter(), alt.abstand(), alt.anzahl() + 1));
            }
        }
        return new ArrayList<>(treffer.values());
    }

    /** Alle möglichen Treffer im Text, noch ohne Auswahl (siehe waehlen). */
    public List<Kandidat> kandidaten(String text) {
        String[] w = woerter(text);
        List<Kandidat> alle = new ArrayList<>();
        if (w.length == 0) return alle;
        if (modus == Modus.JEDES_WORT) {
            for (int i = 0; i < w.length; i++) {
                for (String e : endungen) {
                    if (!e.isEmpty() && !w[i].endsWith(e)) continue;
                    String stamm = w[i].substring(0, w[i].length() - e.length());
                    List<String> ids = wortIndex.get(stamm);
                    if (ids != null) for (String id : ids) alle.add(new Kandidat(id, i, 1, 0, stamm));
                }
            }
            return alle;
        }
        // Zusammengezogene Wortfolgen nur einmal je Text bauen (statt je Name), Lautgerüste zwischenspeichern
        int maxLen = Math.min(w.length, maxWoerter + 2);
        String[][] folge = new String[maxLen + 1][];
        for (int len = 1; len <= maxLen; len++) {
            folge[len] = new String[w.length - len + 1];
            for (int i = 0; i + len <= w.length; i++) folge[len][i] = String.join("", Arrays.copyOfRange(w, i, i + len));
        }
        Map<String, String> lautCache = new java.util.HashMap<>();
        for (Name n : namen) {
            int k = n.woerter.length;
            Set<String> nameWoerter = n.wortMenge;
            for (int len : new int[] {k - 1, k, k + 1, k + 2}) {
                if (len < 1 || len > w.length) continue;
                for (int i = 0; i + len <= w.length; i++) {
                    String kand0 = folge[len][i];
                    // Länge passt grob gar nicht (auch nicht nach Klang, Endung oder „block“): überspringen
                    if (kand0.length() > n.schluessel.length() * 2 + 8 || kand0.length() * 2 + 8 < n.schluessel.length()) continue;
                    String[] teil = Arrays.copyOfRange(w, i, i + len);
                    // Füllwort am Rand, das nicht zum Namen gehört: bei anderer Wortzahl nie, sonst nur exakt („und stein“
                    // klingt wie „End Stone“, ist es aber nicht)
                    boolean fuellRand = (fuell.contains(teil[0]) && !nameWoerter.contains(teil[0]))
                        || (fuell.contains(teil[len - 1]) && !nameWoerter.contains(teil[len - 1]));
                    if (len != k && fuellRand) continue;
                    // Klang nur über höchstens zwei Wörter; über weniger Wörter als der Name nur bei genau gleichem Klang
                    // („o'clock“ = „Oak Log“), nicht mit Abweichung („played everyone“ ist nicht „Block of Iron“)
                    boolean klangErlaubt = len <= Math.max(k, 2) && !fuellRand;
                    boolean weniger = len < k;
                    int bester = Integer.MAX_VALUE;
                    for (String roh : kandidaten(kand0, n.schluessel)) {
                        for (String e : endungen) {
                            if (!e.isEmpty() && !roh.endsWith(e)) continue;
                            String stamm = roh.substring(0, roh.length() - e.length());
                            int d = stamm.equals(n.schluessel) ? 0 : abstand(stamm, n.schluessel, n.maxAbstand);
                            // Rang: Buchstabenfehler zählen doppelt, eine abgeschnittene Endung einfach, so gewinnt bei
                            // „Eisen“ das Erz (genau so gesagt) gegen „Eis“ + Endung. Klang: 4 gleich, 6 mit Abweichung.
                            int rang;
                            if (d <= n.maxAbstand && (d == 0 || !fuellRand)) {
                                rang = d * 2 + (e.isEmpty() ? 0 : 1);
                            } else {
                                int kl = klangErlaubt ? lautRang(lautCache.computeIfAbsent(stamm, Abgleich::laut), n.laut, empf, true) : Integer.MAX_VALUE;
                                if (weniger && kl == 3) kl = Integer.MAX_VALUE;
                                // Klang mit Abweichung nur für ein einzelnes Wort, nie über zusammengezogene Wörter
                                // („machen davon“ klingt fast wie „Magenta Wolle“)
                                if (len > 1 && kl == 3) kl = Integer.MAX_VALUE;
                                // über mehr Wörter als der Name („habe hier“ → Hopper) erst ab 6 Zeichen Lautgerüst
                                if (len > k && n.laut.length() < 6) kl = Integer.MAX_VALUE;
                                rang = kl == 2 ? 4 : kl == 3 ? 6 : Integer.MAX_VALUE;
                            }
                            bester = Math.min(bester, rang);
                        }
                    }
                    if (bester <= 6) alle.add(new Kandidat(n.id, i, len, bester, n.schluessel));
                }
            }
        }
        return alle;
    }

    /** Der Kandidat selbst und, falls der Name nicht auf „block“ endet, der Kandidat ohne angehängtes „block“. */
    private static List<String> kandidaten(String kand, String name) {
        if (name.endsWith("block")) return List.of(kand);
        for (String a : BLOCK_ANHANG) {
            if (kand.endsWith(a) && kand.length() > a.length() + 2) return List.of(kand, kand.substring(0, kand.length() - a.length()));
        }
        return List.of(kand);
    }

    /**
     * Rang nach Klang: 2 bei gleichem Lautgerüst, 3 bei einer Abweichung (Mindestlängen je Empfindlichkeit), sonst
     * Integer.MAX_VALUE. Zu kurze Gerüste passen zu oft zufällig („habe hier“ klingt wie „Hopper“).
     */
    static int lautRang(String stamm, String nameLaut, Empfindlichkeit empf) {
        return lautRang(laut(stamm), nameLaut, empf, true);
    }

    /** Wie lautRang, aber mit schon berechnetem Lautgerüst l. */
    static int lautRang(String l, String nameLaut, Empfindlichkeit empf, boolean schonLaut) {
        if (empf.klangGleich == 0 || nameLaut.length() < empf.klangGleich) return Integer.MAX_VALUE;
        if (l.equals(nameLaut)) return 2;
        if (nameLaut.length() >= empf.klangEinFehler && abstand(l, nameLaut, 1) <= 1) return 3;
        return Integer.MAX_VALUE;
    }

    /**
     * Lautgerüst: ä/ö/ü → e/o/u, ß → s, ph → f, th → t, ck/c/q → k, x → ks, z → s, v/w → f, d → t, b → p, g → k,
     * y → i, h nach Vokal weg; jede Vokalfolge wird „a“, doppelte Zeichen einfach, ein Vokal am Ende fällt weg.
     */
    static String laut(String wort) {
        String t = wort.toLowerCase(Locale.ROOT).replace("ä", "e").replace("ö", "o").replace("ü", "u").replace("ß", "s")
            .replace("ph", "f").replace("th", "t").replace("ck", "k").replace("sch", "s").replace("ch", "k")
            .replace('c', 'k').replace('q', 'k').replace("x", "ks").replace('z', 's').replace('v', 'f').replace('w', 'f')
            .replace('d', 't').replace('b', 'p').replace('g', 'k').replace('y', 'i');
        StringBuilder sb = new StringBuilder();
        char vor = 0;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            boolean vokal = "aeiou".indexOf(c) >= 0;
            if (c == 'h' && "aeiou".indexOf(vor) >= 0) continue;   // Dehnungs-h
            char z = vokal ? 'a' : c;
            if (z == vor) continue;
            sb.append(z);
            vor = z;
        }
        if (sb.length() > 1 && sb.charAt(sb.length() - 1) == 'a') sb.setLength(sb.length() - 1);
        return sb.toString();
    }

    /** Whisper wiederholt manchmal ein Wort endlos („Deepslide, Deepslide, …“): Folgen gleicher Wörter auf eins kürzen. */
    public static String wiederholungenKuerzen(String text) {
        String[] w = text.split("\\s+");
        StringBuilder sb = new StringBuilder();
        String vor = null;
        int gleich = 0;
        for (String wort : w) {
            String n = normal(wort);
            if (n.equals(vor)) { if (++gleich >= 1) continue; } else { gleich = 0; }
            if (sb.length() > 0) sb.append(' ');
            sb.append(wort);
            vor = n;
        }
        return sb.toString();
    }

    /** Damerau-Levenshtein (eingeschränkt), bricht ab, sobald max überschritten ist (gibt dann max + 1 zurück). */
    static int abstand(String a, String b, int max) {
        if (Math.abs(a.length() - b.length()) > max) return max + 1;
        int[] vor2 = null, vor = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) vor[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int[] cur = new int[b.length() + 1];
            cur[0] = i;
            int min = cur[0];
            for (int j = 1; j <= b.length(); j++) {
                int c = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(vor[j] + 1, cur[j - 1] + 1), vor[j - 1] + c);
                if (vor2 != null && i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
                    cur[j] = Math.min(cur[j], vor2[j - 2] + 1);
                }
                min = Math.min(min, cur[j]);
            }
            if (min > max) return max + 1;
            vor2 = vor;
            vor = cur;
        }
        return vor[b.length()];
    }

    public int groesse() { return namen.size(); }
}
