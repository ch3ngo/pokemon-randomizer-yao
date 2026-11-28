package com.uprfvx.romio.ctr;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Added for YAO (24/11/2026): the external RomFS file that an emulator needs for a game whose RomFS is larger than a
 * 32-bit length. The real image cannot be used in a unit test, so a small synthetic NCSD image with the same header
 * layout exercises the offset arithmetic.
 */
public class NcchRomfsSidecarTest {

    private static final long NCSD_MAGIC_OFFSET = 0x100;
    private static final long NCSD_PARTITION_OFFSET = 0x120;
    private static final long NCCH_OFFSET = 0x4000;
    /** The RomFS offset field is relative to the NCCH header, so the absolute start is one NCCH offset further. */
    private static final long ROMFS_OFFSET_IN_NCCH = 0x5000;
    private static final long ROMFS_SIZE = 0x3000;
    private static final long SIDECAR_START = NCCH_OFFSET + ROMFS_OFFSET_IN_NCCH + 0x1000;
    private static final long SIDECAR_LENGTH = ROMFS_SIZE - 0x1000;

    private static Path writeImage(Path file, long declaredRomfsSize) throws IOException {
        try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "rw")) {
            raf.setLength(SIDECAR_START + SIDECAR_LENGTH);
            raf.seek(NCSD_MAGIC_OFFSET);
            raf.write("NCSD".getBytes());
            raf.seek(NCSD_PARTITION_OFFSET);
            writeFullInt(raf, (int) (NCCH_OFFSET / 512));
            raf.seek(NCCH_OFFSET + NCSD_MAGIC_OFFSET);
            raf.write("NCCH".getBytes());
            raf.seek(NCCH_OFFSET + 0x1B0);
            writeFullInt(raf, (int) (ROMFS_OFFSET_IN_NCCH / 512));
            writeFullInt(raf, (int) (declaredRomfsSize / 512));
            raf.seek(SIDECAR_START);
            for (long i = 0; i < SIDECAR_LENGTH; i++) {
                raf.write((int) (i % 251));
            }
        }
        return file;
    }

    private static void writeFullInt(RandomAccessFile raf, int value) throws IOException {
        raf.write(value & 0xFF);
        raf.write((value >>> 8) & 0xFF);
        raf.write((value >>> 16) & 0xFF);
        raf.write((value >>> 24) & 0xFF);
    }

    @Test
    public void writesTheLevel3RegionAndItsHash(@TempDir Path tempDir) throws Exception {
        Path image = writeImage(tempDir.resolve("game.cxi"), ROMFS_SIZE);
        NCCH.RomfsSidecar sidecar = NCCH.writeRomfsSidecar(image.toString(), 0);
        assertNotNull(sidecar);
        assertEquals(tempDir.resolve("game.cxi.romfs"), sidecar.path());
        assertEquals(SIDECAR_LENGTH, sidecar.bytes());
        byte[] written = Files.readAllBytes(sidecar.path());
        assertEquals(SIDECAR_LENGTH, written.length);
        for (int i = 0; i < written.length; i++) {
            assertEquals(i % 251, written[i] & 0xFF, "byte " + i);
        }
        String expected = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(written));
        assertEquals(expected, sidecar.sha256());
        assertFalse(Files.exists(tempDir.resolve("game.cxi.romfs.part")));
    }

    @Test
    public void noSidecarWhenTheRomfsFitsIn32Bits(@TempDir Path tempDir) throws Exception {
        Path image = writeImage(tempDir.resolve("small.cxi"), ROMFS_SIZE);
        assertNull(NCCH.writeRomfsSidecar(image.toString()));
        assertFalse(Files.exists(tempDir.resolve("small.cxi.romfs")));
    }

    @Test
    public void refusesADeclaredRomfsBeyondTheFile(@TempDir Path tempDir) throws Exception {
        Path image = writeImage(tempDir.resolve("bad.cxi"), ROMFS_SIZE + 0x2000);
        assertThrows(IOException.class, () -> NCCH.writeRomfsSidecar(image.toString(), 0));
        assertFalse(Files.exists(tempDir.resolve("bad.cxi.romfs")));
        assertFalse(Files.exists(tempDir.resolve("bad.cxi.romfs.part")));
    }
}
