package com.zim.organization.presentation.rest.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReasonRequest(
    @NotBlank @Size(max = 500) String reason
) {

  /** The reason must never reach a log, even a debug one. */
  @Override
  public String toString() {
    return "ReasonRequest[hidden]";
  }
}
