package com.uprfvx.romio.romhandlers;

/* Pokemon Randomizer YAO, GPL-3.0-or-later. Added 24/10/2026. */

import java.util.*;

/** Repack existing shop storage without allocating executable space or changing native shop code. */
final class CtrShopTable {
    private CtrShopTable() { }
    record Plan(int start, int capacity, int counts, int[] pointers, int bias, int[] original, Set<Integer> fixed) {
        int[] sizes(byte[] data) {
            int[] sizes = new int[original.length];
            int at=start;
            for(int i=0;i<sizes.length;i++) {
                sizes[i]=data[counts+i]&255;
                if(sizes[i]<1 || fixed.contains(i)&&sizes[i]!=original[i] || word(data,pointers[i])-bias!=at)
                    throw new IllegalArgumentException("Unexpected shop table layout");
                at=Math.addExact(at,sizes[i]*2);
            }
            if(at>start+capacity)throw new IllegalArgumentException("Shop table exceeds its original storage");
            return sizes;
        }
        int uniformLimit() {
            int fixedSlots=0, count=0;
            for(int i=0;i<original.length;i++)if(fixed.contains(i))fixedSlots+=original[i];else count++;
            return count==0?0:Math.min(30,(capacity/2-fixedSlots)/count);
        }
        byte[] write(byte[] data, List<List<Integer>> shops) {
            sizes(data); // Validate the current table before preparing a fully isolated replacement.
            if(shops.size()!=original.length)throw new IllegalArgumentException("Shop count changed");
            int needed=0;
            for(int i=0;i<shops.size();i++) {
                int n=shops.get(i).size();
                if(n<1||n>255||fixed.contains(i)&&n!=original[i])throw new IllegalArgumentException("Unsupported shop size");
                needed=Math.addExact(needed,n*2);
                for(int id:shops.get(i))if(id<=0||id>65535)throw new IllegalArgumentException("Invalid shop item");
            }
            if(needed>capacity)throw new IllegalArgumentException("Shop storage budget exceeded");
            byte[] result=data.clone();int at=start;
            Arrays.fill(result,start,start+capacity,(byte)0);
            for(int i=0;i<shops.size();i++) {
                put(result,pointers[i],at+bias);result[counts+i]=(byte)shops.get(i).size();
                for(int id:shops.get(i)) {result[at++]=(byte)id;result[at++]=(byte)(id>>>8);}
            }
            sizes(result);
            return result;
        }
    }

    static Plan code(byte[] data,int start,int[] original,Set<Integer> fixed) {
        try {
            int counts=counts(data,original);
            byte[] prefix=new byte[12];int at=start;
            for(int i=0;i<3;i++){put(prefix,i*4,at+0x100000);at+=original[i]*2;}
            int table=unique(data,prefix);if(table<0)return null;
            int[] pointers=new int[original.length];for(int i=0;i<pointers.length;i++)pointers[i]=table+4*i;
            int end=start+Arrays.stream(original).sum()*2;
            for(int p=0;p+4<=data.length;p+=4) {
                int target=word(data,p)-0x100000;
                if(target>=start&&target<end && (p<table||p>=table+pointers.length*4))return null;
            }
            // Both native tables must be consumed together by the shop routine's adjacent ARM literal entries.
            byte[] literals=new byte[8];put(literals,0,counts+0x100000);put(literals,4,table+0x100000);
            if(unique(data,literals)<0)return null;
            return validate(data,start,counts,pointers,0x100000,original,fixed);
        } catch(RuntimeException e){return null;}
    }

    static Plan cro(byte[] data,int start,int[] original,Set<Integer> fixed) {
        try {
            if(word(data,0x80)!=0x304f5243)return null;
            int segs=word(data,0xc8), count=word(data,0xcc), ro=-1, rw=-1, roIndex=-1, rwIndex=-1;
            if(count<1||count>16)return null;
            for(int i=0;i<count;i++) {
                int row=segs+i*12,type=word(data,row+8);
                if(type==1){ro=word(data,row);roIndex=i;}
                if(type==2){rw=word(data,row);rwIndex=i;}
            }
            if(ro<0||rw<0)return null;
            int reloc=word(data,0x128), relocCount=word(data,0x12c), flags=(roIndex<<8)|2;
            if(relocCount<1||relocCount>100000||reloc<0||reloc+12L*relocCount>data.length)return null;
            int first=-1;
            for(int i=0;i<relocCount;i++) {
                int row=reloc+i*12, source=word(data,row);
                if((source&15)==rwIndex&&word(data,row+4)==flags&&word(data,row+8)==start-ro) {
                    if(first>=0)return null;first=source>>>4;
                }
            }
            if(first<0)return null;
            int[] pointers=new int[original.length];Arrays.fill(pointers,-1);
            for(int i=0;i<relocCount;i++) {
                int row=reloc+i*12,source=word(data,row), relative=(source>>>4)-first;
                if((source&15)==rwIndex&&word(data,row+4)==flags&&relative>=0&&relative%4==0&&relative/4<pointers.length) {
                    int slot=relative/4;if(pointers[slot]>=0||word(data,rw+first+relative)!=0)return null;
                    pointers[slot]=row+8; // Change relocation addends; leave loader patch locations and types intact.
                }
            }
            for(int p:pointers)if(p<0)return null;
            Set<Integer> owned=new HashSet<>();for(int p:pointers)owned.add(p);
            int end=start+Arrays.stream(original).sum()*2;
            for(int i=0;i<relocCount;i++) {
                int row=reloc+i*12,target=ro+word(data,row+8);
                if(word(data,row+4)==flags && target>=start && target<end && !owned.contains(row+8))return null;
            }
            int counts=counts(data,original), bindings=0;
            for(int i=0;i<relocCount;i++) {
                int row=reloc+i*12,source=word(data,row),sourceSegment=source&15;
                if(sourceSegment>=count || word(data,segs+sourceSegment*12+8)!=0
                        || word(data,segs+sourceSegment*12+4)==0 || word(data,row+4)!=flags || word(data,row+8)!=counts-ro) continue;
                for(int j=0;j<relocCount;j++) {
                    int next=reloc+j*12;
                    if(word(data,next)==source+64 && word(data,next+4)==(rwIndex<<8|2) && word(data,next+8)==first)bindings++;
                }
            }
            if(bindings!=1)return null;
            return validate(data,start,counts,pointers,-ro,original,fixed);
        } catch(RuntimeException e){return null;}
    }

    private static Plan validate(byte[] data,int start,int counts,int[] pointers,int bias,int[] original,Set<Integer> fixed) {
        if(start<0||counts<0)return null;
        int capacity=Arrays.stream(original).sum()*2;
        if(start+(long)capacity>data.length || counts<start+capacity&&counts+original.length>start)return null;
        Plan plan=new Plan(start,capacity,counts,pointers,bias,original.clone(),Set.copyOf(fixed));plan.sizes(data);return plan;
    }
    private static int counts(byte[] data,int[] original) {
        if(original.length<8)throw new IllegalArgumentException("No stable primary-shop prefix");
        byte[] prefix=new byte[8];for(int i=0;i<8;i++)prefix[i]=(byte)original[i];
        return unique(data,prefix);
    }
    private static int unique(byte[] data,byte[] pattern) {
        int found=-1;
        outer:for(int p=0;p+pattern.length<=data.length;p++) {
            for(int i=0;i<pattern.length;i++)if(data[p+i]!=pattern[i])continue outer;
            if(found>=0)return -1;found=p;
        }
        return found;
    }
    private static int word(byte[] b,int p){return(b[p]&255)|(b[p+1]&255)<<8|(b[p+2]&255)<<16|b[p+3]<<24;}
    private static void put(byte[] b,int p,int v){for(int i=0;i<4;i++)b[p+i]=(byte)(v>>>(i*8));}
}
