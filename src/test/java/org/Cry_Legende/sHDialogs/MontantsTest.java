package org.Cry_Legende.sHDialogs;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MontantsTest {

    private static final BigDecimal MAX = new BigDecimal("100000000000");

    private static String lu(String texte) {
        BigDecimal v = Montants.lire(texte, MAX);
        return v == null ? null : Montants.brut(v);
    }

    @Test
    void entiersSimples() {
        assertEquals("50000", lu("50000"));
        assertEquals("1", lu("1"));
        assertEquals("1234567", lu("1 234 567"));
        assertEquals("1000000", lu("1 000 000"));
        assertEquals("1234567", lu("1 234 567"), "espaces insécables");
        assertEquals("1234567", lu("1 234 567"), "fines insécables");
        assertEquals("50000", lu("  50000  "), "espaces autour");
    }

    @Test
    void separateursDeMilliersAvecPointsOuVirgules() {
        assertEquals("50000000", lu("50.000.000"));
        assertEquals("7500", lu("7.500"));
        assertEquals("8491", lu("8.491"));
        assertEquals("1234567", lu("1,234,567"));
        assertEquals("50000", lu("50,000"));
    }

    @Test
    void decimales() {
        assertEquals("12.5", lu("12,5"));
        assertEquals("12.5", lu("12.5"));
        assertEquals("1234.56", lu("1.234,56"));
        assertEquals("1234.56", lu("1,234.56"));
        assertEquals("10999", lu("10,999"), "trois chiffres après une seule virgule = milliers");
        assertEquals("12.34", lu("12,3456"), "le reste est coupé à 2 décimales");
    }

    @Test
    void suffixes() {
        assertEquals("50000", lu("50k"));
        assertEquals("50000", lu("50K"));
        assertEquals("1500000", lu("1,5M"));
        assertEquals("1500000", lu("1.5m"));
        assertEquals("2000000000", lu("2md"));
        assertEquals("2000000000", lu("2Md"));
        assertEquals("1500", lu("1.500k"), "avec un suffixe, le séparateur est la virgule des décimales");
        assertEquals("1500000", lu("1 500 k"), "espaces avant le suffixe");
    }

    @Test
    void refuses() {
        assertNull(lu("9e9999"));
        assertNull(lu("6e6"));
        assertNull(lu("-5"));
        assertNull(lu("0"));
        assertNull(lu("0,001"));
        assertNull(lu("abc"));
        assertNull(lu(""));
        assertNull(lu("k"));
        assertNull(lu(".5"));
        assertNull(lu("5."));
        assertNull(lu("12.34.56"));
        assertNull(lu("1.2.3,4,5"));
        assertNull(lu("2b"), "pas de suffixe anglais pour les milliards");
        assertNull(lu("200md"), "au-dessus du maximum");
        assertNull(Montants.lire(null, null));
    }

    @Test
    void affichage() {
        assertEquals("12 345 678", Montants.afficher(new BigDecimal("12345678")));
        assertEquals("30,40", Montants.afficher(new BigDecimal("30.4")));
        assertEquals("2 500,50", Montants.afficher(new BigDecimal("2500.5")));
        assertEquals("1 000", Montants.afficher(new BigDecimal("1000")));
        assertEquals("1 000 000 000 000 000", Montants.afficher(NumberRule.CEILING));
    }
}
