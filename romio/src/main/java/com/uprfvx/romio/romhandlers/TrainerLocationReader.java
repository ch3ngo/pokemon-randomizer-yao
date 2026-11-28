package com.uprfvx.romio.romhandlers;

import java.util.ArrayList;
import java.util.List;

/** Reads direct NPC trainer-script references, 19/10/2026. Never treats arbitrary script bytes as trainer IDs. */
final class TrainerLocationReader {
    private TrainerLocationReader() { }

    private static int word(byte[] data, int p) {
        return (data[p] & 255) | (data[p + 1] & 255) << 8;
    }

    private static long integer(byte[] data, int p) {
        return Integer.toUnsignedLong(word(data, p) | word(data, p + 2) << 16);
    }

    static List<Integer> ds4Objects(byte[] data, int maximum) {
        if (data.length < 8) return List.of();
        long countOffset = 4 + integer(data, 0) * 20;
        if (countOffset + 4 > data.length) return List.of();
        int offset = (int) countOffset;
        return objects(data, offset + 4, integer(data, offset), 32, maximum, true);
    }

    static List<Integer> ds5Objects(byte[] data, int maximum) {
        if (data.length < 8) return List.of();
        return objects(data, 8 + (data[4] & 255) * 20, data[5] & 255, 36, maximum, false);
    }

    /** Gen 7 ET objects have a dedicated 84-byte record, unlike the story NPCs in EP objects. */
    static List<Integer> ctr7Trainers(byte[] data, int maximum) {
        if (data == null || data.length < 4) return List.of();
        long count = integer(data, 0);
        if (count > (data.length - 4L) / 84) return List.of();
        List<Integer> result = new ArrayList<>();
        for (int n = 0; n < count; n++) {
            int start = 4 + n * 84;
            // ET trainer scripts use the 1000-based trainer-script range consumed by TrainerIDGet.
            long script = integer(data, start + 52);
            long id = script - 1000;
            if (integer(data, start) == 7 && id > 0 && id <= maximum) result.add((int) id);
        }
        return result;
    }

    /** EP story NPCs refer to global/local script IDs, not directly to trainer records. */
    static List<Integer> ctr7StoryScripts(byte[] data) {
        if (data == null || data.length < 4) return List.of();
        long count = integer(data, 0);
        if (count > (data.length - 4L) / 60) return List.of();
        List<Integer> result = new ArrayList<>();
        for (int n = 0; n < count; n++) {
            long script = integer(data, 4 + n * 60 + 44);
            if (script > 0 && script <= Integer.MAX_VALUE) result.add((int) script);
        }
        return result;
    }

    private static List<Integer> objects(byte[] data, int start, long count, int size, int maximum, boolean ds4) {
        if (start + count * size > data.length) return List.of();
        List<Integer> result = new ArrayList<>();
        for (int n = 0; n < count; n++) {
            int script = word(data, start + n * size + 10);
            int id = ds4 && script >= 5000 ? script - 4999 : script - (ds4 ? 2999 : 3000);
            if (id > 0 && id <= maximum) result.add(id);
        }
        return result;
    }
}
