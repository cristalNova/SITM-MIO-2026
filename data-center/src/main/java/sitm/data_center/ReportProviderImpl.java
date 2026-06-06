package com.sitm.mio.data_center;

import com.sitm.mio.data_center.historical.IDatagramRepository;
import com.sitm.mio.data_center.historical.DatagramRepository.SpeedAggregation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * ReportProviderImpl — ICE servant que expone analítica histórica de velocidades
 * y distancias entre paradas.
 *
 * Patrones aplicados:
 *  - Repository: delega toda la consulta SQL a IDatagramRepository.
 *  - Separable Dependencies: acepta cualquier implementación de IDatagramRepository
 *    (Hibernate/PostgreSQL o en-memoria) sin cambios en este servant.
 */
public class ReportProviderImpl implements sitm.mio.datacenter.ReportProvider {

    private static final Logger logger = LoggerFactory.getLogger(ReportProviderImpl.class);

    private final IDatagramRepository repository;

    public ReportProviderImpl(IDatagramRepository repository) {
        this.repository = repository;
    }

    @Override
    public float getAverageSpeed(String lineId, int year, int month, com.zeroc.Ice.Current current)
            throws sitm.mio.common.NotFoundException {
        return fetchAggregation(lineId, year, month).avgSpeed();
    }

    @Override
    public sitm.mio.common.SpeedStatistics getMonthlyStatistics(String lineId, int year, int month,
                                                                 com.zeroc.Ice.Current current)
            throws sitm.mio.common.NotFoundException {
        SpeedAggregation agg = fetchAggregation(lineId, year, month);
        return buildStats(lineId, year, month, agg);
    }

    @Override
    public sitm.mio.common.SpeedStatistics[] getYearlyStatistics(String lineId, int year,
                                                                   com.zeroc.Ice.Current current)
            throws sitm.mio.common.NotFoundException {
        List<sitm.mio.common.SpeedStatistics> result = new ArrayList<>();
        for (int month = 1; month <= 12; month++) {
            try {
                SpeedAggregation agg = fetchAggregation(lineId, year, month);
                result.add(buildStats(lineId, year, month, agg));
            } catch (sitm.mio.common.NotFoundException ignored) {}
        }
        if (result.isEmpty()) {
            throw new sitm.mio.common.NotFoundException(
                "No yearly statistics for line " + lineId + " in " + year);
        }
        return result.toArray(new sitm.mio.common.SpeedStatistics[0]);
    }

    /**
     * Distancia histórica promedio (metros) entre dos paradas de una línea.
     *
     * Usa los odómetros de los datagramas donde stopId coincide con las paradas
     * solicitadas, agrupados por tripId: Δodometer = odomDestino - odomOrigen.
     * Retorna -1 si no hay datos históricos suficientes (US08 reporta "no disponible").
     */
    @Override
    public float getStopDistance(int lineId, int originStop, int destinationStop,
                                 com.zeroc.Ice.Current current)
            throws sitm.mio.common.NotFoundException {

        logger.debug("getStopDistance línea={} paradas {}→{}", lineId, originStop, destinationStop);
        float dist = repository.getStopDistance(lineId, originStop, destinationStop);
        if (dist < 0) {
            throw new sitm.mio.common.NotFoundException(
                "Sin datos históricos para línea=" + lineId +
                " paradas " + originStop + "→" + destinationStop);
        }
        return dist;
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

    private SpeedAggregation fetchAggregation(String lineId, int year, int month)
            throws sitm.mio.common.NotFoundException {
        int route = parseRoute(lineId);
        SpeedAggregation agg = repository.aggregateByRouteAndMonth(route, year, month);
        if (agg == null) {
            throw new sitm.mio.common.NotFoundException(
                "No data for line " + lineId + " (" + year + "-" + String.format("%02d", month) + ")");
        }
        logger.debug("Stats línea={} {}/{}: avg={} km/h", lineId, year, month, agg.avgSpeed());
        return agg;
    }

    private int parseRoute(String lineId) throws sitm.mio.common.NotFoundException {
        try {
            return Integer.parseInt(lineId);
        } catch (NumberFormatException ex) {
            throw new sitm.mio.common.NotFoundException("lineId must be numeric, got: " + lineId);
        }
    }

    private sitm.mio.common.SpeedStatistics buildStats(String lineId, int year, int month,
                                                        SpeedAggregation agg) {
        sitm.mio.common.SpeedStatistics s = new sitm.mio.common.SpeedStatistics();
        s.lineId       = lineId;
        s.year         = year;
        s.month        = month;
        s.averageSpeed = agg.avgSpeed();
        s.maxSpeed     = agg.maxSpeed();
        s.minSpeed     = agg.minSpeed();
        return s;
    }
}
