package com.uprfvx.romio.gamedata;

/** A trainer's location read from a map event, 19/10/2026. Map numbers are cartridge-local identifiers. */
public record TrainerLocation(int map, String name, String spanishName) {
}
