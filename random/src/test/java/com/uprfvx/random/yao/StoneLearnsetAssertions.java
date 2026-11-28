package com.uprfvx.random.yao;

import com.uprfvx.romio.gamedata.MoveLearnt;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

final class StoneLearnsetAssertions {
    private StoneLearnsetAssertions() { }
    static void verify(Map<Integer,List<MoveLearnt>> before, Map<Integer,List<MoveLearnt>> after,
                       List<StoneEvolutionLearnsets.Route> routes) {
        for(var entry:before.entrySet()) assertTrue(after.get(entry.getKey()).containsAll(entry.getValue()),"Own moves preserved: "+entry.getKey());
        for(var route:routes) {
            var parent=before.get(route.from());var child=after.get(route.to());
            if(parent==null||child==null)continue;
            for(var move:parent) if(move.level>1) assertTrue(child.stream().filter(m->m.level==move.level).count()
                    >=parent.stream().filter(m->m.level==move.level).count(),"Missing learning level: "+route);
            Set<Integer> inherited=new HashSet<>();parent.forEach(m->inherited.add(m.move));
            for(var move:child) if(!before.get(route.to()).contains(move)) assertFalse(inherited.contains(move.move),"Copied parent move: "+route);
        }
    }
}
