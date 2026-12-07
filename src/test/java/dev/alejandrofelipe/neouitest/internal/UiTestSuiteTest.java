package dev.alejandrofelipe.neouitest.internal;

import dev.alejandrofelipe.neouitest.UiTestScenario;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pure helpers of the suite (the suite itself runs in a client: see example/ and runClientUiTest). */
class UiTestSuiteTest {
  @Test
  void suiteTimeoutNamesTheModifierHold() {
    assertEquals("suite timeout after 900 s", UiTestSuite.suiteTimeoutMessage(900, 0));
    String held = UiTestSuite.suiteTimeoutMessage(60, 4321);
    assertTrue(held.startsWith("suite timeout after 60 s"), held);
    assertTrue(held.contains("Shift, Ctrl or Alt") && held.contains("4321 tick(s)"), held);
  }

  private static UiTestScenario.Builder builder(String path) {
    return UiTestScenario.builder(ResourceLocation.fromNamespaceAndPath("test", path));
  }

  private static UiTestScenario scenario(String path, String language) {
    UiTestScenario.Builder builder = builder(path);
    if (language != null) {
      builder.language(language);
    }
    return builder.waitTicks(1).build();
  }

  @Test
  void startLanguageIsTheFirstStepOnly() {
    assertEquals(Optional.empty(), scenario("plain", null).startLanguage());
    assertEquals(Optional.of("pt_br"), scenario("pt", "pt_br").startLanguage());
    // tags and timeout are not steps
    assertEquals(Optional.of("pt_br"), builder("tagged").tags("i18n").timeoutTicks(100).language("pt_br").waitTicks(1).build().startLanguage());
    // a later switch leaves the start in the initial language
    assertEquals(Optional.empty(), builder("late").waitTicks(1).language("pt_br").build().startLanguage());
    assertEquals(Optional.of("pt_br"), builder("twice").language("pt_br").language("es_es").build().startLanguage());
  }

  @Test
  void groupingKeepsRegistrationOrderWithinEachLanguage() {
    // the pattern of registering each screen in English and then in Portuguese
    List<UiTestScenario> registered = List.of(
      scenario("a_en", null), scenario("a_pt", "pt_br"),
      scenario("b_en", "en_us"), scenario("b_pt", "pt_br"),
      scenario("c_es", "es_es"), scenario("c_en", null));
    List<String> order = UiTestSuite.groupByLanguage(registered, "en_us").stream().map(s -> s.id().getPath()).toList();
    assertEquals(List.of("a_en", "b_en", "c_en", "a_pt", "b_pt", "c_es"), order);
  }

  @Test
  void groupingPutsTheInitialLanguageFirstEvenWhenItAppearsLater() {
    List<UiTestScenario> registered = List.of(scenario("pt", "pt_br"), scenario("en", null));
    assertEquals(List.of("en", "pt"), UiTestSuite.groupByLanguage(registered, "en_us").stream().map(s -> s.id().getPath()).toList());
    assertEquals(List.of(), UiTestSuite.groupByLanguage(List.of(), "en_us"));
  }
}
