package com.zim.identity.infrastructure.persistence.adapteur;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** The same folding as {@code catalog.search_key}. */
class SearchKeyTest {

  @Test
  void shouldIgnoreCaseAndAccents() {
    assertThat(SearchKey.of("D\u00cfOP")).isEqualTo("diop");
    assertThat(SearchKey.of("Cafe\u0301")).isEqualTo("cafe");
    assertThat(SearchKey.of("\u0301")).isEmpty();
  }

  @Test
  void shouldFoldLettersAndUnbreakableSpaces() {
    assertThat(SearchKey.of("Stra\u00dfe")).isEqualTo("strasse");
    assertThat(SearchKey.of("\u00c6gir \u0152uf")).isEqualTo("aegir oeuf");
    assertThat(SearchKey.of("\u00d8l \u0111o \u0141\u00f3d\u017a")).isEqualTo("ol do lodz");
    assertThat(SearchKey.of("a\u00a0b\u202fc\u2007d")).isEqualTo("a b c d");
  }
}
