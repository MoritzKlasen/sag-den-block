package de.mcscheleba.sagdenblock.client.abgleich;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AbgleichTest {
    private static final List<Abgleich.Eintrag> DE = List.of(
        new Abgleich.Eintrag("dirt", "Erde"), new Abgleich.Eintrag("coarse_dirt", "Grobe Erde"),
        new Abgleich.Eintrag("andesite", "Andesit"), new Abgleich.Eintrag("diorite", "Diorit"),
        new Abgleich.Eintrag("deepslate", "Tiefenschiefer"), new Abgleich.Eintrag("bedrock", "Grundgestein"),
        new Abgleich.Eintrag("water", "Wasser"), new Abgleich.Eintrag("grass_block", "Grasblock"),
        new Abgleich.Eintrag("stone", "Stein"), new Abgleich.Eintrag("end_stone", "Endstein"),
        new Abgleich.Eintrag("pumpkin", "Kürbis"), new Abgleich.Eintrag("sand", "Sand"));
    private static final List<Abgleich.Eintrag> EN = List.of(
        new Abgleich.Eintrag("dirt", "Dirt"), new Abgleich.Eintrag("coarse_dirt", "Coarse Dirt"),
        new Abgleich.Eintrag("andesite", "Andesite"), new Abgleich.Eintrag("deepslate", "Deepslate"),
        new Abgleich.Eintrag("stone_stairs", "Stone Stairs"), new Abgleich.Eintrag("sand", "Sand"),
        new Abgleich.Eintrag("oak_planks", "Oak Planks"), new Abgleich.Eintrag("glass", "Glass"),
        new Abgleich.Eintrag("iron_block", "Block of Iron"), new Abgleich.Eintrag("water", "Water"),
        new Abgleich.Eintrag("oak_log", "Oak Log"), new Abgleich.Eintrag("oak_planks", "Oak Planks"));

    private static String ids(Abgleich a, String text) {
        return String.join(",", a.finden(text).stream().map(Abgleich.Treffer::id).sorted().toList());
    }

    @Test
    void deutschGanzerName() {
        Abgleich a = new Abgleich(DE, "de", Abgleich.Modus.GANZER_NAME);
        assertEquals("dirt", ids(a, "Ich habe hier ganz viel Erde gefunden."));
        assertEquals("andesite", ids(a, "Undesit."));
        assertEquals("andesite", ids(a, "Ander sit."));
        assertEquals("diorite", ids(a, "Schau mal, da drüben liegt Dioret."));
        assertEquals("deepslate", ids(a, "Tief in Schiefer ist echt hart."));
        assertEquals("bedrock", ids(a, "Grundgestein"));
        assertEquals("grass_block", ids(a, "Dahinten ist ein Grasblock."));
        assertEquals("pumpkin,stone", ids(a, "Wir brauchen noch Kürbisse und Steine"));
        assertEquals("", ids(a, "Hast du heute schon was gegessen?"));
        assertEquals("", ids(a, "Ich gehe jetzt schlafen, gute Nacht."));
        assertEquals("coarse_dirt,dirt", ids(a, "Da ist grobe Erde"));
    }

    @Test
    void englischGanzerName() {
        Abgleich a = new Abgleich(EN, "en", Abgleich.Modus.GANZER_NAME);
        assertEquals("deepslate", ids(a, "Deep Slate is really hard to mine."));
        assertEquals("sand", ids(a, "I want some stairs and a bed and the sand"));
        assertEquals("glass,oak_planks", ids(a, "Let's build a house with oak planks and glass"));
        assertEquals("", ids(a, "That was a great game, well played everyone"));
        assertEquals("", ids(a, "And aside."));
        assertEquals("", ids(a, "I need a block of wood"));
        assertEquals("iron_block", ids(a, "give me a block of iron"));
    }

    @Test
    void verhoererAusDemErstenTest() {
        Abgleich de = new Abgleich(DE, "de", Abgleich.Modus.GANZER_NAME);
        Abgleich en = new Abgleich(EN, "en", Abgleich.Modus.GANZER_NAME);
        assertEquals("grass_block", ids(de, "Kressblocks."));
        assertEquals("grass_block", ids(de, "Grafsblocks!"));
        assertEquals("grass_block", ids(de, "Grazblocks."));
        assertEquals("grass_block", ids(de, "Nicht Dressblock,"));
        assertEquals("deepslate", ids(en, "Oh mein Gott, Deepslide"));
        assertEquals("deepslate", ids(en, "Oh mein Gott, Diep Sleit!"));
        assertEquals("dirt", ids(en, "Dirtblocks."));
        assertEquals("dirt", ids(en, "Dirt."));
        assertEquals("", ids(en, "Send."));
        assertEquals("", ids(de, "Epstein."));
        assertEquals("", ids(de, "Es löscht irgendwie den Block nicht."));
        assertEquals("", ids(de, "Ich bin jetzt auf der Spacht."));
        assertEquals("", ids(de, "Also wieso geht es nur mit"));
        assertEquals("", ids(en, "Oh my God. So cool. Crime. Digger!"));
    }

    @Test
    void keineFehlalarmeImAlltag() {
        Abgleich de = new Abgleich(DE, "de", Abgleich.Modus.GANZER_NAME);
        Abgleich en = new Abgleich(EN, "en", Abgleich.Modus.GANZER_NAME);
        for (String s : List.of("Hast du heute schon was gegessen?", "Ich gehe jetzt schlafen, gute Nacht.",
                "Wir treffen uns morgen um acht beim Bahnhof", "Das war echt knapp, fast gestorben",
                "Kannst du mal kurz herkommen und mir helfen", "Ich hab keine Ahnung wo das Haus ist")) {
            assertEquals("", ids(de, s), s);
        }
        for (String s : List.of("Did you eat anything today?", "That was a great game, well played everyone",
                "I am going to sleep now, see you tomorrow", "Can you come over here and help me")) {
            assertEquals("", ids(en, s), s);
        }
    }

    @Test
    void oclockIstOakLog() {
        Abgleich en = new Abgleich(EN, "en", Abgleich.Modus.GANZER_NAME);
        assertEquals("", ids(en, "O'clock."));   // nach Klang erst bei „locker“; im Spiel über ersatz.txt
        assertEquals("oak_log", ids(new Abgleich(EN, "en", Abgleich.Modus.GANZER_NAME, Abgleich.Empfindlichkeit.LOCKER), "O'clock."));
        assertEquals(List.of("o'clock"), Blocknamen.ERSATZ.get("minecraft:oak_log"));
        assertEquals("oak_log", ids(en, "Oak log."));
        assertEquals("", ids(en, "Ook."));
        assertEquals("", ids(new Abgleich(EN, "en", Abgleich.Modus.GANZER_NAME, Abgleich.Empfindlichkeit.STRENG), "O'clock."));
    }

    @Test
    void erzKurzformen() {
        assertEquals(List.of("kohle"), Blocknamen.kurzformen("minecraft:coal_ore", "Steinkohle"));
        assertEquals(List.of("kohle"), Blocknamen.kurzformen("minecraft:deepslate_coal_ore", "Tiefenschiefer-Steinkohle").subList(1, 2));
        assertEquals(List.of("coal"), Blocknamen.kurzformen("minecraft:deepslate_coal_ore", "Deepslate Coal Ore"));
        assertEquals(List.of("gold"), Blocknamen.kurzformen("minecraft:nether_gold_ore", "Nethergolderz"));
        assertEquals(List.of("quarz"), Blocknamen.kurzformen("minecraft:nether_quartz_ore", "Netherquarzerz"));
        assertEquals(List.of("redstone"), Blocknamen.kurzformen("minecraft:redstone_ore", "Redstone-Erz"));
        assertEquals(List.of("lapis lazuli", "lapis"), Blocknamen.kurzformen("minecraft:lapis_ore", "Lapis Lazuli Ore"));
        assertEquals(List.of(), Blocknamen.kurzformen("minecraft:stone", "Stein"));
    }

    @Test
    void beideSprachenGemeinsam() {
        Abgleich de = new Abgleich(DE, "de", Abgleich.Modus.GANZER_NAME);
        Abgleich en = new Abgleich(List.of(new Abgleich.Eintrag("end_stone", "End Stone"), new Abgleich.Eintrag("diamond_ore", "Diamond Ore"),
            new Abgleich.Eintrag("diamond_ore", "diamond"), new Abgleich.Eintrag("deepslate_diamond_ore", "diamond")), "en", Abgleich.Modus.GANZER_NAME);
        String t = "Grasblock hier mit Dörth und Stein.";
        List<Abgleich.Kandidat> k = new java.util.ArrayList<>(de.kandidaten(t));
        k.addAll(en.kandidaten(t));
        assertEquals("grass_block,stone", String.join(",", Abgleich.waehlen(t, k).stream().map(Abgleich.Treffer::id).sorted().toList()));
        assertEquals("deepslate_diamond_ore,diamond_ore", ids(en, "Diamonds!"));
    }

    @Test
    void wiederholteNennungenZaehlen() {
        Abgleich en = new Abgleich(EN, "en", Abgleich.Modus.GANZER_NAME);
        Abgleich.Treffer t = en.finden("Water, Sand, Water, Water").stream().filter(x -> x.id().equals("water")).findFirst().orElseThrow();
        assertEquals(3, t.anzahl());
    }

    @Test
    void wiederholungen() {
        assertEquals("Oh mein Gott, Deepslide,", Abgleich.wiederholungenKuerzen("Oh mein Gott, Deepslide, Deepslide, Deepslide, Deepslide,"));
    }

    @Test
    void jedesWortWieOriginal() {
        Abgleich a = new Abgleich(EN, "en", Abgleich.Modus.JEDES_WORT);
        assertEquals("coarse_dirt,dirt", ids(a, "so much dirt"));
        assertEquals("iron_block", ids(a, "nice block"));
        assertEquals("", ids(a, "a lot of the things"));
    }

    @Test
    void abstand() {
        assertEquals(1, Abgleich.abstand("undesit", "andesit", 2));
        assertEquals(1, Abgleich.abstand("ab", "ba", 1));
        assertEquals(3, Abgleich.abstand("abcdef", "uvwxyz", 2));
    }
}
