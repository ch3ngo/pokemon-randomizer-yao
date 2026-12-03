/* Pokemon Randomizer YAO, GPL-3.0-or-later. Added 28/11/2026.
 * ARMv5TE Thumb-1 payload for Gen 4 (SoulSilver & Platinum, EN & ES) strict level caps.
 * Installed into ITCM (0x01FF8000+), directly reachable via 4-byte Thumb BL from both ARM9 and overlays.
 * Assembled with Keystone (KS_ARCH_ARM, KS_MODE_THUMB) and embedded in Gen4HardLevelCapPatch.java.
 *
 * Entry points:
 *   +0x00 hook_get_level_cap(mon, field=0xA1, buf=0)  -- Rare Candy check/apply & Daycare level check
 *   +0x18 hook_daycare_set_exp(mon, field=8, &newExp) -- Daycare withdraw EXP write clamp
 *   +0x60 hook_battle_exp(mon)                        -- Battle EXP clamp (preserves EVs, zeroes expGain at cap)
 *   +0xB4 get_active_cap()                            -- Reads Badges + E4 flags + SYSFLAG_GAME_CLEAR (0x964)
 *
 * Literal pool starts at +0x108 (9 words), 13-entry cap table starts at +0x12C (52 bytes). Total: 352 bytes.
 */
.syntax unified
.thumb

hook_get_level_cap:
    push {r4, lr}
    ldr  r3, fn_get_mon_data
    blx  r3
    mov  r4, r0
    bl   get_active_cap
    cmp  r4, r0
    blt  .glc_ret
    movs r4, #100
.glc_ret:
    mov  r0, r4
    pop  {r4, pc}
    mov  r8, r8

hook_daycare_set_exp:
    push {r4, r5, r6, r7, lr}
    mov  r4, r0
    mov  r5, r1
    mov  r6, r2
    bl   get_active_cap
    cmp  r0, #100
    bge  .dc_write
    adds r7, r0, #1
    mov  r0, r4
    movs r1, #5
    movs r2, #0
    ldr  r3, fn_get_mon_data
    blx  r3
    mov  r1, r7
    ldr  r3, fn_get_sp_exp
    blx  r3
    subs r7, r0, #1
    mov  r0, r4
    movs r1, #8
    movs r2, #0
    ldr  r3, fn_get_mon_data
    blx  r3
    cmp  r0, r7
    bls  .dc_clamp
    mov  r7, r0
.dc_clamp:
    ldr  r0, [r6]
    cmp  r0, r7
    bls  .dc_write
    str  r7, [r6]
.dc_write:
    mov  r0, r4
    mov  r1, r5
    mov  r2, r6
    ldr  r3, fn_set_mon_data
    blx  r3
    pop  {r4, r5, r6, r7, pc}

hook_battle_exp:
    push {r4, r5, r6, r7, lr}
    mov  r4, r0
    bl   get_active_cap
    cmp  r0, #100
    bge  .bt_done
    mov  r5, r0
    mov  r0, r4
    movs r1, #0xa1
    movs r2, #0
    ldr  r3, fn_get_mon_data
    blx  r3
    cmp  r0, r5
    blt  .bt_below
    movs r0, #0
    str  r0, [sp, #0x4c]
    b    .bt_done
.bt_below:
    mov  r0, r4
    movs r1, #5
    movs r2, #0
    ldr  r3, fn_get_mon_data
    blx  r3
    adds r1, r5, #1
    ldr  r3, fn_get_sp_exp
    blx  r3
    subs r6, r0, #1
    ldr  r0, [sp, #0x60]
    ldr  r1, [sp, #0x4c]
    cmp  r0, r6
    bhs  .bt_zero
    subs r2, r6, r0
    cmp  r1, r2
    bls  .bt_done
    str  r2, [sp, #0x4c]
    b    .bt_done
.bt_zero:
    movs r0, #0
    str  r0, [sp, #0x4c]
.bt_done:
    mov  r0, r4
    ldr  r3, fn_get_cur_lvl_exp
    blx  r3
    pop  {r4, r5, r6, r7, pc}
    mov  r8, r8

get_active_cap:
    push {r4, r5, r6, r7, lr}
    ldr  r3, fn_savedata_ptr
    blx  r3
    cmp  r0, #0
    beq  .cap_100
    mov  r4, r0
    ldr  r3, fn_get_varsflags
    blx  r3
    mov  r5, r0
    ldr  r1, clear_flag_val
    ldr  r3, fn_check_flag
    blx  r3
    cmp  r0, #0
    bne  .cap_100
    mov  r0, r4
    ldr  r3, fn_get_trainer_info
    blx  r3
    ldrb r6, [r0, #0x1a]
    adr  r4, cap_table
    movs r7, #13
.cap_loop:
    ldrh r1, [r4, #0]
    cmp  r1, #0
    bne  .cap_flag
    ldrb r2, [r4, #2]
    movs r0, #1
    lsls r0, r2
    tst  r6, r0
    beq  .cap_hit
    b    .cap_next
.cap_flag:
    mov  r0, r5
    ldr  r3, fn_check_flag
    blx  r3
    cmp  r0, #0
    beq  .cap_hit
.cap_next:
    adds r4, #4
    subs r7, #1
    bne  .cap_loop
.cap_100:
    movs r0, #100
    pop  {r4, r5, r6, r7, pc}
.cap_hit:
    ldrb r0, [r4, #3]
    pop  {r4, r5, r6, r7, pc}
    mov  r8, r8

fn_get_mon_data:     .word 0x0206E541
fn_set_mon_data:     .word 0x0206EC41
fn_get_sp_exp:       .word 0x0206FD01
fn_get_cur_lvl_exp:  .word 0x0206FCDD
fn_savedata_ptr:     .word 0x020272B1
fn_get_varsflags:    .word 0x020503D1
fn_check_flag:       .word 0x020503DD
fn_get_trainer_info: .word 0x02028EA9
clear_flag_val:      .word 0x00000964
cap_table:
    .space 52, 0
