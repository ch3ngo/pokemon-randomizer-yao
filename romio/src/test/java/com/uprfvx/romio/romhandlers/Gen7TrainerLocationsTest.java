package com.uprfvx.romio.romhandlers;

import org.junit.jupiter.api.Test;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class Gen7TrainerLocationsTest {
    @Test
    void readsDedicatedTrainerEntitiesAndIgnoresOtherScriptRanges() {
        byte[] data = new byte[4 + 3 * 84];
        var buffer = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        buffer.putInt(0, 3);
        for (int i = 0; i < 3; i++) buffer.putInt(4 + 84 * i, 7);
        buffer.putInt(4 + 52, 1001);
        buffer.putInt(4 + 84 + 52, 1459);
        buffer.putInt(4 + 168 + 52, 31120);
        assertEquals(List.of(1, 459), TrainerLocationReader.ctr7Trainers(data, 800));
        assertEquals(List.of(1), TrainerLocationReader.ctr7Trainers(data, 400));
        buffer.putInt(0, 400);
        assertEquals(List.of(), TrainerLocationReader.ctr7Trainers(data, 800));
    }
}
