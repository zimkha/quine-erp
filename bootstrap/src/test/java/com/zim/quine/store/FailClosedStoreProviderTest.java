package com.zim.quine.store;

import com.zim.shared.tenant.TenantNotResolvedException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FailClosedStoreProviderTest {

  @Test
  void shouldNeverGrantAStore() {
    assertThatThrownBy(() -> new FailClosedStoreProvider().currentStore())
        .isInstanceOf(TenantNotResolvedException.class);
  }
}
