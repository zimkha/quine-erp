package com.zim.identity.presentation.rest;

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

  public UserController(
      CurrentTenantProvider tenantProvider,
      ListUsersHandler listUsers,
      CreateUserHandler createUser,
      AttachUserToStoreHandler attachUserToStore
  ) {
    this.tenantProvider = tenantProvider;
    this.listUsers = listUsers;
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
}
