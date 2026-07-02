package com.apimonitor.demo.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Note: monitor.enabled is left at its default (false) for these tests --
 * deliberately. This controller's behavior must not depend on whether
 * monitoring happens to be on, which is exactly the property
 * "zero code changes" is supposed to guarantee. If these tests needed
 * monitor.enabled=true to pass, that would itself be a sign the
 * interceptor had somehow become load-bearing for business logic, which
 * defeats the entire premise of an instrumentation-only interceptor.
 */
@WebMvcTest(UserController.class)
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void getUsers_returnsSeededUsers() throws Exception {
        mockMvc.perform(get("/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(3)));
    }

    @Test
    void createUser_withValidPayload_returns201() throws Exception {
        String payload = objectMapper.writeValueAsString(new com.apimonitor.demo.model.CreateUserRequest("New User", "new@example.com"));

        mockMvc.perform(post("/users").contentType("application/json").content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("New User"))
                .andExpect(jsonPath("$.email").value("new@example.com"));
    }

    @Test
    void createUser_withBlankName_returns400() throws Exception {
        String payload = objectMapper.writeValueAsString(new com.apimonitor.demo.model.CreateUserRequest("", "valid@example.com"));

        mockMvc.perform(post("/users").contentType("application/json").content(payload))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createUser_withInvalidEmail_returns400() throws Exception {
        String payload = objectMapper.writeValueAsString(new com.apimonitor.demo.model.CreateUserRequest("Valid Name", "not-an-email"));

        mockMvc.perform(post("/users").contentType("application/json").content(payload))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getSlowUsers_eventuallyReturns200() throws Exception {
        // Confirms the endpoint completes successfully despite its artificial
        // delay; the delay's magnitude itself is exercised manually during the
        // live demo, not asserted on here (asserting timing bounds in a unit
        // test invites exactly the kind of CI flakiness discussed elsewhere in
        // this project regarding async testing).
        mockMvc.perform(get("/users/slow-users"))
                .andExpect(status().isOk());
    }

    @Test
    void getWithError_returnsEither200Or500() throws Exception {
        // This endpoint is randomized by design (see UserController javadoc).
        // We can't assert a single status code without flaking ~50% of runs,
        // so instead we assert the contract: it's always one of the two
        // documented outcomes, never something else.
        var result = mockMvc.perform(get("/users/error")).andReturn();
        int status = result.getResponse().getStatus();
        org.junit.jupiter.api.Assertions.assertTrue(status == 200 || status == 500);
    }
}
