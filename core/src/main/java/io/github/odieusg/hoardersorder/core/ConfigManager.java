package io.github.odieusg.hoardersorder.core;

import org.tomlj.Toml;
import org.tomlj.TomlArray;
import org.tomlj.TomlParseResult;
import org.tomlj.TomlTable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class ConfigManager {
    /** Settings live in one TOML section, so this file can later sit beside other features' sections. */
    public static final String SECTION = "stacking";
    private static final Map<String, Setting> SETTINGS = createSettings();

    private final Path file;
    private Map<String, Object> values = defaults();
    private String loadError;

    public ConfigManager(Path file) {
        this.file = Objects.requireNonNull(file, "file");
    }

    /**
     * Loads the config file, or writes it with defaults if it doesn't exist.
     * Never throws: if the file can't be read or parsed, the defaults are used,
     * the file is left untouched, and the error message is returned (and kept
     * until a successful reload) so the caller can log it.
     *
     * @return null when the config loaded cleanly, otherwise the error message
     */
    public synchronized String loadOrCreate() {
        values = defaults();
        loadError = null;
        try {
            if (!Files.exists(file)) {
                write(values);
                return null;
            }
            ParsedConfig parsed = parse(readText());
            if (parsed.missingKeys()) {
                write(parsed.values());
            }
            values = parsed.values();
            return null;
        } catch (ConfigException | IOException exception) {
            values = defaults();
            loadError = exception.getMessage() + " (" + file.toAbsolutePath() + ")";
            return loadError;
        }
    }

    /** The error from the last failed load, or null when the config is fine. */
    public synchronized String loadError() {
        return loadError;
    }

    public synchronized Object set(String key, String rawValue) throws IOException, ConfigException {
        Setting setting = SETTINGS.get(key);
        if (setting == null) {
            throw new ConfigException("Unknown config key: " + key);
        }

        if (loadError != null) {
            throw new ConfigException("The config file has errors: " + loadError
                    + ". Fix it and run reload before changing values.");
        }
        Object newValue = parseCommandValue(setting, rawValue);
        Map<String, Object> updated = new LinkedHashMap<>(values);
        updated.put(key, newValue);
        write(updated);
        values = Collections.unmodifiableMap(updated);
        return newValue;
    }

    public synchronized int reload() throws IOException, ConfigException {
        ParsedConfig parsed = parse(readText());
        int changed = 0;
        for (String key : SETTINGS.keySet()) {
            if (!Objects.equals(values.get(key), parsed.values().get(key))) {
                changed++;
            }
        }
        if (parsed.missingKeys()) {
            write(parsed.values());
        }
        values = parsed.values();
        loadError = null;
        return changed;
    }

    public synchronized Object get(String key) {
        if (!SETTINGS.containsKey(key)) {
            throw new IllegalArgumentException("Unknown config key: " + key);
        }
        return values.get(key);
    }

    public static List<String> keys() {
        return List.copyOf(SETTINGS.keySet());
    }

    public static String displayValue(Object value) {
        if (value instanceof List<?> list) {
            return formatArray(list);
        }
        return String.valueOf(value);
    }

    private String readText() throws IOException {
        String text = Files.readString(file, StandardCharsets.UTF_8);
        // Some Windows editors save "UTF-8 with BOM"; the BOM is not valid TOML.
        if (!text.isEmpty() && text.charAt(0) == '\uFEFF') {
            text = text.substring(1);
        }
        return text;
    }

    private ParsedConfig parse(String content) throws ConfigException {
        TomlParseResult parsed = Toml.parse(content);
        if (!parsed.errors().isEmpty()) {
            throw new ConfigException("Invalid TOML: " + parsed.errors().get(0));
        }
        Object section = parsed.get(SECTION);
        if (section != null && !(section instanceof TomlTable)) {
            throw new ConfigException("Invalid type for section [" + SECTION + "]: expected a TOML table.");
        }

        Map<String, Object> parsedValues = defaults();
        boolean missingKeys = false;
        for (Map.Entry<String, Setting> entry : SETTINGS.entrySet()) {
            String key = entry.getKey();
            Object rawValue = parsed.get(key);
            if (rawValue == null) {
                missingKeys = true;
                continue;
            }
            parsedValues.put(key, validate(entry.getValue(), rawValue));
        }
        return new ParsedConfig(Collections.unmodifiableMap(parsedValues), missingKeys);
    }

    private Object parseCommandValue(Setting setting, String rawValue) throws ConfigException {
        Object parsed;
        switch (setting.kind()) {
            case BOOLEAN -> {
                if (!rawValue.equals("true") && !rawValue.equals("false")) {
                    throw wrongType(setting, "a boolean (true or false)");
                }
                parsed = Boolean.valueOf(rawValue);
            }
            case INTEGER -> {
                try {
                    parsed = Long.valueOf(rawValue);
                } catch (NumberFormatException exception) {
                    throw wrongType(setting, "a whole number");
                }
            }
            case CHOICE -> parsed = rawValue;
            case STRING_LIST -> {
                TomlParseResult listResult = Toml.parse("value = " + rawValue);
                if (!listResult.errors().isEmpty()) {
                    throw new ConfigException("Invalid value for " + setting.key() + ": " + listResult.errors().get(0));
                }
                return validate(setting, listResult.getArray("value"));
            }
            default -> throw new IllegalStateException("Unsupported config value kind");
        }
        return validate(setting, parsed);
    }

    private Object validate(Setting setting, Object value) throws ConfigException {
        switch (setting.kind()) {
            case BOOLEAN -> {
                if (!(value instanceof Boolean)) {
                    throw wrongType(setting, "a boolean");
                }
            }
            case INTEGER -> {
                if (!(value instanceof Long number)) {
                    throw wrongType(setting, "a whole number");
                }
                if (number < setting.minimum() || number > setting.maximum()) {
                    throw new ConfigException("Value for " + setting.key() + " must be between "
                            + setting.minimum() + " and " + setting.maximum() + ".");
                }
            }
            case CHOICE -> {
                if (!(value instanceof String choice)) {
                    throw wrongType(setting, "a string choice");
                }
                if (!setting.choices().contains(choice)) {
                    throw new ConfigException("Invalid value for " + setting.key() + ": " + choice
                            + ". Expected one of: " + String.join(", ", setting.choices()) + ".");
                }
            }
            case STRING_LIST -> {
                if (!(value instanceof TomlArray array)) {
                    throw wrongType(setting, "a list of item ids");
                }
                List<String> strings = new ArrayList<>();
                for (int index = 0; index < array.size(); index++) {
                    Object item = array.get(index);
                    if (!(item instanceof String id)) {
                        throw new ConfigException("Every item in " + setting.key() + " must be an item id string.");
                    }
                    if (!id.matches("[a-z0-9_.-]+:[a-z0-9/._-]+")) {
                        throw new ConfigException("Invalid item id in " + setting.key() + ": " + id);
                    }
                    strings.add(id);
                }
                return List.copyOf(strings);
            }
            default -> throw new IllegalStateException("Unsupported config value kind");
        }
        return value;
    }

    private ConfigException wrongType(Setting setting, String expected) {
        return new ConfigException("Invalid type for " + setting.key() + ": expected " + expected + ".");
    }

    private void write(Map<String, Object> updated) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        Files.createDirectories(parent);
        Path temporary = Files.createTempFile(parent, file.getFileName().toString(), ".tmp");
        try {
            Files.writeString(temporary, serialize(updated), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private String serialize(Map<String, Object> currentValues) {
        StringBuilder output = new StringBuilder("[").append(SECTION).append("]\n");
        for (Setting setting : SETTINGS.values()) {
            output.append("# ").append(setting.comment()).append('\n')
                    .append(setting.shortName()).append(" = ")
                    .append(formatTomlValue(currentValues.get(setting.key())))
                    .append("\n\n");
        }
        return output.toString();
    }

    private static String formatTomlValue(Object value) {
        if (value instanceof String string) {
            return "\"" + string.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
        }
        if (value instanceof List<?> list) {
            return formatArray(list);
        }
        return String.valueOf(value);
    }

    private static String formatArray(List<?> values) {
        List<String> formatted = new ArrayList<>();
        for (Object value : values) {
            formatted.add(formatTomlValue(value));
        }
        return "[" + String.join(", ", formatted) + "]";
    }

    private static Map<String, Object> defaults() {
        Map<String, Object> defaults = new LinkedHashMap<>();
        for (Setting setting : SETTINGS.values()) {
            defaults.put(setting.key(), setting.defaultValue());
        }
        return defaults;
    }

    private static Map<String, Setting> createSettings() {
        Map<String, Setting> settings = new LinkedHashMap<>();
        addBoolean(settings, "enable_pristine_gear_stacking", true,
                "Let undamaged, unnamed, unenchanted gear (tools, weapons, armor, elytra, shields) stack.");
        addInteger(settings, "pristine_gear_max_stack", 16, 1, 99, "Stack size for pristine gear (1 to 99).");
        addBoolean(settings, "allow_matching_enchanted_stacking", false,
                "Also stack gear whose enchantments match exactly (still undamaged, unnamed, never in an anvil).");
        addBoolean(settings, "enable_empty_shulker_stacking", true,
                "Let empty, unnamed shulker boxes of the same colour stack.");
        addInteger(settings, "empty_shulker_max_stack", 64, 1, 99, "Stack size for empty shulker boxes (1 to 99).");
        addBoolean(settings, "enable_enchanted_book_stacking", true,
                "Let enchanted books with exactly the same enchantments and levels stack (unnamed, never in an anvil).");
        addInteger(settings, "enchanted_book_max_stack", 16, 1, 99, "Stack size for enchanted books (1 to 99).");
        addBoolean(settings, "enable_empty_minecart_stacking", true,
                "Let minecarts stack (plain, chest, hopper, TNT, furnace, command block; each type with its own), "
                        + "and the items in extra_item_ids.");
        addInteger(settings, "empty_minecart_max_stack", 16, 1, 99,
                "Stack size for minecarts and extra_item_ids items (1 to 99).");
        addKind(settings, "book_and_quill", "blank books and quills");
        addKind(settings, "potion", "potions, splash and lingering potions with the same potion and effects");
        addKind(settings, "stew", "mushroom stew, beetroot soup, rabbit stew and suspicious stew with the same effects");
        addKind(settings, "cake", "cakes");
        addKind(settings, "filled_bucket", "water, lava, milk, powder snow and mob buckets holding the same thing");
        addKind(settings, "boat", "boats, rafts and chest boats of the same wood");
        addKind(settings, "horse_gear", "saddles and horse armor");
        addKind(settings, "bed", "beds of the same colour");
        addKind(settings, "totem", "totems of undying");
        addKind(settings, "music_disc", "music discs of the same song");
        addKind(settings, "goat_horn", "goat horns with the same sound");
        addKind(settings, "spyglass", "spyglasses");
        addList(settings, "blacklist_item_ids", List.of(), "Item ids that never stack, for modpack compatibility.");
        addList(settings, "extra_item_ids", List.of(),
                "Other unstackable item ids (for example unlinked redstone parts from mods) that stack while untouched.");
        addInteger(settings, "check_interval_ticks", 1, 1, 200,
                "Ticks between checks of player inventories and open containers (1 = every tick).");
        return Collections.unmodifiableMap(settings);
    }

    /** An on/off key and a stack size key for one kind of item, both defaulting to stacking 16. */
    private static void addKind(Map<String, Setting> settings, String name, String what) {
        addBoolean(settings, "enable_" + name + "_stacking", true, "Let " + what + " stack (unnamed, unchanged).");
        addInteger(settings, name + "_max_stack", 16, 1, 99, "Stack size for " + what + " (1 to 99).");
    }

    private static void addBoolean(Map<String, Setting> settings, String name, boolean value, String comment) {
        add(settings, new Setting(SECTION + "." + name, name, Kind.BOOLEAN, value, 0, 0, Set.of(), comment));
    }

    private static void addInteger(
            Map<String, Setting> settings, String name, long value, long minimum, long maximum, String comment
    ) {
        add(settings, new Setting(SECTION + "." + name, name, Kind.INTEGER, value, minimum, maximum, Set.of(), comment));
    }

    private static void addChoice(
            Map<String, Setting> settings, String name, String value, Set<String> choices, String comment
    ) {
        add(settings, new Setting(SECTION + "." + name, name, Kind.CHOICE, value, 0, 0, choices, comment));
    }

    private static void addList(Map<String, Setting> settings, String name, List<String> value, String comment) {
        add(settings, new Setting(SECTION + "." + name, name, Kind.STRING_LIST, value, 0, 0, Set.of(), comment));
    }

    private static void add(Map<String, Setting> settings, Setting setting) {
        settings.put(setting.key(), setting);
    }

    private enum Kind {
        BOOLEAN,
        INTEGER,
        CHOICE,
        STRING_LIST
    }

    private record Setting(
            String key,
            String shortName,
            Kind kind,
            Object defaultValue,
            long minimum,
            long maximum,
            Set<String> choices,
            String comment
    ) {
    }

    private record ParsedConfig(Map<String, Object> values, boolean missingKeys) {
    }
}
