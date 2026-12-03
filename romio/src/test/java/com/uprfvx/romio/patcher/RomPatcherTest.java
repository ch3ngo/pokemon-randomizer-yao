package com.uprfvx.romio.patcher;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.Adler32;
import java.util.zip.CRC32;

import static org.junit.jupiter.api.Assertions.*;

class RomPatcherTest {

    @TempDir
    Path tempDir;

    @Test
    void appliesIpsNormalAndRleAndTruncates() throws Exception {
        byte[] base = "Hello, World! 0123456789".getBytes(StandardCharsets.US_ASCII);
        Path baseFile = tempDir.resolve("base.gba");
        Files.write(baseFile, base);

        ByteArrayOutputStream ips = new ByteArrayOutputStream();
        ips.write("PATCH".getBytes(StandardCharsets.US_ASCII));
        // Replace offset 7 ("World") with "YAO!!"
        ips.write(new byte[]{0, 0, 7, 0, 5});
        ips.write("YAO!!".getBytes(StandardCharsets.US_ASCII));
        // RLE at offset 14: 4 bytes of '*'
        ips.write(new byte[]{0, 0, 14, 0, 0, 0, 4, '*'});
        // EOF + 3-byte truncation to 18 bytes
        ips.write("EOF".getBytes(StandardCharsets.US_ASCII));
        ips.write(new byte[]{0, 0, 18});

        Path patchFile = tempDir.resolve("test.ips");
        Files.write(patchFile, ips.toByteArray());
        Path outFile = tempDir.resolve("out.gba");

        RomPatcher.Result res = RomPatcher.apply(baseFile, patchFile, outFile, false);
        assertEquals(RomPatcher.Format.IPS, res.format());
        assertFalse(res.usedExternalTool());
        assertEquals("Hello, YAO!!! ****", Files.readString(outFile, StandardCharsets.US_ASCII));
    }

    @Test
    void appliesBpsAndVerifiesChecksums() throws Exception {
        byte[] source = "ABCDEFGHIJ".getBytes(StandardCharsets.US_ASCII);
        byte[] expectedTarget = "ABCDXYZABABAB".getBytes(StandardCharsets.US_ASCII);
        Path baseFile = tempDir.resolve("base.gba");
        Files.write(baseFile, source);

        ByteArrayOutputStream bps = new ByteArrayOutputStream();
        bps.write("BPS1".getBytes(StandardCharsets.US_ASCII));
        writeBpsNumber(bps, source.length);
        writeBpsNumber(bps, expectedTarget.length);
        writeBpsNumber(bps, 0); // metadata

        // SourceRead 4 ("ABCD") -> action 0, len 4 -> ((4-1)<<2)|0 = 12
        writeBpsNumber(bps, ((4 - 1) << 2) | 0);
        // TargetRead 3 ("XYZ") -> action 1, len 3 -> ((3-1)<<2)|1 = 9
        writeBpsNumber(bps, ((3 - 1) << 2) | 1);
        bps.write("XYZ".getBytes(StandardCharsets.US_ASCII));
        // SourceCopy 2 from offset 0 ("AB") -> action 2, len 2 -> ((2-1)<<2)|2 = 6; signed delta 0 -> 0
        writeBpsNumber(bps, ((2 - 1) << 2) | 2);
        writeBpsNumber(bps, 0);
        // TargetCopy 4 from target offset 7 ("ABAB" via overlapping copy of "AB") -> action 3, len 4 -> 15; delta +7 -> 14
        writeBpsNumber(bps, ((4 - 1) << 2) | 3);
        writeBpsNumber(bps, 7L << 1);

        writeU32LE(bps, crc32(source));
        writeU32LE(bps, crc32(expectedTarget));
        byte[] body = bps.toByteArray();
        writeU32LE(bps, crc32(body));

        Path patchFile = tempDir.resolve("test.bps");
        Files.write(patchFile, bps.toByteArray());
        Path outFile = tempDir.resolve("out.gba");

        RomPatcher.Result res = RomPatcher.apply(baseFile, patchFile, outFile, false);
        assertEquals(RomPatcher.Format.BPS, res.format());
        assertArrayEquals(expectedTarget, Files.readAllBytes(outFile));

        // Corrupt base ROM -> must fail when skipChecksum=false
        Path badBase = tempDir.resolve("bad.gba");
        Files.write(badBase, "XXXXXXXXXX".getBytes(StandardCharsets.US_ASCII));
        assertThrows(RomPatcher.PatchException.class,
                () -> RomPatcher.apply(badBase, patchFile, tempDir.resolve("bad_out.gba"), false));
    }

    @Test
    void appliesVcdiffWithAdler32AndSourceCopy() throws Exception {
        byte[] source = "Pokemon Black 2 Base ROM Data!".getBytes(StandardCharsets.US_ASCII);
        byte[] expectedTarget = "Pokemon Boundless!!!! Data!".getBytes(StandardCharsets.US_ASCII);
        Path baseFile = tempDir.resolve("base.nds");
        Files.write(baseFile, source);

        // Build a valid RFC 3284 VCDIFF with VCD_SOURCE | VCD_ADLER32:
        // Copy 8 bytes from source[0..8) ("Pokemon "), ADD 9 bytes ("Boundless"), RUN 4 bytes ('!'), Copy 6 bytes from source[24..30) (" Data!")
        ByteArrayOutputStream dataSec = new ByteArrayOutputStream();
        dataSec.write("Boundless".getBytes(StandardCharsets.US_ASCII));
        dataSec.write('!');

        ByteArrayOutputStream instSec = new ByteArrayOutputStream();
        // COPY size 8, mode 0 (VCD_SELF): opcode = 19 + (8 - 3) = 24
        instSec.write(24);
        // ADD size 9: opcode = 1 + 9 = 10
        instSec.write(10);
        // RUN size 4: opcode 0, varint 4
        instSec.write(0);
        instSec.write(4);
        // COPY size 6, mode 0 (VCD_SELF): opcode = 19 + (6 - 3) = 22
        instSec.write(22);

        ByteArrayOutputStream addrSec = new ByteArrayOutputStream();
        addrSec.write(0);  // offset 0 in source
        addrSec.write(24); // offset 24 in source

        Adler32 adler = new Adler32();
        adler.update(expectedTarget);
        long adlerVal = adler.getValue();

        ByteArrayOutputStream delta = new ByteArrayOutputStream();
        writeVarint(delta, expectedTarget.length);
        delta.write(0); // del_ind = 0 (no secondary compressor)
        writeVarint(delta, dataSec.size());
        writeVarint(delta, instSec.size());
        writeVarint(delta, addrSec.size());
        delta.write((int) ((adlerVal >>> 24) & 0xFF));
        delta.write((int) ((adlerVal >>> 16) & 0xFF));
        delta.write((int) ((adlerVal >>> 8) & 0xFF));
        delta.write((int) (adlerVal & 0xFF));
        delta.write(dataSec.toByteArray());
        delta.write(instSec.toByteArray());
        delta.write(addrSec.toByteArray());

        ByteArrayOutputStream vcd = new ByteArrayOutputStream();
        vcd.write(new byte[]{(byte) 0xD6, (byte) 0xC3, (byte) 0xC4, 0x00});
        vcd.write(0x00); // hdr_ind
        vcd.write(0x01 | 0x04); // win_ind: VCD_SOURCE | VCD_ADLER32
        writeVarint(vcd, source.length);
        writeVarint(vcd, 0);
        writeVarint(vcd, delta.size());
        vcd.write(delta.toByteArray());

        Path patchFile = tempDir.resolve("test.xdelta");
        Files.write(patchFile, vcd.toByteArray());
        Path outFile = tempDir.resolve("out.nds");

        RomPatcher.Result res = RomPatcher.apply(baseFile, patchFile, outFile, false);
        assertEquals(RomPatcher.Format.VCDIFF, res.format());
        assertFalse(res.usedExternalTool());
        assertEquals("Pokemon Boundless!!!! Data!", Files.readString(outFile, StandardCharsets.US_ASCII));
    }

    @Test
    void rejectsOverwritingBaseRomOrUnsupportedFormat() throws Exception {
        Path baseFile = tempDir.resolve("base.gba");
        Path patchFile = tempDir.resolve("bad.bin");
        Files.write(baseFile, new byte[]{1, 2, 3, 4});
        Files.write(patchFile, new byte[]{9, 9, 9, 9, 9});

        assertThrows(RomPatcher.PatchException.class,
                () -> RomPatcher.apply(baseFile, patchFile, baseFile, false));
        assertThrows(RomPatcher.PatchException.class,
                () -> RomPatcher.apply(baseFile, patchFile, tempDir.resolve("out.gba"), false));
    }

    private static void writeBpsNumber(ByteArrayOutputStream out, long value) {
        long v = value;
        while (true) {
            int x = (int) (v & 0x7FL);
            v >>>= 7;
            if (v == 0) {
                out.write(0x80 | x);
                return;
            }
            out.write(x);
            v--;
        }
    }

    private static void writeU32LE(ByteArrayOutputStream out, long v) {
        out.write((int) (v & 0xFF));
        out.write((int) ((v >>> 8) & 0xFF));
        out.write((int) ((v >>> 16) & 0xFF));
        out.write((int) ((v >>> 24) & 0xFF));
    }

    private static long crc32(byte[] data) {
        CRC32 c = new CRC32();
        c.update(data);
        return c.getValue();
    }

    private static void writeVarint(ByteArrayOutputStream out, long v) {
        byte[] tmp = new byte[10];
        int i = 0;
        tmp[i++] = (byte) (v & 0x7F);
        v >>>= 7;
        while (v > 0) {
            tmp[i++] = (byte) ((v & 0x7F) | 0x80);
            v >>>= 7;
        }
        for (int j = i - 1; j >= 0; j--) {
            out.write(tmp[j]);
        }
    }
}
