package de.mcscheleba.sagdenblock.client.ui;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnzeigetextTest {
    private static int breite(String s) { return s.length() * 6; }   // wie die Minecraft-Schrift, grob

    @Test
    void gezogeneBuchstaben() {
        assertEquals("Brooo!", Anzeigetext.kuerzen("Broooooooooooooooooooo!"));
        assertEquals("hahahahahahahahahaha", Anzeigetext.kuerzen("hahahahahahahahahaha"));
        assertEquals("Oooo, shiii", Anzeigetext.kuerzen("Ooooooooo,    shiiiiiiii"));
    }

    @Test
    void langesWortWirdUmgebrochenUndBegrenzt() {
        String haha = "ha".repeat(200);
        List<String> z = Anzeigetext.zeilen(Anzeigetext.kuerzen(haha), 260, 2, AnzeigetextTest::breite);
        assertEquals(2, z.size());
        assertTrue(z.stream().allMatch(s -> breite(s) <= 260 + 6), z.toString());
        assertTrue(z.get(0).startsWith("…"));
    }

    @Test
    void normalerSatz() {
        assertEquals(List.of("Ich habe hier Erde"), Anzeigetext.zeilen("Ich habe hier Erde", 260, 2, AnzeigetextTest::breite));
    }
}
