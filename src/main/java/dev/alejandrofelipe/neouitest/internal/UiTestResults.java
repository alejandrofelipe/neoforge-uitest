// SPDX-License-Identifier: MIT
package dev.alejandrofelipe.neouitest.internal;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * The {@code uitest-results.json} report. Layout (format 1):
 * <pre>{@code
 * {
 *   "format": 1,
 *   "minecraft": "1.21.1",
 *   "startedAt": "2026-12-05T12:00:00Z", "finishedAt": "...",
 *   "filter": { "only": "", "tags": "" },
 *   "total": 3, "passed": 2, "failed": 1,
 *   "languageReloads": 2,
 *   "scenarios": [
 *     { "id": "mymod:furnace", "tags": ["gui"], "status": "ok", "ticks": 57, "screenshots": ["uitest-screenshots/mymod/furnace.png"] },
 *     { "id": "mymod:broken", "tags": [], "status": "fail", "message": "step 'wait for FurnaceScreen': timeout ...", "ticks": 200, "screenshots": [] }
 *   ]
 * }
 * }</pre>
 * Problems of the suite itself (startup, suite timeout) appear as scenarios with the id {@code neouitest:suite}.
 * {@code languageReloads} counts the resource reloads the language switches took (since 0.2.0).
 */
public final class UiTestResults {
  /** File name, under the game directory. */
  public static final String FILE = "uitest-results.json";
  /** Report format version. */
  public static final int FORMAT = 1;
  /** Id of the entry reporting suite problems. */
  public static final String SUITE_ID = "neouitest:suite";

  /**
   * One scenario's outcome.
   *
   * @param id          full id
   * @param tags        tags
   * @param ok          whether it passed
   * @param message     failure message, empty when it passed
   * @param ticks       client ticks its steps took
   * @param screenshots PNGs written, relative to the game directory
   */
  public record Entry(String id, Set<String> tags, boolean ok, String message, int ticks, List<String> screenshots) {}

  private final String minecraft;
  private final Instant startedAt;
  private final String only;
  private final String tags;
  private final List<Entry> entries = new ArrayList<>();
  private int languageReloads = 0;

  /**
   * @param minecraft Minecraft version
   * @param startedAt when the suite started
   * @param only      id filter value as given
   * @param tags      tag filter value as given
   */
  public UiTestResults(String minecraft, Instant startedAt, String only, String tags) {
    this.minecraft = minecraft;
    this.startedAt = startedAt;
    this.only = only == null ? "" : only;
    this.tags = tags == null ? "" : tags;
  }

  /** @param entry a scenario's outcome */
  public void add(Entry entry) {
    entries.add(entry);
  }

  /** @param message a suite problem, recorded as a failed {@link #SUITE_ID} entry */
  public void addSuiteFailure(String message) {
    entries.add(new Entry(SUITE_ID, Set.of(), false, message, 0, List.of()));
  }

  /** @param reloads resource reloads the language switches took in all */
  public void setLanguageReloads(int reloads) {
    this.languageReloads = reloads;
  }

  /** @return the entries so far */
  public List<Entry> entries() {
    return List.copyOf(entries);
  }

  /** @return whether there is at least one entry and all passed */
  public boolean allPassed() {
    return !entries.isEmpty() && entries.stream().allMatch(Entry::ok);
  }

  /**
   * @param finishedAt when the suite finished
   * @return the report
   */
  public JsonObject toJson(Instant finishedAt) {
    JsonObject root = new JsonObject();
    root.addProperty("format", FORMAT);
    root.addProperty("minecraft", minecraft);
    root.addProperty("startedAt", startedAt.toString());
    root.addProperty("finishedAt", finishedAt.toString());
    JsonObject filter = new JsonObject();
    filter.addProperty("only", only);
    filter.addProperty("tags", tags);
    root.add("filter", filter);
    long passed = entries.stream().filter(Entry::ok).count();
    root.addProperty("total", entries.size());
    root.addProperty("passed", passed);
    root.addProperty("failed", entries.size() - passed);
    root.addProperty("languageReloads", languageReloads);
    JsonArray scenarios = new JsonArray();
    for (Entry entry : entries) {
      JsonObject e = new JsonObject();
      e.addProperty("id", entry.id());
      JsonArray tagArray = new JsonArray();
      new TreeSet<>(entry.tags()).forEach(tagArray::add);
      e.add("tags", tagArray);
      e.addProperty("status", entry.ok() ? "ok" : "fail");
      if (!entry.ok()) {
        e.addProperty("message", entry.message());
      }
      e.addProperty("ticks", entry.ticks());
      JsonArray shots = new JsonArray();
      entry.screenshots().forEach(shots::add);
      e.add("screenshots", shots);
      scenarios.add(e);
    }
    root.add("scenarios", scenarios);
    return root;
  }

  /**
   * @param file       where to write
   * @param finishedAt when the suite finished
   * @throws IOException on failure
   */
  public void write(Path file, Instant finishedAt) throws IOException {
    Gson gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    Files.writeString(file, gson.toJson(toJson(finishedAt)) + "\n", StandardCharsets.UTF_8);
  }
}
