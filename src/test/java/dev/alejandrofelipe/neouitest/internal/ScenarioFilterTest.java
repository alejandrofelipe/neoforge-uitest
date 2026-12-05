package dev.alejandrofelipe.neouitest.internal;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScenarioFilterTest {
  @Test
  void blankRunsEverything() {
    ScenarioFilter filter = ScenarioFilter.parse(null, "  ");
    assertTrue(filter.isEmpty());
    assertTrue(filter.test("mymod:anything", Set.of()));
    assertTrue(ScenarioFilter.ALL.test("mymod:anything", Set.of("x")));
  }

  @Test
  void onlyMatchesSubstringsOfTheFullId() {
    ScenarioFilter filter = ScenarioFilter.parse(" station_ , mymod:book", null);
    assertEquals(List.of("station_", "mymod:book"), filter.only());
    assertTrue(filter.test("mymod:station_reflow", Set.of()));
    assertTrue(filter.test("mymod:book_interior", Set.of()));
    assertFalse(filter.test("other:book", Set.of()));
    assertTrue(filter.test("other:station_x", Set.of()), "namespace is part of the matched id");
  }

  @Test
  void tagsIncludeAnyAndExcludeWithBang() {
    ScenarioFilter filter = ScenarioFilter.parse("", "gui,tooltip,!slow");
    assertEquals(Set.of("gui", "tooltip"), filter.include());
    assertEquals(Set.of("slow"), filter.exclude());
    assertTrue(filter.test("a:b", Set.of("gui")));
    assertTrue(filter.test("a:b", Set.of("tooltip", "other")));
    assertFalse(filter.test("a:b", Set.of("gui", "slow")), "exclusion wins");
    assertFalse(filter.test("a:b", Set.of()), "an include list needs one of its tags");
  }

  @Test
  void onlyExclusionsKeepUntaggedScenarios() {
    ScenarioFilter filter = ScenarioFilter.parse(null, "!neouitest-self");
    assertTrue(filter.test("mymod:x", Set.of()));
    assertFalse(filter.test("neouitest:input_isolation", Set.of("neouitest-self")));
  }

  @Test
  void idAndTagsMustBothPass() {
    ScenarioFilter filter = ScenarioFilter.parse("furnace", "gui");
    assertTrue(filter.test("mymod:furnace", Set.of("gui")));
    assertFalse(filter.test("mymod:furnace", Set.of("i18n")));
    assertFalse(filter.test("mymod:chest", Set.of("gui")));
  }

  @Test
  void loneBangIsIgnored() {
    ScenarioFilter filter = ScenarioFilter.parse(null, "!");
    assertTrue(filter.exclude().isEmpty());
    assertTrue(filter.include().isEmpty());
  }
}
