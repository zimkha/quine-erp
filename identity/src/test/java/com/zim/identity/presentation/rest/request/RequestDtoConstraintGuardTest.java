package com.zim.identity.presentation.rest.request;

import org.junit.jupiter.api.Test;

import static com.zim.shared.web.testing.RequestDtoConstraintGuard.assertOnlyPinnedConstraints;

class RequestDtoConstraintGuardTest {

  @Test
  void shouldOnlyUseConstraintsWithPinnedTexts() {
    assertOnlyPinnedConstraints(
        "com.zim.identity.presentation.rest.request",
        RequestDtoConstraintGuardTest.class
    );
  }
}
