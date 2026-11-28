package com.uprfvx.random.yao.guide;

import com.uprfvx.romio.constants.*;
import com.uprfvx.romio.gamedata.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class GuideCheckpointsTest {
    private static Trainer trainer(int id,int level,String tag) {
        var t=new Trainer();t.setIndex(id);t.setTag(tag);
        t.getPokemon().add(new TrainerPokemon(new Species(1),level));return t;
    }
    private static List<Trainer> profileTeams(int gen,int type) {
        List<Trainer> teams=new ArrayList<>();
        for(var spec:GuideCheckpoints.profile(gen,type))for(int id:spec.ids())teams.add(trainer(id,20,""));
        return teams;
    }
    @Test
    void explicitPrimaryRecordsExcludeHighLevelRematchesAndKeepActualDescendingLevels() {
        var teams=profileTeams(6,Gen6Constants.Type_ORAS);
        teams.stream().filter(t->t.getIndex()==570).findFirst().orElseThrow().getPokemon().getFirst().setLevel(45);
        teams.stream().filter(t->t.getIndex()==571).findFirst().orElseThrow().getPokemon().getFirst().setLevel(30);
        teams.add(trainer(943,100,"GYM8-LEADER"));teams.add(trainer(913,100,"CHAMPION"));
        Collections.reverse(teams);
        var model=GuideCheckpoints.collect(teams,List.of(),6,Gen6Constants.Type_ORAS);
        assertTrue(model.missing().isEmpty());assertEquals(13,model.checkpoints().size());
        assertEquals(45,model.checkpoints().get(4).get("level"));assertEquals(30,model.checkpoints().get(5).get("level"));
        assertEquals(20,model.checkpoints().getLast().get("level"));
        assertEquals(12,model.checkpoints().get(11).get("stage"));
    }
    @Test
    void freelyOrderedEliteFourAndDifficultyAlternativesStayExplicit() {
        var teams=profileTeams(5,Gen5Constants.Type_BW2);
        teams.stream().filter(t->t.getIndex()==0x304).findFirst().orElseThrow().getPokemon().getFirst().setLevel(25);
        var model=GuideCheckpoints.collect(teams,List.of(),5,Gen5Constants.Type_BW2);
        assertTrue(model.missing().isEmpty());
        for(int i=8;i<12;i++)assertEquals(9,model.checkpoints().get(i).get("stage"));
        assertEquals(20,model.checkpoints().get(8).get("minLevel"));assertEquals(25,model.checkpoints().get(8).get("level"));
        assertEquals(10,model.checkpoints().getLast().get("stage"));
    }
    @Test
    void missingRecordsDisableTheWholeTrackerRatherThanInventProgress() {
        var teams=profileTeams(4,Gen4Constants.Type_HGSS);teams.removeFirst();
        var model=GuideCheckpoints.collect(teams,List.of(),4,Gen4Constants.Type_HGSS);
        assertTrue(model.checkpoints().isEmpty());assertFalse(model.missing().isEmpty());
        assertTrue(GuideCheckpoints.profile(8,0).isEmpty());
    }
    @Test
    void gen1VariantsUseHighestFinalChampionLevelAndIgnoreRematches() {
        List<Trainer> teams=new ArrayList<>();int id=1;
        for(int i=1;i<=8;i++)teams.add(trainer(id++,10+i,"GYM"+i+"-LEADER"));
        for(int i=1;i<=4;i++)teams.add(trainer(id++,30+i,"ELITE"+i));
        teams.add(trainer(id++,51,"RIVAL8-0"));teams.add(trainer(id++,55,"RIVAL8-1"));teams.add(trainer(id++,53,"RIVAL8-2"));
        teams.add(trainer(id,100,"RIVAL9-0"));
        var model=GuideCheckpoints.collect(teams,List.of(),1,0);
        assertTrue(model.missing().isEmpty());assertEquals(55,model.checkpoints().getLast().get("level"));
        assertEquals(51,model.checkpoints().getLast().get("minLevel"));
    }
    @Test
    void alolaUsesTrialDataAlliesAndTheFirstChampionInsteadOfTitleDefenses() {
        var teams=profileTeams(7,Gen7Constants.Type_USUM);teams.add(trainer(477,100,"RIVAL2-0"));
        List<TotemPokemon> totems=new ArrayList<>();
        for(int i=0;i<18;i++){var boss=new TotemPokemon(new Species(i+1));boss.setLevel(10+i);totems.add(boss);}
        var ally=new StaticEncounter(new Species(40));ally.setLevel(90);totems.get(9).getAllies().put(1,ally);
        var model=GuideCheckpoints.collect(teams,totems,7,Gen7Constants.Type_USUM);
        assertTrue(model.missing().isEmpty());assertEquals(19,model.checkpoints().size());
        assertEquals(90,model.checkpoints().stream().filter(c->c.get("key").equals("trial2")).findFirst().orElseThrow().get("level"));
        assertEquals(List.of(494,495,496),model.checkpoints().getLast().get("trainers"));
        assertEquals(20,model.checkpoints().getLast().get("level"));
    }
}
