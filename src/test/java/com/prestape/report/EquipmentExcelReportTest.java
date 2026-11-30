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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.prestape.dto.response.EquipmentListResponse;
import com.prestape.dto.response.EquipmentListResponse.CategoryInfo;
import com.prestape.entity.enums.EquipmentAvailability;
import com.prestape.entity.enums.EquipmentCondition;
import com.prestape.report.configuration.ReportFileConfiguration;

@DisplayName("Reporte Excel de equipos")
class EquipmentExcelReportTest {

    private final EquipmentExcelReport report = new EquipmentExcelReport(ExcelTestSupport.writer());

    private static EquipmentListResponse equipo(EquipmentAvailability disponibilidad, EquipmentCondition condicion) {
        return new EquipmentListResponse(1L, "EQ-0001", "SN-123", "Multímetro digital", "Equipo de medición",
                disponibilidad, condicion, "Pantalla rayada", new CategoryInfo(3L, "Medición"),
                Instant.parse("2026-10-15T17:00:00Z"));
    }

    @Test
    @DisplayName("Genera la hoja Equipos con sus encabezados y nombre de archivo")
    void hojaYEncabezados() throws IOException {
        ReportFileConfiguration file = report.generate(List.of());

        assertThat(file.filename()).startsWith("reporte_equipos_").endsWith(".xlsx");
        try (Workbook workbook = open(file)) {
            assertThat(headers(workbook.getSheet("Equipos"))).containsExactly(
                    "N°", "Código", "Nombre", "Serie", "Categoría", "Disponibilidad", "Condición",
                    "Notas de condición", "Descripción", "Fecha de registro");
        }
    }

    @Test
    @DisplayName("Escribe los datos del equipo con la categoría y la fecha de registro")
    void datosDelEquipo() throws IOException {
        try (Workbook workbook = open(report.generate(List.of(
                equipo(EquipmentAvailability.AVAILABLE, EquipmentCondition.GOOD))))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertThat(value(sheet, 1, 0)).isEqualTo(1.0);
            assertThat(value(sheet, 1, "Código")).isEqualTo("EQ-0001");
            assertThat(value(sheet, 1, "Nombre")).isEqualTo("Multímetro digital");
            assertThat(value(sheet, 1, "Serie")).isEqualTo("SN-123");
            assertThat(value(sheet, 1, "Categoría")).isEqualTo("Medición");
            assertThat(value(sheet, 1, "Notas de condición")).isEqualTo("Pantalla rayada");
            assertThat(value(sheet, 1, "Descripción")).isEqualTo("Equipo de medición");
            assertThat(value(sheet, 1, "Fecha de registro")).isEqualTo(LocalDateTime.of(2026, 10, 15, 12, 0));
        }
    }

    @ParameterizedTest(name = "{0} / {1} → {2} / {3}")
    @CsvSource({
            "AVAILABLE, GOOD, Disponible, Bueno",
            "LOANED, WORN, Prestado, Desgastado",
            "IN_MAINTENANCE, DAMAGED, En mantenimiento, Dañado",
            "RETIRED, DAMAGED, De baja, Dañado"
    })
    @DisplayName("Traduce la disponibilidad y la condición a su etiqueta en español")
    void etiquetas(EquipmentAvailability disponibilidad, EquipmentCondition condicion,
                   String etiquetaDisponibilidad, String etiquetaCondicion) throws IOException {
        try (Workbook workbook = open(report.generate(List.of(equipo(disponibilidad, condicion))))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertThat(value(sheet, 1, "Disponibilidad")).isEqualTo(etiquetaDisponibilidad);
            assertThat(value(sheet, 1, "Condición")).isEqualTo(etiquetaCondicion);
        }
    }
}
