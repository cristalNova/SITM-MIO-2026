package com.sitm.mio.aplication_server;

import com.sitm.mio.aplication_server.analytics.AnalyticsKey;
import com.sitm.mio.aplication_server.analytics.SpeedCache;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * AnalyticsServiceImpl — subcomponente analytics del aplication-server (US07).
 *
 * Patrones aplicados:
 *  - Proxy Caché: SpeedCache evita recalcular períodos históricos ya consultados.
 *  - Repository (delegado): ReportProviderPrx abstrae el acceso al data-center.
 *  - SOA: expone AnalyticsService como servant ICE independiente.
 *  - Separable Dependencies: ReportProviderPrx es inyectado — se puede sustituir
 *    por un mock en pruebas sin modificar esta clase.
 *
 * Regla de negocio US07:
 *  La velocidad promedio se calcula en el data-center usando Δodometer / Δtime
 *  por viaje (tripId), luego promediada sobre todos los viajes válidos del mes.
 *  Esta clase consume ese resultado y lo cachea.
 */
public class AnalyticsServiceImpl implements sitm.mio.aplicationserver.AnalyticsService {

    private static final Logger logger = LoggerFactory.getLogger(AnalyticsServiceImpl.class);

    private final sitm.mio.datacenter.ReportProviderPrx reportProvider;
    private final SpeedCache cache;

    public AnalyticsServiceImpl(sitm.mio.datacenter.ReportProviderPrx reportProvider) {
        this.reportProvider = reportProvider;
        this.cache          = new SpeedCache();
    }

    // ── getMonthlyAverageSpeed (US07 — método principal) ─────────────────────

    /**
     * Velocidad promedio mensual de una línea.
     *
     * @param lineId  identificador entero de la línea MIO
     * @param month   período en formato "YYYY-MM" (ej. "2019-05")
     * @return        velocidad promedio en km/h
     * @throws sitm.mio.common.NotFoundException si no hay datos para el período
     */
    @Override
    public double getMonthlyAverageSpeed(int lineId, String month, com.zeroc.Ice.Current current)
            throws sitm.mio.common.NotFoundException {

        YearMonth ym = parseYearMonth(month);
        AnalyticsKey key = new AnalyticsKey(lineId, ym);

        Optional<Double> cached = cache.get(key);
        if (cached.isPresent()) {
            logger.debug("Cache HIT — línea={} mes={} → {} km/h", lineId, month, cached.get());
            return cached.get();
        }

        logger.info("Cache MISS — consultando data-center línea={} mes={}", lineId, month);
        float avg = reportProvider.getAverageSpeed(String.valueOf(lineId), ym.getYear(), ym.getMonthValue());

        if (avg <= 0f) {
            throw new sitm.mio.common.NotFoundException(
                "Sin datos de velocidad para línea=" + lineId + " mes=" + month);
        }

        cache.put(key, avg);
        logger.info("Velocidad promedio línea={} mes={}: {} km/h (cacheada)", lineId, month, avg);
        return avg;
    }

    // ── getLineAverageSpeed (método legacy con solo mes) ─────────────────────

    @Override
    public float getLineAverageSpeed(String lineId, int month, com.zeroc.Ice.Current current)
            throws sitm.mio.common.NotFoundException {

        int parsedLineId = parseLineId(lineId);
        int year         = LocalDate.now().getYear();
        AnalyticsKey key = new AnalyticsKey(parsedLineId, YearMonth.of(year, month));

        Optional<Double> cached = cache.get(key);
        if (cached.isPresent()) return cached.get().floatValue();

        float avg = reportProvider.getAverageSpeed(lineId, year, month);
        if (avg <= 0f) {
            throw new sitm.mio.common.NotFoundException(
                "Sin datos de velocidad para línea=" + lineId + " mes=" + month);
        }
        cache.put(key, avg);
        return avg;
    }

    // ── estimateTripDuration ──────────────────────────────────────────────────

    /**
     * Estima la duración de un viaje en minutos dado la distancia (km) y la
     * velocidad promedio histórica de la línea en el mes corriente.
     *
     * tiempo_min = (distancia_km / velocidad_kmh) × 60
     */
    @Override
    public float estimateTripDuration(String lineId, float distance, com.zeroc.Ice.Current current)
            throws sitm.mio.common.NotFoundException {

        if (distance <= 0) throw new sitm.mio.common.NotFoundException("Distancia inválida: " + distance);

        int parsedLineId = parseLineId(lineId);
        YearMonth now    = YearMonth.now();
        AnalyticsKey key = new AnalyticsKey(parsedLineId, now);

        double speedKmh;
        Optional<Double> cached = cache.get(key);
        if (cached.isPresent()) {
            speedKmh = cached.get();
        } else {
            try {
                float avg = reportProvider.getAverageSpeed(lineId, now.getYear(), now.getMonthValue());
                speedKmh = avg > 0 ? avg : 40.0;
                if (avg > 0) cache.put(key, avg);
            } catch (sitm.mio.common.NotFoundException e) {
                speedKmh = 40.0; // velocidad MIO urbana de referencia si no hay histórico
            }
        }

        return (float) ((distance / speedKmh) * 60.0);
    }

    // ── getMonthlyTrend ───────────────────────────────────────────────────────

    /**
     * Retorna estadísticas de los últimos N meses para una línea.
     */
    @Override
    public sitm.mio.common.SpeedStatistics[] getMonthlyTrend(String lineId, int months,
                                                              com.zeroc.Ice.Current current)
            throws sitm.mio.common.NotFoundException {

        List<sitm.mio.common.SpeedStatistics> result = new ArrayList<>();
        YearMonth now = YearMonth.now();

        for (int i = months - 1; i >= 0; i--) {
            YearMonth ym = now.minusMonths(i);
            try {
                sitm.mio.common.SpeedStatistics stats =
                    reportProvider.getMonthlyStatistics(lineId, ym.getYear(), ym.getMonthValue());
                result.add(stats);
            } catch (sitm.mio.common.NotFoundException ignored) {}
        }

        if (result.isEmpty()) {
            throw new sitm.mio.common.NotFoundException(
                "Sin tendencia histórica para línea=" + lineId);
        }
        return result.toArray(new sitm.mio.common.SpeedStatistics[0]);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private YearMonth parseYearMonth(String month) throws sitm.mio.common.NotFoundException {
        try {
            return YearMonth.parse(month);
        } catch (DateTimeParseException ex) {
            throw new sitm.mio.common.NotFoundException(
                "Formato de mes inválido: '" + month + "'. Esperado: YYYY-MM");
        }
    }

    private int parseLineId(String lineId) throws sitm.mio.common.NotFoundException {
        try {
            return Integer.parseInt(lineId);
        } catch (NumberFormatException ex) {
            throw new sitm.mio.common.NotFoundException("lineId no es numérico: " + lineId);
        }
    }

    /** Acceso al caché para uso interno desde TravelEstimationServiceImpl. */
    public SpeedCache getCache() { return cache; }

    /** Proxy hacia el data-center para uso interno desde TravelEstimationServiceImpl. */
    public sitm.mio.datacenter.ReportProviderPrx getReportProvider() { return reportProvider; }
}
