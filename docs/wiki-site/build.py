#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Zero-dependency bilingual (EN + ES) static wiki generator for Pokemon Randomizer YAO.

Reads settings-meta.json, Settings.java (for exact default values), i18n-es.json,
and guides_data.py to generate a complete static site in docs/wiki-site/dist/
ready for Cloudflare Pages or GitHub Pages at pokerandom-yao.chengo.dev.
"""

import html
import json
import os
import re
import shutil
from pathlib import Path

from guides_data import GUIDES

ROOT = Path(__file__).resolve().parents[2]
SITE_DIR = Path(__file__).resolve().parent
DIST = SITE_DIR / "dist"

SETTINGS_META_PATH = ROOT / "random/src/main/resources/com/uprfvx/random/web/settings-meta.json"
SETTINGS_JAVA_PATH = ROOT / "random/src/main/java/com/uprfvx/random/Settings.java"
I18N_ES_PATH = ROOT / "random/src/main/resources/com/uprfvx/random/web/i18n-es.json"
IMAGES_DIR = ROOT / "docs/images"

VERSION_TAG = "v1.4.0"
DOMAIN = "pokerandom-yao.chengo.dev"

# YAO-specific options per UI section (exact defaults matching YaoSettings.java & app.js)
YAO_SECTION_OPTIONS = {
    "general": [
        {
            "key": "levelModifier",
            "en_label": "Overall level modifier (Target League / Flat / Percentage)",
            "es_label": "Modificador de nivel global (Nivel de Liga / Fijo / Porcentaje)",
            "default": "Off (percent: 0%)",
            "type": "mode (target_league, flat, percent) + target (30..100) + curve (gentle, balanced, steep) + flat (-50..+50) + percent (-90%..+300%) + levelScaleWildAndStatic (boolean)",
            "en_desc": "Scales trainer levels (and optionally wild, static, gift and Totem levels via 'Also scale wild & static Pokemon') with a live preview of both the unskippable in-game hard level caps and all story bosses. Choose between three modes: (1) Target League Level (recommended): pick your desired Champion/League ace level (e.g. 85 or 100) and smoothly stretch [Lv 5 .. vanilla Champion] using a Gentle Start, Balanced, or Steep Early curve. (2) Flat +Levels: adds a fixed level offset uniformly so gaps between consecutive trainers never widen. (3) Percentage %: classic percentage scaling. On Boundless Black 2 (and games with Strict in-game EXP level caps enabled), the game's real unskippable hard level caps are automatically substituted with these exact scaled caps. Overrides individual level modifiers. The first rival battle is never raised.",
            "es_desc": "Escala los niveles de entrenadores (y opcionalmente salvajes, estaticos, regalos y Totems) mostrando en vivo tanto los level caps duros no saltables del juego como todos los jefes de historia. Tres modos disponibles: (1) Nivel de Liga (recomendado): elige el nivel objetivo del Campeon/Liga y estira suavemente [Nv 5 .. Campeon original] con curva Inicio suave, Equilibrada o Inicio fuerte. (2) +Niveles fijos: suma un numero fijo de niveles para que la diferencia entre entrenadores nunca crezca. (3) Porcentaje %: escalado porcentual clasico. En Boundless Black 2 (y juegos con Levelcaps estrictos activos), los level caps duros no saltables del juego se sustituyen automaticamente por estos mismos valores escalados. Sustituye los modificadores individuales. El primer combate rival nunca sube.",
        },
        {
            "key": "removeNativeLevelCaps",
            "en_label": "Remove native in-game hard level caps (unlock Lv 100)",
            "es_label": "Eliminar los level caps duros nativos del juego (desbloquear Nv 100)",
            "default": "false (Off)",
            "type": "boolean (Boundless Black 2 only)",
            "en_desc": "Shown only for ROM hacks with built-in unskippable hard level caps (such as Boundless Black 2). Overwrites all 9 entries of the ROM's built-in ARM9 hard level cap table with Lv 100 so Battle EXP, Rare Candy, and Daycare are completely uncapped from the start of the game. Works independently whether or not Overall level modifier is active.",
            "es_desc": "Solo aparece en ROM hacks con level caps duros integrados no saltables (como Boundless Black 2). Sobrescribe las 9 entradas de la tabla ARM9 de level caps con Nv 100 para que la EXP de combate, Caramelos Raros y Guarderia queden sin limite desde el principio. Funciona con o sin el modificador de nivel global.",
        },
        {
            "key": "trainerMaxLevelSpread",
            "en_label": "Tighten trainer team level spread",
            "es_label": "Reducir diferencia de niveles en equipos rivales",
            "default": "-1 (Off)",
            "type": "int (-1 off, 0..10 max levels below ace) + trainerSpreadScope (all, important)",
            "en_desc": "Keeps every Pokemon on a trainer's team within a chosen maximum level gap below the trainer's ace (0 = whole team equals the ace; 1 to 4 = teammates smoothly compressed within that many levels below the ace while preserving relative order). Works independently whether or not the Overall level modifier is active, and can apply to All trainers or Bosses & important trainers only.",
            "es_desc": "Mantiene a todos los Pokemon del equipo de un entrenador dentro de una diferencia maxima de niveles respecto a su as (0 = todo el equipo al nivel del as; 1 a 4 = el resto del equipo se comprime suavemente dentro de ese margen conservando el orden relativo). Funciona de forma independiente al modificador global y puede aplicarse a Todos los entrenadores o solo a Jefes e importantes.",
        },
        {
            "key": "noPrematureEvos",
            "en_label": "No Premature Evolutions (accumulative scopes)",
            "es_label": "Sin evoluciones prematuras (ambitos acumulativos)",
            "default": "Wild + Regular trainers + Boss trainers (Static off)",
            "type": "4 accumulative booleans (Wild, Regular trainers, Boss/important trainers, Static & gift)",
            "en_desc": "Prevents low-level slots from rolling evolved Pokemon below their evolution level (or Estimated Evolution Level for stone, trade, and friendship evolutions). Toggle any combination of Wild Pokemon, Regular trainers, Boss & important trainers (plus an All trainers shortcut), and Static & gift Pokemon. Overridden in wilds if Same Evolution Stage or Keep Relations is active; respects the trainer evolution level modifier.",
            "es_desc": "Evita que aparezcan Pokemon evolucionados en niveles por debajo de su nivel de evolucion (o nivel estimado en evoluciones por piedra, intercambio o amistad). Combina libremente Pokemon salvajes, Entrenadores normales, Jefes y entrenadores importantes (con atajo Todos los entrenadores) y Pokemon estaticos y regalos.",
        },
        {
            "key": "independentSectionSeeds",
            "en_label": "Independent per-section RNG seeding",
            "es_label": "Semillas RNG independientes por seccion",
            "default": "true (On)",
            "type": "boolean",
            "en_desc": "Derives an independent deterministic sub-seed for every randomization stage from the master seed. Lets you tweak settings mid-run from your base ROM and keep every untouched section identical.",
            "es_desc": "Deriva una sub-semilla determinista independiente para cada fase desde la semilla principal. Permite ajustar opciones a mitad de partida desde la ROM base manteniendo identicas las secciones sin cambios.",
        },
        {
            "key": "starterReroll",
            "en_label": "Starter reroll counter",
            "es_label": "Contador de reroll de iniciales",
            "default": "0",
            "type": "int (0 to 10000)",
            "en_desc": "Incremented automatically when clicking 'Reroll starters only' in Spoiler Peek. Changes only the starter trio RNG stream while keeping every other randomized section identical.",
            "es_desc": "Se incrementa automaticamente al pulsar 'Rerollear solo iniciales' en el Vistazo de spoilers. Cambia unicamente los 3 iniciales manteniendo el resto del juego identico.",
        },
    ],
    "pokemon": [
        {
            "key": "excludedAbilities",
            "en_label": "Excluded abilities",
            "es_label": "Habilidades excluidas",
            "default": "[] (None)",
            "type": "list of ability IDs",
            "en_desc": "Bans specific abilities from the randomizer pool (in addition to Wonder Guard, trapping, negative and bad ability filters). Searchable by both localized ROM name and ROM description, with automatic fallback if fewer than 3 abilities remain.",
            "es_desc": "Excluye habilidades concretas del pool del randomizer (ademas de Superguarda y los filtros nativos). Buscable tanto por nombre como por descripcion leida de la ROM, con fallback seguro si quedan menos de 3.",
        },
        {
            "key": "boostFloor",
            "en_label": "Stat booster (BST floor & percent)",
            "es_label": "Potenciador de estadisticas (BST minimo y porcentaje)",
            "default": "0 (Off)",
            "type": "int (BST floor / %)",
            "en_desc": "Automatically boosts weak Pokemon below a chosen Base Stat Total floor or raises their stats by a percentage.",
            "es_desc": "Mejora automaticamente los Pokemon debiles por debajo de un BST minimo o sube sus estadisticas por porcentaje.",
        },
        {
            "key": "statEdits",
            "en_label": "Pokemon modifier (stats & types)",
            "es_label": "Modificador de Pokemon (estadisticas y tipos)",
            "default": "[] (None)",
            "type": "list of per-species edits",
            "en_desc": "Fine-tune individual base stats (quick % or per-stat values) and primary/secondary types for any species, including Mega forms independently.",
            "es_desc": "Ajusta estadisticas base individuales (porcentaje rapido o valor exacto por stat) y tipos de cualquier especie, incluyendo Megas de forma independiente.",
        },
        {
            "key": "evolutions",
            "en_label": "Custom evolutions & slot inspector",
            "es_label": "Evoluciones personalizadas e inspector de huecos",
            "default": "[] (None)",
            "type": "list of evolution edits/removals",
            "en_desc": "Inspect any Pokemon's current evolutions, see occupied/free slots (e.g. Eevee 7/7), edit triggers directly, add new evolutions, or remove existing ones.",
            "es_desc": "Inspecciona las evoluciones actuales de cualquier Pokemon, revisa huecos libres (como Eevee 7/7), edita requisitos directamente, anade nuevas evoluciones o elimina existentes.",
        },
        {
            "key": "fullyEvolvedByLevel",
            "en_label": "Every Pokemon is fully evolved by level X",
            "es_label": "Todos los Pokemon evolucionan completamente al nivel X",
            "default": "0 (Off)",
            "type": "int (15 to 100, 0 = Off)",
            "en_desc": "Condenses late level-up evolution thresholds down to the chosen level (middle stages scaled to 75%). Runs before trainer generation, so rivals, gym leaders and all trainers follow it too when 'Trainers Evolve their Pokemon' is enabled.",
            "es_desc": "Reduce los niveles altos de evolucion hasta el nivel elegido (etapas intermedias al 75%). Se aplica antes de generar entrenadores, asi que rivales, lideres y demas entrenadores tambien lo siguen si 'Trainers Evolve their Pokemon' esta activo.",
        },
        {
            "key": "stoneEvolutionsAlsoLevel",
            "en_label": "Stone evolutions also by level",
            "es_label": "Evoluciones por piedra tambien por nivel",
            "default": "false (Off)",
            "type": "boolean",
            "en_desc": "Adds distinct, non-colliding level-up evolution routes to single- and multi-branch stone evolutions where free slots exist while keeping the original stone method.",
            "es_desc": "Anade rutas de evolucion por nivel sin colisiones a evoluciones por piedra simples y ramificadas cuando existen huecos libres, manteniendo ademas la piedra original.",
        },
        {
            "key": "stoneEvolutionLearnsets",
            "en_label": "Stone-evolution learnsets",
            "es_label": "Movimientos por nivel para evoluciones por piedra",
            "default": "false (Off)",
            "type": "boolean",
            "en_desc": "Grants stone-evolved Pokemon new random moves at their pre-evolution's missing learning levels while preserving their own moves. Separate trainer learnsets get their own draw; Metronome-only mode takes priority.",
            "es_desc": "Otorga nuevos movimientos randomizados a evoluciones por piedra en los niveles de aprendizaje que les faltaban respecto a su preevolucion, conservando sus propios ataques. Los learnsets de entrenadores tiran aparte y el modo solo Metronomo tiene prioridad.",
        },
        {
            "key": "evolutionScale",
            "en_label": "Evolution level scale",
            "es_label": "Escala de niveles de evolucion",
            "default": "Off (from Lv 30, -20%, All stages, min gap +10 levels, single-evo floor Lv 30)",
            "type": "toggle + minLevel (2-60) + percent (5-90%) + scope (all, non_final, final_only) + minGap (0-20 levels) + singleFloor (0-50, 0 = Off)",
            "en_desc": "Lowers level-up evolutions at or above the chosen threshold by a percentage (floored at level 2). Runs BEFORE 'Fully evolved by level X' and 'Make Evolutions Easier' so capped evolutions (e.g. Lv 40) are never double-reduced. Choose whether the percentage applies to All stages, Early & middle stages only (e.g. lowering Mankey -> Primeape without rushing Primeape -> Annihilape), or Final stages only, and set a Minimum gap between consecutive stages (default +10 levels) so 3-stage lines never get crammed together. Also includes a configurable Strong single-evolution floor (default Lv 30, 0 = Off) so strong 2-stage lines (final BST 480+, e.g. Feebas -> Milotic, Wimpod -> Golisopod, Onix -> Steelix) do not evolve too early from percentage scaling or stone/item-to-level routes. Custom manual evolutions are never lowered.",
            "es_desc": "Reduce por porcentaje las evoluciones por nivel a partir del umbral elegido (minimo nivel 2). Se aplica ANTES de 'Todos los Pokemon evolucionan completamente al nivel X' y 'Make Evolutions Easier' para que el tope actue como techo real sin reducir dos veces. Permite elegir si el porcentaje aplica a Todas las fases, Solo fases iniciales y medias o Solo fases finales, y definir una Diferencia minima entre fases consecutivas (por defecto +10 niveles) para no apretar lineas de 3 fases. Tambien incluye un Nivel minimo configurable para evoluciones unicas fuertes (por defecto Nv 30, 0 = Desactivado) para que lineas fuertes de 2 fases (BST final 480+, como Feebas -> Milotic, Wimpod -> Golisopod u Onix -> Steelix) no evolucionen demasiado pronto. Las evoluciones manuales nunca se bajan.",
        },
    ],
    "moves": [
        {
            "key": "excludedMovesAll",
            "en_label": "Excluded moves (All / TMs / Tutors / Learnsets)",
            "es_label": "Movimientos excluidos (Todos / MT / Tutores / Por nivel)",
            "default": "[] (None)",
            "type": "4 scoped move ID lists",
            "en_desc": "Ban specific moves completely (All random pools) or only from TMs, Move Tutors, or random level-up learnsets. Uses localized ROM move names and falls back safely if a pool would become too small.",
            "es_desc": "Excluye movimientos concretos de todos los pools o unicamente de MT, Tutores o learnsets por nivel. Usa los nombres reales de la ROM con fallback seguro.",
        },
        {
            "key": "moveEdits",
            "en_label": "Move modifier",
            "es_label": "Modificador de movimientos",
            "default": "[] (None)",
            "type": "list of per-move edits",
            "en_desc": "Edit individual moves (power, accuracy, PP, type, category, priority, status/stat chances) and automatically rewrite their in-game descriptions in English and Spanish.",
            "es_desc": "Edita movimientos individuales (potencia, precision, PP, tipo, categoria, prioridad y efectos secundarios) reescribiendo automaticamente su descripcion en ingles y espanol.",
        },
        {
            "key": "healingMovePp",
            "en_label": "Recovery, boosting & protecting move PP caps",
            "es_label": "Limites de PP para curacion, boosteo y proteccion",
            "default": "0 (Off; defaults to 5 PP when toggled on)",
            "type": "int (0 = Off, 1 to 63)",
            "en_desc": "Sets separate base PP caps for recovery moves (Recover, Roost, Synthesis...), strong stat-boosting moves (Swords Dance, Dragon Dance, Quiver Dance...), and protecting moves (Protect, Detect, Endure, King's Shield, Spiky Shield, Baneful Bunker, Obstruct, Wide Guard, Quick Guard, Crafty Shield, Mat Block). Individual move PP edits take priority.",
            "es_desc": "Establece limites independientes de PP base para movimientos de curacion (Recuperacion, Respiro, Sintesis...), de boosteo fuerte (Danza Espada, Danza Dragon, Danza Aleteo...) y de proteccion (Proteccion, Deteccion, Aguante, Escudo Real, Barrera Espinosa, Bunker, Obstruccion, Vastaguardia, Anticipo, Escudo Tatami y Truco Defensa). Los cambios individuales de PP tienen prioridad.",
        },
    ],
    "difficulty": [
        {
            "key": "difficultyPresets",
            "en_label": "Difficulty presets",
            "es_label": "Perfiles de dificultad",
            "default": "Custom / Regular",
            "type": "quick preset bar",
            "en_desc": "One-click starting points: Easy, Regular, Hard, Challenge, and Completely Random. Sets trainer levels, extra Pokemon, better movesets, held items, gauntlet cap, and strict level caps in one click while allowing full fine-tuning.",
            "es_desc": "Puntos de partida rapidos: Facil, Normal, Dificil, Desafio y Totalmente random. Configura niveles, Pokemon extra, mejores movesets, objetos, limite de gauntlets y levelcaps en un clic.",
        },
        {
            "key": "incrementalMovesets",
            "en_label": "Moveset control & tuning",
            "es_label": "Control y ajuste de movesets",
            "default": "Balanced (Boss + Important + Regular, 4 evolution stages) + Match stats from Lv 26 + Drop weak from Lv 26 + Allow status ON",
            "type": "enum + 3 tier booleans (Boss, Important, Regular) + custom stage list (2..8 milestones) + 3 booleans + 2 scaled start levels",
            "en_desc": "Progressively interpolates both minimum and maximum attacking power smoothly across 4 evolution-aligned story stages: Early (Gym 1), First Evos (Gym 3), Final Evos (Gym 6), and Endgame (League), counting all hits of multi-hit moves like Triple Axel = 120 and always-crit moves x1.5, and auto-scaled with your Overall level modifier. In Custom mode, starts with 4 editable stages (editing final scaled levels directly) and lets you add up to 8 custom level/floor/ceiling milestones. Independently toggleable per trainer tier (Boss, Important, Regular). Physical/Special/Mixed stat matching and dropping low-power moves are level-oriented (defaulting near Gym 3, ramping smoothly over +20 levels) with live Gym position context.",
            "es_desc": "Interpola progresivamente la potencia minima y maxima a lo largo de 4 fases alineadas con las evoluciones: Inicio (Gimnasio 1), Primeras evos (Gimnasio 3), Evos finales (Gimnasio 6) y Final (Liga), contando todos los golpes en movimientos multigolpe como Triple Axel = 120 y criticos garantizados x1.5, autoescalado con tu Modificador de nivel global. En modo Personalizado empieza con 4 fases editables (editando niveles finales escalados) y permite anadir hasta 8 hitos. Activable de forma independiente por categoria (Jefes, Importantes, Normales). El ajuste de ataques Fisicos/Especiales/Mixtos y el descarte de movimientos debiles son configurables por nivel (por defecto cerca del Gimnasio 3, escalando en +20 niveles) con referencia en vivo del gimnasio correspondiente.",
        },
        {
            "key": "gauntletMode",
            "en_label": "Gauntlet-safe extra Pokemon",
            "es_label": "Pokemon extra seguros en gauntlets",
            "default": "cap (max 3 Pokemon) + Safe early limits (hard cap trim ON)",
            "type": "enum (cap, skip, last_only, off) + int cap (1 to 6) + earlyGameTeamCapMode (safe, custom, yolo) + earlyGameTrimOversized (bool)",
            "en_desc": "Controls extra trainer Pokemon in back-to-back no-heal chains (such as Kimono Girls or multi-battle pairs): Cap team size (default 3), Skip extras, Last member only, or Off. Also includes Early-game extra Pokemon limits: Safe Pokemon limits (default: per-game route and rod progression caps for Gen 1 to 7 and Boundless Black 2, auto-scaled by level modifiers), Custom (editable base-level cutoffs, max Pokemon per stage, and Rival 1 protection), and YOLO (ignores all early limits and gives full extra Pokemon everywhere, including Rival 1). Toggle 'Hard cap: trim oversized teams (all trainers)' (default ON) to trim oversized early regular/boss teams down to the stage cap while keeping their ace, or turn it off to only cap extra added Pokemon without shrinking vanilla teams.",
            "es_desc": "Controla los Pokemon extra en combates seguidos sin curar: Limitar tamano (por defecto 3), Omitir extras, Solo el ultimo miembro, o Desactivado. Tambien incluye Limites de Pokemon extra al inicio: Limites seguros de Pokemon (por defecto: curva de progresion real por juego para Gen 1 a 7 y Boundless Black 2, escalada automaticamente por el modificador de nivel), Personalizado (cortes de nivel base editables, max. Pokemon por fase y proteccion del primer rival) y YOLO (ignora todos los limites iniciales y da el maximo de Pokemon extra en todas partes, incluido el primer rival). Activa 'Limite estricto: recortar equipos excedidos (todos los entrenadores)' (por defecto activo) para recortar equipos iniciales sobredimensionados conservando su as, o desactivalo para limitar solo los Pokemon extra sin reducir equipos originales.",
        },
        {
            "key": "trainerItems",
            "en_label": "Trainer battle items",
            "es_label": "Objetos de combate de entrenadores",
            "default": "tiered (Limit by tier and stage)",
            "type": "enum (tiered, unchanged) + regularTrainersKeepItems (false)",
            "en_desc": "Limits mid-battle Potions and Full Restores by trainer tier and stage of the game (Gen 3 to 7). Revives are removed for everyone.",
            "es_desc": "Limita Pociones y Restaurar Todo segun la categoria del entrenador y la fase del juego (Gen 3 a 7). Elimina Revivir para todos.",
        },
        {
            "key": "incrementalDifficulty",
            "en_label": "Make difficulty incremental",
            "es_label": "Hacer la dificultad progresiva",
            "default": "off (Gentle / Balanced / Challenging / Custom)",
            "type": "enum + custom level/BST bands + 4 accumulative scopes (Wild, Regular trainers, Bosses, Static)",
            "en_desc": "Scales randomized Pokemon strength smoothly by encounter/trainer level so early routes never roll Legendaries, Mythicals, or high-BST single-stage monsters (like Aerodactyl or Volcanion), while ramping up cleanly for mid- and late-game fights. Offers 4 curves: Gentle (max BST 370/440/510/570/uncapped, Legendaries at Lv 45+), Balanced (max BST 420/490/555/610/uncapped, no Legendaries up to Lv 32, no Strong Legendaries up to Lv 42), Challenging (min-max BST 280-460, 350-525, 420-585, 470/500-630, and 500/535+ uncapped for late bosses), and Custom (edit up to 8 level bands with custom Min BST, Max BST or uncapped, and per-band Legendary/UB policy, with preset quick-loaders). Accumulatively configurable for Wild Pokemon, Regular trainers, Boss & important trainers, and Static & gift Pokemon.",
            "es_desc": "Escala la fuerza de los Pokemon randomizados segun el nivel para que al principio no salgan Legendarios, Singulares ni Pokemon de una sola fase con BST altisimo (como Aerodactyl o Volcanion), subiendo progresivamente hacia el final. Ofrece 4 curvas: Suave (BST max. 370/440/510/570/sin limite, Legendarios desde Nv 45+), Equilibrada (BST max. 420/490/555/610/sin limite, sin Legendarios hasta Nv 32 ni Legendarios fuertes hasta Nv 42), Desafiante (BST min-max 280-460, 350-525, 420-585, 470/500-630 y 500/535+ sin limite para jefes finales) y Personalizado (edita hasta 8 franjas de nivel con BST min., BST max. o sin limite y regla de Legendarios/Ultraentes por franja, con carga rapida desde preajustes). Configurable por ambito para salvajes, entrenadores normales, jefes y estaticos.",
        },
        {
            "key": "megaFinale",
            "en_label": "Mega finale",
            "es_label": "Mega Finale",
            "default": "Off",
            "type": "tier checkboxes + fromLevel (0..100) + replace + normalPoint",
            "en_desc": "Gives the last Pokemon of chosen trainer tiers a matching Mega Stone so fights end with a Mega Evolution. Boss quick-pick buttons are sorted from lowest to highest scaled level.",
            "es_desc": "Da al ultimo Pokemon de los entrenadores elegidos su Megapiedra para cerrar el combate con una Megaevolucion. Los accesos rapidos de jefes aparecen ordenados de menor a mayor nivel.",
        },
        {
            "key": "disableEnemyMegas",
            "en_label": "Disable Mega Evolutions for enemy trainers",
            "es_label": "Desactivar Megaevoluciones para entrenadores rivales",
            "default": "false (Off)",
            "type": "boolean (Gen 6, Gen 7 and Boundless Black 2)",
            "en_desc": "Strips every Mega Stone from all enemy trainers (rivals, gym leaders, evil bosses, league and regular trainers), reverts any pre-Mega trainer forms to their base form, and overrides Mega Finale so no opponent can Mega Evolve.",
            "es_desc": "Quita todas las Megapiedras a todos los entrenadores enemigos (rivales, lideres de gimnasio, jefes, Liga y entrenadores normales), revierte formas Mega previas a su forma base y anula Mega Finale para que ningun rival pueda megaevolucionar.",
        },
        {
            "key": "earlyPlayerMega",
            "en_label": "Early player Mega access & unlock point",
            "es_label": "Acceso a Megaevolucion del jugador y punto de desbloqueo",
            "default": "false (Off; start)",
            "type": "boolean + milestone (Gen 6, Gen 7 and Boundless Black 2)",
            "en_desc": "Controls when the player unlocks Mega Evolution (or disables it completely). On Gen 6 and Gen 7, patches the battle Mega Ring check to allow Mega Evolution from the start or disable it completely. On Boundless Black 2, hooks story scripts to grant the Key Stone and Mega unlock from the start (Aspertia City), after any Gym (Gym 1 Cheren through Gym 8 Marlon), or disable player Mega Evolution completely (skipping the vanilla Route 4 Colress unlock when set to Gym 3..8 or disabled). Independent of enemy Mega settings.",
            "es_desc": "Controla cuando desbloquea el jugador la Megaevolucion (o la desactiva por completo). En Gen 6 y Gen 7 parchea la comprobacion en combate para permitirla desde el principio o desactivarla. En Boundless Black 2 engancha scripts de historia para dar la Piedra Activadora desde el principio (Ciudad Engobe), tras cualquier Gimnasio (del 1 Cheren al 8 Ciprian) o desactivarla por completo (omitiendo el evento de Acromo en Ruta 4 si eliges Gimnasio 3..8 o desactivada). Independiente de los ajustes de Megaevolucion enemiga.",
        },
        {
            "key": "hardLevelCaps",
            "en_label": "Strict in-game EXP level caps",
            "es_label": "Levelcaps estrictos de EXP en el juego",
            "default": "false (Off)",
            "type": "boolean (Gen 1 to 4 beta)",
            "en_desc": "Patches battle EXP, Rare Candy, and Daycare so Pokemon cannot pass the next undefeated boss's final level cap. Unlocks level 100 after the first Champion win.",
            "es_desc": "Parchea EXP de combate, Carameloraros y Guarderia para no superar el levelcap del siguiente jefe. Desbloquea nivel 100 tras vencer al Campeon.",
        },
    ],
    "wild": [
        {
            "key": "staticNoLegendaries",
            "en_label": "Static & trade legendary / Ultra Beast filters",
            "es_label": "Filtros de legendarios y Ultraentes en estaticos e intercambios",
            "default": "false (Off)",
            "type": "4 booleans (staticNoLegendaries, staticNoUltraBeasts, tradeNoLegendaries, tradeNoUltraBeasts)",
            "en_desc": "Independently exclude legendaries/mythicals and (in Gen 7) Ultra Beasts from randomized static/gift encounters and in-game trades.",
            "es_desc": "Excluye de forma independiente legendarios/singulares y (en Gen 7) Ultraentes de estaticos/regalos e intercambios en el juego.",
        },
        {
            "key": "tradeAnyPokemon",
            "en_label": "Offer any Pokemon in in-game trades",
            "es_label": "Ofrecer cualquier Pokemon en intercambios",
            "default": "false (Off)",
            "type": "boolean",
            "en_desc": "NPC traders accept any offered species while keeping their original or randomized reward.",
            "es_desc": "Los NPC aceptan cualquier especie ofrecida manteniendo la recompensa original o randomizada.",
        },
        {
            "key": "eggBox",
            "en_label": "Egg box",
            "es_label": "Caja de huevos",
            "default": "count: 0 (Off)",
            "type": "object (count 0..90, legendary, stages, basicOnly, duplicates)",
            "en_desc": "Hands you up to 90 randomized eggs from an in-game character (Emerald).",
            "es_desc": "Entrega hasta 90 huevos randomizados mediante un personaje dentro del juego (Esmeralda).",
        },
        {
            "key": "shinyPercent",
            "en_label": "Real shiny chance",
            "es_label": "Probabilidad shiny real",
            "default": "0% (Off)",
            "type": "number (0.1% to 100%)",
            "en_desc": "Patches the game's actual shiny roll for wild, static, gift, egg, and trainer Pokemon (requires code-patch confirmation).",
            "es_desc": "Parchea la probabilidad shiny real del juego para salvajes, estaticos, regalos, huevos y entrenadores.",
        },
    ],
    "starters": [
        {
            "key": "previewStarters",
            "en_label": "Preview & reroll starters before randomizing",
            "es_label": "Ver y rerollear iniciales antes de randomizar",
            "default": "true (On in Run tab)",
            "type": "boolean (Run screen toggle)",
            "en_desc": "When starters are randomized, rolls and displays your 3 starter candidates (with types and BST) in an instant modal before writing the ROM. Reroll as many times as you want, lock in the trio, or skip to randomize blind.",
            "es_desc": "Cuando los iniciales estan randomizados, muestra al instante los 3 iniciales generados (con tipos y BST) antes de guardar la ROM. Permite rerollear todas las veces que quieras, fijar el trio o omitir para ir a ciegas.",
        },
    ],
    "items": [
        {
            "key": "shopItemCount",
            "en_label": "Secondary item shop stock size",
            "es_label": "Tamano de stock en tiendas secundarias de objetos",
            "default": "0 (Vanilla)",
            "type": "int (0 to 30)",
            "en_desc": "Configure how many items appear in non-TM secondary shops (department store floors, market stalls, secondary Poke Mart clerks). Regular Poke Marts keep their stock size.",
            "es_desc": "Configura cuantos objetos aparecen en tiendas secundarias que no venden MT (centros comerciales, puestos y dependientes secundarios). Las tiendas normales conservan su tamano.",
        },
        {
            "key": "tmShopItemCount",
            "en_label": "TM shop stock size",
            "es_label": "Tamano de stock en tiendas de MT",
            "default": "0 (Vanilla)",
            "type": "int (0 to 30)",
            "en_desc": "Configure how many TMs dedicated TM clerks sell, independently from regular secondary item shops.",
            "es_desc": "Configura cuantas MT venden los dependientes dedicados a MT, de forma independiente a las tiendas secundarias de objetos.",
        },
        {
            "key": "shopItems",
            "en_label": "Custom shop items & protected supplies",
            "es_label": "Articulos propios en tiendas y suministros protegidos",
            "default": "[] (None)",
            "type": "list of {id, price} + keepBasicShopItems + protectedItems",
            "en_desc": "Add custom items with chosen prices to regular Poke Marts while keeping everyday supplies protected.",
            "es_desc": "Anade articulos propios con precio elegido a las tiendas normales protegiendo suministros basicos.",
        },
        {
            "key": "tmScope",
            "en_label": "TM items scope",
            "es_label": "Ambito de objetos MT",
            "default": "follow (Follow item settings)",
            "type": "enum (follow, shops, ground, both, neither)",
            "en_desc": "Independently control whether TM items are randomized in shops, on the ground, both, or neither.",
            "es_desc": "Controla de forma independiente si las MT se randomizan en tiendas, en el suelo, ambos o ninguno.",
        },
        {
            "key": "npcGiftItemsMode",
            "en_label": "NPC gift items mode",
            "es_label": "Modo de objetos regalados por NPCs",
            "default": "tms_only (Only TMs)",
            "type": "enum (tms_only, all, items_only, off)",
            "en_desc": "Controls which scripted NPC item gifts are randomized when field items are randomized: Only TMs (default, randomizes only TM gifts from NPCs), All (randomizes both TM and normal item gifts), Only items (normal items only, leaves TM gifts vanilla), or Off. Key Items, HMs, tutorial Poke Balls, and Boundless Black 2's room Wii / QoL items (Infinite Rare Candy, mints, Ability Capsule) are always protected.",
            "es_desc": "Controla que regalos de objetos de NPCs se randomizan al activar objetos del suelo: Solo MTs (por defecto, solo randomiza las MTs entregadas por NPCs), Todos (MTs y objetos normales), Solo objetos (deja las MTs intactas) o Desactivado. Objetos clave, MOs, Poke Balls de tutorial y la Wii / objetos QoL de Boundless Black 2 (Caramelo Raro infinito, mentas, Capsula Habilidad) estan siempre protegidos.",
        },
        {
            "key": "allowBerriesInBadItems",
            "en_label": "Keep berries allowed with Ban Bad Items",
            "es_label": "Permitir bayas con Banear Objetos Malos",
            "default": "false (Off)",
            "type": "boolean",
            "en_desc": "Separates Berries from Mail and junk when 'Ban Bad Items' is enabled for field items, shops, Pickup, or wild held items. Turn on to keep Berries in the pool while still banning Mail and useless junk items.",
            "es_desc": "Separa las Bayas de las Cartas y objetos inutiles cuando 'Banear Objetos Malos' esta activo en suelo, tiendas, Recogida o equipados salvajes. Activalo para mantener las Bayas en el pool siguiendo baneando Cartas y chatarra.",
        },
        {
            "key": "spoilerFreeAbilityCapsule",
            "en_label": "Spoiler-free Ability Capsule prompt",
            "es_label": "Confirmacion de Capsula Habilidad sin spoilers",
            "default": "false (Off)",
            "type": "boolean (Gen 6 and 7 retail layouts)",
            "en_desc": "Hides the target ability name in the Ability Capsule confirmation prompt (English and Spanish). Currently verified for Generation 6 and 7 retail text tables; ROM hacks with backported Ability Capsules use custom text tables.",
            "es_desc": "Oculta el nombre de la habilidad destino en la confirmacion de la Capsula Habilidad (ingles y espanol). Verificado actualmente en las tablas de texto originales de Gen 6 y 7; los hackroms con Capsula Habilidad anadida usan tablas propias.",
        },
    ],
    "gamemodes": [
        {
            "key": "locke",
            "en_label": "Locke / Soft-Locke mode (experimental)",
            "es_label": "Modo Locke / Soft-Locke (experimental)",
            "default": "none (Off)",
            "type": "enum (none, soft, full)",
            "en_desc": "Removes revive items (Revive, Max Revive, Revival Herb, Sacred Ash) from shops, field items, Pickup, and Gen 5 scripted NPC gifts (replaced with random items if field items are randomized, or with your chosen replacement item(s) such as Hyper Potion, Super Potion, Max Potion, Full Restore, Ultra Ball, or Rare Candy), and (on HGSS, B2W2, and Boundless Black 2) patches Pokemon Centers and white-outs so fainted Pokemon cannot be revived.",
            "es_desc": "Elimina objetos de revivir (Revivir, Revivir Maximo, Hierba Revivir, Ceniza Sagrada) de tiendas, objetos del suelo, Recogida y regalos de NPC en Gen 5 (sustituyendolos por objetos random si los objetos estan en random, o por los objetos elegidos como Hiperpocion, Superpocion, Pocion Maxima, Restaurar Todo, Ultra Ball o Carameloraro), y (en HGSS, B2W2 y Boundless Black 2) parchea los Centros Pokemon para que los debilitados no revivan.",
        },
    ],
}

SECTION_TITLES_ES = {
    "general": "General",
    "pokemon": "Pokemon",
    "starters": "Iniciales",
    "moves": "Movimientos",
    "trainers": "Entrenadores",
    "difficulty": "Dificultad",
    "wild": "Salvajes y estaticos",
    "items": "Objetos",
    "gamemodes": "Modos de juego",
    "misc": "Otros",
}


def parse_java_defaults(java_text: str) -> dict:
    """Extracts field types and default initializers from Settings.java."""
    defaults = {}
    pat = re.compile(
        r"private\s+(boolean|int|[A-Z][A-Za-z0-9_.]+)\s+([a-zA-Z0-9_]+)\s*(?:=\s*([^;]+))?;"
    )
    for m in pat.finditer(java_text):
        ftype, name, init = m.group(1), m.group(2), m.group(3)
        if init is None:
            val = "false" if ftype == "boolean" else "0" if ftype == "int" else "null"
        else:
            val = init.strip()
            if "." in val and not val[0].isdigit():
                val = val.split(".")[-1]
        defaults[name] = {"type": ftype, "default": val}
    # Explicit overrides from SettingsSchema.freshSettings()
    defaults["selectedEXPCurve"] = {"type": "ExpCurve", "default": "MEDIUM_FAST"}
    defaults["customStarters"] = {"type": "int[3]", "default": "[1, 4, 7]"}
    defaults["genRestrictions"] = {"type": "GenRestrictions", "default": "All generations (Gen 1 to 7)"}
    defaults["battleStyle"] = {"type": "BattleStyle", "default": "UNCHANGED"}
    defaults["miscTweaks"] = {"type": "List<MiscTweak>", "default": "[] (None)"}
    defaults["startersBSTMinimum"] = {"type": "int", "default": "0"}
    defaults["startersBSTMaximum"] = {"type": "int", "default": "1000"}
    defaults["updateBaseStatsToGeneration"] = {"type": "int", "default": "6"}
    defaults["updateMovesToGeneration"] = {"type": "int", "default": "6"}
    defaults["guaranteedMoveCount"] = {"type": "int", "default": "2"}
    return defaults


def esc(s) -> str:
    return html.escape("" if s is None else str(s))


def translate(text: str, i18n_es: dict, lang: str) -> str:
    if lang != "es" or not text:
        return text or ""
    return i18n_es.get(text, text)


def wrap_tables(body_html: str) -> str:
    body_html = body_html.replace("<table>", '<div class="table-wrap"><table>')
    body_html = body_html.replace("</table>", "</table></div>")
    return body_html


def extract_toc_and_ids(body_html: str) -> tuple[str, list[tuple[str, str]]]:
    """Ensures every <h2> has an id and returns (updated_html, [(id, text), ...])."""
    toc = []
    used = set()

    def repl(m):
        attrs = m.group(1) or ""
        inner = m.group(2)
        plain = re.sub(r"<[^>]+>", "", inner).strip()
        id_m = re.search(r'id="([^"]+)"', attrs)
        if id_m:
            hid = id_m.group(1)
        else:
            base = re.sub(r"[^a-z0-9]+", "-", plain.lower()).strip("-") or "section"
            hid = base
            i = 2
            while hid in used:
                hid = f"{base}-{i}"
                i += 1
            attrs = f'{attrs} id="{hid}"'
        used.add(hid)
        toc.append((hid, plain))
        return f"<h2{attrs}>{inner}</h2>"

    updated = re.sub(r"<h2([^>]*)>(.*?)</h2>", repl, body_html, flags=re.DOTALL)
    return updated, toc


def render_home_hero(lang: str) -> str:
    if lang == "es":
        return f"""
<section class="hero-box">
  <div class="hero-kicker">Pokemon Randomizer YAO &middot; {VERSION_TAG}</div>
  <h1 class="hero-title">Documentacion oficial de Pokemon Randomizer YAO</h1>
  <p class="hero-lead">Randomizer moderno de Gen 1 a Gen 7 en ingles y espanol con interfaz web local, parcheador integrado, levelcaps estrictos de EXP, soporte para ROM hacks expandidas y presets JSON/YAML v2.</p>
  <div class="hero-actions">
    <a class="btn primary" href="https://github.com/ch3ngo/pokemon-randomizer-yao/releases" target="_blank" rel="noopener">Descargar {VERSION_TAG}</a>
    <a class="btn" href="getting-started.html">Primeros pasos</a>
    <a class="btn" href="options/general.html">Referencia de opciones</a>
  </div>
  <div class="hero-stats">
    <div class="stat"><b>Gen 1 a 7</b><span>GB, GBC, GBA, NDS y 3DS</span></div>
    <div class="stat"><b>200+ Opciones</b><span>Todos los defaults documentados</span></div>
    <div class="stat"><b>EN &amp; ES</b><span>Nombres reales desde la ROM</span></div>
    <div class="stat"><b>100% Local</b><span>Sin servidores ni subidas</span></div>
  </div>
</section>
"""
    return f"""
<section class="hero-box">
  <div class="hero-kicker">Pokemon Randomizer YAO &middot; {VERSION_TAG}</div>
  <h1 class="hero-title">Pokemon Randomizer YAO Wiki</h1>
  <p class="hero-lead">A modern Gen 1 to Gen 7 Pokemon ROM randomizer (English &amp; Spanish) with a local web interface, built-in ROM patcher, strict in-game EXP level caps, expanded ROM hack support, and nested JSON/YAML v2 presets.</p>
  <div class="hero-actions">
    <a class="btn primary" href="https://github.com/ch3ngo/pokemon-randomizer-yao/releases" target="_blank" rel="noopener">Download {VERSION_TAG}</a>
    <a class="btn" href="getting-started.html">Getting Started</a>
    <a class="btn" href="options/general.html">Options Reference</a>
  </div>
  <div class="hero-stats">
    <div class="stat"><b>Gen 1 to 7</b><span>GB, GBC, GBA, NDS &amp; 3DS</span></div>
    <div class="stat"><b>200+ Options</b><span>Every default documented</span></div>
    <div class="stat"><b>EN &amp; ES</b><span>Localized straight from ROM</span></div>
    <div class="stat"><b>100% Local</b><span>Zero cloud uploads</span></div>
  </div>
</section>
"""


def render_layout(lang: str, title: str, lead: str, body_html: str, active_slug: str,
                  rel_root: str, sidebar_html: str, switch_url: str,
                  prev_item=None, next_item=None, is_home=False) -> str:
    is_es = lang == "es"
    search_ph = "Buscar paginas u opciones..." if is_es else "Search pages or options..."
    lang_label = "EN" if is_es else "ES"
    home_href = rel_root + ("es/index.html" if is_es else "index.html")
    search_idx = rel_root + ("search-index-es.json" if is_es else "search-index-en.json")
    base_prefix = rel_root + ("es/" if is_es else "")

    body_html = wrap_tables(body_html)
    body_html, toc_items = extract_toc_and_ids(body_html)
    show_toc = (not is_home) and len(toc_items) >= 2
    toc_html = ""
    if show_toc:
        toc_title = "En esta pagina" if is_es else "On this page"
        links = "".join(f'<a href="#{esc(tid)}">{esc(ttext)}</a>' for tid, ttext in toc_items)
        toc_html = f'<aside class="toc"><div class="toc-title">{toc_title}</div>{links}</aside>'

    header_block = render_home_hero(lang) if is_home else f'<h1>{esc(title)}</h1><p class="lead">{esc(lead)}</p>'

    pager_html = ""
    if prev_item or next_item:
        p_prev = (
            f'<a class="pager-card prev" href="{prev_item[1]}"><span>&larr; {"Anterior" if is_es else "Previous"}</span><b>{esc(prev_item[0])}</b></a>'
            if prev_item else '<div></div>'
        )
        p_next = (
            f'<a class="pager-card next" href="{next_item[1]}"><span>{"Siguiente" if is_es else "Next"} &rarr;</span><b>{esc(next_item[0])}</b></a>'
            if next_item else '<div></div>'
        )
        pager_html = f'<nav class="pager">{p_prev}{p_next}</nav>'

    shell_cls = "shell" if show_toc else "shell no-toc"
    return f"""<!DOCTYPE html>
<html lang="{lang}">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>{esc(title)} - Pokemon Randomizer YAO Wiki</title>
  <link rel="icon" href="{rel_root}assets/logo.svg" type="image/svg+xml">
  <link rel="stylesheet" href="{rel_root}assets/wiki.css">
</head>
<body data-search-index="{search_idx}" data-base="{base_prefix}">
  <header class="topbar">
    <div class="topbar-left">
      <button id="menu-btn" class="btn menu-btn" type="button" aria-label="Menu">&#9776;</button>
      <a class="brand" href="{home_href}">
        <img src="{rel_root}assets/logo.svg" alt="YAO logo">
        <span>Randomizer YAO</span>
        <span class="ver-badge">{VERSION_TAG}</span>
      </a>
    </div>
    <button id="search-trigger" class="search-trigger" type="button">
      <span>&#128269;</span>
      <span class="stxt">{esc(search_ph)}</span>
      <span class="kbd">Ctrl K</span>
    </button>
    <div class="topbar-right">
      <a id="lang-btn" class="btn" href="{switch_url}" title="Switch language">{lang_label}</a>
      <button id="theme-btn" class="btn" type="button">Light</button>
      <a class="btn primary" href="https://github.com/ch3ngo/pokemon-randomizer-yao/releases" target="_blank" rel="noopener">{"Descargar" if is_es else "Download"}</a>
    </div>
  </header>
  <div class="{shell_cls}">
    <aside id="sidebar" class="sidebar">{sidebar_html}</aside>
    <main class="main">
      {header_block}
      {body_html}
      {pager_html}
      <footer>
        <span>Pokemon Randomizer YAO {VERSION_TAG} &middot; GPL-3.0-or-later</span>
        <span><a href="https://github.com/ch3ngo/pokemon-randomizer-yao" target="_blank" rel="noopener">GitHub</a> &middot; <a href="https://github.com/ch3ngo/pokemon-randomizer-yao/releases" target="_blank" rel="noopener">{"Descargas" if is_es else "Releases"}</a></span>
      </footer>
    </main>
    {toc_html}
  </div>
  <div id="cmd-backdrop" class="cmd-backdrop" role="dialog" aria-modal="true" aria-label="Search">
    <div class="cmd-modal">
      <div class="cmd-head">
        <span>&#128269;</span>
        <input id="cmd-input" class="cmd-input" type="search" placeholder="{esc(search_ph)}" autocomplete="off">
        <span class="pill">ESC</span>
      </div>
      <div id="cmd-list" class="cmd-list"></div>
    </div>
  </div>
  <script src="{rel_root}assets/wiki.js"></script>
</body>
</html>
"""


def build_sidebar(lang: str, active_slug: str, sections: list, rel_prefix: str) -> str:
    is_es = lang == "es"

    def link(slug: str, label: str, href: str) -> str:
        cls = "nav-link active" if slug == active_slug else "nav-link"
        return f'<a class="{cls}" href="{rel_prefix}{href}">{esc(label)}</a>'

    groups = [
        ("start", "Primeros pasos" if is_es else "Getting Started"),
        ("features", "Funciones YAO" if is_es else "YAO Features"),
    ]
    out = []
    for gid, gtitle in groups:
        links = [
            link(g["slug"], g["es_title"] if is_es else g["en_title"], f"{g['slug']}.html")
            for g in GUIDES if g["group"] == gid
        ]
        out.append(f'<div class="nav-group"><div class="nav-title">{esc(gtitle)}</div>{"".join(links)}</div>')

    # Options reference (exact tabs of the web UI)
    opt_title = "Referencia de opciones" if is_es else "Options Reference"
    opt_links = []
    for sec in sections:
        sid = sec["id"]
        stitle = SECTION_TITLES_ES.get(sid, sec["title"]) if is_es else sec["title"]
        opt_links.append(link(f"options/{sid}", stitle, f"options/{sid}.html"))
    out.append(f'<div class="nav-group"><div class="nav-title">{esc(opt_title)}</div>{"".join(opt_links)}</div>')

    proj_title = "Proyecto" if is_es else "Project"
    proj_links = [
        link(g["slug"], g["es_title"] if is_es else g["en_title"], f"{g['slug']}.html")
        for g in GUIDES if g["group"] == "project"
    ]
    out.append(f'<div class="nav-group"><div class="nav-title">{esc(proj_title)}</div>{"".join(proj_links)}</div>')
    return "".join(out)


# Added (13/12/2026): complete EN/ES descriptions for every native option that lacks a short tooltip in settings-meta.json,
# plus human-readable default overrides.
DEFAULT_OVERRIDES = {
    "MAKE_EVOLUTIONS_EASIER_DEFAULT_LVL": "40",
}

NATIVE_OPT_DESCS = {
    "removeTimeBasedEvolutions": (
        "Converts time-of-day evolutions (such as Espeon, Umbreon, Gligar, Sneasel, Riolu, Chingling, Budew and Happiny) into non-time-based methods (for example Sun/Moon Stones or plain level-up/friendship) so you never have to wait for morning, day or night.",
        "Convierte las evoluciones dependientes de la hora del dia (como Espeon, Umbreon, Gligar, Sneasel, Riolu, Chingling, Budew o Happiny) en metodos sin restriccion horaria (por ejemplo Piedra Solar/Lunar o subida de nivel/amistad normal) para no tener que esperar al dia o la noche.",
    ),
    "sensibleItemsOnlyForTrainerPokemon": (
        "Restricts randomized trainer held items to battle-useful items that fit the Pokemon's species, typing, or moveset instead of random junk or unusable items.",
        "Limita los objetos equipados de los entrenadores a objetos utiles en combate acordes a la especie, tipos o movimientos del Pokemon en lugar de objetos inutiles.",
    ),
    "highestLevelOnlyGetsItemsForTrainerPokemon": (
        "Only gives a randomized held item to each trainer's ace (highest-level Pokemon) instead of every member of the team.",
        "Solo entrega un objeto equipado al Pokemon de mayor nivel de cada entrenador en lugar de a todo su equipo.",
    ),
    "guaranteeXItems": (
        "Guarantees that X Attack, X Defense, X Speed, X Sp. Atk, X Sp. Def, X Accuracy, Dire Hit and Guard Spec appear in randomized shops.",
        "Garantiza que los objetos de combate (Ataque X, Defensa X, Velocidad X, Especial X, etc.) aparezcan en las tiendas randomizadas.",
    ),
    "updateMovesToGeneration": (
        "Target generation whose move power, accuracy, PP, type and category balance changes are backported into the loaded ROM.",
        "Generacion objetivo cuyos cambios de potencia, precision, PP, tipo y categoria de movimientos se aplican a la ROM cargada.",
    ),
    "assignEvoStatsRandomly": (
        "When Base Stats Follow Evolutions is active, distributes the extra base stat points gained upon evolving randomly across the six stats instead of keeping the pre-evolution's ratios.",
        "Cuando las estadisticas siguen evoluciones, reparte los puntos base extra al evolucionar de forma aleatoria entre las seis stats en vez de mantener la proporcion anterior.",
    ),
    "bstBuffNerfMaxPercentage": (
        "Maximum percentage by which a Pokemon's base stat total can be buffed or nerfed when using percentage-based BST randomization.",
        "Porcentaje maximo que puede subir o bajar el total de estadisticas base (BST) al usar la randomizacion porcentual de BST.",
    ),
    "updateBaseStatsToGeneration": (
        "Target generation whose official species base stat buffs/nerfs (e.g. Gen 6/7/8/9 stat updates) are backported into the loaded ROM.",
        "Generacion objetivo cuyos cambios oficiales de estadisticas base (por ejemplo mejoras de Gen 6/7/8/9) se aplican a la ROM cargada.",
    ),
    "selectedEXPCurve": (
        "Growth rate curve assigned to every Pokemon when Standardized EXP Curves is enabled (Medium Fast is the standard balanced curve).",
        "Curva de experiencia asignada a todos los Pokemon cuando se estandarizan las curvas (Medium Fast es la curva equilibrada estandar).",
    ),
    "dualTypeOnly": (
        "Forces every randomized Pokemon to have two distinct types rather than allowing single-type Pokemon.",
        "Fuerza a que todos los Pokemon randomizados tengan dos tipos distintos en lugar de permitir Pokemon monotipo.",
    ),
    "startersNoDualTypes": (
        "Restricts randomized starter choices to pure single-type Pokemon.",
        "Limita los iniciales randomizados a Pokemon de un solo tipo.",
    ),
    "startersNoLegendaries": (
        "Excludes legendary and mythical Pokemon from the randomized starter pool.",
        "Excluye Pokemon legendarios y singulares del pool de iniciales randomizados.",
    ),
    "startersBSTMinimum": (
        "Minimum Base Stat Total required for a Pokemon to be eligible as a randomized starter.",
        "Total minimo de estadisticas base (BST) que debe tener un Pokemon para poder salir como inicial.",
    ),
    "trainersBlockLegendaries": (
        "Prevents legendary and mythical Pokemon from appearing on randomized trainer teams.",
        "Evita que aparezcan Pokemon legendarios y singulares en los equipos de entrenadores randomizados.",
    ),
    "trainersUseLocalPokemon": (
        "Restricts trainer teams to species native to the game's regional Pokedex rather than the full National Dex.",
        "Limita los equipos de entrenadores a especies de la Pokedex regional del juego en lugar de toda la Pokedex Nacional.",
    ),
    "trainersEnforceDistribution": (
        "Ensures every type appears evenly across themed/typed trainers instead of clustering on a few common types.",
        "Garantiza una distribucion equilibrada de tipos entre entrenadores tematicos en lugar de concentrarse en unos pocos.",
    ),
    "trainersEnforceMainPlaythrough": (
        "Applies the type-distribution rule specifically across main-story Gym Leaders and Elite Four members.",
        "Aplica la distribucion equilibrada de tipos especificamente a Lideres de Gimnasio y Alto Mando de la historia principal.",
    ),
    "keepWildEvolutionFamilies": (
        "Keeps Pokemon from the same evolutionary line grouped together when mapping wild encounters.",
        "Mantiene agrupados a los Pokemon de la misma linea evolutiva al mapear encuentros salvajes.",
    ),
    "blockWildLegendaries": (
        "Excludes legendary and mythical Pokemon from randomized wild grass, cave, surf and fishing encounters.",
        "Excluye Pokemon legendarios y singulares de los encuentros salvajes randomizados.",
    ),
    "staticLevelModified": (
        "Enables scaling the levels of static overworld encounters and gift Pokemon by a percentage (blocked if Overall Level Modifier in General is on).",
        "Activa el escalado porcentual de niveles para encuentros estaticos y regalos (bloqueado si el Modificador de nivel global esta activo).",
    ),
    "staticLevelModifier": (
        "Percentage change applied to static and gift Pokemon levels (from -50% to +50%).",
        "Porcentaje aplicado a los niveles de Pokemon estaticos y regalos (de -50% a +50%).",
    ),
    "correctStaticMusic": (
        "Patches static legendary encounters so they keep their special legendary battle music even after their species is randomized (retail ROMs with verified patch only).",
        "Parchea encuentros estaticos legendarios para conservar su musica de combate especial tras randomizar la especie (solo en ROMs retail con parche verificado).",
    ),
    "totemLevelModifier": (
        "Percentage change applied to Totem Pokemon levels in Gen 7 (Sun, Moon, Ultra Sun, Ultra Moon).",
        "Porcentaje aplicado a los niveles de los Pokemon Dominantes en Gen 7 (Sol, Luna, UltraSol, UltraLuna).",
    ),
}

# Deep-dive wiki notes appended to native options that have an "i" wiki link in the web UI,
# giving concrete mechanics, edge cases, and interactions beyond the short tooltip.
WIKI_DEEP_NOTES = {
    "banPrematureEvos": (
        "How it works & accumulative scopes: On by default in YAO for Wild Pokemon, Regular trainers, and Boss & important trainers (off for Static & gift Pokemon). You can toggle each scope independently: Wild Pokemon, Regular trainers (weak/route trainers), Boss & important trainers (rivals, gym leaders, evil bosses, League), All trainers (toggles both trainer scopes), and Static & gift Pokemon. For each selected scope, checks the slot's level against each species' evolution level (or Estimated Evolution Level for stone, trade, and friendship evolutions), so only Pokemon that could legally exist at that level can roll. Overridden in Wilds if 'Same Evolution Stage' or 'Keep Relations' is active; respects the trainer evolution level modifier for Trainers.",
        "Como funciona y ambitos acumulativos: Activado por defecto en YAO para Pokemon salvajes, Entrenadores normales y Jefes/entrenadores importantes (desactivado en Estaticos y regalos). Puedes activar o desactivar cada ambito de forma independiente: Pokemon salvajes, Entrenadores normales, Jefes y entrenadores importantes, Todos los entrenadores y Pokemon estaticos y regalos. En cada ambito activo, comprueba el nivel del hueco frente al nivel de evolucion (o nivel estimado en evoluciones por piedra, intercambio o amistad) para elegir solo especies legales a ese nivel.",
    ),
    "changeImpossibleEvolutions": (
        "Details & interactions: Trade evolutions (Machoke, Kadabra, Haunter, Graveler, Boldore, Gurdurr, Phantump, Pumpkaboo) become level-up (usually Lv 37) or level-up while holding their evolution item (Scyther + Metal Coat, Onix + Metal Coat, Seadra + Dragon Scale, Slowpoke + King's Rock, Electabuzz + Electirizer, Magmar + Magmarizer, etc.). Karrablast and Shelmet evolve by leveling with the other in the party. Does not remove time, weather, or friendship checks (use Make Evolutions Easier or Remove Time Based Evolutions for those).",
        "Detalles e interacciones: Las evoluciones por intercambio (Machoke, Kadabra, Haunter, Graveler, Boldore, Gurdurr, etc.) pasan a ser por nivel (normalmente Nv 37) o subiendo de nivel llevando su objeto (Scyther + Revestimiento Metalico, Seadra + Escamadragon, etc.). No elimina restricciones de hora, clima o amistad (usa Make Evolutions Easier o Remove Time Based Evolutions para eso).",
    ),
    "makeEvolutionsEasier": (
        "Details & interactions: Removes weather (Goodra), location (Magnezone, Probopass, Leafeon, Glaceon, Crabominable, Vikavolt), known-move, party-species (Mantyke, Pancham), beauty (Milotic), and affection (Sylveon) requirements. Friendship thresholds are lowered where supported. Runs BEFORE YAO's 'Earlier level evolutions' and 'Evolution level scale', so those stack on top of the levels produced here.",
        "Detalles e interacciones: Elimina requisitos de clima (Goodra), ubicacion (Magnezone, Probopass, Leafeon, Glaceon, Vikavolt), movimiento conocido, especie en el equipo (Mantyke, Pancham), belleza (Milotic) y afecto (Sylveon). Se ejecuta ANTES de 'Earlier level evolutions' y 'Evolution level scale' de YAO.",
    ),
    "makeEvolutionsEasierLvl": (
        "Details & interactions: Default is 40. Any level-based evolution above this cap is lowered to this level (intermediate stages are scaled proportionally). Setting it to 100 keeps all vanilla level thresholds while still removing environmental/special requirements.",
        "Detalles e interacciones: Por defecto es 40. Cualquier evolucion por nivel superior a este limite se reduce hasta ese nivel (las etapas intermedias se escalan proporcionalmente). Ponerlo a 100 conserva los niveles originales mientras elimina los requisitos especiales.",
    ),
    "removeTimeBasedEvolutions": (
        "Details & interactions: Affects Day/Night friendship evolutions (Espeon -> Sun Stone / level, Umbreon -> Moon Stone / level, Budew, Chingling, Riolu), Day/Night item evolutions (Gligar, Sneasel, Happiny), and Gen 6/7 time-gated evolutions (Tyrunt, Amaura, Yungoos, Rockruff). Safe to combine with Change Impossible Evolutions and Make Evolutions Easier.",
        "Detalles e interacciones: Afecta a evoluciones por amistad de dia/noche (Espeon, Umbreon, Budew, Chingling, Riolu), por objeto y hora (Gligar, Sneasel, Happiny) y evoluciones horarias de Gen 6/7 (Tyrunt, Amaura, Yungoos, Rockruff). Se puede combinar con Change Impossible Evolutions y Make Evolutions Easier.",
    ),
    "baseStatsFollowEvolutions": (
        "Details & interactions: Randomizes the base stage's stat distribution first, then carries that profile forward when evolving so a fast physical attacker stays a fast physical attacker through its evolution line instead of flipping roles.",
        "Detalles e interacciones: Randomiza primero la distribucion de la etapa base y hereda ese perfil al evolucionar, evitando que un atacante fisico rapido se convierta en un muro especial al evolucionar.",
    ),
    "bstFollowEvolutions": (
        "Details & interactions: Ensures evolved forms keep their relative BST step-up over their pre-evolutions rather than ending up weaker after evolution.",
        "Detalles e interacciones: Garantiza que las evoluciones mantengan su mejora relativa de BST respecto a sus preevoluciones en lugar de volverse mas debiles al evolucionar.",
    ),
    "abilitiesFollowEvolutions": (
        "Details & interactions: Gives an evolved species the same randomized abilities as its pre-evolution whenever possible (respecting single-ability vs dual-ability slots and Hidden Abilities).",
        "Detalles e interacciones: Mantiene las mismas habilidades randomizadas de la preevolucion al evolucionar siempre que sea posible (respetando huecos normales y Habilidad Oculta).",
    ),
    "evosSimilarStrength": (
        "Details & interactions: Picks replacement evolutions whose Base Stat Total is close to the original evolution target, preventing a Caterpie from evolving directly into Mewtwo on route 1.",
        "Detalles e interacciones: Elige evoluciones de reemplazo con un BST cercano al original, evitando que un Pokemon debil evolucione directamente en un legendario en la Ruta 1.",
    ),
    "tmsFollowEvolutions": (
        "Details & interactions: If a pre-evolution can learn a randomized TM, its evolutions automatically inherit compatibility for that TM as well.",
        "Detalles e interacciones: Si una preevolucion puede aprender una MT randomizada, sus evoluciones heredan automaticamente esa compatibilidad.",
    ),
    "tutorFollowEvolutions": (
        "Details & interactions: Same inheritance rule as TMs Follow Evolutions, applied to Move Tutor compatibility flags across all evolutions.",
        "Detalles e interacciones: Misma regla de herencia que MT siguen evoluciones, aplicada a la compatibilidad con Tutores de movimientos.",
    ),
    "movesetsForceGoodDamaging": (
        "Details & interactions: Guarantees that the configured percentage of every Pokemon's randomized level-up moveset consists of reliable damaging attacks (excluding OHKO, self-destruct, multi-turn recharge, and weak gimmick moves).",
        "Detalles e interacciones: Garantiza que el porcentaje configurado del learnset por nivel consista en ataques de dano fiables (excluyendo ataques fulminantes, autodestruccion y movimientos trampa).",
    ),
    "trainersUsePokemonOfSimilarStrength": (
        "Details & interactions: Replaces each trainer Pokemon with a species within a tight BST window of the original, keeping early routes fair and late bosses threatening without wild power spikes.",
        "Detalles e interacciones: Sustituye cada Pokemon de entrenador por una especie con BST similar al original, manteniendo rutas iniciales justas y jefes finales exigentes.",
    ),
    "similarStrengthEncounters": (
        "Details & interactions: Matches each wild encounter slot to a replacement species with a similar Base Stat Total, so early grass does not flood with 600+ BST Pokemon.",
        "Detalles e interacciones: Empareja cada hueco salvaje con una especie de BST similar al original para que la hierba inicial no se llene de Pokemon de 600+ BST.",
    ),
    "useMinimumCatchRate": (
        "Details & interactions: Raises low catch rates (such as legendaries at catch rate 3 or Beldum) up to the chosen tier floor so early-game Poke Balls can realistically catch randomized encounters.",
        "Detalles e interacciones: Sube los ratios de captura muy bajos (como legendarios con ratio 3 o Beldum) hasta el minimo del nivel elegido para poder capturarlos con Poke Balls normales.",
    ),
    "banBadRandomFieldItems": (
        "Details & interactions: Removes Mail, Flutes, Shoal Salt/Shell, Mulch, and other non-useful or junk items from randomized overworld item balls.",
        "Detalles e interacciones: Elimina Cartas, Flautas, Abonos y objetos inutiles del pool de objetos del suelo randomizados.",
    ),
    "banBadRandomShopItems": (
        "Details & interactions: Removes junk/non-functional items from randomized shops while keeping Pokeballs, healing, battle items, evolution items, and TMs.",
        "Detalles e interacciones: Elimina objetos inutiles de las tiendas randomizadas conservando Balls, curacion, objetos de combate, evolucion y MT.",
    ),
    "typeEffectivenessMod": (
        "Details & interactions: Completely randomizes or inverts the type chart (e.g. Reverse/Inverse Battle mode). Read-only on Boundless Black 2 (custom 18-type engine hook).",
        "Detalles e interacciones: Randomiza o invierte por completo la tabla de tipos (modo Combate Inverso). Desactivado en Boundless Black 2 por usar tabla personalizada de 18 tipos.",
    ),
}

def render_option_card(key: str, label: str, desc: str, default_str: str, type_str: str,
                       depends_on: str, choices: list, lang: str) -> str:
    is_es = lang == "es"
    def_lbl = "Por defecto" if is_es else "Default"
    type_lbl = "Tipo" if is_es else "Type"
    dep_lbl = "Depende de" if is_es else "Requires"
    pills = [
        f'<span class="pill ok">{def_lbl}: {esc(default_str)}</span>',
        f'<span class="pill cyan">{type_lbl}: {esc(type_str)}</span>',
    ]
    if depends_on:
        pills.append(f'<span class="pill warn">{dep_lbl}: {esc(depends_on)}</span>')
    choices_html = ""
    if choices:
        items = []
        for ch in choices:
            clbl = esc(ch.get("label") or ch.get("value") or "")
            ctip = esc(ch.get("tooltip") or "")
            if ctip:
                items.append(f"<li><b>{clbl}:</b> {ctip}</li>")
            else:
                items.append(f"<li><b>{clbl}</b></li>")
        choices_html = f'<ul class="opt-choices">{"".join(items)}</ul>'
    desc_html = f'<p class="opt-desc">{esc(desc)}</p>' if desc else ""
    return (
        f'<article class="opt-card" id="{esc(key)}">'
        f'<div class="opt-head"><span class="opt-title">{esc(label)}</span>'
        f'<a class="opt-key" href="#{esc(key)}">#{esc(key)}</a></div>'
        f'<div class="opt-meta">{"".join(pills)}</div>'
        f'{desc_html}{choices_html}</article>'
    )


def build():
    if DIST.exists():
        shutil.rmtree(DIST)
    (DIST / "assets").mkdir(parents=True)
    (DIST / "options").mkdir(parents=True)
    (DIST / "es" / "options").mkdir(parents=True)

    # Copy static assets
    shutil.copy2(SITE_DIR / "wiki.css", DIST / "assets/wiki.css")
    shutil.copy2(SITE_DIR / "wiki.js", DIST / "assets/wiki.js")
    if IMAGES_DIR.is_dir():
        for f in IMAGES_DIR.iterdir():
            if f.is_file():
                shutil.copy2(f, DIST / "assets" / f.name)

    meta = json.loads(SETTINGS_META_PATH.read_text(encoding="utf-8"))
    i18n_es = json.loads(I18N_ES_PATH.read_text(encoding="utf-8"))
    java_defaults = parse_java_defaults(SETTINGS_JAVA_PATH.read_text(encoding="utf-8"))

    # Add gamemodes virtual section (matches app.js loadRom)
    sections = list(meta["sections"]) + [{"id": "gamemodes", "title": "Game Modes", "groups": []}]
    fields_meta = meta.get("fields", {})

    search_index = {"en": [], "es": []}

    # Ordered page list for Prev/Next navigation
    ordered_pages = []
    for grp in ("start", "features"):
        for g in GUIDES:
            if g["group"] == grp:
                ordered_pages.append((g["slug"], g["en_title"], g["es_title"], f"{g['slug']}.html"))
    for sec in sections:
        sid = sec["id"]
        ordered_pages.append((f"options/{sid}", f"Options: {sec['title']}", f"Opciones: {SECTION_TITLES_ES.get(sid, sec['title'])}", f"options/{sid}.html"))
    for g in GUIDES:
        if g["group"] == "project":
            ordered_pages.append((g["slug"], g["en_title"], g["es_title"], f"{g['slug']}.html"))

    def neighbors(slug: str, lang: str, rel_prefix: str):
        idx = next((i for i, p in enumerate(ordered_pages) if p[0] == slug), -1)
        prev_it = None
        next_it = None
        if idx > 0:
            p = ordered_pages[idx - 1]
            prev_it = (p[2] if lang == "es" else p[1], rel_prefix + p[3])
        if 0 <= idx < len(ordered_pages) - 1:
            n = ordered_pages[idx + 1]
            next_it = (n[2] if lang == "es" else n[1], rel_prefix + n[3])
        return prev_it, next_it

    # 1. Build guide pages (EN + ES)
    for g in GUIDES:
        slug = g["slug"]
        for lang in ("en", "es"):
            is_es = lang == "es"
            title = g["es_title"] if is_es else g["en_title"]
            lead = g["es_lead"] if is_es else g["en_lead"]
            body = g["es_html"] if is_es else g["en_html"]
            if is_es:
                body = body.replace('src="assets/', 'src="../assets/')
            rel_root = "../" if is_es else ""
            rel_prefix = ""
            switch_url = f"../{slug}.html" if is_es else f"es/{slug}.html"
            sidebar = build_sidebar(lang, slug, sections, rel_prefix)
            prev_it, next_it = neighbors(slug, lang, rel_prefix)
            page_html = render_layout(lang, title, lead, body, slug, rel_root, sidebar, switch_url,
                                      prev_it, next_it, is_home=(slug == "index"))
            out_path = (DIST / "es" / f"{slug}.html") if is_es else (DIST / f"{slug}.html")
            out_path.write_text(page_html, encoding="utf-8")

            plain = re.sub(r"<[^>]+>", " ", body)
            plain = re.sub(r"\s+", " ", plain).strip()
            search_index[lang].append({
                "title": title,
                "url": f"{slug}.html",
                "section": "Guia" if is_es else "Guide",
                "snippet": lead[:160],
                "text": (lead + " " + plain)[:600],
            })

    # 2. Build complete Options & Defaults Reference pages (EN + ES)
    for sec in sections:
        sid = sec["id"]
        for lang in ("en", "es"):
            is_es = lang == "es"
            sec_title = SECTION_TITLES_ES.get(sid, sec["title"]) if is_es else sec["title"]
            page_title = (f"Opciones: {sec_title}" if is_es else f"Options: {sec_title}")
            lead = (
                f"Referencia completa de todas las opciones, valores por defecto y modos de la seccion {sec_title}."
                if is_es
                else f"Complete reference of every setting, exact default value, and choice in the {sec_title} tab."
            )
            filter_ph = "Filtrar opciones en esta pagina..." if is_es else "Filter options on this page..."
            blocks = [
                f'<div class="filter-bar"><input id="opt-filter" class="filter-input" type="search" placeholder="{filter_ph}"><span id="opt-filter-count" class="filter-count"></span></div>'
            ]

            # YAO options for this section
            yao_opts = YAO_SECTION_OPTIONS.get(sid, [])
            if yao_opts:
                h2_yao = "Opciones de Pokemon Randomizer YAO" if is_es else "Pokemon Randomizer YAO Features"
                blocks.append(f"<h2>{h2_yao}</h2>")
                for opt in yao_opts:
                    lbl = opt["es_label"] if is_es else opt["en_label"]
                    dsc = opt["es_desc"] if is_es else opt["en_desc"]
                    blocks.append(render_option_card(opt["key"], lbl, dsc, opt["default"], opt["type"], "", [], lang))
                    search_index[lang].append({
                        "title": lbl,
                        "key": opt["key"],
                        "url": f"options/{sid}.html#{opt['key']}",
                        "section": sec_title,
                        "snippet": f"{'Por defecto' if is_es else 'Default'}: {opt['default']} - {dsc[:120]}",
                        "text": f"{opt['key']} {lbl} {opt['default']} {dsc}",
                    })

            # Native groups from settings-meta.json
            for grp in sec.get("groups", []):
                gtitle = translate(grp.get("title", grp["id"]), i18n_es, lang)
                blocks.append(f'<h2 id="group-{esc(grp["id"])}">{esc(gtitle)}</h2>')
                all_keys = ([grp["main"]] if grp.get("main") else []) + list(grp.get("fields", []))
                for fk in all_keys:
                    fm = fields_meta.get(fk, {})
                    raw_label = fm.get("label") or (grp.get("title") if fk == grp.get("main") else fk)
                    lbl = translate(raw_label, i18n_es, lang)
                    raw_tip = fm.get("tooltip") or ""
                    dsc = translate(raw_tip, i18n_es, lang)
                    if not dsc and fk in NATIVE_OPT_DESCS:
                        dsc = NATIVE_OPT_DESCS[fk][1] if is_es else NATIVE_OPT_DESCS[fk][0]
                    if fk in WIKI_DEEP_NOTES:
                        extra = WIKI_DEEP_NOTES[fk][1] if is_es else WIKI_DEEP_NOTES[fk][0]
                        dsc = (dsc + "\n\n" + extra) if dsc else extra
                    jd = java_defaults.get(fk, {"type": "option", "default": "false / unchanged"})
                    def_val = DEFAULT_OVERRIDES.get(jd["default"], jd["default"])
                    ftype = jd["type"]
                    if "min" in fm or "max" in fm:
                        ftype = f"int ({fm.get('min', 0)} to {fm.get('max', 100)})"
                    dep = fm.get("dependsOn") or ""
                    choices = []
                    for opt_choice in fm.get("options", []):
                        cl = opt_choice.get("label")
                        if not cl:
                            continue
                        choices.append({
                            "label": translate(cl, i18n_es, lang),
                            "tooltip": translate(opt_choice.get("tooltip") or "", i18n_es, lang),
                        })
                    blocks.append(render_option_card(fk, lbl, dsc, def_val, ftype, dep, choices, lang))
                    search_index[lang].append({
                        "title": lbl,
                        "key": fk,
                        "url": f"options/{sid}.html#{fk}",
                        "section": sec_title,
                        "snippet": f"{'Por defecto' if is_es else 'Default'}: {def_val} - {(dsc or gtitle)[:115]}",
                        "text": f"{fk} {lbl} {def_val} {dsc}",
                    })

            rel_root = "../../" if is_es else "../"
            rel_prefix = "../"
            switch_url = f"../../options/{sid}.html" if is_es else f"../es/options/{sid}.html"
            sidebar = build_sidebar(lang, f"options/{sid}", sections, rel_prefix)
            prev_it, next_it = neighbors(f"options/{sid}", lang, rel_prefix)
            page_html = render_layout(lang, page_title, lead, "\n".join(blocks), f"options/{sid}",
                                      rel_root, sidebar, switch_url, prev_it, next_it)
            out_path = (DIST / "es" / "options" / f"{sid}.html") if is_es else (DIST / "options" / f"{sid}.html")
            out_path.write_text(page_html, encoding="utf-8")

    # 3. Search indices, CNAME, security headers (Cloudflare Pages), and 404
    (DIST / "search-index-en.json").write_text(json.dumps(search_index["en"], ensure_ascii=False), encoding="utf-8")
    (DIST / "search-index-es.json").write_text(json.dumps(search_index["es"], ensure_ascii=False), encoding="utf-8")
    (DIST / "CNAME").write_text(DOMAIN + "\n", encoding="utf-8")
    (DIST / "_headers").write_text(
        "/*\n"
        "  X-Content-Type-Options: nosniff\n"
        "  X-Frame-Options: DENY\n"
        "  Referrer-Policy: strict-origin-when-cross-origin\n"
        "  Permissions-Policy: camera=(), microphone=(), geolocation=()\n"
        "  Content-Security-Policy: default-src 'self'; style-src 'self' https://fonts.googleapis.com 'unsafe-inline'; "
        "font-src https://fonts.gstatic.com; img-src 'self' data:; frame-ancestors 'none'; base-uri 'self'\n",
        encoding="utf-8",
    )
    shutil.copy2(DIST / "index.html", DIST / "404.html")

    print(f"Built YAO Wiki into {DIST}")
    print(f"  English search entries: {len(search_index['en'])}")
    print(f"  Spanish search entries: {len(search_index['es'])}")
    print(f"  Total HTML files: {len(list(DIST.rglob('*.html')))}")


if __name__ == "__main__":
    build()
