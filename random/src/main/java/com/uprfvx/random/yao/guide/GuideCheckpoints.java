package com.uprfvx.random.yao.guide;

/* Pokemon Randomizer YAO, GPL-3.0-or-later. Added 23/10/2026. */

import com.uprfvx.romio.constants.*;
import com.uprfvx.romio.gamedata.Trainer;
import com.uprfvx.romio.gamedata.TotemPokemon;
import java.util.*;

/** Named first-run boss records, independent of trainer levels, storage order and rematches. */
final class GuideCheckpoints {
    private GuideCheckpoints() { }
    record Spec(String key, String kind, int stage, int[] ids, String tag, int[] totems) { }
    record Model(List<Map<String,Object>> checkpoints, List<String> missing) { }
    private static Spec trainer(String key,String kind,int stage,int... ids) {
        return new Spec(key,kind,stage,ids,null,new int[0]);
    }
    private static Spec tagged(String key,String kind,int stage,String tag) {
        return new Spec(key,kind,stage,new int[0],tag,new int[0]);
    }
    private static Spec trial(int number,int stage,int... indices) {
        return new Spec("trial"+number,"trial",stage,new int[0],null,indices);
    }
    private static void gyms(List<Spec> out,int... ids) {
        for(int i=0;i<ids.length;i++) out.add(trainer("gym"+(i+1),"gym",i+1,ids[i]));
    }
    private static void league(List<Spec> out,int firstStage,boolean anyOrder,int... ids) {
        for(int i=0;i<ids.length;i++) out.add(trainer("elite"+(i+1),"league",firstStage+(anyOrder?0:i),ids[i]));
    }
    /** Record identities come from the per-game trainer tag tables. No level or ID sorting infers story order. */
    static List<Spec> profile(int gen,int type) {
        List<Spec> out=new ArrayList<>();
        if(gen==1 || gen==2) {
            for(int i=1;i<=8;i++)out.add(tagged("gym"+i,"gym",i,"GYM"+i+"-LEADER"));
            for(int i=1;i<=4;i++)out.add(tagged("elite"+i,"league",8+i,"ELITE"+i));
            out.add(tagged("champion","champion",13,gen==1?"RIVAL8-*":"CHAMPION"));
        } else if(gen==3 && type>=0 && type<=Gen3Constants.RomType_FRLG) {
            if(type==Gen3Constants.RomType_FRLG) {
                gyms(out,414,415,416,417,418,420,419,350);league(out,9,false,410,411,412,413);
                out.add(trainer("champion","champion",13,438,439,440));
            } else {
                gyms(out,265,266,267,268,269,270,271,272);league(out,9,false,261,262,263,264);
                out.add(trainer("champion","champion",13,335));
            }
        } else if(gen==4) {
            if(type==Gen4Constants.Type_HGSS) {
                gyms(out,0x14,0x15,0x1e,0x1f,0x22,0x21,0x20,0x23);
                league(out,9,false,0xf5,0xf7,0x1a2,0xf6);out.add(trainer("champion","champion",13,0xf4));
            } else if(type==Gen4Constants.Type_DP || type==Gen4Constants.Type_Plat) {
                if(type==Gen4Constants.Type_Plat)gyms(out,0xf6,0x13b,0x13e,0x13d,0x13c,0xfa,0x13f,0x140);
                else gyms(out,0xf6,0x13b,0x13d,0x13c,0x13e,0xfa,0x13f,0x140);
                league(out,9,false,0x105,0x106,0x107,0x108);out.add(trainer("champion","champion",13,0x10b));
            }
        } else if(gen==5 && type==Gen5Constants.Type_BW) {
            out.add(trainer("gym1","gym",1,0x0b,0x0c,0x0d));
            int[] rest={0x15,0x16,0x17,0x18,0x19,0x83};
            for(int i=0;i<rest.length;i++)out.add(trainer("gym"+(i+2),"gym",i+2,rest[i]));
            out.add(trainer("gym8","gym",8,0x84,0x85));
            league(out,9,true,0xe4,0xe6,0xe7,0xe5);
            out.add(trainer("n","story",10,0x24a,0x24b));out.add(trainer("ghetsis","story",11,0xe8));
            // Alder's first Champion fight is after the postgame League round.
            int[] round2={0x233,0x235,0x236,0x234};
            for(int i=0;i<round2.length;i++)out.add(trainer("eliteRound2-"+(i+1),"league",12,round2[i]));
            out.add(trainer("champion","champion",13,0x197));
        } else if(gen==5 && type==Gen5Constants.Type_BW2) {
            int[] leaders={0x9c,0x9d,0x9a,0x99,0x9e,0x9b,0x9f,0xa0};
            for(int i=0;i<leaders.length;i++)out.add(trainer("gym"+(i+1),"gym",i+1,leaders[i],0x2fc+i));
            out.add(trainer("elite1","league",9,0x26,0x304));out.add(trainer("elite2","league",9,0x28,0x305));
            out.add(trainer("elite3","league",9,0x29,0x307));out.add(trainer("elite4","league",9,0x27,0x306));
            out.add(trainer("champion","champion",10,0x155,0x308));
        } else if(gen==6 && type==Gen6Constants.Type_XY) {
            gyms(out,6,76,21,22,23,24,25,26);league(out,9,true,269,271,187,270);
            out.add(trainer("champion","champion",10,276));
        } else if(gen==6 && type==Gen6Constants.Type_ORAS) {
            gyms(out,561,563,567,569,570,571,552,572);league(out,9,false,553,554,555,556);
            out.add(trainer("champion","champion",13,557));
        } else if(gen==7 && type==Gen7Constants.Type_SM) {
            out.add(trial(1,1,1,2));out.add(trainer("grand1","kahuna",2,23));
            out.add(trial(2,3,3));out.add(trial(3,4,4));out.add(trial(4,5,5));
            out.add(trainer("grand2","kahuna",6,90));out.add(trial(5,7,6));out.add(trial(6,8,7));
            out.add(trainer("grand3","kahuna",9,154));out.add(trainer("grand4","kahuna",10,155));
            out.add(trial(7,11,8));league(out,12,true,152,153,149,156);
            out.add(trainer("champion","champion",13,477,478,479));
        } else if(gen==7 && type==Gen7Constants.Type_USUM) {
            out.add(trial(1,1,1,2));out.add(trainer("grand1","kahuna",2,23));
            out.add(trial(2,3,9));out.add(trial(3,4,17));out.add(trial(4,5,5));
            out.add(trainer("grand2","kahuna",6,90));out.add(trial(5,7,10));out.add(trial(6,8,7));
            out.add(trainer("grand3","kahuna",9,154));out.add(trial(7,10,8));
            out.add(new Spec("necrozmaFusion","story",11,new int[0],null,new int[]{11,12}));
            out.add(new Spec("ultraNecrozma","story",12,new int[0],null,new int[]{13}));
            out.add(trial(8,13,14));out.add(trainer("grand4","kahuna",14,497));
            league(out,15,true,489,153,149,156);out.add(trainer("champion","champion",16,494,495,496));
        }
        return List.copyOf(out);
    }

    static Model collect(List<Trainer> trainers,List<TotemPokemon> totems,int gen,int type) {
        List<Map<String,Object>> rows=new ArrayList<>();List<String> missing=new ArrayList<>();
        Map<Integer,Trainer> byId=new HashMap<>();for(var t:trainers)byId.put(t.getIndex(),t);
        for(var spec:profile(gen,type)) {
            List<Trainer> members=new ArrayList<>();
            if(spec.tag()!=null) {
                boolean prefix=spec.tag().endsWith("*");String match=prefix?spec.tag().substring(0,spec.tag().length()-1):spec.tag();
                for(var t:trainers)if(t.getTag()!=null && (prefix?t.getTag().startsWith(match):t.getTag().equals(match)))members.add(t);
                if(members.isEmpty() || !prefix && members.size()!=1)missing.add(spec.key());
            } else for(int id:spec.ids()) {var t=byId.get(id);if(t==null)missing.add(spec.key()+":"+id);else members.add(t);}
            List<Integer> levels=new ArrayList<>();
            for(var t:members) {if(t.getPokemon().isEmpty())missing.add(spec.key()+":empty");else levels.add(t.getHighestLevel());}
            for(int index:spec.totems()) {
                if(index<0 || index>=totems.size()) {missing.add(spec.key()+":totem"+index);continue;}
                var boss=totems.get(index);int level=boss.getLevel();
                for(var ally:boss.getAllies().values())level=Math.max(level,ally.getLevel());levels.add(level);
            }
            if(levels.isEmpty())continue;
            Map<String,Object> row=new LinkedHashMap<>();row.put("key",spec.key());row.put("kind",spec.kind());
            row.put("stage",spec.stage());row.put("trainers",members.stream().map(Trainer::getIndex).toList());
            row.put("totems",Arrays.stream(spec.totems()).boxed().toList());
            row.put("level",Collections.max(levels));row.put("minLevel",Collections.min(levels));rows.add(row);
        }
        // A partial checkpoint list must never masquerade as a complete progression model.
        return new Model(missing.isEmpty()?List.copyOf(rows):List.of(),List.copyOf(missing));
    }
}
