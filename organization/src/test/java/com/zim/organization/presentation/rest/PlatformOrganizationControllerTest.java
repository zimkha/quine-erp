package com.zim.organization.presentation.rest;

import com.zim.organization.application.handler.GetPlatformOrganizationHandler;
import com.zim.organization.application.handler.PlatformDeactivateStoreHandler;
import com.zim.organization.application.handler.PlatformReactivateStoreHandler;
import com.zim.organization.application.handler.ListPlatformOrganizationsHandler;
import com.zim.organization.application.handler.PlatformActivateOrganizationHandler;
import com.zim.organization.application.handler.PlatformRejectOrganizationHandler;
import com.zim.organization.application.handler.PlatformReinstateOrganizationHandler;
import com.zim.organization.application.handler.PlatformSuspendOrganizationHandler;
import com.zim.organization.presentation.rest.exception.ApiExceptionHandler;
import com.zim.shared.web.GenericExceptionAdvice;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** What the platform routes refuse before reaching a use case. */
class PlatformOrganizationControllerTest {

  private final ListPlatformOrganizationsHandler list =
      mock(ListPlatformOrganizationsHandler.class);
  private final PlatformSuspendOrganizationHandler suspend =
      mock(PlatformSuspendOrganizationHandler.class);
  private final PlatformRejectOrganizationHandler reject =
      mock(PlatformRejectOrganizationHandler.class);
  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders
        .standaloneSetup(new PlatformOrganizationController(
            mock(GetPlatformOrganizationHandler.class),
            mock(PlatformDeactivateStoreHandler.class),
            mock(PlatformReactivateStoreHandler.class),
            list,
            mock(PlatformActivateOrganizationHandler.class),
            suspend,
            mock(PlatformReinstateOrganizationHandler.class),
            reject,
            UUID::randomUUID))
        .setControllerAdvice(
            new ApiExceptionHandler(), new GenericExceptionAdvice())
        .build();
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "status=UNKNOWN", "page=-1", "page=x", "size=0", "size=101"
  })
  void shouldRefuseABadListParameter(String parameter) throws Exception {
    String[] pair = parameter.split("=");

    mockMvc.perform(get("/api/platform/organizations").param(pair[0], pair[1]))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    verifyNoInteractions(list);
  }

  @Test
  void shouldRefuseAnUnreadableSearch() throws Exception {
    mockMvc.perform(get("/api/platform/organizations").param("q", "a" + (char) 0))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    verifyNoInteractions(list);
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "{}", "{\"reason\":\"  \"}", "{\"reason\":\"\\u3000\"}",
      "{\"reason\":\"a\\u0000b\"}"
  })
  void shouldRefuseABadReason(String body) throws Exception {
    for (String action : new String[] {"suspension", "rejection"}) {
      mockMvc.perform(post("/api/platform/organizations/{id}/" + action,
              UUID.randomUUID())
              .contentType(MediaType.APPLICATION_JSON)
              .content(body))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }
    verifyNoInteractions(suspend, reject);
  }

  @Test
  void shouldRefuseATooLongReasonAndAMalformedId() throws Exception {
    mockMvc.perform(post("/api/platform/organizations/{id}/suspension",
            UUID.randomUUID())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"reason\":\"" + "a".repeat(501) + "\"}"))
        .andExpect(status().isBadRequest());
    mockMvc.perform(post("/api/platform/organizations/nope/reinstatement"))
        .andExpect(status().isBadRequest());
    verifyNoInteractions(suspend);
  }
}
