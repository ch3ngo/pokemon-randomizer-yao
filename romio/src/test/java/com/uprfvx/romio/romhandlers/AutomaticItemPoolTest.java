package com.uprfvx.romio.romhandlers;

import com.uprfvx.romio.constants.ItemIDs;
import com.uprfvx.romio.gamedata.Item;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AutomaticItemPoolTest {
    @Test
    void mailIsExcludedEvenWhenBadItemsAreAllowedAndBerriesStayEligible() {
        Item firstMail = new Item(ItemIDs.mail1, "Carta"), lastMail = new Item(ItemIDs.mail12, "Sobre");
        Item berry = new Item(ItemIDs.oranBerry, "Baya Aranja"), bad = new Item(ItemIDs.nugget, "Item");
        bad.setBad(true);
        var rom = new Gen4RomHandler() {
            @Override public List<Item> getItems() { return List.of(firstMail, lastMail, berry, bad); }
        };
        assertEquals(java.util.Set.of(berry, bad), rom.getAllowedItems());
        assertEquals(java.util.Set.of(berry), rom.getNonBadItems());
    }
}
