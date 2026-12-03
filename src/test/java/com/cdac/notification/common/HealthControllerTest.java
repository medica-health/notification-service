package com.cdac.notification.common;

import com.cdac.notification.security.JwtConfig;
import com.cdac.notification.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(value = HealthController.class, properties = {
        "app.jwt.secret=test-secret-that-is-at-least-32-characters",
        "app.jwt.issuer=cdac-auth",
        "app.jwt.audience=cdac-api"})
@Import({SecurityConfig.class, JwtConfig.class})
class HealthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DependencyStatusService dependencies;

    @Test
    void rootSaysRunning() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Running"));
    }

    @Test
    void healthReportsDependencies() throws Exception {
        when(dependencies.status()).thenReturn(Map.of("postgres", "up"));

        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.service").value("notification-service"))
                .andExpect(jsonPath("$.data.dependencies.postgres").value("up"));
    }

    @Test
    void protectedRouteWithoutTokenIs401Envelope() throws Exception {
        mockMvc.perform(get("/api/does-not-exist"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Authentication required"));
    }
}
