package com.uprfvx.romio.patcher;

/*----------------------------------------------------------------------------*/
/*--  RomPatcher.java - pure-Java IPS, BPS and VCDIFF (xdelta3) ROM patcher --*/
/*--  with optional external xdelta3 fallback for secondary-compressed      --*/
/*--  VCDIFF streams.                                                       --*/
/*--                                                                        --*/
/*--  Part of "Pokemon Randomizer YAO", a fork of                           --*/
/*--  "Universal Pokemon Randomizer FVX" (UPR-FVX), licensed under the GPL  --*/
/*--  version 3 or (at your option) any later version. See LICENSE.txt.     --*/
/*----------------------------------------------------------------------------*/

import java.io.BufferedInputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.zip.Adler32;
import java.util.zip.CRC32;

/**
 * Applies ROM patches in IPS, BPS or VCDIFF ({@code .xdelta}) format.
 *
 * <p>IPS, BPS and standard RFC 3284 VCDIFF (including xdelta3's Adler32 window checksum extension) are decoded in pure
 * Java with no external binaries. If a VCDIFF patch uses a secondary compressor (such as LZMA, DJW or FGK) or a custom
 * code table, the patcher falls back to an {@code xdelta3} executable on {@code PATH} using direct process arguments
 * (never a shell). Output is always written to a temporary sibling file and atomically moved into place on success so a
 * failed patch never corrupts an existing file.
 */
public final class RomPatcher {

    public enum Format {
        IPS("IPS"),
        BPS("BPS"),
        VCDIFF("xdelta / VCDIFF");

        public final String displayName;

        Format(String displayName) {
            this.displayName = displayName;
        }
    }

    public static final class PatchException extends IOException {
        public PatchException(String message) {
            super(message);
        }

        public PatchException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    public record Result(Format format, Path outputPath, long outputBytes, boolean usedExternalTool, List<String> warnings) {
    }

    private static final long MAX_OUTPUT_BYTES = 6L * 1024 * 1024 * 1024; // 6 GB ceiling (larger than any 3DS ROM)
    private static final int MAX_IN_MEMORY_ROM_BYTES = 256 * 1024 * 1024; // 256 MB for IPS/BPS in-memory buffers
    private static final int MAX_VCDIFF_WINDOW_BYTES = 128 * 1024 * 1024; // 128 MB per VCDIFF window

    private static final int VCD_DECOMPRESS = 0x01;
    private static final int VCD_CODETABLE = 0x02;
    private static final int VCD_APPHEADER = 0x04;

    private static final int VCD_SOURCE = 0x01;
    private static final int VCD_TARGET = 0x02;
    private static final int VCD_ADLER32 = 0x04;

    private static final int OP_NOOP = 0;
    private static final int OP_ADD = 1;
    private static final int OP_RUN = 2;
    private static final int OP_COPY = 3;

    private record CodeEntry(int type1, int size1, int mode1, int type2, int size2, int mode2) {
    }

    private static final CodeEntry[] DEFAULT_CODE_TABLE = buildDefaultCodeTable();

    private RomPatcher() {
    }

    /** Detects patch format from the first few magic bytes of {@code patchPath}. */
    public static Format detectFormat(Path patchPath) throws IOException {
        if (patchPath == null || !Files.isRegularFile(patchPath)) {
            throw new PatchException("Patch file does not exist or is not a regular file.");
        }
        byte[] header = new byte[5];
        int read;
        try (InputStream in = Files.newInputStream(patchPath)) {
            read = in.readNBytes(header, 0, header.length);
        }
        if (read >= 5 && header[0] == 'P' && header[1] == 'A' && header[2] == 'T' && header[3] == 'C' && header[4] == 'H') {
            return Format.IPS;
        }
        if (read >= 4 && header[0] == 'B' && header[1] == 'P' && header[2] == 'S' && header[3] == '1') {
            return Format.BPS;
        }
        if (read >= 4 && (header[0] & 0xFF) == 0xD6 && (header[1] & 0xFF) == 0xC3 && (header[2] & 0xFF) == 0xC4
                && (header[3] & 0xFF) == 0x00) {
            return Format.VCDIFF;
        }
        throw new PatchException("Unsupported patch format. Supported formats: .xdelta / .vcdiff, .bps and .ips.");
    }

    /**
     * Applies {@code patchPath} onto {@code baseRomPath} and writes the patched ROM to {@code outputPath}.
     *
     * @param skipChecksum if {@code true}, ignores source/target checksum mismatches (useful for decrypted vs encrypted
     *                     NDS dumps when the user explicitly opts in).
     */
    public static Result apply(Path baseRomPath, Path patchPath, Path outputPath, boolean skipChecksum) throws IOException {
        if (baseRomPath == null || !Files.isRegularFile(baseRomPath)) {
            throw new PatchException("Base ROM file does not exist or is not a regular file.");
        }
        if (patchPath == null || !Files.isRegularFile(patchPath)) {
            throw new PatchException("Patch file does not exist or is not a regular file.");
        }
        if (outputPath == null) {
            throw new PatchException("Output path is required.");
        }
        Path normBase = baseRomPath.toAbsolutePath().normalize();
        Path normPatch = patchPath.toAbsolutePath().normalize();
        Path normOut = outputPath.toAbsolutePath().normalize();
        if (normOut.equals(normBase)) {
            throw new PatchException("Output file must be different from the base ROM so your original file is never overwritten.");
        }
        if (normOut.equals(normPatch)) {
            throw new PatchException("Output file must be different from the patch file.");
        }
        if (Files.isDirectory(normOut)) {
            throw new PatchException("Output path is a directory, not a file.");
        }
        Path parent = normOut.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        Format format = detectFormat(normPatch);
        List<String> warnings = new ArrayList<>();
        if (skipChecksum) {
            warnings.add("Checksum verification was skipped at your request. Verify that the patched game boots cleanly.");
        }

        Path tempOut = Files.createTempFile(parent != null ? parent : Path.of("."), ".yao-patch-", ".tmp");
        boolean usedExternal = false;
        try {
            switch (format) {
                case IPS -> applyIps(normBase, normPatch, tempOut);
                case BPS -> applyBps(normBase, normPatch, tempOut, skipChecksum, warnings);
                case VCDIFF -> usedExternal = applyVcdiff(normBase, normPatch, tempOut, skipChecksum, warnings);
            }
            long outSize = Files.size(tempOut);
            try {
                Files.move(tempOut, normOut, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicUnsupported) {
                Files.move(tempOut, normOut, StandardCopyOption.REPLACE_EXISTING);
            }
            return new Result(format, normOut, outSize, usedExternal, warnings);
        } finally {
            try {
                Files.deleteIfExists(tempOut);
            } catch (IOException ignored) {
            }
        }
    }

    // ------------------------------------------------------------------ IPS

    private static void applyIps(Path basePath, Path patchPath, Path outPath) throws IOException {
        long baseSize = Files.size(basePath);
        if (baseSize > MAX_IN_MEMORY_ROM_BYTES) {
            throw new PatchException("IPS patches only support ROMs up to 16 MB (base ROM is too large).");
        }
        byte[] patch = Files.readAllBytes(patchPath);
        if (patch.length < 8) {
            throw new PatchException("IPS patch is truncated.");
        }
        byte[] target = Files.readAllBytes(basePath);
        int pos = 5; // skip "PATCH"
        boolean sawEof = false;
        while (pos + 3 <= patch.length) {
            if (patch[pos] == 'E' && patch[pos + 1] == 'O' && patch[pos + 2] == 'F') {
                pos += 3;
                sawEof = true;
                if (pos + 3 == patch.length) {
                    int truncLen = ((patch[pos] & 0xFF) << 16) | ((patch[pos + 1] & 0xFF) << 8) | (patch[pos + 2] & 0xFF);
                    if (truncLen < target.length) {
                        target = Arrays.copyOf(target, truncLen);
                    }
                }
                break;
            }
            int offset = ((patch[pos] & 0xFF) << 16) | ((patch[pos + 1] & 0xFF) << 8) | (patch[pos + 2] & 0xFF);
            pos += 3;
            if (pos + 2 > patch.length) {
                throw new PatchException("IPS patch ended unexpectedly while reading record length.");
            }
            int size = ((patch[pos] & 0xFF) << 8) | (patch[pos + 1] & 0xFF);
            pos += 2;
            if (size == 0) {
                // RLE record
                if (pos + 3 > patch.length) {
                    throw new PatchException("IPS patch ended unexpectedly while reading RLE record.");
                }
                int rleLen = ((patch[pos] & 0xFF) << 8) | (patch[pos + 1] & 0xFF);
                byte fill = patch[pos + 2];
                pos += 3;
                int end = offset + rleLen;
                if (end < 0 || end > MAX_IN_MEMORY_ROM_BYTES) {
                    throw new PatchException("IPS patch writes beyond the safe ROM size limit.");
                }
                if (end > target.length) {
                    target = Arrays.copyOf(target, end);
                }
                Arrays.fill(target, offset, end, fill);
            } else {
                if (pos + size > patch.length) {
                    throw new PatchException("IPS patch ended unexpectedly while reading record data.");
                }
                int end = offset + size;
                if (end < 0 || end > MAX_IN_MEMORY_ROM_BYTES) {
                    throw new PatchException("IPS patch writes beyond the safe ROM size limit.");
                }
                if (end > target.length) {
                    target = Arrays.copyOf(target, end);
                }
                System.arraycopy(patch, pos, target, offset, size);
                pos += size;
            }
        }
        if (!sawEof) {
            throw new PatchException("IPS patch is missing its EOF marker.");
        }
        Files.write(outPath, target);
    }

    // ------------------------------------------------------------------ BPS

    private static void applyBps(Path basePath, Path patchPath, Path outPath, boolean skipChecksum, List<String> warnings)
            throws IOException {
        long baseSize = Files.size(basePath);
        if (baseSize > MAX_IN_MEMORY_ROM_BYTES) {
            throw new PatchException("BPS patch base ROM exceeds the 256 MB in-memory limit.");
        }
        byte[] patch = Files.readAllBytes(patchPath);
        if (patch.length < 16) {
            throw new PatchException("BPS patch is too small to be valid.");
        }
        long expectedPatchCrc = readU32LE(patch, patch.length - 4);
        long actualPatchCrc = crc32(patch, 0, patch.length - 4);
        if (expectedPatchCrc != actualPatchCrc) {
            if (!skipChecksum) {
                throw new PatchException("BPS patch file checksum mismatch (the patch file may be damaged).");
            }
            warnings.add("BPS patch file CRC32 did not match.");
        }

        byte[] source = Files.readAllBytes(basePath);
        long expectedSourceCrc = readU32LE(patch, patch.length - 12);
        long actualSourceCrc = crc32(source, 0, source.length);
        if (expectedSourceCrc != actualSourceCrc) {
            if (!skipChecksum) {
                throw new PatchException(String.format(Locale.ROOT,
                        "Base ROM checksum mismatch for this BPS patch (expected CRC32 %08X, got %08X). "
                                + "Make sure you selected the exact base ROM required by the patch.",
                        expectedSourceCrc, actualSourceCrc));
            }
            warnings.add(String.format(Locale.ROOT, "Base ROM CRC32 differed (expected %08X, got %08X).",
                    expectedSourceCrc, actualSourceCrc));
        }

        int[] posRef = new int[]{4}; // skip "BPS1"
        long declaredSourceSize = readBpsNumber(patch, posRef, patch.length - 12);
        long declaredTargetSize = readBpsNumber(patch, posRef, patch.length - 12);
        long metadataSize = readBpsNumber(patch, posRef, patch.length - 12);
        if (!skipChecksum && declaredSourceSize != source.length) {
            throw new PatchException("Base ROM size does not match this BPS patch (expected " + declaredSourceSize
                    + " bytes, got " + source.length + ").");
        }
        if (declaredTargetSize < 0 || declaredTargetSize > MAX_IN_MEMORY_ROM_BYTES) {
            throw new PatchException("BPS target ROM size (" + declaredTargetSize + " bytes) exceeds the safe limit.");
        }
        if (metadataSize < 0 || posRef[0] + metadataSize > patch.length - 12) {
            throw new PatchException("BPS metadata length is out of bounds.");
        }
        posRef[0] += (int) metadataSize;

        byte[] target = new byte[(int) declaredTargetSize];
        int outOffset = 0;
        long srcRel = 0;
        long dstRel = 0;
        int endPos = patch.length - 12;

        while (posRef[0] < endPos) {
            long data = readBpsNumber(patch, posRef, endPos);
            int action = (int) (data & 3L);
            long length = (data >>> 2) + 1;
            if (length <= 0 || outOffset + length > target.length) {
                throw new PatchException("BPS action writes past the end of the target ROM.");
            }
            switch (action) {
                case 0 -> { // SourceRead
                    if (outOffset + length > source.length) {
                        throw new PatchException("BPS SourceRead reads past the end of the base ROM.");
                    }
                    System.arraycopy(source, outOffset, target, outOffset, (int) length);
                    outOffset += (int) length;
                }
                case 1 -> { // TargetRead
                    if (posRef[0] + length > endPos) {
                        throw new PatchException("BPS TargetRead reads past the end of the patch.");
                    }
                    System.arraycopy(patch, posRef[0], target, outOffset, (int) length);
                    posRef[0] += (int) length;
                    outOffset += (int) length;
                }
                case 2 -> { // SourceCopy
                    long raw = readBpsNumber(patch, posRef, endPos);
                    long delta = ((raw & 1L) != 0 ? -1L : 1L) * (raw >>> 1);
                    srcRel += delta;
                    if (srcRel < 0 || srcRel + length > source.length) {
                        throw new PatchException("BPS SourceCopy offset is out of bounds.");
                    }
                    System.arraycopy(source, (int) srcRel, target, outOffset, (int) length);
                    srcRel += length;
                    outOffset += (int) length;
                }
                case 3 -> { // TargetCopy
                    long raw = readBpsNumber(patch, posRef, endPos);
                    long delta = ((raw & 1L) != 0 ? -1L : 1L) * (raw >>> 1);
                    dstRel += delta;
                    if (dstRel < 0 || dstRel >= outOffset) {
                        throw new PatchException("BPS TargetCopy offset is out of bounds.");
                    }
                    for (long i = 0; i < length; i++) {
                        target[outOffset++] = target[(int) (dstRel++)];
                    }
                }
                default -> throw new PatchException("Unknown BPS action: " + action);
            }
        }
        if (outOffset != target.length) {
            throw new PatchException("BPS patch produced " + outOffset + " bytes, expected " + target.length + ".");
        }
        long expectedTargetCrc = readU32LE(patch, patch.length - 8);
        long actualTargetCrc = crc32(target, 0, target.length);
        if (expectedTargetCrc != actualTargetCrc) {
            if (!skipChecksum) {
                throw new PatchException(String.format(Locale.ROOT,
                        "Patched ROM checksum mismatch (expected CRC32 %08X, got %08X).",
                        expectedTargetCrc, actualTargetCrc));
            }
            warnings.add(String.format(Locale.ROOT, "Patched ROM CRC32 differed (expected %08X, got %08X).",
                    expectedTargetCrc, actualTargetCrc));
        }
        Files.write(outPath, target);
    }

    private static long readBpsNumber(byte[] buf, int[] posRef, int limit) throws PatchException {
        long data = 0;
        long shift = 1;
        while (true) {
            if (posRef[0] >= limit) {
                throw new PatchException("BPS patch ended unexpectedly while reading a number.");
            }
            int x = buf[posRef[0]++] & 0xFF;
            data += (x & 0x7FL) * shift;
            if ((x & 0x80) != 0) {
                return data;
            }
            shift <<= 7;
            data += shift;
            if (shift <= 0) {
                throw new PatchException("BPS variable-length number overflowed.");
            }
        }
    }

    private static long readU32LE(byte[] buf, int off) {
        return (buf[off] & 0xFFL)
                | ((buf[off + 1] & 0xFFL) << 8)
                | ((buf[off + 2] & 0xFFL) << 16)
                | ((buf[off + 3] & 0xFFL) << 24);
    }

    private static long crc32(byte[] buf, int off, int len) {
        CRC32 crc = new CRC32();
        crc.update(buf, off, len);
        return crc.getValue();
    }

    // ------------------------------------------------------------------ VCDIFF / xdelta3 (RFC 3284)

    /** Returns {@code true} if the external {@code xdelta3} tool was used as a fallback. */
    private static boolean applyVcdiff(Path basePath, Path patchPath, Path outPath, boolean skipChecksum, List<String> warnings)
            throws IOException {
        try (InputStream rawIn = new BufferedInputStream(new FileInputStream(patchPath.toFile()), 65536)) {
            byte[] magic = rawIn.readNBytes(4);
            if (magic.length < 4 || (magic[0] & 0xFF) != 0xD6 || (magic[1] & 0xFF) != 0xC3
                    || (magic[2] & 0xFF) != 0xC4 || (magic[3] & 0xFF) != 0x00) {
                throw new PatchException("Invalid VCDIFF / xdelta header.");
            }
            int hdrInd = readByteOrFail(rawIn, "VCDIFF header indicator");
            if ((hdrInd & VCD_DECOMPRESS) != 0 || (hdrInd & VCD_CODETABLE) != 0) {
                return runExternalXdelta3(basePath, patchPath, outPath, skipChecksum, warnings,
                        "This xdelta patch uses secondary compression or a custom code table");
            }
            if ((hdrInd & VCD_APPHEADER) != 0) {
                long appLen = readVarint(rawIn);
                if (appLen < 0 || appLen > 16 * 1024 * 1024) {
                    throw new PatchException("VCDIFF application header size is out of bounds.");
                }
                skipExact(rawIn, appLen);
            }

            try (RandomAccessFile srcRaf = new RandomAccessFile(basePath.toFile(), "r");
                 RandomAccessFile outRaf = new RandomAccessFile(outPath.toFile(), "rw")) {
                long srcLen = srcRaf.length();
                long totalOut = 0;

                while (true) {
                    int winInd = rawIn.read();
                    if (winInd == -1) {
                        break;
                    }
                    boolean hasSource = (winInd & VCD_SOURCE) != 0;
                    boolean hasTarget = (winInd & VCD_TARGET) != 0;
                    boolean hasAdler = (winInd & VCD_ADLER32) != 0;
                    if (hasSource && hasTarget) {
                        throw new PatchException("VCDIFF window sets both VCD_SOURCE and VCD_TARGET.");
                    }

                    long copySegLen = 0;
                    long copySegPos = 0;
                    if (hasSource || hasTarget) {
                        copySegLen = readVarint(rawIn);
                        copySegPos = readVarint(rawIn);
                        if (copySegLen < 0 || copySegPos < 0 || copySegLen > MAX_VCDIFF_WINDOW_BYTES) {
                            throw new PatchException("VCDIFF source/target segment is out of bounds.");
                        }
                    }

                    long deltaLen = readVarint(rawIn);
                    if (deltaLen < 0 || deltaLen > MAX_VCDIFF_WINDOW_BYTES) {
                        throw new PatchException("VCDIFF delta encoding length is out of bounds.");
                    }
                    long targetWinLenLong = readVarint(rawIn);
                    if (targetWinLenLong < 0 || targetWinLenLong > MAX_VCDIFF_WINDOW_BYTES) {
                        throw new PatchException("VCDIFF target window length is out of bounds.");
                    }
                    int targetWinLen = (int) targetWinLenLong;
                    if (totalOut + targetWinLen > MAX_OUTPUT_BYTES) {
                        throw new PatchException("VCDIFF output exceeds the 6 GB safety ceiling.");
                    }

                    int delInd = readByteOrFail(rawIn, "VCDIFF delta indicator");
                    if (delInd != 0) {
                        // Secondary compression flagged at window level -> fall back to external xdelta3
                        srcRaf.close();
                        outRaf.close();
                        Files.deleteIfExists(outPath);
                        return runExternalXdelta3(basePath, patchPath, outPath, skipChecksum, warnings,
                                "This xdelta patch uses window-level secondary compression");
                    }

                    int dataLen = checkedWindowInt(readVarint(rawIn), "data section");
                    int instLen = checkedWindowInt(readVarint(rawIn), "instruction section");
                    int addrLen = checkedWindowInt(readVarint(rawIn), "address section");

                    long expectedAdler = 0;
                    if (hasAdler) {
                        byte[] adlerBytes = readExact(rawIn, 4);
                        expectedAdler = ((adlerBytes[0] & 0xFFL) << 24)
                                | ((adlerBytes[1] & 0xFFL) << 16)
                                | ((adlerBytes[2] & 0xFFL) << 8)
                                | (adlerBytes[3] & 0xFFL);
                    }

                    byte[] dataSec = readExact(rawIn, dataLen);
                    byte[] instSec = readExact(rawIn, instLen);
                    byte[] addrSec = readExact(rawIn, addrLen);

                    byte[] copySeg = null;
                    if (hasSource) {
                        if (copySegPos + copySegLen > srcLen) {
                            if (!skipChecksum) {
                                throw new PatchException("VCDIFF source window reads past the end of the base ROM. "
                                        + "Make sure you selected the exact base ROM required by this patch.");
                            }
                            copySeg = new byte[(int) copySegLen];
                            if (copySegPos < srcLen) {
                                int avail = (int) Math.min(copySegLen, srcLen - copySegPos);
                                srcRaf.seek(copySegPos);
                                srcRaf.readFully(copySeg, 0, avail);
                            }
                        } else {
                            copySeg = new byte[(int) copySegLen];
                            srcRaf.seek(copySegPos);
                            srcRaf.readFully(copySeg);
                        }
                    } else if (hasTarget) {
                        if (copySegPos + copySegLen > totalOut) {
                            throw new PatchException("VCDIFF target window reads past already-decoded output.");
                        }
                        copySeg = new byte[(int) copySegLen];
                        outRaf.seek(copySegPos);
                        outRaf.readFully(copySeg);
                    }

                    byte[] targetWin = decodeVcdiffWindow(
                            copySeg, (int) copySegLen, targetWinLen, dataSec, instSec, addrSec);

                    if (hasAdler) {
                        Adler32 adler = new Adler32();
                        adler.update(targetWin);
                        long actualAdler = adler.getValue();
                        if (actualAdler != expectedAdler) {
                            if (!skipChecksum) {
                                throw new PatchException(String.format(Locale.ROOT,
                                        "xdelta window checksum mismatch (expected %08X, got %08X). "
                                                + "Your base ROM probably differs from what the patch expects (for example, "
                                                + "decrypted vs encrypted NDS dump). You can retry with checksum verification skipped.",
                                        expectedAdler, actualAdler));
                            }
                        }
                    }

                    outRaf.seek(totalOut);
                    outRaf.write(targetWin);
                    totalOut += targetWinLen;
                }
            }
            return false;
        }
    }

    private static byte[] decodeVcdiffWindow(
            byte[] copySeg, int copySegLen, int targetWinLen,
            byte[] dataSec, byte[] instSec, byte[] addrSec) throws PatchException {
        byte[] target = new byte[targetWinLen];
        int dataPos = 0;
        int instPos = 0;
        int[] addrPosRef = new int[]{0};
        int targetPos = 0;

        int[] near = new int[4];
        int[] same = new int[3 * 256];
        int nextSlot = 0;

        while (instPos < instSec.length) {
            int opcode = instSec[instPos++] & 0xFF;
            CodeEntry entry = DEFAULT_CODE_TABLE[opcode];

            for (int step = 0; step < 2; step++) {
                int type = step == 0 ? entry.type1 : entry.type2;
                if (type == OP_NOOP) {
                    continue;
                }
                int size = step == 0 ? entry.size1 : entry.size2;
                int mode = step == 0 ? entry.mode1 : entry.mode2;
                if (size == 0) {
                    long parsed = readVarintFromArray(instSec, instPos);
                    instPos = varintAdvance(instSec, instPos);
                    if (parsed < 0 || parsed > targetWinLen - targetPos) {
                        throw new PatchException("VCDIFF instruction size is out of bounds.");
                    }
                    size = (int) parsed;
                }
                if (targetPos + size > targetWinLen) {
                    throw new PatchException("VCDIFF instruction writes past the end of the target window.");
                }

                switch (type) {
                    case OP_ADD -> {
                        if (dataPos + size > dataSec.length) {
                            throw new PatchException("VCDIFF ADD reads past data section.");
                        }
                        System.arraycopy(dataSec, dataPos, target, targetPos, size);
                        dataPos += size;
                        targetPos += size;
                    }
                    case OP_RUN -> {
                        if (dataPos >= dataSec.length) {
                            throw new PatchException("VCDIFF RUN reads past data section.");
                        }
                        byte b = dataSec[dataPos++];
                        Arrays.fill(target, targetPos, targetPos + size, b);
                        targetPos += size;
                    }
                    case OP_COPY -> {
                        int here = copySegLen + targetPos;
                        int addr;
                        if (mode == 0) { // VCD_SELF
                            addr = readAddrVarint(addrSec, addrPosRef);
                        } else if (mode == 1) { // VCD_HERE
                            addr = here - readAddrVarint(addrSec, addrPosRef);
                        } else if (mode >= 2 && mode <= 5) { // NEAR
                            addr = near[mode - 2] + readAddrVarint(addrSec, addrPosRef);
                        } else { // SAME (modes 6..8)
                            if (addrPosRef[0] >= addrSec.length) {
                                throw new PatchException("VCDIFF SAME address reads past address section.");
                            }
                            int idx = (mode - 6) * 256 + (addrSec[addrPosRef[0]++] & 0xFF);
                            addr = same[idx];
                        }
                        if (addr < 0 || addr >= here) {
                            throw new PatchException("VCDIFF COPY address " + addr + " is out of bounds (here=" + here + ").");
                        }
                        near[nextSlot] = addr;
                        nextSlot = (nextSlot + 1) & 3;
                        same[addr % (3 * 256)] = addr;

                        for (int i = 0; i < size; i++) {
                            int srcIdx = addr + i;
                            if (srcIdx < copySegLen) {
                                if (copySeg == null) {
                                    throw new PatchException("VCDIFF COPY references a missing source/target segment.");
                                }
                                target[targetPos++] = copySeg[srcIdx];
                            } else {
                                int tIdx = srcIdx - copySegLen;
                                if (tIdx >= targetPos) {
                                    throw new PatchException("VCDIFF COPY references undecoded target bytes.");
                                }
                                target[targetPos++] = target[tIdx];
                            }
                        }
                    }
                    default -> throw new PatchException("Unknown VCDIFF opcode type: " + type);
                }
            }
        }
        if (targetPos != targetWinLen) {
            throw new PatchException("VCDIFF window produced " + targetPos + " bytes, expected " + targetWinLen + ".");
        }
        return target;
    }

    private static int readAddrVarint(byte[] buf, int[] posRef) throws PatchException {
        long val = readVarintFromArray(buf, posRef[0]);
        posRef[0] = varintAdvance(buf, posRef[0]);
        if (val < 0 || val > Integer.MAX_VALUE) {
            throw new PatchException("VCDIFF address varint is out of range.");
        }
        return (int) val;
    }

    private static long readVarintFromArray(byte[] buf, int pos) throws PatchException {
        long val = 0;
        int count = 0;
        while (pos < buf.length) {
            int b = buf[pos++] & 0xFF;
            val = (val << 7) | (b & 0x7F);
            count++;
            if ((b & 0x80) == 0) {
                return val;
            }
            if (count > 9) {
                throw new PatchException("VCDIFF varint overflow.");
            }
        }
        throw new PatchException("VCDIFF patch ended unexpectedly while reading a varint.");
    }

    private static int varintAdvance(byte[] buf, int pos) throws PatchException {
        int count = 0;
        while (pos < buf.length) {
            int b = buf[pos++] & 0xFF;
            count++;
            if ((b & 0x80) == 0) {
                return pos;
            }
            if (count > 9) {
                throw new PatchException("VCDIFF varint overflow.");
            }
        }
        throw new PatchException("VCDIFF patch ended unexpectedly while advancing a varint.");
    }

    private static long readVarint(InputStream in) throws IOException {
        long val = 0;
        int count = 0;
        while (true) {
            int b = in.read();
            if (b == -1) {
                throw new PatchException("VCDIFF patch ended unexpectedly while reading a varint.");
            }
            val = (val << 7) | (b & 0x7F);
            count++;
            if ((b & 0x80) == 0) {
                return val;
            }
            if (count > 9) {
                throw new PatchException("VCDIFF varint overflow.");
            }
        }
    }

    private static int readByteOrFail(InputStream in, String what) throws IOException {
        int b = in.read();
        if (b == -1) {
            throw new PatchException("Patch ended unexpectedly while reading " + what + ".");
        }
        return b;
    }

    private static byte[] readExact(InputStream in, int len) throws IOException {
        byte[] buf = in.readNBytes(len);
        if (buf.length != len) {
            throw new EOFException("Patch ended unexpectedly (needed " + len + " bytes, got " + buf.length + ").");
        }
        return buf;
    }

    private static void skipExact(InputStream in, long len) throws IOException {
        long remaining = len;
        while (remaining > 0) {
            long skipped = in.skip(remaining);
            if (skipped > 0) {
                remaining -= skipped;
            } else {
                if (in.read() == -1) {
                    throw new PatchException("Patch ended unexpectedly while skipping header bytes.");
                }
                remaining--;
            }
        }
    }

    private static int checkedWindowInt(long val, String label) throws PatchException {
        if (val < 0 || val > MAX_VCDIFF_WINDOW_BYTES) {
            throw new PatchException("VCDIFF " + label + " length (" + val + ") is out of bounds.");
        }
        return (int) val;
    }

    /** RFC 3284 Section 5.6 default instruction code table (256 entries). */
    private static CodeEntry[] buildDefaultCodeTable() {
        CodeEntry[] t = new CodeEntry[256];
        int idx = 0;
        // 0: RUN, size 0
        t[idx++] = new CodeEntry(OP_RUN, 0, 0, OP_NOOP, 0, 0);
        // 1..18: ADD, sizes 0..17
        for (int s = 0; s <= 17; s++) {
            t[idx++] = new CodeEntry(OP_ADD, s, 0, OP_NOOP, 0, 0);
        }
        // 19..162: COPY, modes 0..8, sizes 0, 4..18
        for (int mode = 0; mode <= 8; mode++) {
            t[idx++] = new CodeEntry(OP_COPY, 0, mode, OP_NOOP, 0, 0);
            for (int s = 4; s <= 18; s++) {
                t[idx++] = new CodeEntry(OP_COPY, s, mode, OP_NOOP, 0, 0);
            }
        }
        // 163..234: ADD (1..4) + COPY (4..6) for modes 0..5
        for (int mode = 0; mode <= 5; mode++) {
            for (int addSize = 1; addSize <= 4; addSize++) {
                for (int copySize = 4; copySize <= 6; copySize++) {
                    t[idx++] = new CodeEntry(OP_ADD, addSize, 0, OP_COPY, copySize, mode);
                }
            }
        }
        // 235..246: ADD (1..4) + COPY (4) for modes 6..8
        for (int mode = 6; mode <= 8; mode++) {
            for (int addSize = 1; addSize <= 4; addSize++) {
                t[idx++] = new CodeEntry(OP_ADD, addSize, 0, OP_COPY, 4, mode);
            }
        }
        // 247..255: COPY (4, modes 0..8) + ADD (1)
        for (int mode = 0; mode <= 8; mode++) {
            t[idx++] = new CodeEntry(OP_COPY, 4, mode, OP_ADD, 1, 0);
        }
        if (idx != 256) {
            throw new IllegalStateException("RFC 3284 default code table must have 256 entries, got " + idx);
        }
        return t;
    }

    // ------------------------------------------------------------------ external xdelta3 fallback

    private static boolean runExternalXdelta3(
            Path basePath, Path patchPath, Path outPath, boolean skipChecksum, List<String> warnings, String reason)
            throws IOException {
        String exe = findXdelta3Binary();
        if (exe == null) {
            throw new PatchException(reason + ", which requires the external xdelta3 tool. "
                    + "Install xdelta3 on your PATH (or patch the ROM with Delta Patcher) and try again.");
        }
        List<String> cmd = new ArrayList<>();
        cmd.add(exe);
        cmd.add("-d");
        cmd.add("-f");
        if (skipChecksum) {
            cmd.add("-n");
        }
        cmd.add("-s");
        cmd.add(basePath.toString());
        cmd.add(patchPath.toString());
        cmd.add(outPath.toString());

        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        Process p = pb.start();
        p.getOutputStream().close();
        String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
        int code;
        try {
            code = p.waitFor();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            p.destroyForcibly();
            throw new PatchException("External xdelta3 process was interrupted.", e);
        }
        if (code != 0) {
            throw new PatchException("External xdelta3 failed (exit " + code + ")"
                    + (output.isEmpty() ? "." : ": " + output));
        }
        warnings.add("Applied using system xdelta3 (" + reason.toLowerCase(Locale.ROOT) + ").");
        return true;
    }

    private static String findXdelta3Binary() {
        String pathEnv = System.getenv("PATH");
        if (pathEnv == null) {
            return null;
        }
        boolean win = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        String[] candidates = win ? new String[]{"xdelta3.exe", "xdelta.exe"} : new String[]{"xdelta3", "xdelta"};
        for (String dir : pathEnv.split(File.pathSeparator)) {
            if (dir.isBlank()) {
                continue;
            }
            for (String name : candidates) {
                File f = new File(dir, name);
                if (f.isFile() && f.canExecute()) {
                    return f.getAbsolutePath();
                }
            }
        }
        return null;
    }
}
