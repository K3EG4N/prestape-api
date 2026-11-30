package com.prestape.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.prestape.controller.LoanController;
import com.prestape.report.LoanExcelReport;
import com.prestape.service.LoanService;

@WebMvcTest(LoanController.class)
@Import({SecurityConfig.class, JwtService.class})
@TestPropertySource(properties = {
        "jwt.secret=clave-de-pruebas-para-prestape-de-32-bytes-o-mas",
        "jwt.expiration-ms=60000"
})
@DisplayName("Seguridad: cabeceras HTTP")
class SecurityHeadersTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LoanService loanService;
    @MockitoBean
    private LoanExcelReport loanExcelReport;
    @MockitoBean
    private CustomUserDetailsService userDetailsService;

    @Test
    @DisplayName("Incluye cabeceras de seguridad incluso en respuestas 401")
    void sendsSecurityHeaders() throws Exception {
        mockMvc.perform(get("/api/loans").secure(true))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().exists("Content-Security-Policy"))
                .andExpect(header().exists("Permissions-Policy"))
                .andExpect(header().exists("Strict-Transport-Security"));
    }
}
