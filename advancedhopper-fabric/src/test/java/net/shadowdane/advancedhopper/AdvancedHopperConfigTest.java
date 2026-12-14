package net.shadowdane.advancedhopper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class AdvancedHopperConfigTest {
    private static final List<Integer> DEFAULTS = List.of(4, 8, 16, 32, 64);

    @TempDir Path directory;

    private Path file() {
        return directory.resolve("advanced_hopper.toml");
    }

    @Test
    void firstLaunchCreatesDefaultConfig() {
        assertEquals(DEFAULTS, AdvancedHopperConfig.load(directory));
        assertTrue(Files.isRegularFile(file()));
    }

    @Test
    void savingAppliesImmediatelyAndSurvivesReload() throws IOException {
        AdvancedHopperConfig.load(directory);
        var limits = List.of(1, 64, 7, 13, 45);
        AdvancedHopperConfig.saveTransferLimits(directory, limits);
        for (int tier = 1; tier <= 5; tier++) {
            assertEquals(limits.get(tier - 1), AdvancedHopperConfig.transferLimit(tier));
        }
        assertEquals(limits, AdvancedHopperConfig.load(directory));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "65", "-1", "3.5", "\"8\""})
    void invalidTierFallsBackWithoutDiscardingOtherTiers(String value) throws IOException {
        Files.writeString(file(), "[StackUpgrade]\nstack_upgrade_1 = 9\nstack_upgrade_2 = " + value);
        assertEquals(List.of(9, 8, 16, 32, 64), AdvancedHopperConfig.load(directory));
    }

    @ParameterizedTest
    @ValueSource(strings = {"[broken", "StackUpgrade = false",
            "[General]\nconfigVersion = 99\n[StackUpgrade]\nstack_upgrade_1 = 9"})
    void unreadableOrUnsupportedConfigIsPreserved(String input) throws IOException {
        Files.writeString(file(), input);
        assertEquals(DEFAULTS, AdvancedHopperConfig.load(directory));
        assertEquals(input, Files.readString(file()));
    }

    @Test
    void rejectedSavesLeaveFileIntact() throws IOException {
        AdvancedHopperConfig.load(directory);
        String original = Files.readString(file());
        for (var invalid : List.of(List.of(1, 2), List.of(0, 2, 3, 4, 5), List.of(1, 2, 3, 4, 65))) {
            assertThrows(IllegalArgumentException.class,
                    () -> AdvancedHopperConfig.saveTransferLimits(directory, invalid));
            assertEquals(original, Files.readString(file()));
        }
    }
}
