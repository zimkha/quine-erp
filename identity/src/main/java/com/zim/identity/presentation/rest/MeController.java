package com.zim.identity.presentation.rest;

import com.zim.identity.application.handler.ListMyStoresHandler;
import com.zim.identity.infrastructure.security.AuthenticatedUser;
import com.zim.shared.tenant.CurrentTenantProvider;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** User-scoped: the caller only ever sees themselves. X-Store-Id is ignored. */
@RestController
@RequestMapping("/api/me")
public class MeController {

  private final CurrentTenantProvider tenantProvider;
  private final ListMyStoresHandler listMyStores;

  public MeController(
      CurrentTenantProvider tenantProvider,
      ListMyStoresHandler listMyStores
  ) {
    this.tenantProvider = tenantProvider;
    this.listMyStores = listMyStores;
  }

  @GetMapping
  public Me me(@AuthenticationPrincipal AuthenticatedUser user) {
    return new Me(user.userId().value(), user.role().name());
  }

  @GetMapping("/stores")
  public MyStores stores(@AuthenticationPrincipal AuthenticatedUser user) {
    return new MyStores(listMyStores
        .handle(tenantProvider.currentTenant(), user.userId())
        .stream()
        .map(store -> new MyStore(store.id().value(), store.code(), store.name()))
        .toList());
  }

  public record Me(UUID userId, String role) {
  }

  public record MyStores(List<MyStore> stores) {
  }

  public record MyStore(UUID storeId, String storeCode, String storeName) {
  }
}
