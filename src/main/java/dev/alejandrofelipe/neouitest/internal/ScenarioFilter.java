// SPDX-License-Identifier: MIT
package dev.alejandrofelipe.neouitest.internal;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * The id and tag filters ({@code -Dneouitest.only}, {@code -Dneouitest.tags}). A scenario runs when it passes both:
 * <ul>
 *   <li>id: no tokens, or its full id ({@code namespace:path}) contains one of the comma-separated substrings;</li>
 *   <li>tags: it has none of the {@code !tag} tokens, and has one of the plain tag tokens when there are any.</li>
 * </ul>
 *
 * @param only    id substrings
 * @param include tags of which a scenario needs one (none: no tag needed)
 * @param exclude tags a scenario must not have
 */
public record ScenarioFilter(List<String> only, Set<String> include, Set<String> exclude) {
  /** Runs everything. */
  public static final ScenarioFilter ALL = new ScenarioFilter(List.of(), Set.of(), Set.of());

  /**
   * @param only id filter value, may be null or blank
   * @param tags tag filter value, may be null or blank
   * @return the parsed filter
   */
  public static ScenarioFilter parse(String only, String tags) {
    List<String> onlyTokens = tokens(only);
    List<String> tagTokens = tokens(tags);
    Set<String> include = Set.copyOf(tagTokens.stream().filter(t -> !t.startsWith("!")).toList());
    Set<String> exclude = Set.copyOf(tagTokens.stream().filter(t -> t.startsWith("!") && t.length() > 1).map(t -> t.substring(1)).toList());
    return new ScenarioFilter(onlyTokens, include, exclude);
  }

  private static List<String> tokens(String value) {
    if (value == null || value.isBlank()) {
      return List.of();
    }
    return Arrays.stream(value.split(",")).map(String::trim).filter(s -> !s.isEmpty()).distinct().toList();
  }

  /** @return whether the filter keeps every scenario */
  public boolean isEmpty() {
    return only.isEmpty() && include.isEmpty() && exclude.isEmpty();
  }

  /**
   * @param id   full scenario id
   * @param tags its tags
   * @return whether it runs
   */
  public boolean test(String id, Set<String> tags) {
    if (!only.isEmpty() && only.stream().noneMatch(id::contains)) {
      return false;
    }
    if (tags.stream().anyMatch(exclude::contains)) {
      return false;
    }
    return include.isEmpty() || tags.stream().anyMatch(include::contains);
  }
}
