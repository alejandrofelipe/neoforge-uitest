// SPDX-License-Identifier: MIT
package dev.alejandrofelipe.neouitest;

/**
 * The suite's switches, all JVM system properties (set them on the run configuration, not as environment variables).
 * <ul>
 *   <li>{@value #ENABLED}: {@code true} arms the suite; anything else leaves the library inert.</li>
 *   <li>{@value #ONLY}: comma-separated substrings; only scenarios whose full id ({@code namespace:path}) contains one run.</li>
 *   <li>{@value #TAGS}: comma-separated tags; only scenarios having one of them run, and a {@code !tag} token excludes.</li>
 *   <li>{@value #SUITE_TIMEOUT}: seconds before the whole suite gives up and reports (default
 *       {@value #DEFAULT_SUITE_TIMEOUT_SECONDS}).</li>
 *   <li>{@value #GROUP_BY_LANGUAGE}: {@code true} runs the scenarios grouped by the language they start in (the initial
 *       language first, then the others in order of first appearance), keeping the registration order within each group, so
 *       the suite reloads resources once per language instead of once per switch.</li>
 * </ul>
 * The Gradle script plugin maps {@code -PuitestOnly=...}, {@code -PuitestTags=...} and {@code -PuitestGroupByLanguage} to these
 * properties.
 */
public final class UiTest {
  /** System property that arms the suite. */
  public static final String ENABLED = "neouitest.enabled";
  /** System property: id substring filter. */
  public static final String ONLY = "neouitest.only";
  /** System property: tag filter. */
  public static final String TAGS = "neouitest.tags";
  /** System property: whole-suite timeout in seconds. */
  public static final String SUITE_TIMEOUT = "neouitest.suiteTimeoutSeconds";
  /** System property: run the scenarios grouped by the language they start in. */
  public static final String GROUP_BY_LANGUAGE = "neouitest.groupByLanguage";
  /** Default whole-suite timeout in seconds. */
  public static final int DEFAULT_SUITE_TIMEOUT_SECONDS = 900;
  /** Tag carried by the library's own self-check scenarios; exclude them with {@code -PuitestTags=!neouitest-self}. */
  public static final String SELF_CHECK_TAG = "neouitest-self";

  private UiTest() {}

  /**
   * @return whether the suite was requested with {@code -Dneouitest.enabled=true}
   */
  public static boolean isEnabled() {
    return Boolean.getBoolean(ENABLED);
  }
}
