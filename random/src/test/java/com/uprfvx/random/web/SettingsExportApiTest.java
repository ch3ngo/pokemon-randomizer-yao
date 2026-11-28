package com.uprfvx.random.web;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SettingsExportApiTest {
    @Test
    void readableAndLegacyFilesReimportToTheSameEffectiveSettings() throws Exception {
        WebServer server = new WebServer(0);
        server.start();
        try (HttpClient client = HttpClient.newHttpClient()) {
            String origin = "http://127.0.0.1:" + server.port();
            String token = URI.create(server.url()).getQuery().substring(2);
            Map<String, Object> input = Map.of("values", Map.of("trainersMod", "RANDOM",
                    "trainersLevelModified", true, "trainersLevelModifier", 20),
                    "yao", Map.of("healingMovePp", 5, "boostingMovePp", 3, "tradeAnyPokemon", true,
                            "fullyEvolvedByLevel", 40, "levelModifier", 20,
                            "typeEdits", java.util.List.of(Map.of("species", 6, "primary", "FIRE", "secondary", "FAIRY"))));
            Json.Obj readable = post(client, origin, token, "/api/settings/export-readable", input);
            Json.Obj legacy = post(client, origin, token, "/api/settings/export-file", input);
            String encoded = Base64.getEncoder().encodeToString(readable.string("text", "").getBytes(StandardCharsets.UTF_8));
            Json.Obj loadedReadable = post(client, origin, token, "/api/settings/import", Map.of("file", encoded));
            Json.Obj loadedLegacy = post(client, origin, token, "/api/settings/import", Map.of("file", legacy.string("file", "")));
            assertEquals(loadedLegacy.object("values").raw(), loadedReadable.object("values").raw());
            assertEquals(loadedLegacy.object("yao").raw(), loadedReadable.object("yao").raw());
            assertEquals(5L, loadedReadable.object("yao").raw().get("healingMovePp"));
            assertTrue(loadedReadable.object("yao").bool("tradeAnyPokemon", false));
        } finally {
            server.stop();
        }
    }

    private Json.Obj post(HttpClient client, String origin, String token, String path, Map<String, Object> body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(origin + path)).header("X-YAO-Token", token)
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(Json.write(body))).build();
        var response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        var result = new Json.Obj(Json.parseObject(response.body()));
        assertTrue(result.bool("ok", false), response.body());
        return result;
    }
}
