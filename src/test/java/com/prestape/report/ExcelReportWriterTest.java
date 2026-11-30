package com.prestape.report;

import static com.prestape.report.ExcelTestSupport.LIMA;
import static com.prestape.report.ExcelTestSupport.headers;
import static com.prestape.report.ExcelTestSupport.open;
import static com.prestape.report.ExcelTestSupport.value;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;

import com.prestape.report.configuration.ExcelColumnConfiguration;
import com.prestape.report.configuration.ExcelGroupedSheetConfiguration;
import com.prestape.report.configuration.ReportFileConfiguration;

@DisplayName("ExcelReportWriter")
class ExcelReportWriterTest {

    private final ExcelReportWriter writer = ExcelTestSupport.writer();

    record Fila(String nombre, Integer cantidad, Instant fecha) {
    }

    record Grupo(String codigo, List<String> detalles) {
    }

    private static final List<ExcelColumnConfiguration<Fila>> COLUMNAS = List.of(
            new ExcelColumnConfiguration<>("Nombre", Fila::nombre),
            new ExcelColumnConfiguration<>("Cantidad", Fila::cantidad),
            new ExcelColumnConfiguration<>("Fecha", Fila::fecha),
            ExcelColumnConfiguration.dateTime("Fecha y hora", Fila::fecha));

    @Nested
    @DisplayName("Hoja simple")
    class HojaSimple {

        @Test
        @DisplayName("Genera encabezados con la columna N° y numera las filas")
        void encabezadosYNumeracion() throws IOException {
            ReportFileConfiguration report = writer.write("Prueba", "reporte_prueba_", COLUMNAS, List.of(
                    new Fila("A", 1, null), new Fila("B", 2, null)));

            try (Workbook workbook = open(report)) {
                Sheet sheet = workbook.getSheet("Prueba");
                assertThat(sheet).isNotNull();
                assertThat(headers(sheet)).containsExactly("N°", "Nombre", "Cantidad", "Fecha", "Fecha y hora");
                assertThat(value(sheet, 1, 0)).isEqualTo(1.0);
                assertThat(value(sheet, 2, 0)).isEqualTo(2.0);
                assertThat(value(sheet, 2, "Nombre")).isEqualTo("B");
                assertThat(sheet.getLastRowNum()).isEqualTo(2);
            }
        }

        @Test
        @DisplayName("Escribe números como numéricos y valores nulos como texto vacío")
        void numerosYNulos() throws IOException {
            ReportFileConfiguration report = writer.write("Prueba", "reporte_prueba_", COLUMNAS, List.of(
                    new Fila(null, 7, null)));

            try (Workbook workbook = open(report)) {
                Sheet sheet = workbook.getSheetAt(0);
                assertThat(value(sheet, 1, "Cantidad")).isEqualTo(7.0);
                assertThat(value(sheet, 1, "Nombre")).isEqualTo("");
                assertThat(value(sheet, 1, "Fecha")).isEqualTo("");
            }
        }

        @Test
        @DisplayName("Convierte fechas a la zona horaria de Lima con el formato de cada columna")
        void fechasEnZonaLima() throws IOException {
            Instant instante = Instant.parse("2026-11-20T15:30:00Z");
            ReportFileConfiguration report = writer.write("Prueba", "reporte_prueba_", COLUMNAS, List.of(
                    new Fila("A", 1, instante)));

            try (Workbook workbook = open(report)) {
                Sheet sheet = workbook.getSheetAt(0);
                assertThat(value(sheet, 1, "Fecha")).isEqualTo(LocalDateTime.of(2026, 11, 20, 10, 30));
                assertThat(sheet.getRow(1).getCell(3).getCellStyle().getDataFormatString()).isEqualTo("dd/mm/yyyy");
                assertThat(sheet.getRow(1).getCell(4).getCellStyle().getDataFormatString()).isEqualTo("dd/mm/yyyy hh:mm");
            }
        }

        @Test
        @DisplayName("Congela la fila de encabezados y aplica autofiltro")
        void panelYFiltro() throws IOException {
            ReportFileConfiguration report = writer.write("Prueba", "reporte_prueba_", COLUMNAS, List.of(
                    new Fila("A", 1, null), new Fila("B", 2, null), new Fila("C", 3, null)));

            try (Workbook workbook = open(report)) {
                Sheet sheet = workbook.getSheetAt(0);
                assertThat(sheet.getPaneInformation().isFreezePane()).isTrue();
                assertThat(sheet.getPaneInformation().getHorizontalSplitPosition()).isEqualTo((short) 1);
                assertThat(((org.apache.poi.xssf.usermodel.XSSFSheet) sheet).getCTWorksheet().getAutoFilter().getRef())
                        .isEqualTo("A1:E4");
            }
        }

        @Test
        @DisplayName("Con lista vacía genera solo los encabezados")
        void listaVacia() throws IOException {
            ReportFileConfiguration report = writer.write("Prueba", "reporte_prueba_", COLUMNAS, List.of());

            try (Workbook workbook = open(report)) {
                Sheet sheet = workbook.getSheetAt(0);
                assertThat(headers(sheet)).hasSize(5);
                assertThat(sheet.getLastRowNum()).isZero();
            }
        }
    }

    @Nested
    @DisplayName("Archivo generado")
    class Archivo {

        @Test
        @DisplayName("Nombra el archivo con el prefijo y la fecha actual de Lima")
        void nombreDelArchivo() {
            ReportFileConfiguration report = writer.write("Prueba", "reporte_prueba_", COLUMNAS, List.of());

            String hoy = LocalDate.now(LIMA).format(DateTimeFormatter.ofPattern("yyyyMMdd"));
            assertThat(report.filename()).isEqualTo("reporte_prueba_" + hoy + ".xlsx");
            assertThat(report.contentType()).isEqualTo(ReportFileConfiguration.XLSX);
            assertThat(report.content()).isNotEmpty();
        }

        @Test
        @DisplayName("La respuesta HTTP se descarga como adjunto con el nombre del archivo")
        void respuestaHttp() {
            ReportFileConfiguration report = writer.write("Prueba", "reporte_prueba_", COLUMNAS, List.of());

            ResponseEntity<byte[]> response = report.toResponse();

            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
                    .startsWith("attachment").contains(report.filename());
            assertThat(response.getHeaders().getContentType()).isEqualTo(ReportFileConfiguration.XLSX);
            assertThat(response.getBody()).isEqualTo(report.content());
        }
    }

    @Nested
    @DisplayName("Hoja agrupada")
    class HojaAgrupada {

        private final ExcelGroupedSheetConfiguration<Grupo, String> configuracion = new ExcelGroupedSheetConfiguration<>(
                List.of(new ExcelColumnConfiguration<>("Código", Grupo::codigo)),
                List.of(new ExcelColumnConfiguration<>("Detalle", detalle -> detalle)),
                List.of(new ExcelColumnConfiguration<>("Total", grupo -> grupo.detalles().size())),
                Grupo::detalles);

        @Test
        @DisplayName("Escribe una fila por detalle y combina las columnas del grupo")
        void filasPorDetalleYCeldasCombinadas() throws IOException {
            ReportFileConfiguration report = writer.writeGrouped("Grupos", "reporte_grupos_", configuracion, List.of(
                    new Grupo("G-1", List.of("d1", "d2", "d3")),
                    new Grupo("G-2", List.of("d4"))));

            try (Workbook workbook = open(report)) {
                Sheet sheet = workbook.getSheet("Grupos");
                assertThat(headers(sheet)).containsExactly("N°", "Código", "Detalle", "Total");
                assertThat(sheet.getLastRowNum()).isEqualTo(4);
                assertThat(value(sheet, 1, "Código")).isEqualTo("G-1");
                assertThat(value(sheet, 1, "Detalle")).isEqualTo("d1");
                assertThat(value(sheet, 3, "Detalle")).isEqualTo("d3");
                assertThat(value(sheet, 1, "Total")).isEqualTo(3.0);
                assertThat(value(sheet, 4, 0)).isEqualTo(2.0);
                assertThat(value(sheet, 4, "Código")).isEqualTo("G-2");

                assertThat(sheet.getMergedRegions()).extracting(CellRangeAddress::formatAsString)
                        .containsExactlyInAnyOrder("A2:A4", "B2:B4", "D2:D4");
            }
        }

        @Test
        @DisplayName("Un grupo sin detalles ocupa una sola fila y no se combina")
        void grupoSinDetalles() throws IOException {
            ReportFileConfiguration report = writer.writeGrouped("Grupos", "reporte_grupos_", configuracion, List.of(
                    new Grupo("G-1", List.of())));

            try (Workbook workbook = open(report)) {
                Sheet sheet = workbook.getSheetAt(0);
                assertThat(sheet.getLastRowNum()).isEqualTo(1);
                assertThat(value(sheet, 1, "Código")).isEqualTo("G-1");
                assertThat(value(sheet, 1, "Detalle")).isNull();
                assertThat(value(sheet, 1, "Total")).isEqualTo(0.0);
                assertThat(sheet.getNumMergedRegions()).isZero();
            }
        }
    }
}
