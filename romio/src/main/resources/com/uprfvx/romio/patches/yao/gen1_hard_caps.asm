; Pokemon Randomizer YAO, GPL-3.0-or-later. Added 23/10/2026.
DEF BADGES EQU $d356
DEF HALL_COUNT EQU $d5a2
DEF DAYCARE_LEVEL EQU $da62
SECTION "cap cmp vector", ROM0[$18]
    jp CapCompare
    ds 5, 0
SECTION "cap D vector", ROM0[$20]
    push af
    call CapGet
    ld d,a
    pop af
    ret
    ds 1,0
SECTION "cap daycare D vector", ROM0[$28]
CapDaycareD:
    push af
    call CapGet
    ld d,a
    ld a,[DAYCARE_LEVEL]
    cp d
    jr c,.done
    ld d,a
.done
    pop af
    ret
    ds $38-@,0
SECTION "cap table", ROM0[$be]
; The randomizer supplies actual final boss levels, these are assembler fixture placeholders.
CapTable:
    FOR n,8
      dw BADGES
      db 1<<n, 14+n*5
    ENDR
    FOR n,5
      dw $d863+n
      db 2, 54+n*3
    ENDR
SECTION "cap helper", ROM0[$3fa6]
CapGet:
    push bc
    push de
    push hl
    ld a,[HALL_COUNT]
    and a
    jr nz,.unlimited
    ld hl,CapTable
    ld b,13
.loop
    ld e,[hl]
    inc hl
    ld d,[hl]
    inc hl
    ld a,[de]
    ld c,a
    ld a,[hli]
    and c
    ld c,[hl]
    inc hl
    jr z,.done
    dec b
    jr nz,.loop
.unlimited
    ld c,100
.done
    ld a,c
    pop hl
    pop de
    pop bc
    ret
CapCompare:
    push bc
    ld b,a
    call CapGet
    ld c,a
    ld a,b
    cp c
    jr c,.done
    cp a
.done
    pop bc
    ret
ASSERT @ <= $4000
CapHelperEnd:
SECTION "cap XP guard", ROMX[$6a4b],BANK[$15]
CapXPGuard:
    push af
    push hl
    push de
    ld hl,7
    add hl,de
    ld a,[hl]
    rst $18
    pop de
    pop hl
    jr nz,.allowed
    pop af
    pop hl
    jp $5436
.allowed
    pop af
    ld a,[$d008]
    ret
CapXPGuardEnd:
