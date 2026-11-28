package com.uprfvx.random.yao.guide;

import com.uprfvx.romio.romio.RomOpener;
import com.uprfvx.romio.romhandlers.RomHandler;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.io.File;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class GuideCheckpointRomRandomizerTest {
    @ParameterizedTest
    @ValueSource(strings={"Crystal (U).gbc","Emerald (U).gba","FireRed (U).gba","FireRed (S).gba",
            "Diamond (E).nds","Diamond (S).nds","Platinum (U).nds","Platinum (S).nds",
            "SoulSilver (U).nds","SoulSilver (S).nds","Black (U).nds","Black (S).nds",
            "Black 2 (U).nds","Black 2 (S).nds","Omega Ruby (E).3ds","X (E).3ds","Sun (E).3ds","Ultra Sun (E).3ds"})
    void bossCheckpointIdentitiesAndFinalLevelsExistInEveryAvailableCartridge(String name)throws Exception {
        String folder=System.getProperty("romsPath");Assumptions.assumeTrue(folder!=null);
        File file=new File(folder,name);Assumptions.assumeTrue(file.isFile(),name);
        var opener=new RomOpener();opener.setExtraMemoryAvailable(true);
        var opened=opener.openRomFile(file);assertTrue(opened.wasOpeningSuccessful());var rom=opened.getRomHandler();
        try {
            var model=GuideCheckpoints.collect(rom.getTrainers(),rom.hasTotemPokemon()?rom.getTotemPokemon():List.of(),rom.generationOfPokemon(),rom.getROMType());
            assertTrue(model.missing().isEmpty(),model.missing().toString());assertFalse(model.checkpoints().isEmpty());
            assertEquals("champion",model.checkpoints().getLast().get("key"));
            assertEquals(model.checkpoints().size(),model.checkpoints().stream().map(c->c.get("key")).distinct().count());
            for(var checkpoint:model.checkpoints())assertTrue((int)checkpoint.get("level")>=1 && (int)checkpoint.get("level")<=100);
            if(name.equals("Omega Ruby (E).3ds"))assertEquals(List.of(557),model.checkpoints().getLast().get("trainers"));
            if(name.equals("Ultra Sun (E).3ds")) {
                assertEquals(List.of(494,495,496),model.checkpoints().getLast().get("trainers"));
                assertEquals(60,model.checkpoints().getLast().get("level"));
            }
            if (rom.generationOfPokemon() == 7) {
                Map<String, Object> guide = GuideDataCollector.collect(rom, true, new GuideNames.Resolver(rom));
                assertTrue(guide.get("totems") instanceof List<?> rows && !rows.isEmpty());
                @SuppressWarnings("unchecked")
                Map<String, Object> first = (Map<String, Object>) ((List<?>) guide.get("totems")).getFirst();
                assertTrue(first.containsKey("species") && first.containsKey("level")
                        && first.containsKey("item") && first.containsKey("aura") && first.containsKey("allies"));
                assertTrue(model.checkpoints().stream().anyMatch(checkpoint -> !((List<?>) checkpoint.get("totems")).isEmpty()));
            }
        } finally {if(rom.getResourceLifetime()==RomHandler.ResourceLifetime.SAME_AS_ROMHANDLER)rom.closeResources();}
    }
}
