# Store isolation

Second level of isolation, on top of the tenant. Source: `docs/tickets/store-isolation.md` (T11).

Every ticket classifies each new aggregate as **store** or **tenant**, and each new endpoint as **public**,
**user-scoped**, **tenant-scoped** or **store-scoped**. A store aggregate is the activity of one point of sale
(stock, sales, cash...).

## Rule for a store aggregate

1. **Model:** it carries a `StoreId` and a `TenantId`, both mandatory and immutable.
2. **Database:** `store_id` and `tenant_id` are `NOT NULL`. There is **no foreign key to `organization.stores`**
   (modules do not share a schema, T11-A2): the store only comes from a verified provider or from a store
   directory port. Accepted residual risk until row-level security (T10).
3. **Origin of the store:** the controller calls `currentTenant()` then `currentStore()` once per request and
   passes both in the command. Never from the path, query or body; only the provider reads `X-Store-Id`. No
   request DTO names the current store and responses do not echo it. A store named as **another resource** (the
   destination of a transfer) is checked through a directory port.
4. **Repositories:** every read and write takes `(TenantId, StoreId)`. No `findById(id)` alone, no unfiltered list.
5. **Indistinguishability:** data of another store is absent data: same 404, same `code`, same `message`. Never 409
   or 403. Ownership is checked before any business rule.
6. **Domain events** carry `storeId` and `tenantId`.

## Endpoint behaviour

Order: validation (400), tenant (401 `TENANT_NOT_RESOLVED`), store (400 `STORE_NOT_SELECTED`, then 404
`STORE_NOT_FOUND`), then the handler (404, 422, 409). The model to copy is `StoreScopedEndpointTest` in `web-shared`.

`STORE_NOT_FOUND` (the store the caller works on, or targets, is not accessible) is distinct from
`STORE_DOES_NOT_BELONG_TO_ORGANIZATION`, which `organization` answers on its own store routes.

## Mandatory cross-store test

One Testcontainers `*IT` per store aggregate, with two stores of the **same** tenant, next to the cross-tenant test:

```java
@Test
void shouldHideStoreAFromStoreB() {
  Id id = create(tenant, storeA);

  // read, update and state change from store B: same error as an unknown id
  assertThat(repository.findById(tenant, storeB, id)).isEmpty();
  assertThatThrownBy(() -> update.handle(new UpdateCommand(tenant, storeB, id.value())))
      .isInstanceOf(NotFoundException.class);
  assertThat(repository.findAll(tenant, storeB)).isEmpty();

  // store A's data is untouched
  assertThat(repository.findById(tenant, storeA, id)).contains(original);
}
```
