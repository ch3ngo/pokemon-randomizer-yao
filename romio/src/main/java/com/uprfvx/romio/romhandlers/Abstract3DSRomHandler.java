package com.uprfvx.romio.romhandlers;

/*----------------------------------------------------------------------------*/
/*--  Part of "Universal Pokemon Randomizer ZX" by the UPR-ZX team          --*/
/*--  Pokemon and any associated names and the like are                     --*/
/*--  trademark and (C) Nintendo 1996-2020.                                 --*/
/*--                                                                        --*/
/*--  The custom code written here is licensed under the terms of the GPL:  --*/
/*--                                                                        --*/
/*--  This program is free software: you can redistribute it and/or modify  --*/
/*--  it under the terms of the GNU General Public License as published by  --*/
/*--  the Free Software Foundation, either version 3 of the License, or     --*/
/*--  (at your option) any later version.                                   --*/
/*--                                                                        --*/
/*--  This program is distributed in the hope that it will be useful,       --*/
/*--  but WITHOUT ANY WARRANTY; without even the implied warranty of        --*/
/*--  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the          --*/
/*--  GNU General Public License for more details.                          --*/
/*--                                                                        --*/
/*--  You should have received a copy of the GNU General Public License     --*/
/*--  along with this program. If not, see <http://www.gnu.org/licenses/>.  --*/
/*----------------------------------------------------------------------------*/

import com.uprfvx.romio.constants.Gen6Constants;
import com.uprfvx.romio.ctr.GARCArchive;
import com.uprfvx.romio.ctr.NCCH;
import com.uprfvx.romio.ctr.RomfsFileInput;
import com.uprfvx.romio.exceptions.CannotWriteToLocationException;
import com.uprfvx.romio.exceptions.EncryptedROMException;
import com.uprfvx.romio.exceptions.RomIOException;
import com.uprfvx.romio.gamedata.*;
import filefunctions.FileFunctions;
import text.N3DSTextHandler;

import java.awt.image.BufferedImage;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/**
 * An abstract base class for 3DS {@link RomHandler}s, which standardises common 3DS functions.
 */
public abstract class Abstract3DSRomHandler extends AbstractRomHandler {
    // Modified from FVX (23/10/2026): bypass only battle queries, leaving story unlock flags and gifts intact.
    private boolean earlyPlayerMegaApplied;

    protected FeatureAvailability checkEarlyPlayerMega(String battlePath, byte[] currentCode, int expectedCalls) {
        if (earlyPlayerMegaApplied) return FeatureAvailability.yes();
        try {
            byte[] symbols = generationOfPokemon() == 6 ? readFile("static.crs") : null;
            return CtrEarlyMegaPatch.plan(readFile(battlePath), currentCode, symbols,
                    generationOfPokemon(), expectedCalls) != null ? FeatureAvailability.yes()
                    : FeatureAvailability.no("The battle module's Mega-unlock checks do not match a verified layout.");
        } catch (IOException | RuntimeException failure) {
            return FeatureAvailability.no("The Mega-unlock checks could not be read: " + failure.getMessage());
        }
    }

    @Override
    public List<EarlyMegaMilestone> getEarlyPlayerMegaMilestones() {
        if (!checkEarlyPlayerMega().available()) {
            return List.of();
        }
        return List.of(
                new EarlyMegaMilestone("start", "From the start"),
                new EarlyMegaMilestone("disabled", "Disable player Mega Evolution")
        );
    }

    protected PatchResult applyEarlyPlayerMega(String battlePath, byte[] currentCode, int expectedCalls) {
        return applyEarlyPlayerMega(battlePath, currentCode, expectedCalls, "start");
    }

    protected PatchResult applyEarlyPlayerMega(String battlePath, byte[] currentCode, int expectedCalls, String milestoneId) {
        if (earlyPlayerMegaApplied) return PatchResult.applied("Early player Mega access was already applied.");
        boolean disable = "disabled".equalsIgnoreCase(milestoneId);
        byte[] before;
        CtrEarlyMegaPatch.Plan plan;
        try {
            before = readFile(battlePath);
            byte[] symbols = generationOfPokemon() == 6 ? readFile("static.crs") : null;
            plan = CtrEarlyMegaPatch.plan(before, currentCode, symbols, generationOfPokemon(), expectedCalls);
        } catch (IOException | RuntimeException failure) {
            return PatchResult.notApplied("Could not read the Mega-unlock checks: " + failure.getMessage());
        }
        if (plan == null) return PatchResult.notApplied("The battle module's Mega-unlock checks do not match a verified layout.");
        try {
            writeFile(battlePath, plan.apply(before, !disable));
        } catch (IOException | RuntimeException failure) {
            try { writeFile(battlePath, before); }
            catch (IOException | RuntimeException rollback) {
                failure.addSuppressed(rollback);
                throw new com.uprfvx.romio.exceptions.RomIOException(failure);
            }
            return PatchResult.notApplied("Player Mega patch was rolled back: " + failure.getMessage());
        }
        earlyPlayerMegaApplied = true;
        if (disable) {
            return PatchResult.applied("Player Mega Evolution disabled: " + plan.calls().size()
                    + " battle checks forced to false. Story flags and gifts are preserved.");
        }
        return PatchResult.applied("Early player Mega access: " + plan.calls().size()
                + " battle checks changed. A matching Mega Stone is still required. Story flags and gifts are preserved.");
    }

	private NCCH baseRom;
	private NCCH gameUpdate;
	private String loadedFN;

	@Override
	public boolean loadRom(String filename) {
		String productCode = getProductCodeFromFile(filename);
		String titleId = getTitleIdFromFile(filename);
		if (!this.detect3DSRom(productCode, titleId)) {
			return false;
		}
		// Load inner rom
		try {
			baseRom = new NCCH(filename, productCode, titleId);
			if (!baseRom.isDecrypted()) {
				throw new EncryptedROMException(filename);
			}
		} catch (IOException e) {
			throw new RomIOException(e);
		}
		loadedFN = filename;
		this.loadedROM(productCode, titleId);
        estimateEvolutionLevels();
		return true;
	}

	protected abstract boolean detect3DSRom(String productCode, String titleId);

	@Override
	public String loadedFilename() {
		return loadedFN;
	}

	protected abstract void loadedROM(String productCode, String titleId);


	protected abstract String getGameAcronym();

	@Override
	public boolean saveRomFile(String filename, long seed) {
		try {
			baseRom.saveAsNCCH(filename, getGameAcronym(), seed);
		} catch (IOException | NoSuchAlgorithmException e) {
			if (e.getMessage().contains("Access is denied")) {
				throw new CannotWriteToLocationException("The randomizer cannot write to this location: " + filename);
			} else {
				throw new RomIOException(e);
			}
		}
		// Added for YAO (24/11/2026): an expanded hack's RomFS can be larger than a 32-bit length. Azahar then needs a
		// same-named external file beside the image. It is written from the finished image itself, never copied from
		// anything older, and a failure only warns: the image is already complete and valid.
		try {
			NCCH.RomfsSidecar sidecar = NCCH.writeRomfsSidecar(filename);
			if (sidecar != null) {
				System.out.println("NCCH: this game's RomFS is larger than 2 GiB, so the external file "
						+ sidecar.path() + " (" + sidecar.bytes() + " bytes, SHA-256 " + sidecar.sha256()
						+ ") was written beside it. Keep both files together: the emulator loads the .romfs one.");
			}
		} catch (IOException | RuntimeException e) {
			System.err.println("Warning: the game was written, but the external RomFS file it needs could not be written ("
					+ e.getMessage() + "). Do not use an older .romfs file with it; free some disk space and randomize"
					+ " again, or the emulator will not load this game.");
		}
		return true;
	}

	@Override
	public boolean saveRomDirectory(String filename) {
		try {
			baseRom.saveAsLayeredFS(filename);
		} catch (IOException e) {
			throw new RomIOException(e);
		}
		return true;
	}

	protected abstract boolean isGameUpdateSupported(int version);

	@Override
	public boolean hasGameUpdateLoaded() {
		return gameUpdate != null;
	}

	@Override
	public boolean loadGameUpdate(String filename) {
		String productCode = getProductCodeFromFile(filename);
		String titleId = getTitleIdFromFile(filename);
		try {
			gameUpdate = new NCCH(filename, productCode, titleId);
			if (!gameUpdate.isDecrypted()) {
				throw new EncryptedROMException(filename);
			}
			int version = gameUpdate.getVersion();
			if (!this.isGameUpdateSupported(version)) {
				System.out.println("Game Update: Supplied unexpected version " + version);
			}
		} catch (IOException e) {
			throw new RomIOException(e);
		}
		this.loadedROM(baseRom.getProductCode(), baseRom.getTitleId());
		return true;
	}

	@Override
	public void removeGameUpdate() {
		gameUpdate = null;
		this.loadedROM(baseRom.getProductCode(), baseRom.getTitleId());
	}

	protected abstract String getGameVersion();

	@Override
	public String getGameUpdateVersion() {
		return getGameVersion();
	}

	@Override
	public void printRomDiagnostics(PrintStream logStream) {
		baseRom.printRomDiagnostics(logStream, gameUpdate);
	}

    @Override
    public ResourceLifetime getResourceLifetime() {
        return ResourceLifetime.SAME_AS_ROMHANDLER;
    }

    @Override
	public void closeResources() throws IOException {
		baseRom.closeROM();
	}

	@Override
	public boolean hasPhysicalSpecialSplit() {
		// Default value for Gen4+.
		// Handlers can override again in case of ROM hacks etc.
		return true;
	}

	protected byte[] readCode() throws IOException {
		if (gameUpdate != null) {
			return gameUpdate.getCode();
		}
		return baseRom.getCode();
	}

	/** Modified from FVX (10/10/2026): the size of the code segment of the executable returned by {@link #readCode}. */
	protected int readTextSegmentSize() {
		if (gameUpdate != null) {
			return gameUpdate.getTextSegmentSize();
		}
		return baseRom.getTextSegmentSize();
	}

	protected void writeCode(byte[] data) throws IOException {
		baseRom.writeCode(data);
	}
	protected GARCArchive readGARC(String subpath, boolean skipDecompression) throws IOException {
		return new GARCArchive(readFileInput(subpath), skipDecompression);
	}

	protected GARCArchive readGARC(String subpath, List<Boolean> compressThese) throws IOException {
		return new GARCArchive(readFileInput(subpath), compressThese);
	}

	protected void writeGARC(String subpath, GARCArchive garc) throws IOException {
		this.writeFile(subpath, garc.getBytes());
	}

    private RomfsFileInput readFileInput(String location) throws IOException {
        if (gameUpdate != null && gameUpdate.hasFile(location)) {
            return gameUpdate.getFile(location);
        }
        return baseRom.getFile(location);
    }

	protected byte[] readFile(String location) throws IOException {
        return readFileInput(location).readFully();
    }

    /**
     * Modified from FVX (24/11/2026): streamed CRC32 of a file, so a RomFS entry above 2 GiB does not have to be
     * copied into a single array just to validate the ROM.
     */
    protected long readFileCRC32(String location) throws IOException {
        if (gameUpdate != null && gameUpdate.hasFile(location)) {
            return gameUpdate.getFileCRC32(location);
        }
        return baseRom.getFileCRC32(location);
    }

	protected void writeFile(String location, byte[] data) throws IOException {
		writeFile(location, data, 0, data.length);
	}

	protected void readByteIntoFlags(byte[] data, boolean[] flags, int offsetIntoFlags, int offsetIntoData) {
		int thisByte = data[offsetIntoData] & 0xFF;
		for (int i = 0; i < 8 && (i + offsetIntoFlags) < flags.length; i++) {
			flags[offsetIntoFlags + i] = ((thisByte >> i) & 0x01) == 0x01;
		}
	}

	protected byte getByteFromFlags(boolean[] flags, int offsetIntoFlags) {
		int thisByte = 0;
		for (int i = 0; i < 8 && (i + offsetIntoFlags) < flags.length; i++) {
			thisByte |= (flags[offsetIntoFlags + i] ? 1 : 0) << i;
		}
		return (byte) thisByte;
	}

	protected int readWord(byte[] data, int offset) {
		return (data[offset] & 0xFF) | ((data[offset + 1] & 0xFF) << 8);
	}

	protected void writeWord(byte[] data, int offset, int value) {
		data[offset] = (byte) (value & 0xFF);
		data[offset + 1] = (byte) ((value >> 8) & 0xFF);
	}

	protected int readLong(byte[] data, int offset) {
		return (data[offset] & 0xFF) | ((data[offset + 1] & 0xFF) << 8) | ((data[offset + 2] & 0xFF) << 16)
				| ((data[offset + 3] & 0xFF) << 24);
	}

	protected void writeLong(byte[] data, int offset, int value) {
		data[offset] = (byte) (value & 0xFF);
		data[offset + 1] = (byte) ((value >> 8) & 0xFF);
		data[offset + 2] = (byte) ((value >> 16) & 0xFF);
		data[offset + 3] = (byte) ((value >> 24) & 0xFF);
	}

	protected void writeFile(String location, byte[] data, int offset, int length) throws IOException {
		if (offset != 0 || length != data.length) {
			byte[] newData = new byte[length];
			System.arraycopy(data, offset, newData, 0, length);
			data = newData;
		}
		baseRom.writeFile(location, data);
		if (gameUpdate != null && gameUpdate.hasFile(location)) {
			gameUpdate.writeFile(location, data);
		}
	}

	public String getTitleIdFromLoadedROM() {
		return baseRom.getTitleId();
	}

	protected static String getProductCodeFromFile(String filename) {
		try {
			long ncchStartingOffset = NCCH.getCXIOffsetInFile(filename);
			if (ncchStartingOffset == -1) {
				return null;
			}
			FileInputStream fis = new FileInputStream(filename);
			fis.skip(ncchStartingOffset + 0x150);
			byte[] productCode = FileFunctions.readFullyIntoBuffer(fis, 0x10);
			fis.close();
			return new String(productCode, StandardCharsets.UTF_8).trim();
		} catch (IOException e) {
			throw new RomIOException(e);
		}
	}

	public static String getTitleIdFromFile(String filename) {
		try {
			long ncchStartingOffset = NCCH.getCXIOffsetInFile(filename);
			if (ncchStartingOffset == -1) {
				return null;
			}
			FileInputStream fis = new FileInputStream(filename);
			fis.skip(ncchStartingOffset + 0x118);
			byte[] programId = FileFunctions.readFullyIntoBuffer(fis, 0x8);
			fis.close();
			reverseArray(programId);
			return bytesToHex(programId);
		} catch (IOException e) {
			throw new RomIOException(e);
		}
	}

	private static void reverseArray(byte[] bytes) {
		for (int i = 0; i < bytes.length / 2; i++) {
			byte temp = bytes[i];
			bytes[i] = bytes[bytes.length - i - 1];
			bytes[bytes.length - i - 1] = temp;
		}
	}

	private static final char[] HEX_ARRAY = "0123456789ABCDEF".toCharArray();

	private static String bytesToHex(byte[] bytes) {
		char[] hexChars = new char[bytes.length * 2];
		for (int i = 0; i < bytes.length; i++) {
			int unsignedByte = bytes[i] & 0xFF;
			hexChars[i * 2] = HEX_ARRAY[unsignedByte >>> 4];
			hexChars[i * 2 + 1] = HEX_ARRAY[unsignedByte & 0x0F];
		}
		return new String(hexChars);
	}

	protected int typeTMPaletteNumber(Type t, boolean isGen7) {
		if (t == null) {
			return 322; // CURSE
		}
        return switch (t) {
            case DARK -> 309;
            case DRAGON -> 310;
            case PSYCHIC -> 311;
            case NORMAL -> 312;
            case POISON -> 313;
            case ICE -> 314;
            case FIGHTING -> 315;
            case FIRE -> 316;
            case WATER -> 317;
            case FLYING -> 323;
            case GRASS -> 318;
            case ROCK -> 319;
            case ELECTRIC -> 320;
            case GROUND -> 321;
            case STEEL -> 324;
            case BUG -> 325;
            case FAIRY -> isGen7 ? 555 : 546;
            default -> 322; // for CURSE
        };
	}

	@Override
	public Set<Item> getMegaStones() {
		return itemIdsToSet(Gen6Constants.megaStones);
	}

    @Override
    public void loadPokemonPalettes() {
        // not applicable
    }

	@Override
	public void savePokemonPalettes() {
		// not applicable
	}

	@Override
	public List<BufferedImage> getAllPokemonImages() {
		List<BufferedImage> bims = new ArrayList<>();

		String GARCPath = getGARCPath("PokemonGraphics");
		GARCArchive pokeGraphicsGARC;
		try {
			pokeGraphicsGARC = readGARC(GARCPath, false);
		} catch (IOException e) {
			throw new RomIOException(e);
		}

		for (int i = 1; i < pokeGraphicsGARC.size(); i++) {
			BufferedImage icon = getPokemonIcon(i, pokeGraphicsGARC, false, true);
			bims.add(icon);
		}
		return bims;
	}

	public int getIconGARCSize() {
		try {
			String GARCPath = getGARCPath("PokemonGraphics");
			GARCArchive pokeGraphicsGARC = readGARC(GARCPath, false);
			return pokeGraphicsGARC.size();
		} catch (IOException e) {
			throw new RomIOException(e);
		}
	}

	public BufferedImage getPokemonIcon(int iconIndex) {
		try {
			String GARCPath = getGARCPath("PokemonGraphics");
			GARCArchive pokeGraphicsGARC = readGARC(GARCPath, false);

			return getPokemonIcon(iconIndex, pokeGraphicsGARC, true, false);
		} catch (IOException e) {
			throw new RomIOException(e);
		}
	}

	public abstract BufferedImage getPokemonIcon(int pkIndex, GARCArchive pokeGraphicsGARC,
												 boolean transparentBackground, boolean includePalette);


	public PokemonImageGetter createPokemonImageGetter(Species pk) {
		// No PokemonImageGetter for the 3DS games for now, in part because they can only get icons,
		// and in part because there's no code to get the icon(s) of a specific Pokemon.
		throw new UnsupportedOperationException();
	}

	// because RomEntry is an inner class it can't be accessed here 
	// (or can it in ZX?), so an abstract method is needed.
	// a refactoring might be better, but is outside of the scope for the changes
	// I'm making now
	// - voliol 2022-08-07
	public abstract String getGARCPath(String fileName);

	@Override
	public boolean isEnglish() {
		// 3DS games are multi-language, but they all include English so we default to true
		return true;
	}

	// ------------------------------------------------------------------
	// Extra language text banks (modified from FVX 15/10/2026)
	//
	// FVX used to write the English trainer class and trainer name lists over the text bank of every
	// other language. Now the extra banks are only touched for entries the randomizer actually changed,
	// and with names that were chosen for that language.
	// ------------------------------------------------------------------

	private static final String[][] SECONDARY_BANKS = {
			{"fr", "Fr"}, {"it", "It"}, {"de", "De"}, {"es", "Es"}, {"ko", "Ko"},
			{"ja-kana", "JaKana"}, {"ja-kanji", "JaKanji"},
			{"zh-hans", "ZhSimplified"}, {"zh-hant", "ZhTraditional"}};

	private final Map<String, List<String>> pendingSecondaryClassNames = new HashMap<>();
	private final Map<String, List<String>> pendingSecondaryTrainerNames = new HashMap<>();

	/** Path of the text GARC for the ROM entry file key, or null when the ROM entry lacks it. */
	protected abstract String secondaryBankPath(String fileKey);

	protected abstract int secondaryBankRomType();

	protected abstract int trainerClassNamesTextIndex();

	protected abstract int trainerNamesTextIndex();

	/** Same as the ROM's trainers, trainer i has its name at text entry i + 1 (entry 0 is blank). */
	protected abstract int trainerCount();

	private String secondaryBankKey(String language) {
		for (String[] bank : SECONDARY_BANKS) {
			if (bank[0].equals(language)) {
				return "TextStrings" + bank[1];
			}
		}
		return null;
	}

	@Override
	public List<String> getSecondaryTextLanguages() {
		List<String> languages = new ArrayList<>();
		for (String[] bank : SECONDARY_BANKS) {
			if (secondaryBankPath("TextStrings" + bank[1]) != null) {
				languages.add(bank[0]);
			}
		}
		return languages;
	}

	protected List<String> readSecondaryText(String language, int textIndex) {
		String key = secondaryBankKey(language);
		String path = key == null ? null : secondaryBankPath(key);
		if (path == null) {
			return null;
		}
		try {
			GARCArchive garc = readGARC(path, true);
			return new ArrayList<>(N3DSTextHandler.readTexts(garc.getFile(textIndex), true, secondaryBankRomType()));
		} catch (IOException | RuntimeException e) {
			System.err.println("Could not read the " + language + " text bank: " + e);
			return null;
		}
	}

	/**
	 * Writes only the entries of the bank that differ from the wanted ones. Wanted entry j lands at text entry
	 * j + offset. Never throws: a bank that cannot be written is left as it was, with a warning.
	 */
	private void writeSecondaryChanges(String language, int textIndex, List<String> wanted, int offset) {
		String key = secondaryBankKey(language);
		String path = key == null ? null : secondaryBankPath(key);
		if (path == null || wanted == null) {
			return;
		}
		try {
			GARCArchive garc = readGARC(path, true);
			List<String> current = new ArrayList<>(
					N3DSTextHandler.readTexts(garc.getFile(textIndex), true, secondaryBankRomType()));
			boolean changed = false;
			for (int j = 0; j < wanted.size(); j++) {
				int k = j + offset;
				String w = wanted.get(j);
				if (w != null && k < current.size() && !w.equals(current.get(k))) {
					current.set(k, w);
					changed = true;
				}
			}
			if (changed) {
				byte[] oldRaw = garc.getFile(textIndex);
				garc.setFile(textIndex, N3DSTextHandler.saveEntry(oldRaw, current, secondaryBankRomType()));
				writeGARC(path, garc);
			}
		} catch (IOException | RuntimeException e) {
			System.err.println("Warning: could not update the " + language + " text bank, it keeps its original names: " + e);
		}
	}

	@Override
	public List<String> getSecondaryTrainerClassNames(String language) {
		List<String> bank = readSecondaryText(language, trainerClassNamesTextIndex());
		if (bank == null) {
			return null;
		}
		// aligned with getTrainerClasses(): pad or cut to its size
		int size = getTrainerClasses().size();
		List<String> aligned = new ArrayList<>(size);
		for (int i = 0; i < size; i++) {
			aligned.add(i < bank.size() ? bank.get(i) : null);
		}
		return aligned;
	}

	@Override
	public void setSecondaryTrainerClassNames(String language, List<String> names) {
		pendingSecondaryClassNames.put(language, names == null ? null : new ArrayList<>(names));
	}

	@Override
	public List<String> getSecondaryTrainerNames(String language) {
		List<String> bank = readSecondaryText(language, trainerNamesTextIndex());
		if (bank == null) {
			return null;
		}
		int size = trainerCount();
		List<String> aligned = new ArrayList<>(size);
		for (int i = 0; i < size; i++) {
			aligned.add(i + 1 < bank.size() ? bank.get(i + 1) : null);
		}
		return aligned;
	}

	@Override
	public void setSecondaryTrainerNames(String language, List<String> names) {
		pendingSecondaryTrainerNames.put(language, names == null ? null : new ArrayList<>(names));
	}

	/** To be called by the subclass when it saves its trainer classes. */
	protected void writePendingSecondaryClassNames() {
		for (Map.Entry<String, List<String>> e : pendingSecondaryClassNames.entrySet()) {
			writeSecondaryChanges(e.getKey(), trainerClassNamesTextIndex(), e.getValue(), 0);
		}
		pendingSecondaryClassNames.clear();
	}

	/** To be called by the subclass when it saves its trainers. */
	protected void writePendingSecondaryTrainerNames() {
		for (Map.Entry<String, List<String>> e : pendingSecondaryTrainerNames.entrySet()) {
			writeSecondaryChanges(e.getKey(), trainerNamesTextIndex(), e.getValue(), 1);
		}
		pendingSecondaryTrainerNames.clear();
	}
}
