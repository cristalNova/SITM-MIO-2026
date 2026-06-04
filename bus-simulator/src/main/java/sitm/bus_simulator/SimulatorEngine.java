package com.sitm.mio.bus_simulator;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.FileReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * SimulatorEngine — subcomponente datagram-sender del bus-simulator.
 *
 * Lee el CSV real del SITM-MIO y envía cada fila como un Datagram ICE completo.
 *
 * Formato de columnas (por índice — el CSV real MIO NO tiene fila de encabezado):
 *   0  eventType    — entero (e.g. 0)
 *   1  registerDate — texto  (e.g. "28-MAY-19")
 *   2  stopId       — entero (e.g. 514350)
 *   3  odometer     — entero (e.g. 199)
 *   4  latitude     — entero crudo × 10^7 (e.g. 34418567)
 *   5  longitude    — entero crudo × 10^7 (e.g. -765022250)
 *   6  taskId       — entero (e.g. 287)
 *   7  lineId       — entero (e.g. 282)
 *   8  tripId       — entero (e.g. 142)
 *   9  unknown1     — long   (e.g. 6255401383)
 *   10 datagramDate — texto  (e.g. "2019-05-27 20:14:43")
 *   11 busId        — entero (e.g. 180)
 *
 * Las coordenadas se envían crudas (latitudeRaw/longitudeRaw).
 * La normalización decimal es responsabilidad del event-processor.
 *
 * Filas con menos de 12 columnas o con el campo 0 no numérico (posibles
 * encabezados o líneas corruptas) se omiten con un WARN.
 */
public class SimulatorEngine {

    private static final Logger logger = LoggerFactory.getLogger(SimulatorEngine.class);

    private static final int REQUIRED_COLS = 12;
    private static final int BATCH_SIZE    = 10;

    private final sitm.mio.eventprocessor.DatagramReceiverPrx eventProcessor;

    public SimulatorEngine(sitm.mio.eventprocessor.DatagramReceiverPrx eventProcessor) {
        this.eventProcessor = eventProcessor;
    }

    public void simulateFromCSV(String csvFilePath) {
        try {
            List<sitm.mio.common.Datagram> datagrams = readDatagramsFromCSV(csvFilePath);
            logger.info("Cargados {} datagramas del CSV MIO: {}", datagrams.size(), csvFilePath);

            if (datagrams.isEmpty()) {
                logger.warn("No se cargaron datagramas. Verificar formato del CSV ({} columnas requeridas).", REQUIRED_COLS);
                return;
            }

            for (int i = 0; i < datagrams.size(); i += BATCH_SIZE) {
                int end = Math.min(i + BATCH_SIZE, datagrams.size());
                sitm.mio.common.Datagram[] batch =
                    datagrams.subList(i, end).toArray(new sitm.mio.common.Datagram[0]);

                try {
                    eventProcessor.receiveDatagramBatch(batch);
                    int batchNum    = (i / BATCH_SIZE) + 1;
                    int totalBatches = (datagrams.size() + BATCH_SIZE - 1) / BATCH_SIZE;
                    logger.info("Batch {}/{} enviado ({} datagramas)", batchNum, totalBatches, batch.length);
                    Thread.sleep(500);
                } catch (java.lang.Exception e) {
                    logger.error("Error enviando batch: {}", e.getMessage());
                }
            }
            logger.info("Simulación completada");

        } catch (IOException e) {
            logger.error("Error leyendo CSV '{}': {}", csvFilePath, e.getMessage());
        }
    }

    // ── Parsing ────────────────────────────────────────────────────

    private List<sitm.mio.common.Datagram> readDatagramsFromCSV(String path) throws IOException {
        List<sitm.mio.common.Datagram> datagrams = new ArrayList<>();

        // CSVFormat.DEFAULT: sin procesamiento de encabezado, coma como separador.
        // El CSV real del MIO no tiene fila de encabezado; parseamos por índice.
        CSVFormat format = CSVFormat.DEFAULT.builder()
            .setIgnoreEmptyLines(true)
            .setTrim(true)
            .build();

        try (FileReader reader = new FileReader(path, StandardCharsets.UTF_8);
             CSVParser parser  = new CSVParser(reader, format)) {

            long lineNum = 0;
            for (CSVRecord rec : parser) {
                lineNum++;
                if (rec.size() < REQUIRED_COLS) {
                    logger.warn("Fila {} ignorada — menos de {} columnas (tiene {})",
                        lineNum, REQUIRED_COLS, rec.size());
                    continue;
                }

                String col0 = rec.get(0).trim();

                // Saltar filas de encabezado o corruptas (columna 0 no es número)
                if (!isInteger(col0)) {
                    if (lineNum == 1) {
                        logger.debug("Fila 1 omitida como encabezado: {}", col0);
                    } else {
                        logger.warn("Fila {} ignorada — col[0] no es entero: '{}'", lineNum, col0);
                    }
                    continue;
                }

                try {
                    sitm.mio.common.Datagram dg = new sitm.mio.common.Datagram();

                    dg.eventType    = parseInt(col0,            0);
                    dg.registerDate = rec.get(1).trim();
                    dg.stopId       = parseInt(rec.get(2),     -1);
                    dg.odometer     = parseInt(rec.get(3),      0);
                    dg.latitudeRaw  = parseInt(rec.get(4),      0);
                    dg.longitudeRaw = parseInt(rec.get(5),      0);
                    dg.taskId       = parseInt(rec.get(6),     -1);
                    dg.lineId       = parseInt(rec.get(7),     -1);
                    dg.tripId       = parseInt(rec.get(8),     -1);
                    dg.unknown1     = parseLong(rec.get(9),    0L);
                    dg.datagramDate = rec.get(10).trim();
                    dg.busId        = parseInt(rec.get(11),    -1);

                    // Coordenadas decimales: el event-processor las calculará.
                    // Se inicializan a 0; el EP normaliza: latRaw / 10_000_000.0
                    dg.latitude  = 0.0;
                    dg.longitude = 0.0;

                    if (dg.busId <= 0) {
                        logger.warn("Fila {} ignorada — busId inválido: {}", lineNum, rec.get(11));
                        continue;
                    }
                    datagrams.add(dg);

                } catch (java.lang.Exception e) {
                    logger.warn("Fila {} ignorada — error de parseo: {}", lineNum, e.getMessage());
                }
            }
        }
        return datagrams;
    }

    // ── Helpers ────────────────────────────────────────────────────

    private static boolean isInteger(String s) {
        if (s == null || s.isEmpty()) return false;
        int start = s.charAt(0) == '-' ? 1 : 0;
        if (start == s.length()) return false;
        for (int i = start; i < s.length(); i++) {
            if (!Character.isDigit(s.charAt(i))) return false;
        }
        return true;
    }

    private static int parseInt(String val, int fallback) {
        try { return Integer.parseInt(val.trim()); }
        catch (NumberFormatException e) { return fallback; }
    }

    private static long parseLong(String val, long fallback) {
        try { return Long.parseLong(val.trim()); }
        catch (NumberFormatException e) { return fallback; }
    }
}
