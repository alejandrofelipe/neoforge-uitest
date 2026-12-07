package dev.alejandrofelipe.neouitest.internal;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiTestResultsTest {
  private static final Instant START = Instant.parse("2026-12-05T12:00:00Z");
  private static final Instant END = Instant.parse("2026-12-05T12:03:00Z");

  @Test
  void reportLayout() {
    UiTestResults results = new UiTestResults("1.21.1", START, "furnace", null);
    results.add(new UiTestResults.Entry("mymod:furnace", Set.of("vanilla", "gui"), true, "", 57, List.of("uitest-screenshots/mymod/furnace.png")));
    results.add(new UiTestResults.Entry("mymod:broken", Set.of(), false, "step 'x': boom", 12, List.of()));
    JsonObject json = results.toJson(END);

    assertEquals(UiTestResults.FORMAT, json.get("format").getAsInt());
    assertEquals("1.21.1", json.get("minecraft").getAsString());
    assertEquals("2026-12-05T12:00:00Z", json.get("startedAt").getAsString());
    assertEquals("2026-12-05T12:03:00Z", json.get("finishedAt").getAsString());
    assertEquals("furnace", json.getAsJsonObject("filter").get("only").getAsString());
    assertEquals("", json.getAsJsonObject("filter").get("tags").getAsString());
    assertEquals(2, json.get("total").getAsInt());
    assertEquals(1, json.get("passed").getAsInt());
    assertEquals(1, json.get("failed").getAsInt());
    assertEquals(0, json.get("languageReloads").getAsInt());
    results.setLanguageReloads(3);
    assertEquals(3, results.toJson(END).get("languageReloads").getAsInt());

    JsonObject ok = json.getAsJsonArray("scenarios").get(0).getAsJsonObject();
    assertEquals("mymod:furnace", ok.get("id").getAsString());
    assertEquals("ok", ok.get("status").getAsString());
    assertFalse(ok.has("message"));
    assertEquals("gui", ok.getAsJsonArray("tags").get(0).getAsString(), "tags sorted");
    assertEquals(57, ok.get("ticks").getAsInt());
    assertEquals("uitest-screenshots/mymod/furnace.png", ok.getAsJsonArray("screenshots").get(0).getAsString());

    JsonObject fail = json.getAsJsonArray("scenarios").get(1).getAsJsonObject();
    assertEquals("fail", fail.get("status").getAsString());
    assertEquals("step 'x': boom", fail.get("message").getAsString());
  }

  @Test
  void allPassedNeedsAtLeastOneEntry() {
    UiTestResults results = new UiTestResults("1.21.1", START, "", "");
    assertFalse(results.allPassed());
    results.add(new UiTestResults.Entry("a:b", Set.of(), true, "", 1, List.of()));
    assertTrue(results.allPassed());
    results.addSuiteFailure("suite timeout after 900 s");
    assertFalse(results.allPassed());
    assertEquals(UiTestResults.SUITE_ID, results.entries().get(1).id());
  }

  @Test
  void writesUtf8Json(@TempDir Path dir) throws IOException {
    UiTestResults results = new UiTestResults("1.21.1", START, "", "");
    results.add(new UiTestResults.Entry("a:b", Set.of(), false, "texto 'Configurações' <não> cabe", 1, List.of()));
    Path file = dir.resolve(UiTestResults.FILE);
    results.write(file, END);
    JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    assertEquals("texto 'Configurações' <não> cabe", json.getAsJsonArray("scenarios").get(0).getAsJsonObject().get("message").getAsString());
    assertTrue(Files.readString(file).contains("<não>"), "no HTML escaping");
  }
}
