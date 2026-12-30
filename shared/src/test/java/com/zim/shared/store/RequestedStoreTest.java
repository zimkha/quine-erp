package com.zim.shared.store;

import com.zim.shared.domain.StoreId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RequestedStoreTest {

  @Test
  void shouldReadACanonicalUuidWhateverItsCase() {
    StoreId store = StoreId.generate();

    assertThat(RequestedStore.parse(store.toString())).isEqualTo(store);
    assertThat(RequestedStore.parse(
        " " + store.toString().toUpperCase(Locale.ROOT) + " "
    )).isEqualTo(store);
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {" ", "not-a-uuid", "1-1-1-1-1"})
  void shouldRefuseAnythingElseWithoutEchoingIt(String value) {
    assertThatThrownBy(() -> RequestedStore.parse(value))
        .isInstanceOf(StoreNotSelectedException.class)
        .hasMessage("A store must be selected with the X-Store-Id header");
  }
}
