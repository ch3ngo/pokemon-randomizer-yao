@ Pokemon Randomizer YAO, GPL-3.0-or-later. Added 23/10/2026.
@ Position-independent Thumb cap hooks. Native addresses are for verified Emerald English.
@ Assemble with GNU arm-none-eabi-as, link at text address zero, then objcopy to binary.
@ Gen3HardLevelCapPatch embeds that template and fills caller/milestone tables at randomization.
@ Only the named level-limit callers see level 100 at the cap. Normal UI reads remain accurate.
@ EXP writes to the player's party or the daycare withdrawal temporary are clamped separately.
@ Capped Pokemon below natural level 100 still receive their normal battle EVs.
.syntax unified
.cpu arm7tdmi
.thumb
.text
.global get_hook, set_hook, get_original, set_original, cap_level
get_hook:
    push {r4,r5,r6,r7,lr}
    mov r4,lr
    bl get_owned_original
    movs r5,r0
    adr r6,level_callers
1:  ldr r0,[r6]
    adds r6,#4
    cmp r0,#0
    beq 3f
    cmp r0,r4
    bne 1b
    bl cap_level
    cmp r5,r0
    bl enforce_cap
3:  movs r0,r5
    pop {r4,r5,r6,r7}
    pop {r3}
    bx r3

set_hook:
    push {r4,r5,r6,r7,lr}
    sub sp,#12
    movs r4,r0
    movs r5,r1
    movs r6,r2
    mov r7,lr
    cmp r5,#25
    bne 8f
    ldr r0,party_begin
    cmp r4,r0
    blo 4f
    ldr r0,party_end
    cmp r4,r0
    blo 5f
4:  ldr r0,daycare_caller
    cmp r7,r0
    bne 8f
5:  bl cap_level
    cmp r0,#100
    bhs 8f
    adds r0,#1
    str r0,[sp,#0]
    movs r0,r4
    movs r1,#11
    movs r2,#0
    bl get_original
    ldr r1,base_stats
    movs r2,#28
    muls r0,r2
    adds r1,r0
    ldrb r1,[r1,#19]
    cmp r1,#5
    bhi 8f
    movs r2,#101
    muls r1,r2
    ldr r0,[sp,#0]
    adds r0,r1
    lsls r0,#2
    ldr r1,experience_tables
    ldr r0,[r1,r0]
    subs r0,#1
    str r0,[sp,#0]
    movs r0,r4
    movs r1,#25
    movs r2,#0
    bl get_original
    ldr r1,[sp,#0]
    cmp r0,r1
    blo 6f
    str r0,[sp,#0]
6:  ldr r0,[r6]
    ldr r1,[sp,#0]
    cmp r0,r1
    bls 8f
    mov r6,sp
8:  movs r0,r4
    movs r1,r5
    movs r2,r6
    bl set_original
    add sp,#12
    pop {r4,r5,r6,r7}
    pop {r3}
    bx r3

cap_level:
    push {r4,r5,r6,lr}
    ldr r0,game_clear_flag
    ldr r3,flag_get
    bl call_r3
    cmp r0,#0
    bne 11f
    adr r4,milestones
    movs r5,#13
9:  ldrh r0,[r4]
    ldr r3,flag_get
    bl call_r3
    cmp r0,#0
    beq 10f
    adds r4,#4
    subs r5,#1
    bne 9b
11: movs r0,#100
    b 12f
10: ldrb r0,[r4,#2]
12: pop {r4,r5,r6}
    pop {r3}
    bx r3
call_r3:
    bx r3
.balign 4
get_original:
    .byte 0x10,0xb5,0x04,0x1c,0x0b,0x1c,0x18,0x1c
    push {r3}
    ldr r3,get_return
    mov r12,r3
    pop {r3}
    bx r12
.balign 4
set_original:
    .byte 0x00,0xb5,0x03,0x1c,0x08,0x1c,0x37,0x38
    push {r3}
    ldr r3,set_return
    mov r12,r3
    pop {r3}
    bx r12
.balign 4
.global party_begin, party_end, daycare_caller, base_stats, experience_tables, game_clear_flag, flag_get, get_return, set_return, level_callers, milestones
party_begin: .word 0x020244ec
party_end: .word 0x020244ec+600
daycare_caller: .word 0x0806fd41
base_stats: .word 0x083203cc
experience_tables: .word 0x0831f72c
game_clear_flag: .word 0x864
flag_get: .word 0x0809d791
get_return: .word 0x0806a521
set_return: .word 0x0806acb5
level_callers:
    .space 32
milestones:
    .space 52

.balign 4
.global daycare_hook, daycare_original, daycare_return
daycare_hook:
    push {r4,r5,r6,r7,lr}
    sub sp,#4
    movs r4,r0
    movs r5,r1
    movs r1,#0
    bl daycare_original
    movs r6,r0
    movs r0,r4
    movs r1,r5
    bl daycare_original
    movs r7,r0
    bl cap_level
    cmp r0,r6
    bhs 13f
    movs r0,r6
13: cmp r7,r0
    bls 14f
    movs r7,r0
14: movs r0,r7
    add sp,#4
    pop {r4,r5,r6,r7}
    pop {r3}
    bx r3
.balign 4
daycare_original:
    .byte 0x30,0xb5,0x95,0xb0,0x04,0x1c,0x0d,0x1c
    push {r3}
    ldr r3,daycare_return
    mov r12,r3
    pop {r3}
    bx r12
.balign 4
daycare_return:
    .word 0x0806fdf5

.balign 4
get_owned_original:
    movs r7,r0
    b get_original

enforce_cap:
    blo 17f
    push {lr}
    cmp r5,#100
    bhs 16f
    ldr r0,ev_caller
    cmp r4,r0
    bne 16f
    movs r0,r7
    movs r1,#57
    movs r2,#0
    bl get_original
    cmp r0,#0
    beq 16f
    ldr r0,fainted_battler
    ldrb r0,[r0]
    movs r2,#88
    muls r0,r2
    ldr r1,battle_mons
    ldrh r1,[r1,r0]
    movs r0,r7
    ldr r3,gain_evs
    bl call_r3
16: movs r5,#100
    pop {r3}
    bx r3
17: bx lr
.balign 4
.global ev_caller, fainted_battler, battle_mons, gain_evs
ev_caller: .word 0x0804a5bf
fainted_battler: .word 0x0202420d
battle_mons: .word 0x02024084
gain_evs: .word 0x0806dadd
