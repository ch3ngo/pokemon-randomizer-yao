package com.uprfvx.random.yao;

/* Pokemon Randomizer YAO, GPL-3.0-or-later. Added 28/11/2026. */

import com.uprfvx.random.GameRandomizer;
import com.uprfvx.random.web.SettingsSchema;
import com.uprfvx.romio.newnds.NDSRom;
import com.uprfvx.romio.romhandlers.RomHandler;
import com.uprfvx.romio.romio.RomOpener;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.Map;
import java.util.ResourceBundle;

import static org.junit.jupiter.api.Assertions.*;

/** Saved-ROM verification for Gen 4 strict in-game level caps (SoulSilver & Platinum, EN & ES). */
class Gen4HardCapRomRandomizerTest {
    @TempDir
    Path temp;

    private static int decodeBl(byte[] buf, int off, int base) {
        int h1 = (buf[off] & 0xFF) | ((buf[off + 1] & 0xFF) << 8);
        int h2 = (buf[off + 2] & 0xFF) | ((buf[off + 3] & 0xFF) << 8);
        assertEquals(0xF000, h1 & 0xF800, "Not a Thumb BL hi halfword");
        assertEquals(0xF800, h2 & 0xF800, "Not a Thumb BL lo halfword");
        int hi = h1 & 0x7FF;
        if ((hi & 0x400) != 0) hi -= 0x800;
        int lo = h2 & 0x7FF;
        return base + off + 4 + (hi << 12) + (lo << 1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"SoulSilver (U).nds", "SoulSilver (S).nds", "Platinum (U).nds", "Platinum (S).nds"})
    void hardLevelCapsInstallAndSurviveSaveOnGen4(String name) throws Exception {
        String folder = System.getProperty("romsPath");
        Assumptions.assumeTrue(folder != null);
        File input = new File(folder, name);
        Assumptions.assumeTrue(input.isFile(), name);

        var opened = new RomOpener().openRomFile(input);
        assertTrue(opened.wasOpeningSuccessful(), name);
        RomHandler rom = opened.getRomHandler();
        assertTrue(rom.checkHardLevelCaps().available(), () -> name + ": " + rom.checkHardLevelCaps().reason());

        var settings = new SettingsSchema().build(Map.of(), -1, rom.getROMName());
        settings.getYaoSettings().setHardLevelCaps(true);
        settings.getYaoSettings().setCodePatchesAccepted(true);
        settings.getYaoSettings().setLevelModifierPercent(15);

        Path output = temp.resolve("caps_" + name);
        var result = new GameRandomizer(settings, null, rom,
                ResourceBundle.getBundle("com/uprfvx/random/gui/Bundle"), false)
                .randomize(output.toString(), new PrintStream(new ByteArrayOutputStream()), 28112026L);
        assertTrue(result.wasSaveSuccessful(), () -> name + ": " + result.getException());
        assertTrue(rom.isHardLevelCapsEnabled(), () -> name + ": " + settings.getYaoSettings().getRunNotes());
        assertTrue(rom.applyHardLevelCaps().applied());

        // Read back the saved NDS ROM and verify all 5 BL hooks point into ITCM (0x01FF8000+)
        NDSRom saved = new NDSRom(output.toString());
        try {
            byte[] arm9 = saved.getARM9();
            int arm9Base = saved.getARM9RamAddress();
            String code = saved.getCode();

            int candy1 = switch (code) {
                case "IPGE", "IPGS" -> 0x8FEE6;
                case "CPUE" -> 0x9656A;
                case "CPUS" -> 0x9660A;
                default -> throw new AssertionError("Unexpected code " + code);
            };
            int candy2 = switch (code) {
                case "IPGE", "IPGS" -> 0x90424;
                case "CPUE" -> 0x96AA6;
                case "CPUS" -> 0x96B46;
                default -> throw new AssertionError(code);
            };
            int itcmBase = decodeBl(arm9, candy1, arm9Base);
            assertTrue(itcmBase >= 0x01FF8000 && itcmBase < 0x02000000,
                    () -> name + ": candy1 target not in ITCM: 0x" + Integer.toHexString(itcmBase));
            assertEquals(itcmBase, decodeBl(arm9, candy2, arm9Base), name + ": candy2 mismatch");

            if (code.startsWith("IPG")) {
                assertEquals(itcmBase, decodeBl(arm9, 0x6C00C, arm9Base), name + ": daycare getLvl mismatch");
                assertEquals(itcmBase + 0x18, decodeBl(arm9, 0x6C032, arm9Base), name + ": daycare setExp mismatch");
                byte[] ov12 = saved.getOverlay(12);
                assertEquals(itcmBase + 0x60, decodeBl(ov12, 0xE220, saved.getOverlayAddress(12)), name + ": battle ov12 mismatch");
            } else {
                int dcLvl = code.equals("CPUE") ? 0x1570C : 0x1575C;
                int dcExp = code.equals("CPUE") ? 0x15732 : 0x15782;
                int btOff = code.equals("CPUE") ? 0xDF7C : 0xE084;
                byte[] ov05 = saved.getOverlay(5);
                byte[] ov16 = saved.getOverlay(16);
                assertEquals(itcmBase, decodeBl(ov05, dcLvl, saved.getOverlayAddress(5)), name + ": daycare ov05 getLvl mismatch");
                assertEquals(itcmBase + 0x18, decodeBl(ov05, dcExp, saved.getOverlayAddress(5)), name + ": daycare ov05 setExp mismatch");
                assertEquals(itcmBase + 0x60, decodeBl(ov16, btOff, saved.getOverlayAddress(16)), name + ": battle ov16 mismatch");
            }
        } finally {
            saved.closeROM();
        }

        // Re-opening the already-patched ROM should cleanly report hashes no longer match clean ROM
        var reopened = new RomOpener().openRomFile(output.toFile());
        assertTrue(reopened.wasOpeningSuccessful());
        try {
            assertFalse(reopened.getRomHandler().checkHardLevelCaps().available());
        } finally {
            if (reopened.getRomHandler() instanceof com.uprfvx.romio.romhandlers.AbstractDSRomHandler ds) {
                ds.closeResources();
            }
        }
    }
}
