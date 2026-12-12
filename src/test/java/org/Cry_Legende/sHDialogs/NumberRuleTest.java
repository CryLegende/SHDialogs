package org.Cry_Legende.sHDialogs;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class NumberRuleTest {

    private static final NumberRule BANK = new NumberRule(List.of("tout", "all", "max"), "all", null, null);

    private static String value(NumberRule rule, String typed) {
        NumberRule.Reading reading = rule.read(typed);
        assertNull(reading.problem(), "« " + typed + " » devrait être lu");
        return reading.value();
    }

    private static NumberRule.Problem problem(NumberRule rule, String typed) {
        NumberRule.Reading reading = rule.read(typed);
        assertEquals("", reading.value());
        return reading.problem();
    }

    @Test
    void ecrituresDuJoueur() {
        assertEquals("1000000", value(BANK, "1 000 000"));
        assertEquals("1500000", value(BANK, "1,5M"));
        assertEquals("1500000", value(BANK, "1.5m"));
        assertEquals("50000", value(BANK, "50k"));
        assertEquals("50000", value(BANK, "50 000"));
        assertEquals("50000000", value(BANK, "50.000.000"));
        assertEquals("2000000000", value(BANK, "2md"));
        assertEquals("2000000000", value(BANK, "2Md"));
        assertEquals("50000", value(BANK, "  50000  "));
        assertEquals("1234.5", value(BANK, "1 234,50"));
    }

    @Test
    void motsTout() {
        assertEquals("all", value(BANK, "tout"));
        assertEquals("all", value(BANK, "TOUT"));
        assertEquals("all", value(BANK, "  Tout "));
        assertEquals("all", value(BANK, "all"));
        assertEquals("all", value(BANK, "MAX"));
        NumberRule accents = new NumberRule(List.of("Tout l'argent", "épuisé"), "*", null, null);
        assertEquals("*", value(accents, "tout l'argent"));
        assertEquals("*", value(accents, "epuise"));
        assertEquals(NumberRule.Problem.INVALID, problem(BANK, "toute"));
    }

    @Test
    void sansMotsToutUnMotNEstPasUnNombre() {
        NumberRule plain = new NumberRule(List.of(), "", null, null);
        assertEquals(NumberRule.Problem.INVALID, problem(plain, "tout"));
    }

    @Test
    void refus() {
        assertEquals(NumberRule.Problem.INVALID, problem(BANK, "abc"));
        assertEquals(NumberRule.Problem.INVALID, problem(BANK, "-5"));
        assertEquals(NumberRule.Problem.INVALID, problem(BANK, "0"));
        assertEquals(NumberRule.Problem.INVALID, problem(BANK, "6e6"));
        assertEquals(NumberRule.Problem.INVALID, problem(BANK, "12 ; op"));
        assertEquals(NumberRule.Problem.INVALID, problem(BANK, "1b"));
        assertEquals(NumberRule.Problem.EMPTY, problem(BANK, ""));
        assertEquals(NumberRule.Problem.EMPTY, problem(BANK, "   "));
        assertEquals(NumberRule.Problem.EMPTY, problem(BANK, null));
    }

    @Test
    void limites() {
        NumberRule bounded = new NumberRule(List.of("tout"), "all", new BigDecimal("1000"), new BigDecimal("5000000"));
        assertEquals("1000", value(bounded, "1k"));
        assertEquals("5000000", value(bounded, "5M"));
        assertEquals(NumberRule.Problem.TOO_SMALL, problem(bounded, "999"));
        assertEquals(NumberRule.Problem.TOO_BIG, problem(bounded, "5 000 001"));
        assertEquals(NumberRule.Problem.TOO_BIG, problem(bounded, "2md"));
        assertEquals("all", value(bounded, "tout"), "tout n'est pas soumis à min et max");
    }

    @Test
    void plafondSansMax() {
        assertEquals("1000000000000000", value(BANK, "1000000md"));
        assertEquals(NumberRule.Problem.TOO_BIG, problem(BANK, "1000001md"));
        assertEquals(NumberRule.Problem.TOO_BIG, problem(BANK, "9".repeat(60)));
        assertEquals(NumberRule.CEILING, BANK.limit());
    }

    @Test
    void entierSiRondSinonDeuxDecimales() {
        assertEquals("12", value(BANK, "12,00"));
        assertEquals("12.5", value(BANK, "12,5"));
        assertEquals("12.34", value(BANK, "12,3456"));
        assertEquals("12349", value(BANK, "12,349"), "trois chiffres après la virgule = milliers");
    }
}
