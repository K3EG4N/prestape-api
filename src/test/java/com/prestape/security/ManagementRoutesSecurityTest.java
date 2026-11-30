package com.prestape.security;

import static com.prestape.support.TestFixtures.ADMIN;
import static com.prestape.support.TestFixtures.STUDENT;
import static com.prestape.support.TestFixtures.principal;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.prestape.controller.UserController;
import com.prestape.report.UserExcelReport;
import com.prestape.service.UserService;

@WebMvcTest(UserController.class)
@Import({SecurityConfig.class, JwtService.class})
@TestPropertySource(properties = {
        "jwt.secret=clave-de-pruebas-para-prestape-de-32-bytes-o-mas",
        "jwt.expiration-ms=60000"
})
@DisplayName("Seguridad: rutas de gestión (hallazgos del escaneo ZAP)")
class ManagementRoutesSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;
    @MockitoBean
    private UserExcelReport userExcelReport;
    @MockitoBean
    private CustomUserDetailsService userDetailsService;

    @Test
    @DisplayName("Un estudiante recibe 403 sin que se valide ni exponga el esquema del cuerpo")
    void studentIsRejectedBeforeValidation() throws Exception {
        mockMvc.perform(post("/api/users").with(user(principal(10L, STUDENT)))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errors").doesNotExist());

        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("Un Content-Type no soportado responde 415, no 500")
    void unsupportedMediaTypeIs415() throws Exception {
        mockMvc.perform(post("/api/users").with(user(principal(1L, ADMIN)))
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED).content("a=b"))
                .andExpect(status().isUnsupportedMediaType());
    }
}
