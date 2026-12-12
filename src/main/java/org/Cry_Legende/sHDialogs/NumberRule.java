package org.Cry_Legende.sHDialogs;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Règles d'un champ « nombre » (champ.type: nombre) : les mots qui valent « tout » et la valeur qu'ils donnent, le plus petit et
 * le plus grand nombre permis (null : pas de limite choisie). {@link #read} lit ce que le joueur a tapé et rend ce qui entre dans
 * {saisie} : un nombre sans séparateur (entier s'il est rond, sinon 2 décimales au plus, avec un point) ou la valeur de « tout ».
 */
record NumberRule(List<String> allWords, String allValue, BigDecimal min, BigDecimal max) {

    /** Plus grand nombre lu quand aucun max n'est choisi. */
    static final BigDecimal CEILING = new BigDecimal("1000000000000000");

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");

    enum Problem {
        /** Rien d'écrit. */
        EMPTY,
        /** Ne se lit pas comme un nombre positif. */
        INVALID,
        /** Plus petit que min. */
        TOO_SMALL,
        /** Plus grand que max (ou que le plafond). */
        TOO_BIG
    }

    /**
     * Ce que donne la lecture : la valeur pour {saisie}, ou la raison du refus.
     */
    record Reading(String value, Problem problem) {

        static Reading ok(String value) {
            return new Reading(value, null);
        }

        static Reading refused(Problem problem) {
            return new Reading("", problem);
        }
    }

    NumberRule {
        allWords = List.copyOf(allWords);
    }

    /** Le plus grand nombre permis : max, ou le plafond. */
    BigDecimal limit() {
        return max != null ? max : CEILING;
    }

    Reading read(String raw) {
        String typed = raw == null ? "" : raw.strip();
        if (typed.isEmpty()) {
            return Reading.refused(Problem.EMPTY);
        }
        String word = fold(typed);
        for (String candidate : allWords) {
            if (word.equals(fold(candidate))) {
                return Reading.ok(allValue);
            }
        }
        BigDecimal value = Montants.lire(typed, null);
        if (value == null) {
            return Reading.refused(Problem.INVALID);
        }
        if (min != null && value.compareTo(min) < 0) {
            return Reading.refused(Problem.TOO_SMALL);
        }
        if (value.compareTo(limit()) > 0) {
            return Reading.refused(Problem.TOO_BIG);
        }
        return Reading.ok(Montants.brut(value));
    }

    /** Minuscules, sans accents, espaces multiples réduits à un : « Tout », « TOUT » et « tout » se valent. */
    private static String fold(String text) {
        String lower = text.strip().toLowerCase(Locale.ROOT);
        String plain = MARKS.matcher(Normalizer.normalize(lower, Normalizer.Form.NFD)).replaceAll("");
        return plain.replaceAll("\\s+", " ");
    }
}
