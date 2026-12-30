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
import com.zim.shared.domain.TenantId;
import com.zim.shared.tenant.CurrentTenantProvider;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Tenant-scoped user management. Who may call it is decided by the security chain. */
@RestController
@RequestMapping("/api/users")
public class UserController {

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

  @GetMapping
  public UserListResponse list() {
    return UserListResponse.from(
        listUsers.handle(tenantProvider.currentTenant()));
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
}
