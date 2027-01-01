package com.zim.shared.web;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QueryParametersTest {

  @Test
  void shouldAcceptBothBounds() {
    assertThat(QueryParameters.integer("size", "1", 1, 100)).isEqualTo(1);
    assertThat(QueryParameters.integer("size", "100", 1, 100)).isEqualTo(100);
  }

  @Test
  void shouldStripTheTextAndTreatBlankAsNoFilter() {
    assertThat(QueryParameters.text(null)).isNull();
    assertThat(QueryParameters.text("  ")).isNull();
    assertThat(QueryParameters.text(" awa\t")).isEqualTo("awa");
    assertThat(QueryParameters.text("a".repeat(200))).hasSize(200);
  }

  @Test
  void shouldStripUnbreakableSpaces() {
    assertThat(QueryParameters.text("\u00a0diop\u202f\u2007")).isEqualTo("diop");
    assertThat(QueryParameters.text("\u00a0")).isNull();
    assertThat(QueryParameters.text("a\u00a0b")).isEqualTo("a\u00a0b");
  }

  @Test
  void shouldRefuseUnreadableOrTooLongText() {
    assertThatThrownBy(() -> QueryParameters.text("a\u0000b"))
        .isInstanceOf(InvalidQueryParameterException.class)
        .hasMessage("q: must be readable text");
    assertThatThrownBy(() -> QueryParameters.text("a".repeat(201)))
        .isInstanceOf(InvalidQueryParameterException.class)
        .hasMessage("q: must be at most 200 characters");
  }

  @Test
  void shouldNameTheParameterAndApplyItsLimit() {
    assertThat(QueryParameters.text("city", " Thies ", 100)).isEqualTo("Thies");
    assertThatThrownBy(() -> QueryParameters.text("city", "a".repeat(101), 100))
        .hasMessage("city: must be at most 100 characters");
    assertThatThrownBy(() -> QueryParameters.text("city", "a\u0007b", 100))
        .hasMessage("city: must be readable text");
  }

  @Test
  void shouldRefuseWithAFixedTextThatDoesNotEchoTheValue() {
    for (String value : new String[] {"0", "101", "abc-secret", "", "1.5"}) {
      assertThatThrownBy(() -> QueryParameters.integer("size", value, 1, 100))
          .isInstanceOf(InvalidQueryParameterException.class)
          .hasMessage("size: must be between 1 and 100");
    }
  }
}
