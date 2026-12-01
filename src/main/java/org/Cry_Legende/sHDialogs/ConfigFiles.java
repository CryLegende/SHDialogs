package org.Cry_Legende.sHDialogs;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.function.Consumer;

/**
 * Lecture de config.yml pour le démarrage (bootstrap), avant que le plugin lui-même n'existe : copie le fichier par défaut
 * s'il manque, y ajoute les options nouvelles du jar ({@link FusionYaml}, comme {@link FichierConfig} une fois le plugin
 * démarré) et le rend avec les valeurs du jar par défaut.
 */
final class ConfigFiles {

    /** Sections de config.yml dont les entrées sont celles du serveur : les exemples du jar n'y sont jamais ajoutés. */
    static final String[] CONTENUS = {"menu.boutons", "dialogues"};

    private ConfigFiles() {
    }

    /**
     * Lit config.yml en mode strict (une erreur de syntaxe est levée), complété des options nouvelles du jar.
     */
    static YamlConfiguration load(Path dataDirectory, Consumer<String> info, Consumer<String> warn)
            throws IOException, InvalidConfigurationException {
        Files.createDirectories(dataDirectory);
        Path file = dataDirectory.resolve("config.yml");
        String jar;
        try (InputStream in = ConfigFiles.class.getResourceAsStream("/config.yml")) {
            if (in == null) {
                throw new IOException("config.yml absent du jar");
            }
            jar = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        if (!Files.exists(file)) {
            Files.writeString(file, jar, StandardCharsets.UTF_8);
        }
        String texte = Files.readString(file, StandardCharsets.UTF_8);
        if (!texte.isEmpty() && texte.charAt(0) == '﻿') {
            texte = texte.substring(1);
        }
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(texte);

        FusionYaml.Resultat fusion = FusionYaml.completer(texte, jar, Arrays.asList(CONTENUS));
        if (fusion.erreur != null) {
            warn.accept("config.yml : options nouvelles non ajoutées (" + fusion.erreur + "), leurs valeurs du jar s'appliquent.");
        } else if (!fusion.ajouts.isEmpty()) {
            try {
                Files.writeString(file, fusion.texte, StandardCharsets.UTF_8,
                        StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
                config = new YamlConfiguration();
                config.loadFromString(fusion.texte);
                info.accept("config.yml : " + fusion.ajouts.size() + " option(s) ajoutée(s) : " + String.join(", ", fusion.ajouts));
            } catch (IOException e) {
                warn.accept("config.yml : écriture impossible (" + e.getMessage() + "), les valeurs du jar s'appliquent aux options nouvelles.");
            }
        }

        YamlConfiguration defauts = new YamlConfiguration();
        defauts.loadFromString(jar);
        config.setDefaults(defauts);
        return config;
    }
}
