package com.uprfvx.romio.romhandlers;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class TrainerLocationReaderTest {
    private void word(byte[] data, int p, int value) {
        data[p] = (byte) value;
        data[p + 1] = (byte) (value >>> 8);
    }

    @Test
    void ds4SkipsBackgroundEventsAndResolvesBothNativeTrainerScriptRanges() {
        byte[] data = new byte[4 + 20 + 4 + 32 * 3];
        word(data, 0, 1);
        word(data, 24, 3);
        word(data, 28 + 10, 3000);
        word(data, 28 + 32 + 10, 5016);
        word(data, 28 + 64 + 10, 2000);
        assertEquals(List.of(1, 17), TrainerLocationReader.ds4Objects(data, 800));
    }

    @Test
    void ds5DoesNotApplyDs4sTrainerIndexOffset() {
        byte[] data = new byte[8 + 20 + 36 * 2];
        data[4] = 1;
        data[5] = 2;
        word(data, 28 + 10, 3017);
        word(data, 28 + 36 + 10, 6000);
        assertEquals(List.of(17), TrainerLocationReader.ds5Objects(data, 1000));
    }

    @Test
    void malformedCountsDoNotProduceLocationsOrThrow() {
        byte[] data = new byte[40];
        java.util.Arrays.fill(data, (byte) 255);
        assertEquals(List.of(), TrainerLocationReader.ds4Objects(data, 1000));
        assertEquals(List.of(), TrainerLocationReader.ds5Objects(data, 1000));
        assertEquals(List.of(), TrainerLocationReader.ds4Objects(new byte[0], 1000));
    }
}
