; Pokemon Randomizer YAO, GPL-3.0-or-later. Added 23/10/2026.
; English Crystal. Table levels are assembler fixtures, replaced with final teams by the randomizer.
SECTION "cap cmp vector", ROM0[$18]
 jp CapCompare
 ds 5,0
SECTION "cap D vector", ROM0[$20]
 push af
 call CapGet
 ld d,a
 pop af
 ret
 ds 1,0
SECTION "cap table",ROM0[$be]
CapTable:
 FOR n,8
  dw $d857
  db 1<<n, 9+n*4
 ENDR
 FOR n,5
  dw $db29
  db 1<<n, 40+n*3
 ENDR
SECTION "cap resolver",ROM0[$3fb5]
CapGet:
 push bc
 push de
 push hl
 ld a,[$da7a]
 bit 4,a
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
CapHelperEnd:
 ASSERT @<=$4000
SECTION "award guard",ROMX[$7e86],BANK[$f]
CapGuard:
 push af
 push hl
 push de
 ld hl,10
 add hl,de
 ld a,[hl]
 rst $18
 pop de
 pop hl
 jr nz,.allowed
 pop af
 pop hl
 pop bc
 jp $70b9
.allowed
 pop af
 xor a
 ldh [$ffb4],a
 ret
CapGuardEnd:
SECTION "daycare caps",ROMX[$7a0b],BANK[3]
CapDaycareOne:
 ld a,[$df2b]
 jr CapClampDaycare
CapDaycareTwo:
 ld a,[$df64]
CapClampDaycare:
 push bc
 push af
 ld b,a
 call CapGet
 cp b
 jr nc,.max
 ld a,b
.max
 ld b,a
 ld a,d
 cp b
 jr c,.level
 ld d,b
.level
 pop af
 pop bc
 ret
CapDaycareEnd:
