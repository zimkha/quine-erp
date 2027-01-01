package com.zim.identity.presentation.rest;

import com.zim.identity.application.handler.DeactivateUserHandler;
import com.zim.identity.application.handler.ReactivateUserHandler;
import com.zim.identity.application.handler.ChangeUserRoleHandler;
import com.zim.identity.application.command.DeactivateUserCommand;
import com.zim.identity.application.command.ReactivateUserCommand;
import com.zim.identity.application.command.ChangeUserRoleCommand;
import com.zim.identity.presentation.rest.request.ChangeRoleRequest;
import com.zim.identity.presentation.rest.response.UserStatusResponse;
import com.zim.identity.presentation.rest.response.UserRoleResponse;
import com.zim.identity.domain.valueobject.Role;
import org.springframework.web.bind.annotation.PutMapping;
import com.zim.identity.application.handler.ListUsersHandler;
import com.zim.identity.application.query.ListUsersQuery;
import com.zim.identity.presentation.rest.response.UserListResponse;
import org.springframework.web.bind.annotation.GetMapping;
import com.zim.identity.application.command.AttachUserToStoreCommand;
import com.zim.identity.application.command.CreateUserCommand;
import com.zim.identity.application.handler.AttachUserToStoreHandler;
import com.zim.identity.application.handler.CreateUserHandler;
import com.zim.identity.application.result.AttachUserToStoreResult;
import com.zim.identity.application.result.CreateUserResult;
import com.zim.identity.presentation.rest.request.AttachStoreRequest;
import com.zim.identity.presentation.rest.request.CreateUserRequest;
import com.zim.identity.presentation.rest.response.AttachStoreResponse;
import com.zim.identity.presentation.rest.response.CreateUserResponse;
import com.zim.shared.domain.StoreId;
import com.zim.shared.domain.TenantId;
import com.zim.shared.tenant.CurrentTenantProvider;
import com.zim.shared.web.InvalidQueryParameterException;
import com.zim.shared.web.QueryParameters;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.UUID;

/** Tenant-scoped user management. Who may call it is decided by the security chain. */
@RestController
@RequestMapping("/api/users")
public class UserController {

  private static final int DEFAULT_PAGE = 0;
  private static final int DEFAULT_SIZE = 20;
  private static final int MAX_PAGE = 1_000_000;
  private static final int MAX_SIZE = 100;

  private final CurrentTenantProvider tenantProvider;
  private final CreateUserHandler createUser;
  private final AttachUserToStoreHandler attachUserToStore;

  private final ListUsersHandler listUsers;
  private final DeactivateUserHandler deactivateUser;
  private final ReactivateUserHandler reactivateUser;
  private final ChangeUserRoleHandler changeRole;

  public UserController(
      CurrentTenantProvider tenantProvider,
      ListUsersHandler listUsers,
      DeactivateUserHandler deactivateUser,
      ReactivateUserHandler reactivateUser,
      ChangeUserRoleHandler changeRole,
      CreateUserHandler createUser,
      AttachUserToStoreHandler attachUserToStore
  ) {
    this.tenantProvider = tenantProvider;
    this.listUsers = listUsers;
    this.deactivateUser = deactivateUser;
    this.reactivateUser = reactivateUser;
    this.changeRole = changeRole;
    this.createUser = createUser;
    this.attachUserToStore = attachUserToStore;
  }

  /**
   * Every parameter is read as text: an empty one must not pass for an absent
   * one, and no value is converted leniently.
   */
  @GetMapping
  public UserListResponse list(
      @RequestParam(name = "q", required = false) String q,
      @RequestParam(name = "role", required = false) String role,
      @RequestParam(name = "active", required = false) String active,
      @RequestParam(name = "storeId", required = false) String storeId,
      @RequestParam(name = "page", required = false) String page,
      @RequestParam(name = "size", required = false) String size
  ) {
    return UserListResponse.from(listUsers.handle(new ListUsersQuery(
        tenantProvider.currentTenant(),
        QueryParameters.text(q),
        role(role),
        active(active),
        storeId(storeId),
        paging(page, size))));
  }

  @PostMapping
  public ResponseEntity<CreateUserResponse> create(
      @Valid @RequestBody CreateUserRequest request
  ) {
    TenantId tenantId = tenantProvider.currentTenant();
    CreateUserResult result = createUser.handle(new CreateUserCommand(
        tenantId,
        request.email(),
        request.password(),
        request.role(),
        request.storeIds()
    ));
    return ResponseEntity.status(HttpStatus.CREATED).body(
        new CreateUserResponse(
            result.userId(),
            result.email(),
            result.role(),
            result.storeIds(),
            result.createdAt()
        ));
  }

  @PostMapping("/{userId}/stores")
  public ResponseEntity<AttachStoreResponse> attachStore(
      @PathVariable("userId") UUID userId,
      @Valid @RequestBody AttachStoreRequest request
  ) {
    TenantId tenantId = tenantProvider.currentTenant();
    AttachUserToStoreResult result = attachUserToStore.handle(
        new AttachUserToStoreCommand(tenantId, userId, request.storeId()));
    return ResponseEntity.status(HttpStatus.CREATED).body(
        new AttachStoreResponse(
            result.userId(), result.storeId(), result.attachedAt()));
  }

  @PostMapping("/{userId}/deactivation")
  public UserStatusResponse deactivate(@PathVariable("userId") UUID userId) {
    deactivateUser.handle(new DeactivateUserCommand(
        tenantProvider.currentTenant(), userId));
    return new UserStatusResponse(userId, false);
  }

  @PostMapping("/{userId}/reactivation")
  public UserStatusResponse reactivate(@PathVariable("userId") UUID userId) {
    reactivateUser.handle(new ReactivateUserCommand(
        tenantProvider.currentTenant(), userId));
    return new UserStatusResponse(userId, true);
  }

  @PutMapping("/{userId}/role")
  public UserRoleResponse changeRole(
      @PathVariable("userId") UUID userId,
      @Valid @RequestBody ChangeRoleRequest request
  ) {
    Role role = changeRole.handle(new ChangeUserRoleCommand(
        tenantProvider.currentTenant(), userId, request.role()));
    return new UserRoleResponse(userId, role.name());
  }

  /** Null, the whole list, only when both parameters are absent (LIST-1). */
  private static ListUsersQuery.Paging paging(String page, String size) {
    if (page == null && size == null) {
      return null;
    }
    return new ListUsersQuery.Paging(
        number("page", page, DEFAULT_PAGE, 0, MAX_PAGE),
        number("size", size, DEFAULT_SIZE, 1, MAX_SIZE));
  }

  private static int number(
      String name, String value, int fallback, int min, int max
  ) {
    return value == null || value.isEmpty()
        ? fallback
        : QueryParameters.integer(name, value, min, max);
  }

  private static Role role(String value) {
    if (value == null) {
      return null;
    }
    return Arrays.stream(Role.values())
        .filter(role -> role.name().equals(value))
        .findFirst()
        .orElseThrow(() ->
            new InvalidQueryParameterException("role: unknown value"));
  }

  private static Boolean active(String value) {
    if (value == null) {
      return null;
    }
    return switch (value) {
      case "true" -> true;
      case "false" -> false;
      default -> throw new InvalidQueryParameterException(
          "active: unknown value");
    };
  }

  /** {@code UUID.fromString} alone accepts shortened forms. */
  private static StoreId storeId(String value) {
    if (value == null) {
      return null;
    }
    try {
      UUID id = UUID.fromString(value);
      if (id.toString().equalsIgnoreCase(value)) {
        return new StoreId(id);
      }
    } catch (IllegalArgumentException ignored) {
      // Same answer as a shortened form.
    }
    throw new InvalidQueryParameterException("storeId: must be a valid UUID");
  }
}
