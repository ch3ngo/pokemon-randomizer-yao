package com.uprfvx.romio.romhandlers;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Added for YAO (24/11/2026): the Gen 7 personal-record ability layout. The boundary ids are the ones the previous
 * one-byte codec corrupted: 255 (largest one-byte value), 256 (first id that needs the high byte), 281
 * (Protosynthesis, whose low byte is 25, Wonder Guard) and 319 (highest id the game's own readers accept).
 *
 * <p>No ROM data is used here; the records are synthetic and every assertion is on the bytes the handler would
 * write and read back.</p>
 */
public class Gen7AbilityCodecTest {

    private static final int RECORD_SIZE = 0x54;
    private static final int[] BOUNDARY_IDS = {255, 256, 281, 319};

    private static byte[] blankRecord() {
        return new byte[RECORD_SIZE];
    }

    @Test
    public void decodesBothHalvesForEverySlot() {
        byte[] record = blankRecord();
        record[0x18] = 25;
        record[0x19] = 0;
        record[0x1A] = 55;
        record[0x48] = 1;
        record[0x49] = 1;
        record[0x4A] = 0;
        assertArrayEquals(new int[]{281, 256, 55}, Gen7AbilityCodec.readSlots(record));
    }

    @Test
    public void roundTripsBoundaryIdsInEverySlot() {
        for (int id : BOUNDARY_IDS) {
            for (int slot = 0; slot < Gen7AbilityCodec.SLOTS; slot++) {
                byte[] record = blankRecord();
                Gen7AbilityCodec.write(record, slot, id, true);
                assertEquals(id, Gen7AbilityCodec.read(record, slot),
                        "slot " + slot + " must read back id " + id);
                assertEquals((byte) (id & 0xFF), record[0x18 + slot]);
                assertEquals((byte) (id >> 8), record[0x48 + slot]);
            }
        }
    }

    @Test
    public void clearsHighBytesWhenAnIdDropsBelow256() {
        for (int slot = 0; slot < Gen7AbilityCodec.SLOTS; slot++) {
            byte[] record = blankRecord();
            Gen7AbilityCodec.write(record, slot, 281, true);
            assertEquals(1, record[0x48 + slot]);
            Gen7AbilityCodec.write(record, slot, 100, true);
            assertEquals(0, record[0x48 + slot], "high byte of slot " + slot + " must be cleared");
            assertEquals(100, Gen7AbilityCodec.read(record, slot));
        }
    }

    @Test
    public void oneByteModeNeverTouchesTheHighByte() {
        byte[] record = blankRecord();
        record[0x48] = 0x7F;
        Gen7AbilityCodec.write(record, 0, 100, false);
        assertEquals(0x7F, record[0x48]);
        assertEquals(100, record[0x18]);
    }

    @Test
    public void slotTwoDuplicationComparesWholeIds() {
        // 25 and 281 share a low byte but are different abilities; slot 2 must survive.
        assertArrayEquals(new int[]{25, 281, 55}, Gen7AbilityCodec.normalizeSlots(new int[]{25, 281, 55}));
        // The retail convention, equal complete ids, still collapses slot 2 to zero.
        assertArrayEquals(new int[]{281, 0, 55}, Gen7AbilityCodec.normalizeSlots(new int[]{281, 281, 55}));
        assertArrayEquals(new int[]{25, 0, 25}, Gen7AbilityCodec.normalizeSlots(new int[]{25, 25, 25}));
    }

    @Test
    public void zeroSecondSlotIsStoredAsACompleteCopyOfTheFirst() {
        assertArrayEquals(new int[]{281, 281, 0}, Gen7AbilityCodec.slotsForWrite(281, 0, 0));
        assertArrayEquals(new int[]{319, 256, 255}, Gen7AbilityCodec.slotsForWrite(319, 256, 255));
    }

    @Test
    public void writeThenReadIsStableAcrossExpectedTransitions() {
        byte[] record = blankRecord();
        int[] ids = {281, 0, 256};
        Gen7AbilityCodec.writeSlots(record, Gen7AbilityCodec.slotsForWrite(ids[0], ids[1], ids[2]), true);
        assertArrayEquals(new int[]{281, 281, 256}, Gen7AbilityCodec.readSlots(record));
        // A later, smaller assignment clears the high bytes it does not need.
        Gen7AbilityCodec.writeSlots(record, Gen7AbilityCodec.slotsForWrite(255, 0, 255), true);
        assertArrayEquals(new int[]{255, 255, 255}, Gen7AbilityCodec.readSlots(record));
    }

    @Test
    public void bulkRecordIsRebuiltFromRecordOrder() {
        byte[][] records = new byte[4][];
        for (int i = 0; i < records.length; i++) {
            records[i] = new byte[RECORD_SIZE];
            records[i][0] = (byte) i;
        }
        byte[] bulk = new byte[records.length * RECORD_SIZE];
        assertTrue(Gen7AbilityCodec.rebuildBulk(records, records.length, bulk));
        for (int i = 0; i < records.length; i++) {
            assertEquals(i, bulk[i * RECORD_SIZE]);
        }
    }

    @Test
    public void bulkRecordOfTheWrongSizeIsRefusedWithoutBeingTouched() {
        byte[][] records = {new byte[RECORD_SIZE], new byte[RECORD_SIZE]};
        byte[] bulk = new byte[RECORD_SIZE];
        bulk[0] = 42;
        assertFalse(Gen7AbilityCodec.rebuildBulk(records, 2, bulk));
        assertEquals(42, bulk[0]);
    }

    @Test
    public void shortRecordIsNotReadOrWritten() {
        byte[] shortRecord = new byte[0x20];
        assertEquals(0, Gen7AbilityCodec.read(shortRecord, 0));
        assertFalse(Gen7AbilityCodec.fits(shortRecord));
        Gen7AbilityCodec.write(shortRecord, 0, 319, true);
        assertArrayEquals(new byte[0x20], shortRecord);
    }
}
