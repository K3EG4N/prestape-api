package com.prestape.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.apache.tomcat.util.http.InvalidParameterException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.HttpMediaTypeNotSupportedException;

@DisplayName("Seguridad: errores del cliente no responden 500 (hallazgos ZAP)")
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    @DisplayName("Query string mal formada -> 400")
    void malformedQueryIsBadRequest() {
        var response = handler.handleInvalidParameter(new InvalidParameterException("Invalid chunk"));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("Content-Type no soportado -> 415 y sin detalles internos")
    void unsupportedMediaTypeIs415() {
        var response = handler.handleUnexpected(new HttpMediaTypeNotSupportedException("text/plain"));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        assertThat(response.getBody().message()).doesNotContain("text/plain");
    }

    @Test
    @DisplayName("Un error inesperado sigue siendo 500 con mensaje genérico")
    void unexpectedIsGeneric500() {
        var response = handler.handleUnexpected(new IllegalStateException("detalle interno"));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().message()).isEqualTo("Error interno del servidor");
    }
}
