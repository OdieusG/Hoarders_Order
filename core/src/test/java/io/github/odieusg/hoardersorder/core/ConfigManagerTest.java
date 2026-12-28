package io.github.odieusg.hoardersorder.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigManagerTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void writesTheSpecDefaultsWithComments() throws Exception {
        Path file = temporaryDirectory.resolve("hoardersorder.toml");
        ConfigManager config = new ConfigManager(file);
        assertNull(config.loadOrCreate());

        String contents = Files.readString(file);
        assertTrue(contents.startsWith("[stacking]\n"));
        assertTrue(contents.contains("\nenable_pristine_gear_stacking = true\n"));
        assertTrue(contents.contains("\npristine_gear_max_stack = 16\n"));
        assertTrue(contents.contains("\nallow_matching_enchanted_stacking = false\n"));
        assertTrue(contents.contains("\nenable_empty_shulker_stacking = true\n"));
        assertTrue(contents.contains("\nempty_shulker_max_stack = 64\n"));
        assertTrue(contents.contains("\nenable_enchanted_book_stacking = true\n"));
        assertTrue(contents.contains("\nenchanted_book_max_stack = 16\n"));
        assertTrue(contents.contains("\nenable_empty_minecart_stacking = true\n"));
        assertTrue(contents.contains("\nempty_minecart_max_stack = 16\n"));
        assertTrue(contents.contains("\nblacklist_item_ids = []\n"));
        assertEquals(ConfigManager.keys().size(), contents.lines().filter(line -> line.startsWith("# ")).count());
    }

    @Test
    void setSavesToTheFileAndValidates() throws Exception {
        Path file = temporaryDirectory.resolve("hoardersorder.toml");
        ConfigManager config = new ConfigManager(file);
        config.loadOrCreate();

        config.set("stacking.pristine_gear_max_stack", "8");
        config.set("stacking.blacklist_item_ids", "[\"minecraft:elytra\"]");

        assertEquals(8L, config.get("stacking.pristine_gear_max_stack"));
        assertEquals(List.of("minecraft:elytra"), config.get("stacking.blacklist_item_ids"));
        assertTrue(Files.readString(file).contains("pristine_gear_max_stack = 8"));
        assertThrows(ConfigException.class, () -> config.set("stacking.pristine_gear_max_stack", "100"));
        assertThrows(ConfigException.class, () -> config.set("stacking.enable_empty_shulker_stacking", "yes"));
        assertThrows(ConfigException.class, () -> config.set("stacking.blacklist_item_ids", "[\"Not An Id\"]"));
        assertThrows(ConfigException.class, () -> config.set("stacking.nope", "1"));
    }

    @Test
    void loadsAFileWithABomAndReloadsChanges() throws Exception {
        Path file = temporaryDirectory.resolve("hoardersorder.toml");
        Files.writeString(file, "\uFEFF[stacking]\nempty_shulker_max_stack = 32\n");
        ConfigManager config = new ConfigManager(file);
        assertNull(config.loadOrCreate());
        assertEquals(32L, config.get("stacking.empty_shulker_max_stack"));

        Files.writeString(file, "[stacking]\nempty_shulker_max_stack = 16\nempty_minecart_max_stack = 4\n");
        assertEquals(2, config.reload());
        assertEquals(16L, config.get("stacking.empty_shulker_max_stack"));
    }

    @Test
    void aBrokenFileFallsBackToDefaultsAndBlocksSetUntilFixed() throws Exception {
        Path file = temporaryDirectory.resolve("hoardersorder.toml");
        String broken = "[stacking]\npristine_gear_max_stack = = 3\n";
        Files.writeString(file, broken);
        ConfigManager config = new ConfigManager(file);

        assertTrue(config.loadOrCreate() != null);
        assertEquals(16L, config.get("stacking.pristine_gear_max_stack"));
        assertEquals(broken, Files.readString(file));
        assertThrows(ConfigException.class, () -> config.set("stacking.pristine_gear_max_stack", "4"));

        Files.writeString(file, "[stacking]\npristine_gear_max_stack = 3\n");
        config.reload();
        assertNull(config.loadError());
        assertEquals(3L, config.get("stacking.pristine_gear_max_stack"));
    }
}
