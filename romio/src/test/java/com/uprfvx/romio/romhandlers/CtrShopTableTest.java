package com.uprfvx.romio.romhandlers;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CtrShopTableTest {
    final int[] sizes={1,2,3,4,5,6,7,8,9,3,7};
    final Set<Integer> fixed=Set.of(0,1,2,3,4,5,6,7,8);
    private void put(byte[] b,int p,int value){for(int i=0;i<4;i++)b[p+i]=(byte)(value>>>(8*i));}
    private byte[] code() {
        byte[] b=new byte[0x800];int at=0x100;
        for(int i=0;i<sizes.length;i++) {
            b[0x80+i]=(byte)sizes[i];put(b,0x300+4*i,at+0x100000);
            for(int j=0;j<sizes[i];j++){b[at]=(byte)(i+1);at+=2;}
        }
        put(b,0x40,0x100080);put(b,0x44,0x100300);return b;
    }
    private List<List<Integer>> stock() {
        List<List<Integer>> rows=new ArrayList<>();
        for(int i=0;i<sizes.length;i++)rows.add(new ArrayList<>(Collections.nCopies(fixed.contains(i)?sizes[i]:5,i+1)));
        return rows;
    }
    @Test void codeTablesRepackWithStablePrimaryStockAndCanBeReopened() {
        byte[] before=code();var plan=CtrShopTable.code(before,0x100,sizes,fixed);assertNotNull(plan);
        assertEquals(5,plan.uniformLimit());byte[] after=plan.write(before,stock());
        assertNotNull(CtrShopTable.code(after,0x100,sizes,fixed));
        assertArrayEquals(new int[]{1,2,3,4,5,6,7,8,9,5,5},plan.sizes(after));
        for(int i=0;i<before.length;i++)if(before[i]!=after[i])assertTrue(i>=0x100&&i<0x100+110||i>=0x80&&i<0x80+11||i>=0x300&&i<0x300+44);
        assertEquals(3,before[0x89]);assertEquals(7,before[0x8a]);
    }
    @Test void capacityAndFixedStockFailuresNeverMutateInput() {
        byte[] before=code(),copy=before.clone();var plan=CtrShopTable.code(before,0x100,sizes,fixed);
        var rows=stock();rows.get(9).add(40);assertThrows(IllegalArgumentException.class,()->plan.write(before,rows));
        rows.get(9).removeLast();rows.get(0).add(40);assertThrows(IllegalArgumentException.class,()->plan.write(before,rows));
        assertArrayEquals(copy,before);
        byte[] aliased=code();put(aliased,0x400,0x100102);assertNull(CtrShopTable.code(aliased,0x100,sizes,fixed));
        put(before,0x300,123);assertNull(CtrShopTable.code(before,0x100,sizes,fixed));
    }
    @Test void croRewritesRelocationAddendsRatherThanRuntimePointerSlots() {
        byte[] b=new byte[0x1800];put(b,0x80,0x304f5243);put(b,0xc8,0x200);put(b,0xcc,3);
        put(b,0x200,0x180);put(b,0x204,0x40);put(b,0x208,0);
        put(b,0x20c,0x400);put(b,0x210,0x400);put(b,0x214,1);
        put(b,0x218,0x1000);put(b,0x21c,0x100);put(b,0x220,2);
        put(b,0x128,0x1100);put(b,0x12c,sizes.length+2);int at=0x500;
        for(int i=0;i<sizes.length;i++) {
            b[0x650+i]=(byte)sizes[i];put(b,0x1100+12*i,((8+4*i)<<4)|2);
            put(b,0x1104+12*i,0x102);put(b,0x1108+12*i,at-0x400);
            for(int j=0;j<sizes[i];j++){b[at]=(byte)(i+1);at+=2;}
        }
        int binding=0x1100+sizes.length*12;
        put(b,binding,0x100);put(b,binding+4,0x102);put(b,binding+8,0x250);
        put(b,binding+12,0x140);put(b,binding+16,0x202);put(b,binding+20,8);
        var primary=Set.of(0,1,2,3,4,5,6,7);
        var plan=CtrShopTable.cro(b,0x500,sizes,primary);assertNotNull(plan);
        var rows=stock();rows.get(8).subList(5,9).clear();
        byte[] out=plan.write(b,rows);assertNotNull(CtrShopTable.cro(out,0x500,sizes,primary));
        for(int i=0;i<sizes.length;i++) {
            assertArrayEquals(Arrays.copyOfRange(b,0x1100+i*12,0x1108+i*12),Arrays.copyOfRange(out,0x1100+i*12,0x1108+i*12));
        }
        assertArrayEquals(Arrays.copyOfRange(b,0x1000,0x1100),Arrays.copyOfRange(out,0x1000,0x1100));
    }
}
