package com.uprfvx.romio.romhandlers;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Cartridge object events use class IDs beginning at 201, not the handler's zero-based class IDs. */
class Gen1TrainerLocationTest {
    @Test
    void classAndPartyNumbersResolveAcrossEmptyClasses() {
        int[] counts = {3, 0, 5, 1};
        assertEquals(1, Gen1RomHandler.trainerIndexForObject(201, 1, counts));
        assertEquals(3, Gen1RomHandler.trainerIndexForObject(201, 3, counts));
        assertEquals(4, Gen1RomHandler.trainerIndexForObject(203, 1, counts));
        assertEquals(8, Gen1RomHandler.trainerIndexForObject(203, 5, counts));
        assertEquals(9, Gen1RomHandler.trainerIndexForObject(204, 1, counts));
    }

    @Test
    void staticPokemonAndInvalidPartyReferencesAreNotTrainerLocations() {
        int[] counts = {3, 0, 5, 1};
        assertEquals(-1, Gen1RomHandler.trainerIndexForObject(200, 1, counts));
        assertEquals(-1, Gen1RomHandler.trainerIndexForObject(150, 50, counts));
        assertEquals(-1, Gen1RomHandler.trainerIndexForObject(201, 0, counts));
        assertEquals(-1, Gen1RomHandler.trainerIndexForObject(201, 4, counts));
        assertEquals(-1, Gen1RomHandler.trainerIndexForObject(202, 1, counts));
        assertEquals(-1, Gen1RomHandler.trainerIndexForObject(205, 1, counts));
    }
}
