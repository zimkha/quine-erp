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
  void shouldRefuseWithAFixedTextThatDoesNotEchoTheValue() {
    for (String value : new String[] {"0", "101", "abc-secret", "", "1.5"}) {
      assertThatThrownBy(() -> QueryParameters.integer("size", value, 1, 100))
          .isInstanceOf(InvalidQueryParameterException.class)
          .hasMessage("size: must be between 1 and 100");
    }
  }
}
