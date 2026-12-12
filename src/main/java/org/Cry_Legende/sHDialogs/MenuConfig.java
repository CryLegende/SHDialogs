package org.Cry_Legende.sHDialogs;

import net.kyori.adventure.key.Key;
import org.bukkit.configuration.ConfigurationSection;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Menu SkyHand tel que décrit par la section « menu » de config.yml.
 * <p>
 * Lu deux fois : au démarrage du serveur (pour construire le dialogue du registre, qui ne change plus ensuite) et à chaque
 * rechargement (pour retrouver la commande de chaque bouton au moment du clic).
 */
record MenuConfig(boolean enabled, boolean pauseScreen, boolean quickActions, List<String> title, String buttonTitle,
                  List<String> text, int columns, int buttonWidth, String closeLabel, List<Button> buttons) {

    /**
     * Une ligne de « commande » d'un bouton : commande lancée par le joueur (sans préfixe, ou [player]), par la console
     * ([console], dialogues de la section « dialogues » seulement), ou message envoyé au joueur ([message]).
     */
    record Action(Kind kind, String text) {
        enum Kind {
            PLAYER, CONSOLE, MESSAGE
        }
    }

    /**
     * Ce qu'un bouton de dialogue exige avant de lancer ses commandes : des objets dans l'inventaire et des conditions. Si tout
     * est réuni, les objets sont retirés puis les commandes du bouton sont lancées ; sinon seules les lignes de refus le sont.
     */
    record Requirement(List<ItemRequirement.Item> items, List<Condition> conditions, List<Action> refusal) {
    }

    /**
     * Un bouton : des actions (commandes, messages), une adresse web, ou rien (bouton « fermer » : le client referme le dialogue).
     * Un bouton de dialogue peut avoir une exigence (null sans).
     */
    record Button(String id, String label, List<String> tooltip, List<Action> actions, String url, String permission, boolean close,
                  Requirement requirement) {

        Button(String id, String label, List<String> tooltip, List<Action> actions, String url, String permission, boolean close) {
            this(id, label, tooltip, actions, url, permission, close, null);
        }

        boolean isUrl() {
            return url != null;
        }

        /**
         * Au moins une commande lancée par la console, dans les commandes du bouton ou dans ses lignes de refus.
         */
        boolean hasConsole() {
            return actions.stream().anyMatch(action -> action.kind() == Action.Kind.CONSOLE)
                    || (requirement != null && requirement.refusal().stream().anyMatch(action -> action.kind() == Action.Kind.CONSOLE));
        }

        /**
         * Une commande, un message, une condition ou une ligne de refus du bouton contient {saisie} : le bouton a besoin du
         * texte tapé dans le champ du dialogue.
         */
        boolean usesInput() {
            if (actions.stream().anyMatch(action -> Texts.hasInput(action.text()))) {
                return true;
            }
            if (requirement == null) {
                return false;
            }
            return requirement.refusal().stream().anyMatch(action -> Texts.hasInput(action.text()))
                    || requirement.conditions().stream().anyMatch(c -> Texts.hasInput(c.left()) || Texts.hasInput(c.right()));
        }

        /**
         * Clé envoyée par le client au clic (boutons de commande seulement) : menu/&lt;id&gt; pour le menu SkyHand.
         */
        Key clickKey() {
            return clickKey("menu");
        }

        /**
         * Même clé pour un autre parent, par exemple dialogue/&lt;dialogue&gt; (voir {@link DialogueConfig}).
         */
        Key clickKey(String scope) {
            return Key.key("shdialogs", scope + "/" + id);
        }
    }

    private static final Pattern ID = Pattern.compile("[a-z0-9_-]{1,40}");
    static final int MAX_COMMAND_LENGTH = 200;
    /** Une commande console n'a pas la limite du chat : objets avec composants, longues commandes vanilla. */
    static final int MAX_CONSOLE_COMMAND_LENGTH = 2000;
    static final int MAX_MESSAGE_LENGTH = 512;

    static MenuConfig read(ConfigurationSection root, Consumer<String> warn) {
        ConfigurationSection menu = root.getConfigurationSection("menu");
        if (menu == null) {
            return disabled();
        }
        List<Button> buttons = readButtons(menu.getConfigurationSection("boutons"), warn, false);
        // le menu s'ouvre depuis l'écran Échap sans passer par le serveur : un bouton [console] y servirait à tous, à tout moment
        buttons.removeIf(button -> {
            if (button.hasConsole()) {
                warn.accept("Bouton « " + button.id() + " » du menu ignoré : [console] est réservé aux dialogues de la section dialogues.");
                return true;
            }
            return false;
        });
        boolean enabled = menu.getBoolean("actif", true);
        if (enabled && buttons.isEmpty()) {
            warn.accept("Menu SkyHand ignoré : aucun bouton valide dans menu.boutons.");
            enabled = false;
        }
        return new MenuConfig(enabled, menu.getBoolean("ecran-echap", true), menu.getBoolean("actions-rapides", true),
                Texts.lineList(menu, "titre", List.of("&7&l« &e&lSkyHand &8&l»", "&fMenu du serveur")), menu.getString("titre-bouton", "&eMenu SkyHand"),
                menu.getStringList("texte"), clamp(menu.getInt("colonnes", 2), 1, 4), clamp(menu.getInt("largeur-bouton", 150), 20, 1024),
                menu.getString("bouton-fermer", "&c⤾ &fFermer"), List.copyOf(buttons));
    }

    private static MenuConfig disabled() {
        return new MenuConfig(false, false, false, List.of(), "", List.of(), 1, 150, "", List.of());
    }

    /**
     * Les boutons actifs et valides d'une section « boutons » (menu ou dialogue), dans l'ordre du fichier. Les exigences
     * (exige) ne sont lues que pour un dialogue : le menu est lu au démarrage, avant que les objets du serveur n'existent.
     */
    static List<Button> readButtons(ConfigurationSection section, Consumer<String> warn, boolean requirements) {
        List<Button> buttons = new ArrayList<>();
        if (section == null) {
            return buttons;
        }
        for (String id : section.getKeys(false)) {
            ConfigurationSection b = section.getConfigurationSection(id);
            if (b == null || !b.getBoolean("actif", true)) {
                continue;
            }
            Button button = readButton(id, b, warn, requirements);
            if (button != null) {
                buttons.add(button);
            }
        }
        return buttons;
    }

    /**
     * Lit exige : objets (« MATERIAL:quantité », « #tag:quantité »), si (conditions) et refus (lignes lancées si l'exigence n'est
     * pas remplie). Null, après l'avoir signalé, si elle est invalide ou vide.
     */
    private static Requirement readRequirement(String id, ConfigurationSection e, Consumer<String> warn) {
        Consumer<String> problem = message -> warn.accept("Bouton « " + id + " » ignoré : exige : " + message);
        List<ItemRequirement.Item> items = new ArrayList<>();
        for (String line : Texts.lineList(e, "objets", List.of())) {
            ItemRequirement.Item item = ItemRequirement.parse(line, problem);
            if (item == null) {
                return null;
            }
            items.add(item);
        }
        List<Condition> conditions = Condition.readAll(e, "si", problem);
        if (conditions == null) {
            return null;
        }
        List<Action> refusal = new ArrayList<>();
        for (String line : Texts.lineList(e, "refus", List.of())) {
            Action action = readAction(line);
            if (action == null) {
                problem.accept("ligne de refus invalide : " + line);
                return null;
            }
            refusal.add(action);
        }
        if (items.isEmpty() && conditions.isEmpty()) {
            problem.accept("ni objets ni si.");
            return null;
        }
        return new Requirement(List.copyOf(items), conditions, List.copyOf(refusal));
    }

    private static Button readButton(String id, ConfigurationSection b, Consumer<String> warn, boolean requirements) {
        if (!ID.matcher(id).matches()) {
            warn.accept("Bouton « " + id + " » ignoré : l'identifiant doit contenir seulement a-z, 0-9, _ et - (40 caractères au plus).");
            return null;
        }
        String label = b.getString("libelle");
        if (label == null || label.isBlank()) {
            warn.accept("Bouton « " + id + " » ignoré : libelle manquant.");
            return null;
        }
        List<String> tooltip = b.getStringList("infobulle");
        String permission = b.getString("permission", "");
        List<String> lines = Texts.lineList(b, "commande", List.of());
        String url = b.getString("url", "");
        // « fermer » seul : le bouton ferme. Avec une commande ou une adresse, elle est lancée et le dialogue se ferme ensuite
        // de lui-même (sauf si elle en ouvre un autre)
        if (b.getBoolean("fermer", false) && lines.isEmpty() && url.isBlank()) {
            return new Button(id, label, tooltip, List.of(), null, "", true);
        }
        if (!url.isBlank()) {
            String checked = checkUrl(url.trim());
            if (checked == null) {
                warn.accept("Bouton « " + id + " » ignoré : url invalide (http ou https attendu) : " + url);
                return null;
            }
            return new Button(id, label, tooltip, List.of(), checked, permission == null ? "" : permission, false);
        }
        if (lines.isEmpty()) {
            warn.accept("Bouton « " + id + " » ignoré : commande manquante.");
            return null;
        }
        List<Action> actions = new ArrayList<>();
        for (String line : lines) {
            Action action = readAction(line);
            if (action == null) {
                warn.accept("Bouton « " + id + " » ignoré : commande invalide : " + line);
                return null;
            }
            actions.add(action);
        }
        Requirement requirement = null;
        if (b.isSet("exige")) {
            if (!requirements) {
                warn.accept("Bouton « " + id + " » du menu ignoré : exige est réservé aux dialogues de la section dialogues.");
                return null;
            }
            ConfigurationSection e = b.getConfigurationSection("exige");
            if (e == null) {
                warn.accept("Bouton « " + id + " » ignoré : exige doit être une section (objets, si, refus).");
                return null;
            }
            requirement = readRequirement(id, e, warn);
            if (requirement == null) {
                return null;
            }
        }
        return new Button(id, label, tooltip, List.copyOf(actions), null, permission == null ? "" : permission, false, requirement);
    }

    /**
     * Une ligne de « commande » : « [console] ... », « [player] ... », « [message] ... » ou une commande sans préfixe
     * (lancée par le joueur). Null si elle est vide, trop longue, sur plusieurs lignes ou si le préfixe est inconnu.
     */
    static Action readAction(String raw) {
        if (raw == null) {
            return null;
        }
        String line = raw.trim();
        Action.Kind kind = Action.Kind.PLAYER;
        if (line.startsWith("[")) {
            int end = line.indexOf(']');
            if (end < 0) {
                return null;
            }
            String prefix = line.substring(1, end).trim().toLowerCase(Locale.ROOT);
            kind = switch (prefix) {
                case "console" -> Action.Kind.CONSOLE;
                case "player" -> Action.Kind.PLAYER;
                case "message" -> Action.Kind.MESSAGE;
                default -> null;
            };
            if (kind == null) {
                return null;
            }
            line = line.substring(end + 1);
        }
        if (kind == Action.Kind.MESSAGE) {
            String text = line.trim();
            return text.isEmpty() || text.length() > MAX_MESSAGE_LENGTH || text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0
                    ? null : new Action(kind, text);
        }
        String command = cleanCommand(line, kind == Action.Kind.CONSOLE ? MAX_CONSOLE_COMMAND_LENGTH : MAX_COMMAND_LENGTH);
        return command == null ? null : new Action(kind, command);
    }

    /**
     * Commande sans le « / » initial, ou null si elle est vide, trop longue ou sur plusieurs lignes.
     */
    static String cleanCommand(String raw) {
        return cleanCommand(raw, MAX_COMMAND_LENGTH);
    }

    static String cleanCommand(String raw, int maxLength) {
        if (raw == null) {
            return null;
        }
        String command = raw.trim();
        while (command.startsWith("/")) {
            command = command.substring(1).trim();
        }
        if (command.isEmpty() || command.length() > maxLength || command.indexOf('\n') >= 0 || command.indexOf('\r') >= 0) {
            return null;
        }
        return command;
    }

    private static String checkUrl(String raw) {
        try {
            URI uri = new URI(raw);
            String scheme = uri.getScheme();
            if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https")) || uri.getHost() == null) {
                return null;
            }
            return uri.toString();
        } catch (java.net.URISyntaxException e) {
            return null;
        }
    }

    static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    Button button(String id) {
        for (Button button : buttons) {
            if (button.id().equals(id)) {
                return button;
            }
        }
        return null;
    }

    /**
     * Tout ce qui est figé dans le dialogue du registre. Si la signature change après un rechargement, l'aspect du menu
     * ne sera à jour qu'au prochain démarrage.
     */
    String signature() {
        StringBuilder sb = new StringBuilder();
        sb.append(enabled).append('|').append(pauseScreen).append('|').append(quickActions).append('|').append(title).append('|')
                .append(buttonTitle).append('|').append(text).append('|').append(columns).append('|').append(buttonWidth).append('|')
                .append(closeLabel);
        for (Button b : buttons) {
            sb.append('\n').append(b.id().toLowerCase(Locale.ROOT)).append('|').append(b.label()).append('|').append(b.tooltip())
                    .append('|').append(b.url()).append('|').append(b.close());
        }
        return sb.toString();
    }
}
