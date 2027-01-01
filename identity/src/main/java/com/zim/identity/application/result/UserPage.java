package com.zim.identity.application.result;

import java.util.List;

public record UserPage(
    List<TenantUserResult> items,
    int page,
    int size,
    long totalElements
) {
}
