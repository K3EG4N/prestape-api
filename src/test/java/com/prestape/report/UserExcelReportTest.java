package com.prestape.report;

import static com.prestape.report.ExcelTestSupport.headers;
import static com.prestape.report.ExcelTestSupport.open;
import static com.prestape.report.ExcelTestSupport.value;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.prestape.dto.response.PersonSummaryResponse;
import com.prestape.dto.response.RoleResponse;
import com.prestape.dto.response.UserListResponse;
import com.prestape.entity.enums.UserStatus;
import com.prestape.report.configuration.ReportFileConfiguration;

@DisplayName("Reporte Excel de usuarios")
class UserExcelReportTest {

    private final UserExcelReport report = new UserExcelReport(ExcelTestSupport.writer());

    private static final PersonSummaryResponse PERSONA = new PersonSummaryResponse(
            "U24315349", "Juan Felipe Espinoza Huarcaya", "Juan", "Felipe", "Espinoza", "Huarcaya",
            "70000000", "987654321");

    private static UserListResponse usuario(UserStatus status, boolean perfilCompleto, PersonSummaryResponse persona,
                                            RoleResponse... roles) {
        return new UserListResponse(1L, "juan@utp.edu.pe", List.of(roles), status, perfilCompleto, persona,
                Instant.parse("2026-09-01T05:00:00Z"));
    }

    @Test
    @DisplayName("Genera la hoja Usuarios con sus encabezados y nombre de archivo")
    void hojaYEncabezados() throws IOException {
        ReportFileConfiguration file = report.generate(List.of());

        assertThat(file.filename()).startsWith("reporte_usuarios_").endsWith(".xlsx");
        try (Workbook workbook = open(file)) {
            assertThat(headers(workbook.getSheet("Usuarios"))).containsExactly(
                    "N°", "Código", "Nombre completo", "DNI", "Celular", "Correo", "Rol", "Estado", "Fecha de registro");
        }
    }

    @Test
    @DisplayName("Escribe los datos de la persona, roles en formato legible y la fecha de registro")
    void datosDelUsuario() throws IOException {
        UserListResponse user = usuario(UserStatus.ACTIVE, true, PERSONA,
                new RoleResponse(1L, "ADMIN", "ADMINISTRADOR"), new RoleResponse(2L, "TEACHER", "docente"));

        try (Workbook workbook = open(report.generate(List.of(user)))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertThat(value(sheet, 1, "Código")).isEqualTo("U24315349");
            assertThat(value(sheet, 1, "Nombre completo")).isEqualTo("Juan Felipe Espinoza Huarcaya");
            assertThat(value(sheet, 1, "DNI")).isEqualTo("70000000");
            assertThat(value(sheet, 1, "Celular")).isEqualTo("987654321");
            assertThat(value(sheet, 1, "Correo")).isEqualTo("juan@utp.edu.pe");
            assertThat(value(sheet, 1, "Rol")).isEqualTo("Administrador, Docente");
            assertThat(value(sheet, 1, "Estado")).isEqualTo("Activo");
            assertThat(value(sheet, 1, "Fecha de registro")).isEqualTo(LocalDateTime.of(2026, 9, 1, 0, 0));
        }
    }

    @Test
    @DisplayName("Omite el segundo nombre vacío al armar el nombre completo")
    void nombreSinSegundoNombre() throws IOException {
        PersonSummaryResponse persona = new PersonSummaryResponse(
                "U1", null, "Ana", " ", "Pérez", "Rojas", "1", "2");

        try (Workbook workbook = open(report.generate(List.of(usuario(UserStatus.ACTIVE, true, persona))))) {
            assertThat(value(workbook.getSheetAt(0), 1, "Nombre completo")).isEqualTo("Ana Pérez Rojas");
        }
    }

    @Test
    @DisplayName("Muestra 'Perfil incompleto' para usuarios activos sin perfil completo y 'Suspendido' para suspendidos")
    void estados() throws IOException {
        List<UserListResponse> users = List.of(
                usuario(UserStatus.ACTIVE, false, PERSONA),
                usuario(UserStatus.SUSPENDED, false, PERSONA));

        try (Workbook workbook = open(report.generate(users))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertThat(value(sheet, 1, "Estado")).isEqualTo("Perfil incompleto");
            assertThat(value(sheet, 2, "Estado")).isEqualTo("Suspendido");
        }
    }

    @Test
    @DisplayName("Deja vacías las columnas de persona cuando el usuario aún no registró sus datos")
    void usuarioSinPersona() throws IOException {
        try (Workbook workbook = open(report.generate(List.of(usuario(UserStatus.ACTIVE, false, null))))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertThat(value(sheet, 1, "Código")).isEqualTo("");
            assertThat(value(sheet, 1, "Nombre completo")).isEqualTo("");
            assertThat(value(sheet, 1, "DNI")).isEqualTo("");
            assertThat(value(sheet, 1, "Correo")).isEqualTo("juan@utp.edu.pe");
            assertThat(value(sheet, 1, "Rol")).isEqualTo("");
        }
    }
}
