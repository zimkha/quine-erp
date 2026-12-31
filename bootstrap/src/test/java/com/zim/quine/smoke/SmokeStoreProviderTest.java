package com.zim.quine.smoke;

import com.zim.identity.application.port.StoreDirectory;
import com.zim.identity.application.port.StoreSnapshot;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;
import com.zim.shared.store.StoreNotFoundException;
import com.zim.shared.store.StoreNotSelectedException;
import com.zim.shared.tenant.TenantNotResolvedException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SmokeStoreProviderTest {

  private final TenantId tenant = TenantId.generate();
  private final StoreId store = StoreId.generate();
  private final StoreDirectory directory = mock(StoreDirectory.class);
  private final SmokeStoreProvider provider =
      new SmokeStoreProvider(() -> tenant, directory);

  @AfterEach
  void clearRequest() {
    RequestContextHolder.resetRequestAttributes();
  }

  @Test
  void shouldReturnAnActiveStoreOfTheTenant() {
    requestStore(store.toString());
    when(directory.find(tenant, store)).thenReturn(snapshot(true));

    assertThat(provider.currentStore()).isEqualTo(store);
  }

  @Test
  void shouldRefuseAnInactiveOrUnknownStoreTheSameWay() {
    requestStore(store.toString());
    when(directory.find(tenant, store)).thenReturn(snapshot(false));
    assertThatThrownBy(provider::currentStore)
        .isInstanceOf(StoreNotFoundException.class);

    // The directory reports another tenant's store as absent.
    when(directory.find(any(), any())).thenReturn(Optional.empty());
    assertThatThrownBy(provider::currentStore)
        .isInstanceOf(StoreNotFoundException.class);
  }

  @Test
  void shouldNotDefaultToAStoreWhenTheHeaderIsMissing() {
    requestStore(null);

    assertThatThrownBy(provider::currentStore)
        .isInstanceOf(StoreNotSelectedException.class);
    verifyNoInteractions(directory);
  }

  @Test
  void shouldFailClosedOutsideARequest() {
    assertThatThrownBy(provider::currentStore)
        .isInstanceOf(TenantNotResolvedException.class);
    verifyNoInteractions(directory);
  }

  private Optional<StoreSnapshot> snapshot(boolean active) {
    return Optional.of(new StoreSnapshot(store, "CODE", "Name", active));
  }

  private static void requestStore(String value) {
    MockHttpServletRequest request = new MockHttpServletRequest();
    if (value != null) {
      request.addHeader("X-Store-Id", value);
    }
    RequestContextHolder.setRequestAttributes(
        new ServletRequestAttributes(request));
  }
}
