package com.zim.organization.presentation.rest;

import com.zim.organization.application.handler.PlatformSuspendOrganizationHandler;
import com.zim.organization.application.handler.PlatformReinstateOrganizationHandler;
import com.zim.organization.application.handler.PlatformRejectOrganizationHandler;
import com.zim.organization.application.result.PlatformActionResult;
import com.zim.organization.domain.valueobject.Reason;
import com.zim.organization.presentation.rest.request.ReasonRequest;
import com.zim.organization.presentation.rest.response.PlatformOrganizationListResponse;
import com.zim.organization.presentation.rest.response.SuspensionResponse;
import com.zim.organization.presentation.rest.response.ReinstatementResponse;
import com.zim.organization.presentation.rest.response.RejectionResponse;
import com.zim.shared.tenant.CurrentPlatformAdminProvider;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.RequestBody;
import com.zim.organization.application.handler.ListPlatformOrganizationsHandler;
import com.zim.organization.application.handler.PlatformActivateOrganizationHandler;
import com.zim.organization.application.result.ActivateOrganizationResult;
import com.zim.organization.domain.model.OrganizationStatus;
import com.zim.organization.presentation.rest.exception.InvalidQueryParameterException;
import com.zim.organization.presentation.rest.response.ActivateOrganizationResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;

/**
 * Platform administrators only (security chain of {@code /api/platform/**}).
 * No tenant here: it sees every one.
 */
@RestController
@RequestMapping("/api/platform/organizations")
public class PlatformOrganizationController {

  private static final int MAX_SIZE = 100;
  private static final int MAX_PAGE = 1_000_000;

  private final ListPlatformOrganizationsHandler list;
  private final PlatformActivateOrganizationHandler activate;

  private final PlatformSuspendOrganizationHandler suspend;
  private final PlatformReinstateOrganizationHandler reinstate;
  private final PlatformRejectOrganizationHandler reject;
  private final CurrentPlatformAdminProvider currentAdmin;

  public PlatformOrganizationController(
      ListPlatformOrganizationsHandler listHandler,
      PlatformActivateOrganizationHandler activate,
      PlatformSuspendOrganizationHandler suspend,
      PlatformReinstateOrganizationHandler reinstate,
      PlatformRejectOrganizationHandler reject,
      CurrentPlatformAdminProvider currentAdmin
  ) {
    this.suspend = Objects.requireNonNull(suspend);
    this.reinstate = Objects.requireNonNull(reinstate);
    this.reject = Objects.requireNonNull(reject);
    this.currentAdmin = Objects.requireNonNull(currentAdmin);
    this.list = Objects.requireNonNull(listHandler);
    this.activate = Objects.requireNonNull(activate);
  }

  @GetMapping
  public PlatformOrganizationListResponse list(
      @RequestParam(name = "status", required = false) String status,
      @RequestParam(name = "page", defaultValue = "0") String page,
      @RequestParam(name = "size", defaultValue = "20") String size
  ) {
    if (status != null && Arrays.stream(OrganizationStatus.values())
        .noneMatch(value -> value.name().equals(status))) {
      throw new InvalidQueryParameterException("status: unknown value");
    }
    return PlatformOrganizationListResponse.from(list.handle(
        status,
        integer("page", page, 0, MAX_PAGE),
        integer("size", size, 1, MAX_SIZE)
    ));
  }

  @PostMapping("/{id}/activation")
  public ActivateOrganizationResponse activate(@PathVariable("id") UUID id) {
    ActivateOrganizationResult result = activate.handle(id, currentAdmin.currentAdminId());
    return new ActivateOrganizationResponse(
        result.organizationId(),
        result.status(),
        result.activatedAt()
    );
  }

  @PostMapping("/{id}/suspension")
  public SuspensionResponse suspend(
      @PathVariable("id") UUID id,
      @Valid @RequestBody ReasonRequest request
  ) {
    PlatformActionResult result = suspend.handle(
        id, currentAdmin.currentAdminId(), reason(request));
    return new SuspensionResponse(
        result.organizationId(), result.status(), result.occurredAt());
  }

  @PostMapping("/{id}/reinstatement")
  public ReinstatementResponse reinstate(@PathVariable("id") UUID id) {
    PlatformActionResult result =
        reinstate.handle(id, currentAdmin.currentAdminId());
    return new ReinstatementResponse(
        result.organizationId(), result.status(), result.occurredAt());
  }

  @PostMapping("/{id}/rejection")
  public RejectionResponse reject(
      @PathVariable("id") UUID id,
      @Valid @RequestBody ReasonRequest request
  ) {
    PlatformActionResult result = reject.handle(
        id, currentAdmin.currentAdminId(), reason(request));
    return new RejectionResponse(
        result.organizationId(), result.status(), result.occurredAt());
  }

  /** Stricter than {@code @NotBlank}: see {@link Reason}. */
  private static Reason reason(ReasonRequest request) {
    try {
      return new Reason(request.reason());
    } catch (IllegalArgumentException exception) {
      throw new InvalidQueryParameterException(
          "reason: must be readable text");
    }
  }

  private static int integer(String name, String value, int min, int max) {
    try {
      int number = Integer.parseInt(value);
      if (number >= min && number <= max) {
        return number;
      }
    } catch (NumberFormatException ignored) {
      // Same answer as out of range.
    }
    throw new InvalidQueryParameterException(
        name + ": must be between " + min + " and " + max);
  }
}
