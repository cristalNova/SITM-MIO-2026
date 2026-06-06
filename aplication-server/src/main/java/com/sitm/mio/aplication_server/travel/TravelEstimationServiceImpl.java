package com.sitm.mio.aplication_server.travel;

import com.sitm.mio.aplication_server.AnalyticsServiceImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.YearMonth;
import java.util.Optional;

/**
 * TravelEstimationServiceImpl — subcomponente travel del aplication-server (US08).
 *
 * Calcula el tiempo estimado de viaje entre dos paradas de una línea usando:
 *
 *   tiempo_min = (distancia_metros / 1000) / velocidad_kmh × 60
 *
 * donde:
 *  - distancia_metros: promedio histórico de Δodometer entre las dos paradas
 *    (consultado al data-center vía ReportProvider.getStopDistance)
 *  - velocidad_kmh: velocidad promedio mensual de la línea
 *    (consultada a AnalyticsService vía ReportProvider.getAverageSpeed)
 *
 * Patrones aplicados:
 *  - SOA: servant ICE independiente con responsabilidad única.
 *  - Proxy Caché: StopDistanceCache evita consultas repetidas al data-center.
 *  - Separable Dependencies: recibe AnalyticsServiceImpl y ReportProviderPrx
 *    por constructor — sustituibles en pruebas sin modificar esta clase.
 *  - DTO: TravelEstimation encapsula todos los campos del resultado.
 */
public class TravelEstimationServiceImpl implements sitm.mio.aplicationserver.TravelEstimationService {

    private static final Logger logger = LoggerFactory.getLogger(TravelEstimationServiceImpl.class);

    private final AnalyticsServiceImpl               analyticsService;
    private final sitm.mio.datacenter.ReportProviderPrx reportProvider;
    private final StopDistanceCache                  distanceCache;

    public TravelEstimationServiceImpl(AnalyticsServiceImpl analyticsService,
                                       sitm.mio.datacenter.ReportProviderPrx reportProvider) {
        this.analyticsService = analyticsService;
        this.reportProvider   = reportProvider;
        this.distanceCache    = new StopDistanceCache();
    }

    /**
     * Estima el tiempo de viaje en minutos entre dos paradas de una línea.
     *
     * Flujo:
     *  1. Obtener distancia entre paradas (caché o data-center).
     *  2. Obtener velocidad promedio mensual (AnalyticsService).
     *  3. Calcular tiempo estimado y construir TravelEstimation.
     *
     * Si no hay datos históricos suficientes para la distancia o la velocidad,
     * lanza NotFoundException — nunca inventa valores.
     */
    @Override
    public sitm.mio.aplicationserver.TravelEstimation getTravelEstimation(
            int lineId, int originStop, int destinationStop,
            com.zeroc.Ice.Current current)
            throws sitm.mio.common.NotFoundException {

        logger.info("getTravelEstimation — línea={} paradas {}→{}",
            lineId, originStop, destinationStop);

        // 1. Distancia histórica entre paradas (metros)
        float distanceMeters = resolveStopDistance(lineId, originStop, destinationStop);

        // 2. Velocidad promedio de la línea en el mes corriente
        double speedKmh = resolveAverageSpeed(lineId);

        // 3. tiempo = (distancia_km / velocidad_kmh) × 60 min
        double distanceKm      = distanceMeters / 1000.0;
        double estimatedMinutes = (distanceKm / speedKmh) * 60.0;

        logger.info("Estimación línea={} {}→{}: {:.0f} m | {:.2f} km/h | {:.1f} min",
            lineId, originStop, destinationStop, distanceMeters, speedKmh, estimatedMinutes);

        sitm.mio.aplicationserver.TravelEstimation result =
            new sitm.mio.aplicationserver.TravelEstimation();
        result.lineId            = lineId;
        result.originStop        = originStop;
        result.destinationStop   = destinationStop;
        result.distanceMeters    = distanceMeters;
        result.avgSpeedKmh       = speedKmh;
        result.estimatedMinutes  = estimatedMinutes;
        result.message           = String.format(
            "Estimación basada en %.0f m históricos a %.1f km/h promedio", distanceMeters, speedKmh);

        return result;
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /**
     * Retorna la distancia histórica promedio entre paradas en metros.
     * Consulta el caché primero; si no hay entrada, llama al data-center.
     */
    private float resolveStopDistance(int lineId, int originStop, int destinationStop)
            throws sitm.mio.common.NotFoundException {

        StopDistanceKey key = new StopDistanceKey(lineId, originStop, destinationStop);
        Optional<Float> cached = distanceCache.get(key);
        if (cached.isPresent()) {
            logger.debug("Cache HIT — distancia {}→{}: {} m", originStop, destinationStop, cached.get());
            return cached.get();
        }

        logger.debug("Cache MISS — consultando data-center distancia {}→{}", originStop, destinationStop);
        float dist = reportProvider.getStopDistance(lineId, originStop, destinationStop);

        if (dist < 0) {
            throw new sitm.mio.common.NotFoundException(
                "Sin datos históricos de distancia para línea=" + lineId +
                " paradas " + originStop + "→" + destinationStop);
        }

        distanceCache.put(key, dist);
        return dist;
    }

    /**
     * Retorna la velocidad promedio km/h de la línea en el mes corriente.
     * Delega a AnalyticsServiceImpl que ya aplica su propio caché.
     */
    private double resolveAverageSpeed(int lineId) throws sitm.mio.common.NotFoundException {
        String monthStr = YearMonth.now().toString(); // "YYYY-MM"
        try {
            return analyticsService.getMonthlyAverageSpeed(lineId, monthStr, null);
        } catch (sitm.mio.common.NotFoundException e) {
            // Sin datos del mes corriente — intenta mes anterior como fallback
            String prevMonth = YearMonth.now().minusMonths(1).toString();
            logger.warn("Sin velocidad para mes corriente, intentando {}", prevMonth);
            return analyticsService.getMonthlyAverageSpeed(lineId, prevMonth, null);
        }
    }
}
