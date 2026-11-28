package com.uprfvx.romio.ctr;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Added for YAO (24/11/2026): a RomFS window above 2 GiB must be representable, and reading it all into one array
 * must fail cleanly instead of allocating a negative-size array.
 */
public class RandomAccessWindowInputTest {

    @Test
    public void windowSizeAboveIntMaxIsRepresentable(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("window.bin");
        try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "rw")) {
            raf.write(new byte[]{1, 2, 3, 4, 5, 6, 7, 8});
        }
        try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "r")) {
            long declared = 3_000_000_000L;
            RandomAccessWindowInput input = new RandomAccessWindowInput(raf, 0, declared);
            assertEquals(declared, input.size());
            assertThrows(IOException.class, input::readFully);

            input.setPosition(2);
            assertEquals(3, input.readByte());
            assertDoesNotThrow(() -> input.setPosition(declared - 1));
        }
    }

    @Test
    public void smallWindowStillReadsLittleEndianValues(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("small.bin");
        try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "rw")) {
            raf.write(new byte[]{0x34, 0x12, 0x78, 0x56, 0x34, 0x12});
        }
        try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "r")) {
            RandomAccessWindowInput input = new RandomAccessWindowInput(raf, 0, 6);
            assertEquals(0x1234, input.readShort());
            assertEquals(0x12345678, input.readInt());
        }
    }

    @Test
    public void largeOffsetUsesLongArithmetic(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("offset.bin");
        try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "rw")) {
            raf.setLength(16);
            raf.seek(10);
            raf.write(new byte[]{0x42});
        }
        try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "r")) {
            RandomAccessWindowInput input = new RandomAccessWindowInput(raf, 10, 6);
            assertEquals(0x42, input.readByte());
        }
    }
}
