# -*- coding: utf-8 -*-
"""Bilingual (English + Spanish) feature guides for the Pokemon Randomizer YAO Wiki."""

GUIDES = [
    {
        "slug": "index",
        "group": "start",
        "en_title": "Home",
        "es_title": "Inicio",
        "en_lead": "A modern Pokemon ROM randomizer for Generation 1 to 7 (English and Spanish), built on Universal Pokemon Randomizer FVX with a local browser interface, built-in ROM patcher, strict in-game EXP level caps, expanded ROM hack support, and complete JSON/YAML presets.",
        "es_lead": "Un randomizer moderno de ROMs de Pokemon para Generacion 1 a 7 (ingles y espanol), basado en Universal Pokemon Randomizer FVX con interfaz web local, parcheador de ROMs integrado, levelcaps estrictos de EXP en el juego, soporte para ROM hacks expandidas y presets JSON/YAML completos.",
        "en_html": """
<div class="notice ok"><b>100% local and private.</b> Everything runs on your own computer. Your ROMs are never uploaded anywhere and your original game files are never modified.</div>

<div class="grid three">
  <a class="card card-link" href="getting-started.html">
    <h3>Getting Started</h3>
    <p>Download the bundled archive for Windows, Linux or macOS and launch the web interface in seconds.</p>
  </a>
  <a class="card card-link" href="rom-patcher.html">
    <h3>Built-in ROM Patcher</h3>
    <p>Apply <code>.xdelta</code>, <code>.vcdiff</code>, <code>.bps</code> and <code>.ips</code> patches directly inside Game Selection.</p>
  </a>
  <a class="card card-link" href="rom-hacks.html">
    <h3>Expanded ROM Hacks</h3>
    <p>Dedicated support for Pokemon Boundless Black 2 (v1.0.8 &amp; v1.1.0, Gen 5) and UltraSol Nexus v0.93F2 (Gen 7).</p>
  </a>
  <a class="card card-link" href="progression.html">
    <h3>Incremental Difficulty &amp; Early Limits</h3>
    <p>BST progression curves (Gentle / Balanced / Challenging / Custom), per-game early-game trainer limits (Safe / Custom / YOLO), and Mega unlock milestones.</p>
  </a>
  <a class="card card-link" href="presets.html">
    <h3>Presets &amp; Mid-Run Tweaks</h3>
    <p>Nested JSON/YAML v2 presets, independent per-section RNG seeding, and automatic <code>.yao.json</code> run sidecars.</p>
  </a>
  <a class="card card-link" href="spoiler-peek.html">
    <h3>Spoiler Peek &amp; Starter Reroll</h3>
    <p>Reveal starters or standout abilities after a run, and reroll only the starter trio while keeping everything else identical.</p>
  </a>
</div>

<h2>Complete Options Reference</h2>
<p>Every single native and YAO setting, its exact default value, its choices, and its behavior is documented in the sidebar under <b>Options Reference</b>, matching the exact tabs of the web interface:</p>
<div class="grid two">
  <a class="card card-link" href="options/general.html"><h3>General &amp; Overall Levels</h3><p>Pokemon pool, generation limits, race mode, overall level modifier with live boss caps, and per-section RNG seeding.</p></a>
  <a class="card card-link" href="options/pokemon.html"><h3>Pokemon</h3><p>Base stats, BST, types, abilities, ability exclusions, evolutions, custom evolutions, stone evos by level, and palettes.</p></a>
  <a class="card card-link" href="options/starters.html"><h3>Starters</h3><p>Starter randomization modes, custom starters, type filters, BST bounds, and starter held items.</p></a>
  <a class="card card-link" href="options/moves.html"><h3>Moves &amp; TMs</h3><p>Move data, move modifier, healing/boosting PP caps, learnsets, scoped move exclusions, TMs, and Move Tutors.</p></a>
  <a class="card card-link" href="options/trainers.html"><h3>Trainers</h3><p>Trainer Pokemon randomization, type themes, rival carries starter, similar strength, names, and battle style.</p></a>
  <a class="card card-link" href="options/difficulty.html"><h3>Difficulty</h3><p>Difficulty presets, battle levels, extra Pokemon, gauntlet rules, better movesets, held items, battle items, Mega Finale, Early Mega, and strict level caps.</p></a>
  <a class="card card-link" href="options/wild.html"><h3>Wild, Static &amp; Trades</h3><p>Wild areas, catch rates, static/gift filters, Totem Pokemon, Egg Box, flexible in-game trades, and real shiny chance.</p></a>
  <a class="card card-link" href="options/items.html"><h3>Items &amp; Shops</h3><p>Field items, regular and secondary shops, custom shop items, TM scope, pickup items, and spoiler-free Ability Capsule.</p></a>
</div>

<h2>Interface Preview</h2>
<div class="screenshots">
  <figure><img src="assets/ui-game.png" alt="Choosing a game"><figcaption>Game Selection with cover card, compatibility inspector and built-in ROM patcher.</figcaption></figure>
  <figure><img src="assets/ui-randomizer.png" alt="Randomizer settings"><figcaption>Every option grouped by topic with inline tooltips and direct wiki links.</figcaption></figure>
  <figure><img src="assets/ui-trainers.png" alt="Trainer and difficulty options"><figcaption>Difficulty presets, granular movesets, battle style rules and Mega Finale.</figcaption></figure>
  <figure><img src="assets/guide-wild.png" alt="Offline HTML guide"><figcaption>Offline spoiler-safe HTML guide in English and Spanish with Nuzlocke tracker.</figcaption></figure>
</div>
""",
        "es_html": """
<div class="notice ok"><b>100% local y privado.</b> Todo se ejecuta en tu propio equipo. Tus ROMs nunca se suben a ningun servidor y tus archivos originales nunca se modifican.</div>

<div class="grid three">
  <a class="card card-link" href="getting-started.html">
    <h3>Primeros pasos</h3>
    <p>Descarga el archivo para Windows, Linux o macOS y abre la interfaz web en segundos (incluye Java).</p>
  </a>
  <a class="card card-link" href="rom-patcher.html">
    <h3>Parcheador de ROMs integrado</h3>
    <p>Aplica parches <code>.xdelta</code>, <code>.vcdiff</code>, <code>.bps</code> e <code>.ips</code> directamente en la seleccion de juego.</p>
  </a>
  <a class="card card-link" href="rom-hacks.html">
    <h3>ROM Hacks expandidas</h3>
    <p>Soporte dedicado para Pokemon Boundless Black 2 (v1.0.8 y v1.1.0, Gen 5) y UltraSol Nexus v0.93F2 (Gen 7).</p>
  </a>
  <a class="card card-link" href="progression.html">
    <h3>Dificultad progresiva y limites iniciales</h3>
    <p>Curvas de BST (Suave / Equilibrada / Desafiante / Personalizado), limites por juego al inicio (Seguro / Personalizado / YOLO) y desbloqueo de Megas.</p>
  </a>
  <a class="card card-link" href="presets.html">
    <h3>Presets y ajustes a mitad de run</h3>
    <p>Presets JSON/YAML v2 anidados, semillas independientes por seccion y archivo <code>.yao.json</code> automatico.</p>
  </a>
  <a class="card card-link" href="spoiler-peek.html">
    <h3>Vistazo de spoilers y reroll</h3>
    <p>Revisa tus iniciales o habilidades destacadas al terminar y rerollea solo los iniciales manteniendo el resto igual.</p>
  </a>
</div>

<h2>Referencia completa de opciones</h2>
<p>Cada opcion nativa y de YAO, su valor por defecto exacto, sus elecciones y su comportamiento estan documentados en la barra lateral bajo <b>Referencia de opciones</b>, siguiendo exactamente las pestanas de la interfaz web:</p>
<div class="grid two">
  <a class="card card-link" href="options/general.html"><h3>General y nivel global</h3><p>Pool de Pokemon, generaciones, modo carrera, modificador de nivel global con levelcaps en vivo y semillas por seccion.</p></a>
  <a class="card card-link" href="options/pokemon.html"><h3>Pokemon</h3><p>Estadisticas base, BST, tipos, habilidades, habilidades excluidas, evoluciones personalizadas, evoluciones por piedra y paletas.</p></a>
  <a class="card card-link" href="options/starters.html"><h3>Iniciales</h3><p>Modos de randomizacion de iniciales, iniciales personalizados, filtros de tipo, rangos de BST y objetos equipados.</p></a>
  <a class="card card-link" href="options/moves.html"><h3>Movimientos y MT</h3><p>Datos de movimientos, editor de movimientos, limites de PP, movesets, exclusiones por ambito, MT y Tutores.</p></a>
  <a class="card card-link" href="options/trainers.html"><h3>Entrenadores</h3><p>Randomizacion de equipos, tematicas de tipo, rival mantiene inicial, fuerza similar, nombres y estilo de combate.</p></a>
  <a class="card card-link" href="options/difficulty.html"><h3>Dificultad</h3><p>Perfiles de dificultad, niveles, Pokemon extra, gauntlets, mejores movesets, objetos de combate, Mega Finale, Mega temprana y levelcaps estrictos.</p></a>
  <a class="card card-link" href="options/wild.html"><h3>Salvajes, estaticos e intercambios</h3><p>Rutas salvajes, ratios de captura, filtros de estaticos/regalos, Totems, Caja de Huevos, intercambios flexibles y shiny real.</p></a>
  <a class="card card-link" href="options/items.html"><h3>Objetos y tiendas</h3><p>Objetos de campo, tiendas normales y secundarias, articulos propios, ambito de MT, Recogida y Capsula Habilidad sin spoilers.</p></a>
</div>
"""
    },
    {
        "slug": "getting-started",
        "group": "start",
        "en_title": "Getting Started",
        "es_title": "Primeros pasos",
        "en_lead": "How to download, launch, and run your first randomization on Windows, Linux, or macOS.",
        "es_lead": "Como descargar, iniciar y ejecutar tu primera randomizacion en Windows, Linux o macOS.",
        "en_html": """
<h2>1. Download</h2>
<p>Download the archive for your platform from the <a href="https://github.com/ch3ngo/pokemon-randomizer-yao/releases" target="_blank" rel="noopener">GitHub Releases page</a> and extract it. Java 25 is already bundled inside the archive, so nothing else needs to be installed.</p>
<p>You must provide your own legally dumped ROM. This project does not distribute ROMs.</p>

<h2>2. Launch the web interface</h2>
<table>
  <thead><tr><th>Platform</th><th>Command</th></tr></thead>
  <tbody>
    <tr><td><b>Windows</b></td><td>Double-click <code>web-launcher.bat</code></td></tr>
    <tr><td><b>Linux (x86 / ARM)</b></td><td><code>chmod +x web-launcher.sh &amp;&amp; ./web-launcher.sh</code></td></tr>
    <tr><td><b>macOS (Intel / Apple Silicon)</b></td><td>Run <code>web-launcher.command</code> (first time: right-click, Open)</td></tr>
  </tbody>
</table>
<p>Keep the terminal window open while using the browser interface. If anything fails to start, check <code>console_output.log</code> next to the launcher.</p>

<h2>3. Choose or patch your game</h2>
<p>Drag a ROM onto the drop zone, use <b>Browse for a game</b>, or click <b>Patch a ROM (.xdelta / .ips / .bps)</b> to patch a clean base ROM right inside the randomizer. Once loaded, the Compatibility Inspector shows every YAO feature supported by your game.</p>

<h2>4. 3DS games note</h2>
<p>Gen 6 and Gen 7 games (<code>.3ds</code> or <code>.cxi</code>) must be <b>decrypted dumps</b> and need roughly 6 GB of RAM (which the launcher requests automatically). You can save output as a compact <b>Luma3DS LayeredFS folder</b> (<code>luma/titles/&lt;titleId&gt;</code>) or as a standalone <b><code>.cxi</code></b> file for Citra/Azahar.</p>
""",
        "es_html": """
<h2>1. Descarga</h2>
<p>Descarga el archivo para tu sistema operativo desde la <a href="https://github.com/ch3ngo/pokemon-randomizer-yao/releases" target="_blank" rel="noopener">pagina de Releases en GitHub</a> y descomprimelo. Java 25 ya viene incluido, asi que no necesitas instalar nada mas.</p>
<p>Debes aportar tu propia ROM. Este proyecto no incluye ni distribuye ROMs.</p>

<h2>2. Iniciar la interfaz web</h2>
<table>
  <thead><tr><th>Sistema</th><th>Como iniciarlo</th></tr></thead>
  <tbody>
    <tr><td><b>Windows</b></td><td>Haz doble clic en <code>web-launcher.bat</code></td></tr>
    <tr><td><b>Linux (x86 / ARM)</b></td><td><code>chmod +x web-launcher.sh &amp;&amp; ./web-launcher.sh</code></td></tr>
    <tr><td><b>macOS (Intel / Apple Silicon)</b></td><td>Ejecuta <code>web-launcher.command</code> (primera vez: clic derecho, Abrir)</td></tr>
  </tbody>
</table>
<p>Manten abierta la ventana de consola mientras usas el navegador. Si algo falla al arrancar, revisa <code>console_output.log</code> junto al lanzador.</p>

<h2>3. Elegir o parchear tu juego</h2>
<p>Arrastra una ROM a la zona de carga, pulsa <b>Elegir un juego</b> o usa <b>Parchear una ROM (.xdelta / .ips / .bps)</b> para parchear tu ROM base directamente en el randomizer. Al cargarla, el Inspector de compatibilidad muestra exactamente que extras soporta tu juego.</p>

<h2>4. Nota para juegos de 3DS</h2>
<p>Los juegos de Gen 6 y Gen 7 (<code>.3ds</code> o <code>.cxi</code>) deben estar <b>descifrados</b> y requieren unos 6 GB de RAM (el lanzador ya los solicita). Puedes guardar el resultado como una <b>carpeta LayeredFS de Luma3DS</b> o como un archivo <b><code>.cxi</code></b> independiente para Citra/Azahar.</p>
"""
    },
    {
        "slug": "supported-games",
        "group": "start",
        "en_title": "Supported Games",
        "es_title": "Juegos soportados",
        "en_lead": "Mainline Pokemon games from Generation 1 to Generation 7 (English and Spanish), plus supported expanded ROM hacks.",
        "es_lead": "Juegos principales de Pokemon desde Generacion 1 hasta Generacion 7 (ingles y espanol), ademas de ROM hacks expandidas.",
        "en_html": """
<table>
  <thead><tr><th>Gen</th><th>Games</th><th>Formats</th><th>Strict EXP Level Caps</th><th>Real Shiny Chance</th></tr></thead>
  <tbody>
    <tr><td><b>Gen 1</b></td><td>Red, Blue, Yellow</td><td><code>.gb</code></td><td>Red / Blue (EN)</td><td>Yes</td></tr>
    <tr><td><b>Gen 2</b></td><td>Gold, Silver, Crystal</td><td><code>.gbc</code></td><td>Crystal (EN)</td><td>Yes</td></tr>
    <tr><td><b>Gen 3</b></td><td>Ruby, Sapphire, Emerald, FireRed, LeafGreen</td><td><code>.gba</code></td><td>Emerald, FireRed (EN/ES), LeafGreen, Ruby, Sapphire</td><td>Yes (except FireRed)</td></tr>
    <tr><td><b>Gen 4</b></td><td>Diamond, Pearl, Platinum, HeartGold, SoulSilver</td><td><code>.nds</code></td><td>SoulSilver (EN/ES), Platinum (EN/ES)</td><td>Yes</td></tr>
    <tr><td><b>Gen 5</b></td><td>Black, White, Black 2, White 2, <b>Boundless Black 2 v1.0.8 &amp; v1.1.0</b></td><td><code>.nds</code></td><td>Auto-scaled native caps on Boundless Black 2; retail Gen 5 in progress</td><td>Yes</td></tr>
    <tr><td><b>Gen 6</b></td><td>X, Y, Omega Ruby, Alpha Sapphire</td><td><code>.3ds</code>, <code>.cxi</code></td><td>Planned</td><td>Yes</td></tr>
    <tr><td><b>Gen 7</b></td><td>Sun, Moon, Ultra Sun, Ultra Moon, <b>UltraSol Nexus v0.93F2</b></td><td><code>.3ds</code>, <code>.cxi</code></td><td>Planned</td><td>Yes</td></tr>
  </tbody>
</table>
<p>Switch-generation games (Gen 8 and 9) are out of scope. Names of Pokemon, moves, abilities, and items are always read directly from the loaded ROM so English and Spanish dumps stay completely consistent.</p>
""",
        "es_html": """
<table>
  <thead><tr><th>Gen</th><th>Juegos</th><th>Formatos</th><th>Levelcaps estrictos de EXP</th><th>Shiny real</th></tr></thead>
  <tbody>
    <tr><td><b>Gen 1</b></td><td>Rojo, Azul, Amarillo</td><td><code>.gb</code></td><td>Red / Blue (EN)</td><td>Si</td></tr>
    <tr><td><b>Gen 2</b></td><td>Oro, Plata, Cristal</td><td><code>.gbc</code></td><td>Crystal (EN)</td><td>Si</td></tr>
    <tr><td><b>Gen 3</b></td><td>Rubi, Zafiro, Esmeralda, Rojo Fuego, Verde Hoja</td><td><code>.gba</code></td><td>Emerald, FireRed (EN/ES), LeafGreen, Ruby, Sapphire</td><td>Si (excepto FireRed)</td></tr>
    <tr><td><b>Gen 4</b></td><td>Diamante, Perla, Platino, Oro HeartGold, Plata SoulSilver</td><td><code>.nds</code></td><td>SoulSilver (EN/ES), Platinum (EN/ES)</td><td>Si</td></tr>
    <tr><td><b>Gen 5</b></td><td>Negro, Blanco, Negro 2, Blanco 2, <b>Boundless Black 2 v1.0.8 y v1.1.0</b></td><td><code>.nds</code></td><td>Levelcaps nativos autoescalados en Boundless Black 2; Gen 5 retail en progreso</td><td>Si</td></tr>
    <tr><td><b>Gen 6</b></td><td>X, Y, Rubi Omega, Zafiro Alfa</td><td><code>.3ds</code>, <code>.cxi</code></td><td>Planeado</td><td>Si</td></tr>
    <tr><td><b>Gen 7</b></td><td>Sol, Luna, Ultrasol, Ultraluna, <b>UltraSol Nexus v0.93F2</b></td><td><code>.3ds</code>, <code>.cxi</code></td><td>Planeado</td><td>Si</td></tr>
  </tbody>
</table>
<p>Los juegos de Nintendo Switch (Gen 8 y 9) quedan fuera del alcance. Los nombres de Pokemon, movimientos, habilidades y objetos se leen siempre de la ROM cargada para respetar el idioma del juego.</p>
"""
    },
    {
        "slug": "rom-hacks",
        "group": "start",
        "en_title": "Expanded ROM Hacks",
        "es_title": "ROM Hacks expandidas",
        "en_lead": "Dedicated beta profiles for expanded Gen 5 and Gen 7 ROM hacks with Gen 1 to 9 species, abilities, and moves.",
        "es_lead": "Perfiles beta dedicados para ROM hacks expandidas de Gen 5 y Gen 7 con especies, habilidades y movimientos de Gen 1 a 9.",
        "en_html": """
<div class="notice warn"><b>Beta support.</b> Expanded hack profiles are verified by structural read-back and full stress randomization, not full playthroughs. Always keep a backup of your clean base ROM and save file.</div>

<h2>Pokemon Boundless Black 2 v1.0.8 &amp; v1.1.0 (Gen 5, EN &amp; ES)</h2>
<p>Recognized automatically via ROM code <code>IMWE</code> (works for both English and Spanish patched ROMs).</p>
<ul>
  <li><b>Expanded catalog:</b> 1,025 playable base species (Gen 1 to 9, skipping retail Pokestar/Egg slots <code>650..709</code>), 347 alternate forms including 89 Megas, 18 types (including Fairy at index 17), 919 playable moves, 414 abilities decoded and written via the 16-bit split codec with Boundless Black 2's required <code>personal[0x39..0x3B] = 42 32 01</code> signature so all Gen 8-9 abilities (&gt;=256) work in-game on every species and form, and 92 Gen 1 to 9 Legendaries/Mythicals + 10 Ultra Beasts properly tagged.</li>
  <li><b>Supported randomizers:</b> Base stats, BST, types, abilities (including &gt;255 IDs and exclusions), evolutions (including all 40 alt-form and custom Gen 6 to 9 methods like Eevee &rarr; Sylveon and Galarian Farfetch'd &rarr; Sirfetch'd), moves, movesets (with accurate escalating/crit power scoring for Triple Axel, Surging Strikes, Population Bomb, etc.), TMs &amp; TM compatibility, starters, static/gift Pokemon, shops (with separate TM-shop vs secondary-shop item limits), wild encounters (all 628 areas including Johto), trainers (1,138 trainers, with 77 protected gauntlet fights including the Kalos Trio, Shadow Triad, Kimono Girls, and Johto Indigo Plateau Elite Four + Champion), field/pickup items, trades, Gen 5 Locke scripted NPC Revive replacements, and real shiny chance.</li>
  <li><b>Clean item &amp; TM pools + protected QoL items:</b> Uses <code>ItemData</code> pocket bytes to exclude <code>???</code> placeholders, Key Items, HMs, and Z-Crystals from all random pools, separates Berries from Mail via the Berries toggle, controls scripted NPC gifts (Only TMs / All / Only items / Off), always protects the player's room Wii &amp; QoL items (Infinite Rare Candy, mints, Ability Capsule), and tags <code>MT100..MT199</code> as TMs so they roll in TM ground slots and dedicated TM shops just like standard TMs.</li>
  <li><b>Automatic native hard level cap scaling:</b> Scales Boundless Black 2's built-in ARM9 hard level cap table (<code>15, 21, 28, 34, 38, 45, 53, 58, 74</code>) with the exact same curve as Overall Level Modifier (Target League, Direct Hard Level Caps, Flat +Levels, or Percentage) so your unskippable in-game cap always matches scaled Gym Leaders and League bosses.</li>
  <li><b>Mega Evolution controls:</b> Supports Mega Finale, <b>Disable Enemy Megas</b> (strips all enemy trainer Mega Stones), and <b>Early Player Mega unlock milestones</b> (from the start in Aspertia City, after any Gym from Gym 1 Cheren through Gym 8 Marlon, or disabled completely).</li>
  <li><b>Safely disabled:</b> Only options incompatible with the hack's custom engine (move tutors, type-chart edits, palettes, and retail ARM9 tweaks) are disabled so custom scripts are never broken.</li>
</ul>

<h2>Pokemon UltraSol Nexus v0.93F2 (Gen 7)</h2>
<p>Recognized automatically by hashing immutable native code windows in <code>.code</code> and <code>Battle.cro</code> (even though it shares Ultra Sun's title ID).</p>
<ul>
  <li><b>Expanded catalog:</b> 1,025 base species, 304 alternate forms, 920 moves, and audited storable abilities.</li>
  <li><b>Supported randomizers:</b> Core Pokemon stats, types, abilities, evolutions, movesets, TMs, trainers, wild encounters, items, and YAO features compatible with Gen 7.</li>
  <li><b>Oversized RomFS (&gt;2 GB):</b> When saving a standalone <code>.cxi</code>, YAO automatically writes the matching <code>.romfs</code> sidecar required by Citra/Azahar.</li>
</ul>
""",
        "es_html": """
<div class="notice warn"><b>Soporte beta.</b> Los perfiles de ROM hacks expandidas estan verificados mediante pruebas estructurales y relectura completa tras randomizar, no con partidas completas. Conserva siempre copia de tu ROM base y tu partida.</div>

<h2>Pokemon Boundless Black 2 v1.0.8 y v1.1.0 (Gen 5, EN y ES)</h2>
<p>Detectado automaticamente mediante el codigo de ROM <code>IMWE</code> (compatible con versiones en ingles y espanol).</p>
<ul>
  <li><b>Catalogo expandido:</b> 1.025 especies base jugables (Gen 1 a 9, omitiendo slots de Pokestar/Huevo <code>650..709</code>), 347 formas alternativas incluyendo 89 Megas, 18 tipos (incluyendo Hada en indice 17), 919 movimientos jugables, 414 habilidades decodificadas y escritas con la firma <code>personal[0x39..0x3B] = 42 32 01</code> requerida por Boundless Black 2 para que todas las habilidades de Gen 8-9 (&gt;=256) funcionen en partida en cualquier especie o forma, y 92 Legendarios/Singulares de Gen 1 a 9 + 10 Ultraentes etiquetados correctamente.</li>
  <li><b>Randomizacion soportada:</b> Estadisticas base, BST, tipos, habilidades (incluyendo IDs &gt;255 y exclusiones), evoluciones (incluyendo las 40 evoluciones de formas alternativas y metodos de Gen 6 a 9 como Eevee &rarr; Sylveon y Farfetch'd de Galar &rarr; Sirfetch'd), movimientos, movesets (con calculo real para Triple Axel, Azote Torrencial, Proliferacion y golpes criticos garantizados), MT y compatibilidad, iniciales, estaticos/regalos, tiendas, salvajes (628 areas incluyendo Johto), 1.138 entrenadores (con 77 combates de gauntlet protegidos incluyendo el Trio de Kalos, Trio Sombrio, Chicas Kimono y Alto Mando + Campeon de Johto), objetos de campo/Recogida, intercambios, modo Locke y probabilidad shiny real.</li>
  <li><b>Pools limpios de objetos/MT y objetos QoL protegidos:</b> Excluye marcadores <code>???</code>, Objetos Clave, MO y Cristales Z, separa Bayas de Cartas, permite elegir que regalos de NPCs randomizar (Solo MTs / Todos / Solo objetos / Off), protege siempre la Wii del cuarto y los objetos QoL (Caramelo Raro infinito, mentas, Capsula Habilidad) y trata <code>MT100..MT199</code> igual que las MT estandar.</li>
  <li><b>Autoescalado de levelcaps nativos:</b> Escala la tabla interna de levelcaps en ARM9 de Boundless Black 2 (<code>15, 21, 28, 34, 38, 45, 53, 58, 74</code>) con la misma curva exacta del Modificador de nivel global (Nivel de Liga, Level Caps duros directos, +Niveles fijos o Porcentaje).</li>
  <li><b>Control de Megaevolucion:</b> Soporta Mega Finale, <b>Desactivar Megas enemigas</b> (quita todas las Megapiedras de entrenadores rivales) y <b>hitos de desbloqueo de Mega para el jugador</b> (desde el inicio en Ciudad Engobe, tras cualquier Gimnasio del 1 Cheren al 8 Ciprian, o desactivada por completo).</li>
  <li><b>Desactivado por seguridad:</b> Solo se desactivan las opciones incompatibles con el motor personalizado de la hack (tutores de movimientos, tabla de tipos, paletas y parches ARM9 retail).</li>
</ul>

<h2>Pokemon UltraSol Nexus v0.93F2 (Gen 7)</h2>
<p>Detectado automaticamente mediante hash de bloques inmutables en <code>.code</code> y <code>Battle.cro</code>.</p>
<ul>
  <li><b>Catalogo expandido:</b> 1.025 especies base, 304 formas alternativas, 920 movimientos y catalogo auditado de habilidades almacenables.</li>
  <li><b>RomFS &gt; 2 GB:</b> Al guardar como <code>.cxi</code>, YAO escribe automaticamente el archivo auxiliar <code>.romfs</code> requerido por Citra/Azahar.</li>
</ul>
"""
    },
    {
        "slug": "rom-patcher",
        "group": "features",
        "en_title": "Built-in ROM Patcher",
        "es_title": "Parcheador de ROMs integrado",
        "en_lead": "Patch clean ROMs with .xdelta, .vcdiff, .bps, or .ips files directly inside Game Selection without external tools.",
        "es_lead": "Parchea ROMs limpias con archivos .xdelta, .vcdiff, .bps o .ips directamente desde la seleccion de juego sin herramientas externas.",
        "en_html": """
<h2>Supported patch formats</h2>
<table>
  <thead><tr><th>Format</th><th>Extensions</th><th>Implementation</th></tr></thead>
  <tbody>
    <tr><td><b>VCDIFF / xdelta3</b></td><td><code>.xdelta</code>, <code>.vcdiff</code></td><td>Streaming pure-Java RFC 3284 decoder with Adler32 window verification. Automatic direct-argv fallback to system <code>xdelta3</code> if a patch uses LZMA/DJW secondary compression.</td></tr>
    <tr><td><b>BPS</b></td><td><code>.bps</code></td><td>Pure Java with source, target, and patch CRC32 verification.</td></tr>
    <tr><td><b>IPS</b></td><td><code>.ips</code></td><td>Pure Java supporting normal records, RLE records, and 3-byte EOF truncation.</td></tr>
  </tbody>
</table>

<h2>Safety guarantees</h2>
<ul>
  <li><b>Never overwrites your original ROM:</b> Refuses to write if the output path equals the base ROM or patch file.</li>
  <li><b>Atomic output:</b> Decodes into a temporary sibling file and moves it into place only when patching succeeds.</li>
  <li><b>Optional checksum bypass:</b> Off by default. If you have a decrypted No-Intro NDS dump that fails a patch's encrypted-dump checksum, you can opt in to skip checksum verification.</li>
  <li><b>Auto-load:</b> Optionally loads the newly patched ROM straight into the randomizer as soon as patching finishes.</li>
</ul>
""",
        "es_html": """
<h2>Formatos de parche soportados</h2>
<table>
  <thead><tr><th>Formato</th><th>Extensiones</th><th>Implementacion</th></tr></thead>
  <tbody>
    <tr><td><b>VCDIFF / xdelta3</b></td><td><code>.xdelta</code>, <code>.vcdiff</code></td><td>Decodificador RFC 3284 en Java puro con verificacion Adler32 por ventana. Fallback automatico a <code>xdelta3</code> del sistema si el parche usa compresion secundaria LZMA/DJW.</td></tr>
    <tr><td><b>BPS</b></td><td><code>.bps</code></td><td>Java puro con verificacion CRC32 de origen, destino y parche.</td></tr>
    <tr><td><b>IPS</b></td><td><code>.ips</code></td><td>Java puro con soporte de registros normales, RLE y truncado EOF de 3 bytes.</td></tr>
  </tbody>
</table>

<h2>Garantias de seguridad</h2>
<ul>
  <li><b>Nunca sobrescribe tu ROM original:</b> Rechaza escribir si la salida coincide con la ROM base o el archivo de parche.</li>
  <li><b>Escritura atomica:</b> Escribe a un archivo temporal y solo lo mueve al destino si el parcheo termina sin errores.</li>
  <li><b>Omitir checksum (opcional):</b> Desactivado por defecto. Util solo cuando un dump NDS descifrado difiere del checksum esperado por un parche creado sobre un dump cifrado.</li>
  <li><b>Carga automatica:</b> Puede cargar la ROM recien parcheada directamente en el randomizer al acabar.</li>
</ul>
"""
    },
    {
        "slug": "level-caps",
        "group": "features",
        "en_title": "Strict In-Game EXP Level Caps",
        "es_title": "Levelcaps estrictos de EXP en el juego",
        "en_lead": "Optional code patch that enforces the next Gym Leader or League boss level cap directly inside the game.",
        "es_lead": "Parche de codigo opcional que aplica el levelcap del siguiente Lider o Alto Mando directamente dentro del juego.",
        "en_html": """
<h2>What it does</h2>
<p>When enabled (in <b>Difficulty &rarr; Strict in-game level caps</b>), YAO patches the game's EXP gain routines so your Pokemon cannot pass the highest level of the next undefeated Gym Leader or League boss:</p>
<ul>
  <li><b>Battle EXP:</b> Clamped cleanly once a Pokemon reaches the active cap.</li>
  <li><b>Rare Candy:</b> Blocked from raising a Pokemon past the active cap.</li>
  <li><b>Daycare:</b> Blocked from leveling a Pokemon past the active cap.</li>
  <li><b>Post-Champion unlock:</b> Automatically unlocks level 100 after your first Champion victory.</li>
  <li><b>Dynamic boss levels:</b> The cap table is calculated from the <b>final randomized and scaled boss levels</b> of your run.</li>
</ul>

<h2>Currently supported games</h2>
<ul>
  <li><b>Gen 1:</b> Red, Blue (English)</li>
  <li><b>Gen 2:</b> Crystal (English)</li>
  <li><b>Gen 3:</b> Emerald, FireRed (EN &amp; ES), LeafGreen, Ruby, Sapphire</li>
  <li><b>Gen 4:</b> SoulSilver (EN &amp; ES), Platinum (EN &amp; ES)</li>
  <li><b>Gen 5 (Boundless Black 2 v1.0.8 &amp; v1.1.0):</b> Native built-in ARM9 hard level caps (<code>15, 21, 28, 34, 38, 45, 53, 58, 74</code>) are automatically scaled by Target League, Direct Hard Level Caps, Flat +Levels, or Percentage mode.</li>
  <li><b>Gen 5 (retail), Gen 6, Gen 7:</b> Planned for v1.5.0</li>
</ul>
<p>Because this modifies game code, the randomizer asks for your confirmation before saving. You can also preview your live scaled boss caps in <b>General &rarr; Overall level modifier</b>.</p>
""",
        "es_html": """
<h2>Que hace</h2>
<p>Al activarlo (en <b>Dificultad &rarr; Levelcaps estrictos en el juego</b>), YAO parchea las rutinas de ganancia de EXP del juego para que tus Pokemon no superen el nivel maximo del siguiente Lider de Gimnasio o Alto Mando sin derrotar:</p>
<ul>
  <li><b>EXP de combate:</b> Se detiene al alcanzar el levelcap activo.</li>
  <li><b>Carameloraros:</b> No permiten subir por encima del levelcap activo.</li>
  <li><b>Guarderia:</b> No sube niveles por encima del levelcap activo.</li>
  <li><b>Desbloqueo tras el Campeon:</b> Al vencer al Campeon por primera vez, el limite sube automaticamente a nivel 100.</li>
  <li><b>Niveles finales:</b> La tabla de levelcaps usa los <b>niveles finales ya randomizados y escalados</b> de tu partida.</li>
</ul>

<h2>Juegos soportados actualmente</h2>
<ul>
  <li><b>Gen 1:</b> Red, Blue (ingles)</li>
  <li><b>Gen 2:</b> Crystal (ingles)</li>
  <li><b>Gen 3:</b> Emerald, FireRed (EN y ES), LeafGreen, Ruby, Sapphire</li>
  <li><b>Gen 4:</b> SoulSilver (EN y ES), Platinum (EN y ES)</li>
  <li><b>Gen 5 (Boundless Black 2 v1.0.8 y v1.1.0):</b> Los levelcaps nativos en ARM9 (<code>15, 21, 28, 34, 38, 45, 53, 58, 74</code>) se escalan automaticamente con Nivel de Liga, Level Caps duros directos, +Niveles fijos o Porcentaje.</li>
  <li><b>Gen 5 (retail), Gen 6, Gen 7:</b> Planeado para v1.5.0</li>
</ul>
"""
    },
    {
        "slug": "progression",
        "group": "features",
        "en_title": "Incremental Difficulty & Early Limits",
        "es_title": "Dificultad progresiva y limites iniciales",
        "en_lead": "Keep early routes fair and late-game fights intense with level-based BST curves, per-game early trainer team limits (Safe / Custom / YOLO), and accumulative No Premature Evolutions.",
        "es_lead": "Manten justas las primeras rutas y exigente el tramo final con curvas de BST por nivel, limites iniciales de equipo por juego (Seguro / Personalizado / YOLO) y Sin evoluciones prematuras acumulativo.",
        "en_html": """
<h2>1. Make difficulty incremental</h2>
<p>Located in <b>Difficulty &rarr; Make difficulty incremental</b>. Prevents early routes and low-level trainers from rolling Legendaries, Mythicals, Ultra Beasts, or high-BST single-stage monsters (like Aerodactyl or Volcanion), while ramping up cleanly toward the endgame. You can apply it accumulatively to any combination of <b>Wild Pokemon</b>, <b>Regular trainers</b>, <b>Boss &amp; important trainers</b>, and <b>Static &amp; gift Pokemon</b>.</p>
<table>
  <thead><tr><th>Curve</th><th>Level bands (Min &ndash; Max BST)</th><th>Legendary / UB policy</th></tr></thead>
  <tbody>
    <tr><td><b>Gentle</b></td><td>Lv &le;12: <code>0&ndash;370</code> &middot; Lv 13&ndash;22: <code>0&ndash;440</code> &middot; Lv 23&ndash;34: <code>0&ndash;510</code> &middot; Lv 35&ndash;44: <code>0&ndash;570</code> &middot; Lv 45+: uncapped</td><td>No Legendaries/UBs until Lv 45+ (UBs from Lv 35)</td></tr>
    <tr><td><b>Balanced</b></td><td>Lv &le;12: <code>0&ndash;420</code> &middot; Lv 13&ndash;22: <code>0&ndash;490</code> &middot; Lv 23&ndash;32: <code>0&ndash;555</code> &middot; Lv 33&ndash;42: <code>0&ndash;610</code> &middot; Lv 43+: uncapped</td><td>No Legendaries/UBs up to Lv 32; no Strong Legendaries up to Lv 42; all at Lv 43+</td></tr>
    <tr><td><b>Challenging</b></td><td>Lv &le;10: <code>280&ndash;460</code> &middot; Lv 11&ndash;20: <code>350&ndash;525</code> &middot; Lv 21&ndash;30: <code>420&ndash;585</code> &middot; Lv 31&ndash;42: <code>470 (boss 500)&ndash;630</code> &middot; Lv 43+: <code>500 (boss 535)+</code></td><td>No Legendaries/UBs up to Lv 20; no Strong Legendaries up to Lv 42; all at Lv 43+</td></tr>
    <tr><td><b>Custom</b></td><td>Edit up to 8 custom level bands (Up to Lv, Min BST, Max BST or uncapped, and per-band Legendary policy) with one-click preset quick-loaders.</td><td>Per-band: Blocked / No strong / All</td></tr>
  </tbody>
</table>
<p>If a restricted pool (like a mono-type gym) has no candidates in the exact BST band, YAO automatically widens the window by &plusmn;60 BST, then drops BST while keeping legendary gating, and finally falls back to the original pool so randomization never fails.</p>

<h2>2. Early-game extra Pokemon limits (Safe / Custom / YOLO)</h2>
<p>Located inside <b>Difficulty &rarr; Gauntlet-safe extra Pokemon</b>. When you add extra trainer Pokemon (for example <code>+5</code> so late-game trainers have full 6-Pokemon teams), you choose how early-game battles are handled:</p>
<ul>
  <li><b>Safe Pokemon limits (default):</b> Caps early trainers using a researched per-game progression curve based on how many Pokemon a player can actually catch before each milestone (starter + distinct routes/caves + fishing only after receiving a Rod). Always evaluated on <b>base (pre-modifier) levels</b> so any <code>+X%</code> level modifier automatically scales every cutoff. Rival 1 stays fair, and vanilla teams are never shrunk.</li>
  <li><b>Custom:</b> Edit up to 6 base-level cutoffs (<code>Up to base Lv &rarr; Max Pokemon 1..6</code>), toggle whether Rival 1 stays at original size, or click <b>Reset to game defaults</b> to start from the loaded game's curve.</li>
  <li><b>YOLO (no early limits):</b> Ignores all early-game route caps (including Rival 1) and gives every trainer your full extra Pokemon count from the first battle.</li>
</ul>
<table>
  <thead><tr><th>Game family</th><th>Safe base-level progression caps (Max Pokemon)</th></tr></thead>
  <tbody>
    <tr><td><b>Red / Blue &amp; FireRed / LeafGreen</b></td><td>Rival 1: 1 &middot; &le;7: 3 &middot; &le;9: 4 &middot; &le;14 (Brock): 5 &middot; 15+: 6</td></tr>
    <tr><td><b>Yellow</b></td><td>Rival 1: 1 &middot; &le;7: 3 &middot; &le;9: 4 &middot; &le;12 (Brock): 5 &middot; 13+: 6</td></tr>
    <tr><td><b>Gold / Silver &amp; Crystal</b></td><td>Rival 1: 1 &middot; &le;6: 4 &middot; &le;8: 5 &middot; 9+ (Falkner): 6</td></tr>
    <tr><td><b>HeartGold / SoulSilver</b></td><td>Rival 1: 1 &middot; &le;6: 4 &middot; &le;10 (Sprout Tower): 5 &middot; 11+ (Falkner): 6</td></tr>
    <tr><td><b>Ruby / Sapphire / Emerald &amp; OR/AS</b></td><td>Rival 1: 1 &middot; &le;6: 4 &middot; &le;9 (Petalburg Woods): 5 &middot; 10+ (Roxanne): 6</td></tr>
    <tr><td><b>Diamond / Pearl &amp; Platinum</b></td><td>Rival 1: 1 &middot; &le;6: 4 &middot; &le;9 (R203/Rival 2): 5 &middot; 10+ (Old Rod + Oreburgh/Roark): 6</td></tr>
    <tr><td><b>Black / White</b></td><td>Rival 1: 1 &middot; &le;7 (N): 2 &middot; &le;8: 3 &middot; &le;14 (Striaton Gym): 4 &middot; 15+: 6</td></tr>
    <tr><td><b>Black 2 / White 2 (Retail)</b></td><td>Rival 1: 1 &middot; &le;6: 3 &middot; &le;13 (Cheren): 4 &middot; &le;15 (Virbank Outer): 5 &middot; 16+ (Roxie): 6</td></tr>
    <tr><td><b>Boundless Black 2</b></td><td>Rival 1: 1 &middot; &le;6: 3 &middot; &le;14 (Floccesy Rival, Kalos door, Cheren): 4 &middot; &le;16 (Virbank Outer): 5 &middot; 17+ (Roxie): 6</td></tr>
    <tr><td><b>X / Y</b></td><td>Rival 1: 1 &middot; &le;6: 3 &middot; &le;12 (Viola): 5 &middot; 13+: 6</td></tr>
    <tr><td><b>Sun / Moon &amp; US/UM / UltraSol Nexus</b></td><td>Rival 1: 1 &middot; &le;7: 3 &middot; &le;10 (Trainer's School): 5 &middot; 11+ (Trial 1+): 6</td></tr>
  </tbody>
</table>

<h2>3. Accumulative No Premature Evolutions</h2>
<p>Located in <b>General &rarr; No Premature Evolutions</b>. Enabled by default for <b>Wild Pokemon</b>, <b>Regular trainers</b>, and <b>Boss &amp; important trainers</b> (optional for <b>Static &amp; gift Pokemon</b>). Prevents low-level slots from rolling evolved Pokemon below their evolution level (or Estimated Evolution Level for stone, trade, and friendship evolutions).</p>
""",
        "es_html": """
<h2>1. Hacer la dificultad progresiva</h2>
<p>Ubicada en <b>Dificultad &rarr; Hacer la dificultad progresiva</b>. Evita que en las primeras rutas o entrenadores iniciales salgan Legendarios, Singulares, Ultraentes o Pokemon de una sola fase con BST altisimo (como Aerodactyl o Volcanion), subiendo de forma limpia hacia el final. Se aplica de forma acumulativa a cualquier combinacion de <b>Pokemon salvajes</b>, <b>Entrenadores normales</b>, <b>Jefes y entrenadores importantes</b> y <b>Pokemon estaticos y regalos</b>.</p>
<table>
  <thead><tr><th>Curva</th><th>Franjas de nivel (BST min &ndash; max)</th><th>Regla de Legendarios / UE</th></tr></thead>
  <tbody>
    <tr><td><b>Suave</b></td><td>Nv &le;12: <code>0&ndash;370</code> &middot; Nv 13&ndash;22: <code>0&ndash;440</code> &middot; Nv 23&ndash;34: <code>0&ndash;510</code> &middot; Nv 35&ndash;44: <code>0&ndash;570</code> &middot; Nv 45+: sin limite</td><td>Sin Legendarios/UE hasta Nv 45+ (UE desde Nv 35)</td></tr>
    <tr><td><b>Equilibrada</b></td><td>Nv &le;12: <code>0&ndash;420</code> &middot; Nv 13&ndash;22: <code>0&ndash;490</code> &middot; Nv 23&ndash;32: <code>0&ndash;555</code> &middot; Nv 33&ndash;42: <code>0&ndash;610</code> &middot; Nv 43+: sin limite</td><td>Sin Legendarios/UE hasta Nv 32; sin Legendarios fuertes hasta Nv 42; todos en Nv 43+</td></tr>
    <tr><td><b>Desafiante</b></td><td>Nv &le;10: <code>280&ndash;460</code> &middot; Nv 11&ndash;20: <code>350&ndash;525</code> &middot; Nv 21&ndash;30: <code>420&ndash;585</code> &middot; Nv 31&ndash;42: <code>470 (jefe 500)&ndash;630</code> &middot; Nv 43+: <code>500 (jefe 535)+</code></td><td>Sin Legendarios/UE hasta Nv 20; sin Legendarios fuertes hasta Nv 42; todos en Nv 43+</td></tr>
    <tr><td><b>Personalizado</b></td><td>Edita hasta 8 franjas propias (Hasta Nv, BST min., BST max. o sin limite y regla de Legendarios) con carga rapida desde cualquier preajuste.</td><td>Por franja: Bloqueados / Sin fuertes / Todos</td></tr>
  </tbody>
</table>
<p>Si un pool restringido (como un gimnasio monotipo) se queda vacio en esa franja, YAO amplia automaticamente la ventana en &plusmn;60 BST, despues suelta el limite de BST manteniendo el filtro de Legendarios y finalmente vuelve al pool original para que nunca falle.</p>

<h2>2. Limites de Pokemon extra al inicio (Seguro / Personalizado / YOLO)</h2>
<p>Ubicado dentro de <b>Dificultad &rarr; Pokemon extra seguros en gauntlets</b>. Al anadir Pokemon extra a los entrenadores (por ejemplo <code>+5</code> para que el final tenga equipos de 6), puedes elegir como se gestionan los combates iniciales:</p>
<ul>
  <li><b>Limites seguros de Pokemon (por defecto):</b> Limita los entrenadores iniciales usando una curva real investigada para cada juego segun cuantos Pokemon puede capturar el jugador antes de cada hito (inicial + rutas/cuevas + pesca solo tras conseguir cana). Siempre se calcula sobre el <b>nivel base (previo al modificador)</b>, asi que cualquier <code>+X%</code> escala automaticamente cada corte. Protege al primer rival y nunca reduce equipos originales.</li>
  <li><b>Personalizado:</b> Edita hasta 6 cortes de nivel base (<code>Hasta Nv base &rarr; Max. Pokemon 1..6</code>), decide si el primer rival mantiene su equipo original o pulsa <b>Cargar valores de este juego</b>.</li>
  <li><b>YOLO (sin limites iniciales):</b> Ignora todos los limites iniciales (incluido el primer rival) y aplica todos tus Pokemon extra desde el primer combate.</li>
</ul>
<table>
  <thead><tr><th>Familia de juego</th><th>Cortes seguros sobre nivel base (Max. Pokemon)</th></tr></thead>
  <tbody>
    <tr><td><b>Rojo / Azul y Rojo Fuego / Verde Hoja</b></td><td>Rival 1: 1 &middot; &le;7: 3 &middot; &le;9: 4 &middot; &le;14 (Brock): 5 &middot; 15+: 6</td></tr>
    <tr><td><b>Amarillo</b></td><td>Rival 1: 1 &middot; &le;7: 3 &middot; &le;9: 4 &middot; &le;12 (Brock): 5 &middot; 13+: 6</td></tr>
    <tr><td><b>Oro / Plata y Cristal</b></td><td>Rival 1: 1 &middot; &le;6: 4 &middot; &le;8: 5 &middot; 9+ (Pegaso): 6</td></tr>
    <tr><td><b>HeartGold / SoulSilver</b></td><td>Rival 1: 1 &middot; &le;6: 4 &middot; &le;10 (Torre Bellsprout): 5 &middot; 11+ (Pegaso): 6</td></tr>
    <tr><td><b>Rubi / Zafiro / Esmeralda y RO/ZA</b></td><td>Rival 1: 1 &middot; &le;6: 4 &middot; &le;9 (Bosque Petalia): 5 &middot; 10+ (Petra): 6</td></tr>
    <tr><td><b>Diamante / Perla y Platino</b></td><td>Rival 1: 1 &middot; &le;6: 4 &middot; &le;9 (R203/Rival 2): 5 &middot; 10+ (Cana Vieja + Pirita/Roco): 6</td></tr>
    <tr><td><b>Negro / Blanco</b></td><td>Rival 1: 1 &middot; &le;7 (N): 2 &middot; &le;8: 3 &middot; &le;14 (Gimnasio Gres): 4 &middot; 15+: 6</td></tr>
    <tr><td><b>Negro 2 / Blanco 2 (Retail)</b></td><td>Rival 1: 1 &middot; &le;6: 3 &middot; &le;13 (Cheren): 4 &middot; &le;15 (Poligono Hormigon ext.): 5 &middot; 16+ (Hiedra): 6</td></tr>
    <tr><td><b>Boundless Black 2</b></td><td>Rival 1: 1 &middot; &le;6: 3 &middot; &le;14 (Rival Rancho, puerta Kalos, Cheren): 4 &middot; &le;16 (Poligono ext.): 5 &middot; 17+ (Hiedra): 6</td></tr>
    <tr><td><b>X / Y</b></td><td>Rival 1: 1 &middot; &le;6: 3 &middot; &le;12 (Violeta): 5 &middot; 13+: 6</td></tr>
    <tr><td><b>Sol / Luna y US/UL / UltraSol Nexus</b></td><td>Rival 1: 1 &middot; &le;7: 3 &middot; &le;10 (Escuela): 5 &middot; 11+ (Prueba 1+): 6</td></tr>
  </tbody>
</table>

<h2>3. Sin evoluciones prematuras (acumulativo)</h2>
<p>Ubicado en <b>General &rarr; Sin evoluciones prematuras</b>. Activado por defecto para <b>Pokemon salvajes</b>, <b>Entrenadores normales</b> y <b>Jefes y entrenadores importantes</b> (opcional para <b>Estaticos y regalos</b>). Evita que salgan Pokemon evolucionados por debajo de su nivel de evolucion (o nivel estimado en evoluciones por piedra, intercambio o amistad).</p>
"""
    },
    {
        "slug": "exclusions",
        "group": "features",
        "en_title": "Ability & Move Pool Exclusions",
        "es_title": "Exclusiones de habilidades y movimientos",
        "en_lead": "Ban specific abilities (searchable by ROM description) and ban specific moves globally or per pool.",
        "es_lead": "Excluye habilidades concretas (buscables por descripcion de la ROM) y excluye movimientos globalmente o por ambito.",
        "en_html": """
<h2>Excluded Abilities</h2>
<p>Found in <b>Pokemon &rarr; Excluded abilities</b>. Works alongside the native Wonder Guard, trapping, negative, and bad ability filters.</p>
<ul>
  <li><b>Search by name or description:</b> Every ability name and description is read directly from your loaded ROM (English or Spanish, including custom hack abilities).</li>
  <li><b>Safe fallback:</b> If exclusions would leave fewer than 3 usable abilities, YAO skips user ability exclusions and emits a warning instead of failing.</li>
</ul>

<h2>Excluded Moves (Scoped)</h2>
<p>Found in <b>Moves &rarr; Excluded moves</b>. Choose one of four independent scopes:</p>
<ul>
  <li><b>All random pools:</b> Banned from TMs, Move Tutors, and random level-up learnsets.</li>
  <li><b>TMs only:</b> Banned only from randomized TM moves.</li>
  <li><b>Move Tutors only:</b> Banned only from randomized Move Tutor moves.</li>
  <li><b>Level-up learnsets:</b> Banned only from randomized level-up learnsets.</li>
</ul>
<p>All exclusions are persisted in your <code>.yao.json</code> and <code>.yao.yaml</code> preset files.</p>
""",
        "es_html": """
<h2>Habilidades excluidas</h2>
<p>Disponible en <b>Pokemon &rarr; Habilidades excluidas</b>. Se suma a los filtros nativos de Superguarda, habilidades trampa y habilidades negativas.</p>
<ul>
  <li><b>Busqueda por nombre o descripcion:</b> Los nombres y descripciones se leen directamente de la ROM cargada (ingles o espanol, incluyendo habilidades propias de ROM hacks).</li>
  <li><b>Fallback seguro:</b> Si las exclusiones dejan menos de 3 habilidades disponibles, se omiten con un aviso en lugar de fallar.</li>
</ul>

<h2>Movimientos excluidos (por ambito)</h2>
<p>Disponible en <b>Movimientos &rarr; Movimientos excluidos</b> con cuatro ambitos independientes:</p>
<ul>
  <li><b>Todos los pools:</b> Excluidos de MT, Tutores y movimientos randomizados por nivel.</li>
  <li><b>Solo MT:</b> Excluidos unicamente de las MT randomizadas.</li>
  <li><b>Solo Tutores:</b> Excluidos unicamente de los Tutores de Movimientos.</li>
  <li><b>Por nivel:</b> Excluidos unicamente de los learnsets randomizados por nivel.</li>
</ul>
"""
    },
    {
        "slug": "presets",
        "group": "features",
        "en_title": "Presets, Seeding & Mid-Run Tweaks",
        "es_title": "Presets, semillas y ajustes a mitad de run",
        "en_lead": "Complete nested JSON/YAML v2 presets, resilient tampered-file fallback, per-section RNG seeding, and automatic .yao.json sidecars.",
        "es_lead": "Presets JSON/YAML v2 anidados, recuperacion segura ante archivos editados a mano, semillas por seccion y archivo .yao.json automatico.",
        "en_html": """
<h2>Nested JSON &amp; YAML v2 Presets</h2>
<p>Click <b>Import / Export</b> in the Randomizer toolbar to download a complete <code>.yao.json</code> or <code>.yao.yaml</code> file. Version 2 presets organize every native and YAO option under <code>sections.&lt;section&gt;.&lt;subsection&gt;</code>, mirroring the UI 1:1 with no omitted options.</p>
<ul>
  <li><b>Tampered-file protection:</b> If a preset is hand-edited with a typo, wrong type, unknown enum, or out-of-range number, YAO never crashes. Every invalid key falls back cleanly to its default (or clamped bound) and lists a warning.</li>
  <li><b>Backwards compatibility:</b> Legacy <code>formatVersion: 1</code> JSON/YAML files and upstream <code>.rnqs</code> strings still import cleanly.</li>
</ul>

<h2>Per-Section RNG Seeding &amp; Mid-Run Tweaking</h2>
<p>By default, YAO derives an independent deterministic RNG sub-seed for every randomization stage (<code>starters</code>, <code>abilities</code>, <code>wild</code>, <code>trainers</code>, <code>tms</code>, <code>items</code>, etc.) from your master seed.</p>
<p>Every time you randomize a game, YAO also writes a small <code>&lt;game&gt;.yao.json</code> sidecar next to the output ROM storing your exact <b>seed</b>, <b>base ROM fingerprint</b>, and full settings.</p>
<div class="card">
  <h3>How to tweak a run mid-playthrough without breaking your save</h3>
  <ol>
    <li>Open your <b>original clean base ROM</b> in YAO.</li>
    <li>Click <b>Import / Export</b> and load the <code>&lt;game&gt;.yao.json</code> sidecar from your current run. Both your settings and exact seed are restored.</li>
    <li>Adjust only what you want (for example: change trainer levels from <code>+10%</code> to <code>+25%</code>, turn on strict level caps, or disable ability randomization to revert abilities to vanilla).</li>
    <li>Randomize again. Every untouched section rolls <b>identically</b> to your current run, keeping your existing save file compatible.</li>
  </ol>
</div>
""",
        "es_html": """
<h2>Presets JSON y YAML v2 anidados</h2>
<p>Pulsa <b>Importar / Exportar</b> en la barra del randomizer para descargar un archivo <code>.yao.json</code> o <code>.yao.yaml</code> completo. El formato v2 agrupa todas las opciones nativas y de YAO bajo <code>sections.&lt;seccion&gt;.&lt;subseccion&gt;</code>, replicando exactamente la interfaz.</p>
<ul>
  <li><b>Proteccion ante archivos manipulados:</b> Si editas el archivo a mano y dejas un tipo incorrecto, un valor fuera de rango o una clave desconocida, YAO nunca crashea: restaura el valor por defecto y muestra un aviso claro.</li>
  <li><b>Compatibilidad hacia atras:</b> Los archivos v1 planos y las cadenas <code>.rnqs</code> clasicas siguen importandose sin problemas.</li>
</ul>

<h2>Semillas por seccion y ajustes a mitad de partida</h2>
<p>Por defecto, YAO deriva una sub-semilla determinista independiente para cada fase (<code>starters</code>, <code>abilities</code>, <code>wild</code>, <code>trainers</code>, <code>tms</code>, <code>items</code>...) a partir de tu semilla principal.</p>
<p>Ademas, al guardar cualquier ROM randomizada, YAO crea un archivo <code>&lt;juego&gt;.yao.json</code> junto a la ROM con tu <b>semilla exacta</b>, huella de la ROM base y toda la configuracion.</p>
<div class="card">
  <h3>Como ajustar tu partida a mitad de run sin romper el save</h3>
  <ol>
    <li>Carga tu <b>ROM base original</b> en YAO.</li>
    <li>Abre <b>Importar / Exportar</b> e importa el <code>&lt;juego&gt;.yao.json</code> de tu partida actual (restaura opciones y semilla).</li>
    <li>Cambia solo lo que quieras (por ejemplo subir niveles de <code>+10%</code> a <code>+25%</code>, activar levelcaps estrictos o desactivar la randomizacion de habilidades).</li>
    <li>Vuelve a randomizar. Todas las secciones que no tocaste salen <b>identicas</b>, manteniendo tu save totalmente compatible.</li>
  </ol>
</div>
"""
    },
    {
        "slug": "spoiler-peek",
        "group": "features",
        "en_title": "Post-Run Spoiler Peek & Starter Reroll",
        "es_title": "Vistazo de spoilers y reroll de iniciales",
        "en_lead": "Opt-in post-randomization spoiler viewer with one-click starter trio rerolling.",
        "es_lead": "Visor opcional de spoilers al terminar la randomizacion con reroll de iniciales en un clic.",
        "en_html": """
<h2>How Spoiler Peek works</h2>
<p>When a randomization finishes, the result card includes a collapsed <b>Spoiler Peek (optional, hidden until clicked)</b> section so blind runs are never spoiled by accident.</p>
<ul>
  <li><b>Step 1: Reveal starters:</b> Shows the 3 randomized starters with their localized names, types, abilities, and BST.</li>
  <li><b>Reroll starters only (keep everything else):</b> Increments the starter reroll counter while keeping the same master seed. Thanks to independent per-section RNG seeding, only the starter trio changes while wilds, trainers, abilities, TMs, movesets, and items stay 100% identical.</li>
  <li><b>Step 2: Reveal standout abilities:</b> Lists species that rolled high-impact abilities (such as Huge Power, Pure Power, Wonder Guard, Speed Boost, Shadow Tag, Drizzle, Drought, Moody, Protean, Parental Bond, Prankster, and more) using your ROM's localized names.</li>
</ul>
""",
        "es_html": """
<h2>Como funciona el Vistazo de spoilers</h2>
<p>Al terminar una randomizacion, la tarjeta de resultado incluye un bloque plegado llamado <b>Vistazo de spoilers (opcional, oculto hasta pulsar)</b> para no arruinar partidas a ciegas.</p>
<ul>
  <li><b>Paso 1: Ver iniciales:</b> Muestra los 3 iniciales randomizados con su nombre, tipos, habilidades y BST.</li>
  <li><b>Rerollear solo iniciales (mantener el resto):</b> Incrementa el contador de reroll de iniciales manteniendo la misma semilla principal. Gracias a las semillas por seccion, solo cambian los 3 iniciales y el resto del juego (salvajes, entrenadores, habilidades, MT, movimientos y objetos) queda 100% identico.</li>
  <li><b>Paso 2: Ver habilidades destacadas:</b> Lista que especies han recibido habilidades clave (Potencia, Energia Pura, Superguarda, Impulso, Sombra Trampa, Llovizna, Sequia, Veleta, Mutatipo, Amor Filial, Bromista, etc.) con los nombres reales de tu ROM.</li>
</ul>
"""
    },
    {
        "slug": "yao-extras",
        "group": "features",
        "en_title": "YAO Extras: Shiny, Eggs, Shops, Locke & Guide",
        "es_title": "Extras YAO: Shiny, Huevos, Tiendas, Locke y Guia",
        "en_lead": "Overview of Real Shiny Chance, Egg Box, Custom Shops, Pokemon/Move Modifiers, Custom Evolutions, Locke Mode, and the Offline HTML Guide.",
        "es_lead": "Resumen de Probabilidad Shiny real, Caja de Huevos, Tiendas, Modificadores de Pokemon/Movimientos, Evoluciones personalizadas, Modo Locke y Guia HTML offline.",
        "en_html": """
<h2>Real Shiny Chance</h2>
<p>Patches the game's actual shiny roll (0.1% to 100%) across wild, static, gift, egg, and trainer Pokemon. Requires code-patch confirmation before saving. Available across Gen 1 to 7 (except FireRed).</p>

<h2>Egg Box (Emerald)</h2>
<p>Generates up to 90 randomized eggs handed to you by an in-game NPC, filterable by legendary status, evolution line length, basic-only, and duplicate rules.</p>

<h2>Custom Shops &amp; Stock Sizes</h2>
<p>Add your own items with custom prices to regular Poke Marts while keeping everyday supplies protected. Secondary shops (balls, herbs, department store floors) can be shuffled/randomized with configurable stock sizes on verified 3DS layouts.</p>

<h2>Pokemon &amp; Move Modifiers</h2>
<ul>
  <li><b>Stat Booster:</b> Raises weak Pokemon below a BST floor or by a global percentage.</li>
  <li><b>Per-Species Editor:</b> Fine-tune individual stats or types for any species (including independent Mega forms).</li>
  <li><b>Move Editor &amp; PP Caps:</b> Edit power, accuracy, PP, type, category, priority, or secondary effects (rewriting in-game descriptions in EN/ES), or cap recovery and strong boosting move PP globally.</li>
</ul>

<h2>Custom Evolutions &amp; Stone Evolutions by Level</h2>
<p>Inspect any Pokemon's current evolutions, check free slots, edit/remove evolutions directly, or enable <b>Stone evolutions also by level</b> to give single- and multi-branch stone evolutions distinct non-colliding level routes while keeping the stone.</p>

<h2>Locke &amp; Soft-Locke Mode (Experimental)</h2>
<p>Removes revive items and (on HeartGold, SoulSilver, Black 2, and White 2) patches Pokemon Centers and white-outs so fainted Pokemon stay fainted.</p>

<h2>3-File Offline WikiDex Guide, Pokedex &amp; Nuzlocke Tracker</h2>
<p>Generates three linked, self-contained HTML pages (<code>guide.html</code>, <code>pokedex.html</code>, <code>tracker.html</code>) with synced EN/ES language toggle, light/dark themes, and No-Spoiler / Soft-Spoiler / Full spoiler modes:</p>
<ul>
  <li><b>Guide Hub:</b> Overview of what changed, Up Next synced from Tracker, story-ordered Routes &amp; Wild Areas, Static/Gifts/Trades, full <b>TM &amp; All Moves Dex</b> (with Pokemon learnset filter and spoiler-safe TM shop/field locations), Item Dex with real ROM descriptions, Interactive Type Effectiveness Calculator, and adaptive FAQ.</li>
  <li><b>Pokedex:</b> Full species grid &amp; detail pages with Base Stats, Normal/Shiny sprites, merged multi-stage Evolution Chains, centered Mega &amp; Alt Forms, learnsets, and TM compatibility.</li>
  <li><b>Tracker:</b> Story-ordered trainer level caps with team reveal toggles, badge counter, and Nuzlocke route encounter checklist with Pokemon sprites and JSON/CSV export.</li>
  <li><b>Unified Omni-Search:</b> Search Pokemon, All Moves + TMs, Items, Trainers, and Routes from any of the three pages.</li>
</ul>
""",
        "es_html": """
<h2>Probabilidad shiny real</h2>
<p>Parchea la comprobacion shiny real del juego (de 0.1% a 100%) para Pokemon salvajes, estaticos, regalos, huevos y entrenadores. Requiere confirmacion antes de guardar. Disponible de Gen 1 a 7 (excepto FireRed).</p>

<h2>Caja de Huevos (Esmeralda)</h2>
<p>Genera hasta 90 huevos randomizados entregados por un NPC en el juego, con filtros de legendarios, etapas evolutivas, solo basicos y duplicados.</p>

<h2>Tiendas personalizadas y tamano de stock</h2>
<p>Anade tus propios objetos con precio personalizado a las tiendas normales protegiendo los suministros basicos. Las tiendas secundarias pueden randomizarse con tamano de stock configurable en layouts verificados de 3DS.</p>

<h2>Modificadores de Pokemon y Movimientos</h2>
<ul>
  <li><b>Potenciador de estadisticas:</b> Sube Pokemon debiles por debajo de un BST minimo o por porcentaje global.</li>
  <li><b>Editor por especie:</b> Ajusta estadisticas o tipos de cualquier especie (incluyendo Megas de forma independiente).</li>
  <li><b>Editor de movimientos y limites de PP:</b> Modifica potencia, precision, PP, tipo, categoria o efectos secundarios (reescribiendo las descripciones en EN/ES) o limita los PP de movimientos de curacion y boosteo.</li>
</ul>

<h2>Evoluciones personalizadas y evoluciones por piedra por nivel</h2>
<p>Inspecciona las evoluciones actuales de cualquier Pokemon, revisa huecos libres, edita o elimina evoluciones directamente, o activa <b>Evoluciones por piedra tambien por nivel</b> para asignar rutas por nivel sin colisiones manteniendo la piedra.</p>

<h2>Modo Locke y Soft-Locke (Experimental)</h2>
<p>Elimina objetos de revivir y (en HeartGold, SoulSilver, Negro 2 y Blanco 2) parchea los Centros Pokemon para que los Pokemon debilitados no revivan.</p>

<h2>Guia WikiDex offline de 3 archivos, Pokedex y Tracker Nuzlocke</h2>
<p>Genera tres paginas HTML enlazadas y autonomas (<code>guide.html</code>, <code>pokedex.html</code>, <code>tracker.html</code>) con cambio de idioma EN/ES sincronizado, tema claro/oscuro y modos Sin Spoilers / Soft-Spoiler / Completo:</p>
<ul>
  <li><b>Guia central:</b> Resumen de cambios, seccion Siguiente paso sincronizada con el Tracker, Rutas ordenadas por historia, Estaticos/Regalos/Intercambios, <b>Dex de MTs y Todos los Movimientos</b> (con filtro por Pokemon y ubicaciones de MTs en tiendas/suelo protegidas por spoiler), Dex de Objetos con descripciones reales de la ROM, Calculadora interactiva de tipos y FAQ adaptada.</li>
  <li><b>Pokedex:</b> Rejilla completa y fichas detalladas con estadisticas base, sprites normal/shiny, cadenas evolutivas completas, Megas y formas alternativas centradas, movimientos por nivel y compatibilidad de MTs.</li>
  <li><b>Tracker:</b> Entrenadores y levelcaps ordenados por historia con revelacion por equipo, contador de medallas y checklist Nuzlocke por ruta con sprites y exportacion JSON/CSV.</li>
  <li><b>Buscador global unificado:</b> Busca Pokemon, Movimientos, MTs, Objetos, Entrenadores y Rutas desde cualquiera de las tres paginas.</li>
</ul>
"""
    },
    {
        "slug": "building",
        "group": "project",
        "en_title": "Building from Source",
        "es_title": "Compilar desde el codigo fuente",
        "en_lead": "Requirements and Gradle commands to compile, test, and package Pokemon Randomizer YAO locally.",
        "es_lead": "Requisitos y comandos de Gradle para compilar, probar y empaquetar Pokemon Randomizer YAO localmente.",
        "en_html": """
<h2>Requirements</h2>
<ul>
  <li><b>JDK 25</b> (full JDK with <code>javac</code>, e.g. Eclipse Temurin 25)</li>
  <li><b>Git</b> (Gradle wrapper is included in the repository)</li>
</ul>

<h2>Commands</h2>
<pre><code>git clone https://github.com/ch3ngo/pokemon-randomizer-yao.git
cd pokemon-randomizer-yao

# Compile and run unit tests (no ROMs required)
./gradlew build -x testROMs

# Launch the local web interface
./launch-web.sh      # macOS / Linux
launch-web.bat       # Windows

# Build release ZIPs for all 5 platforms (bundled Java runtime)
./gradlew :random:createReleaseZips</code></pre>
<p>The compiled JAR is written to <code>random/build/libs/PokemonRandomizerYAO.jar</code>, and release archives are written to <code>random/build/dist/</code>.</p>
""",
        "es_html": """
<h2>Requisitos</h2>
<ul>
  <li><b>JDK 25</b> (JDK completo con <code>javac</code>, por ejemplo Eclipse Temurin 25)</li>
  <li><b>Git</b> (Gradle wrapper ya viene incluido en el repositorio)</li>
</ul>

<h2>Comandos</h2>
<pre><code>git clone https://github.com/ch3ngo/pokemon-randomizer-yao.git
cd pokemon-randomizer-yao

# Compilar y ejecutar tests unitarios (sin necesidad de ROMs)
./gradlew build -x testROMs

# Abrir la interfaz web local
./launch-web.sh      # macOS / Linux
launch-web.bat       # Windows

# Generar los ZIPs de lanzamiento para las 5 plataformas (con Java incluido)
./gradlew :random:createReleaseZips</code></pre>
<p>El JAR compilado se guarda en <code>random/build/libs/PokemonRandomizerYAO.jar</code> y los archivos ZIP en <code>random/build/dist/</code>.</p>
"""
    },
    {
        "slug": "faq",
        "group": "project",
        "en_title": "FAQ & Troubleshooting",
        "es_title": "Preguntas frecuentes",
        "en_lead": "Common questions about 3DS memory, decrypted dumps, ROM hacks, mid-run tweaks, and privacy.",
        "es_lead": "Preguntas frecuentes sobre memoria en 3DS, dumps descifrados, ROM hacks, ajustes a mitad de run y privacidad.",
        "en_html": """
<div class="card"><h3>Does anything get uploaded to the internet?</h3><p>No. The web interface talks exclusively to a local Java server bound to <code>127.0.0.1</code> on your own machine, protected by a per-run session token.</p></div>
<div class="card"><h3>Why won't my 3DS ROM open?</h3><p>3DS ROMs (<code>.3ds</code> / <code>.cxi</code>) must be <b>decrypted</b> and require roughly 6 GB of free RAM. Always start the randomizer using <code>web-launcher.bat</code> / <code>web-launcher.sh</code> / <code>web-launcher.command</code> so Java receives <code>-Xmx6g</code>.</p></div>
<div class="card"><h3>Can I tweak difficulty mid-run without losing my save?</h3><p>Yes. Load your original clean base ROM, import the <code>&lt;game&gt;.yao.json</code> sidecar created next to your randomized ROM (which restores both your settings and exact seed), change only the difficulty option you want, and randomize again. Because YAO uses independent per-section RNG seeds, untouched sections stay identical.</p></div>
<div class="card"><h3>Why are individual level modifiers blocked?</h3><p>When <b>Overall level modifier</b> is turned on in <b>General</b>, it overrides the four individual level sliders (Trainers, Wild, Static, Totem) so percentages never accidentally multiply together. Turn off Overall level modifier in General to adjust each group separately.</p></div>
<div class="card"><h3>Does "Every Pokemon is fully evolved by level 40" apply to rival trainers too?</h3><p>Yes. Level evolution condensation runs before trainer team generation, so when <b>Trainers Evolve their Pokemon</b> is enabled, rivals, gym leaders, and all other trainers follow the condensed level cap too.</p></div>
""",
        "es_html": """
<div class="card"><h3>Se sube algun archivo a internet?</h3><p>No. La interfaz web se comunica unicamente con un servidor Java local en <code>127.0.0.1</code> en tu propio equipo, protegido con un token por sesion.</p></div>
<div class="card"><h3>Por que no se abre mi ROM de 3DS?</h3><p>Las ROMs de 3DS (<code>.3ds</code> / <code>.cxi</code>) deben estar <b>descifradas</b> y necesitan unos 6 GB de RAM libre. Inicia siempre con <code>web-launcher.bat</code> / <code>web-launcher.sh</code> / <code>web-launcher.command</code> para que Java arranque con <code>-Xmx6g</code>.</p></div>
<div class="card"><h3>Puedo ajustar la dificultad a mitad de partida sin perder mi save?</h3><p>Si. Carga tu ROM base limpia, importa el archivo <code>&lt;juego&gt;.yao.json</code> generado junto a tu ROM randomizada (restaura opciones y semilla), cambia solo la opcion de dificultad que desees y vuelve a randomizar. Gracias a las semillas independientes por seccion, el resto queda identico.</p></div>
<div class="card"><h3>Por que salen bloqueados los modificadores de nivel individuales?</h3><p>Cuando el <b>Modificador de nivel global</b> esta activado en <b>General</b>, sustituye a los cuatro controles individuales (Entrenadores, Salvajes, Estaticos, Totems) para evitar que los porcentajes se multipliquen entre si. Desactivalo en General si prefieres ajustarlos por separado.</p></div>
<div class="card"><h3>Si pongo "Todos los Pokemon evolucionan completamente al nivel 40", aplica tambien a los rivales?</h3><p>Si. La condensacion de niveles de evolucion se aplica antes de generar los equipos de entrenadores, asi que con <b>Trainers Evolve their Pokemon</b> activado, los rivales, lideres y demas entrenadores tambien siguen ese limite.</p></div>
"""
    },
    {
        "slug": "credits",
        "group": "project",
        "en_title": "Credits & License",
        "es_title": "Creditos y licencia",
        "en_lead": "Attribution, upstream ancestry, and GPL-3.0-or-later license terms.",
        "es_lead": "Atribucion, proyectos base y terminos de la licencia GPL-3.0-or-later.",
        "en_html": """
<p><b>Pokemon Randomizer YAO</b> is licensed under the <b>GNU General Public License v3.0 or later (GPL-3.0-or-later)</b>. See <code>LICENSE.txt</code> in the repository for the full license text.</p>
<h2>Upstream ancestry</h2>
<ul>
  <li><b>Universal Pokemon Randomizer FVX</b> (<code>upr-fvx</code>) by the UPR-FVX contributors, which YAO is forked from.</li>
  <li><b>Universal Pokemon Randomizer ZX</b> by Ajarmar and contributors.</li>
  <li><b>Universal Pokemon Randomizer</b> by Dabomstew.</li>
</ul>
<p>Pokemon is a trademark of Nintendo, Creatures Inc., and GAME FREAK Inc. This is an independent, non-commercial fan tool and is not affiliated with or endorsed by any of those companies.</p>
""",
        "es_html": """
<p><b>Pokemon Randomizer YAO</b> se distribuye bajo la licencia <b>GNU General Public License v3.0 o posterior (GPL-3.0-or-later)</b>. Consulta <code>LICENSE.txt</code> en el repositorio para el texto completo.</p>
<h2>Proyectos base</h2>
<ul>
  <li><b>Universal Pokemon Randomizer FVX</b> (<code>upr-fvx</code>) y sus colaboradores, base original de este fork.</li>
  <li><b>Universal Pokemon Randomizer ZX</b> por Ajarmar y colaboradores.</li>
  <li><b>Universal Pokemon Randomizer</b> por Dabomstew.</li>
</ul>
<p>Pokemon es una marca registrada de Nintendo, Creatures Inc. y GAME FREAK Inc. Esta es una herramienta independiente creada por fans y no esta afiliada ni respaldada por dichas empresas.</p>
"""
    },
]
