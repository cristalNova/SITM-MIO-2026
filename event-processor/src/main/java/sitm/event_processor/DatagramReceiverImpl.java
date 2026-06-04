package com.sitm.mio.event_processor;

import com.sitm.mio.event_processor.filtering.EventFilter;
import com.sitm.mio.event_processor.sender.AsyncDatagramSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * DatagramReceiverImpl — subcomponente `datagram-catcher`.
 *
 * Pipeline de procesamiento:
 *  1. Validar campos obligatorios (busId > 0, coordenadas crudas en rango).
 *  2. Normalizar: latitudeRaw / 10_000_000.0 → latitude decimal (6 decimales).
 *  3. Clasificar criticidad por eventType (subcomponente `filtering`).
 *  4. Enrutar al Data Center via `datagram-sender` (AsyncDatagramSender).
 *
 * El Datagram recibido del bus-simulator llega con latitudeRaw/longitudeRaw
 * crudos y latitude/longitude = 0. Este componente es el único que los computa.
 */
public class DatagramReceiverImpl implements sitm.mio.eventprocessor.DatagramReceiver {

    private static final Logger logger = LoggerFactory.getLogger(DatagramReceiverImpl.class);

    // Rango válido de coordenadas crudas (× 10^7): Colombia aproximado
    private static final int LAT_RAW_MIN = 10_000_000;   //  1.0°
    private static final int LAT_RAW_MAX = 80_000_000;   //  8.0°
    private static final int LON_RAW_MIN = -800_000_000; // -80.0°
    private static final int LON_RAW_MAX = -600_000_000; // -60.0°

    private final AtomicLong processedCount = new AtomicLong(0);
    private final AtomicLong errorCount     = new AtomicLong(0);
    private final ConcurrentHashMap<Integer, Long> busStats = new ConcurrentHashMap<>();
    private final long startTime = System.currentTimeMillis();

    private final AsyncDatagramSender sender;
    private final EventFilter filter;

    public DatagramReceiverImpl(AsyncDatagramSender sender, EventFilter filter) {
        this.sender = sender;
        this.filter = filter;
    }

    @Override
    public void receiveDatagram(sitm.mio.common.Datagram datagram, com.zeroc.Ice.Current current)
            throws sitm.mio.common.DataProcessingException {

        validate(datagram);
        try {
            processDatagram(datagram);
            processedCount.incrementAndGet();
            busStats.merge(datagram.busId, 1L, Long::sum);
        } catch (java.lang.Exception ex) {
            errorCount.incrementAndGet();
            logger.error("Error procesando datagram bus={}: {}", datagram.busId, ex.getMessage());
            throw new sitm.mio.common.DataProcessingException(ex.getMessage());
        }
    }

    @Override
    public void receiveDatagramBatch(sitm.mio.common.Datagram[] datagrams, com.zeroc.Ice.Current current)
            throws sitm.mio.common.DataProcessingException {

        logger.info("Batch recibido: {} datagramas", datagrams.length);
        for (sitm.mio.common.Datagram d : datagrams) {
            try {
                receiveDatagram(d, current);
            } catch (sitm.mio.common.DataProcessingException ex) {
                logger.warn("Datagrama descartado (bus={}): {}", d.busId, ex.message);
            }
        }
    }

    @Override
    public String getStatus(com.zeroc.Ice.Current current) {
        return String.format(
            "Event Processor | uptime=%d ms | procesados=%d | errores=%d | buses=%d",
            System.currentTimeMillis() - startTime,
            processedCount.get(), errorCount.get(), busStats.size());
    }

    @Override
    public String getStatistics(com.zeroc.Ice.Current current) {
        StringBuilder sb = new StringBuilder("Bus stats:\n");
        busStats.forEach((busId, cnt) ->
            sb.append(String.format("  bus=%d → %d datagramas%n", busId, cnt)));
        return sb.toString();
    }

    // ── Pipeline interno ──────────────────────────────────────────

    private void validate(sitm.mio.common.Datagram d)
            throws sitm.mio.common.DataProcessingException {
        if (d.busId <= 0) {
            throw new sitm.mio.common.DataProcessingException(
                "busId inválido: " + d.busId);
        }
        if (d.latitudeRaw < LAT_RAW_MIN || d.latitudeRaw > LAT_RAW_MAX) {
            throw new sitm.mio.common.DataProcessingException(
                "latitudeRaw fuera de rango Colombia: " + d.latitudeRaw);
        }
        if (d.longitudeRaw < LON_RAW_MIN || d.longitudeRaw > LON_RAW_MAX) {
            throw new sitm.mio.common.DataProcessingException(
                "longitudeRaw fuera de rango Colombia: " + d.longitudeRaw);
        }
    }

    private void processDatagram(sitm.mio.common.Datagram d) {
        normalizeCoordinates(d);

        sitm.mio.common.EventCriticality criticality = filter.classify(d);
        logger.debug("bus={} | línea={} | viaje={} | eventType={} | criticidad={}",
            d.busId, d.lineId, d.tripId, d.eventType, criticality);

        sender.enqueue(d);
    }

    /**
     * Convierte coordenadas crudas (enteros × 10^7) a grados decimales estándar.
     *
     * Ejemplo:
     *   latitudeRaw = 34418567 → latitude = 3.4418567
     *   longitudeRaw = -765022250 → longitude = -76.5022250
     *
     * Se redondea a 7 decimales para preservar precisión submétrica.
     */
    private void normalizeCoordinates(sitm.mio.common.Datagram d) {
        d.latitude  = Math.round(d.latitudeRaw  / 10_000_000.0 * 1_000_000.0) / 1_000_000.0;
        d.longitude = Math.round(d.longitudeRaw / 10_000_000.0 * 1_000_000.0) / 1_000_000.0;
    }
}
