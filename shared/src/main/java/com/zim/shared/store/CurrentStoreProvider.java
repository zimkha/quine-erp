package com.zim.shared.store;

import com.zim.shared.domain.StoreId;

/**
 * Tells the application which store the current request works on. The caller
 * only <em>asks</em> for a store (header {@link RequestedStore#HEADER}); the
 * provider returns it only once the platform has checked the caller may use it.
 *
 * <p>Implementations fail closed, with no default store even when there is only
 * one: {@code TenantNotResolvedException} when the caller is not identified,
 * {@link StoreNotSelectedException} when no usable value was sent,
 * {@link StoreNotFoundException} when the store is not accessible.
 *
 * <p>A store-scoped controller calls {@code CurrentTenantProvider} first, then
 * this provider, once per request.
 */
@FunctionalInterface
public interface CurrentStoreProvider {

  StoreId currentStore();
}
