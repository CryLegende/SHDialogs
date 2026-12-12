package org.Cry_Legende.sHDialogs;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Lecture du champ « nombre » dans un dialogue, et texte du joueur cité dans un message.
 */
class ChampNombreTest {

    private static final String BASE = """
            banque:
              titre: ['&fBanque']
              champ:
            %s
              boutons:
                valider:
                  libelle: '&aValider'
                  commande: 'is deposit {saisie}'
                retour:
                  libelle: '&fRetour'
                  commande: 'is'
            """;

    private static DialogueConfig.Loaded read(String champ, List<String> warnings) throws InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(BASE.formatted(champ.indent(4).stripTrailing()));
        return DialogueConfig.readAll(List.of(new DialogueConfig.Source("banque.yml", (ConfigurationSection) yaml)), "", warnings::add);
    }

    @Test
    void champNombreComplet() throws Exception {
        List<String> warnings = new ArrayList<>();
        DialogueConfig.Loaded loaded = read("""
                type: nombre
                libelle: '&7Montant'
                mots-tout: [tout, all, max]
                valeur-tout: all
                min: 1000
                max: 2md
                longueur-max: 20""", warnings);
        assertTrue(warnings.isEmpty(), warnings.toString());
        DialogueConfig.Field field = loaded.dialogues().get("banque").field();
        assertNotNull(field);
        assertTrue(field.isNumber());
        assertEquals(20, field.maxLength());
        NumberRule rule = field.number();
        assertEquals(List.of("tout", "all", "max"), rule.allWords());
        assertEquals("all", rule.allValue());
        assertEquals(0, new BigDecimal("1000").compareTo(rule.min()));
        assertEquals(0, new BigDecimal("2000000000").compareTo(rule.max()));
    }

    @Test
    void champTexteParDefaut() throws Exception {
        List<String> warnings = new ArrayList<>();
        DialogueConfig.Field field = read("libelle: '&7Nom'", warnings).dialogues().get("banque").field();
        assertTrue(warnings.isEmpty(), warnings.toString());
        assertNotNull(field);
        assertEquals(false, field.isNumber());
        assertEquals(DialogueConfig.DEFAULT_INPUT_LENGTH, field.maxLength());
    }

    @Test
    void boutonQuiUtiliseLaSaisie() throws Exception {
        DialogueConfig dialogue = read("type: nombre", new ArrayList<>()).dialogues().get("banque");
        assertTrue(dialogue.button("valider").usesInput());
        assertEquals(false, dialogue.button("retour").usesInput());
    }

    @Test
    void refusDuDialogue() throws Exception {
        assertRefused("type: nom", "inconnu");
        assertRefused("type: nombre\nmots-tout: [tout]", "valeur-tout");
        assertRefused("type: nombre\nvaleur-tout: all", "mots-tout");
        assertRefused("type: nombre\nmin: abc", "champ.min");
        assertRefused("type: nombre\nmax: -4", "champ.max");
        assertRefused("type: nombre\nmin: 10\nmax: 5", "min est plus grand que max");
        assertRefused("type: nombre\nmax: 2000000md", "dépasse");
        assertRefused("libelle: x\nmin: 5", "ne servent qu'avec type: nombre");
    }

    private static void assertRefused(String champ, String cause) throws Exception {
        List<String> warnings = new ArrayList<>();
        DialogueConfig.Loaded loaded = read(champ, warnings);
        assertNull(loaded.dialogues().get("banque"), champ);
        assertTrue(warnings.stream().anyMatch(w -> w.contains(cause)), champ + " -> " + warnings);
    }

    @Test
    void texteDuJoueurCiteDansUnMessage() {
        assertEquals("1,5M", Texts.displayInput("1,5M", 40));
        assertEquals("4abc", Texts.displayInput("&4abc", 40), "le & est retiré : le 4 n'est plus un code couleur");
        assertEquals("cabc", Texts.displayInput("§cabc", 40));
        assertEquals("a b", Texts.displayInput("  a \t\n  b ", 40));
        assertEquals("12 ; op", Texts.displayInput("12 ; op", 40));
        assertEquals("abcd…", Texts.displayInput("abcdefgh", 4));
        assertEquals("", Texts.displayInput(null, 40));
    }
}
