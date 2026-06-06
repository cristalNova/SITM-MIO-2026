package com.sitm.mio.aplication_server.analytics;

import java.time.Duration;
import java.time.Instant;

/**
 * Resultado de velocidad promedio mensual almacenado en caché.
 *
 * Patrón DTO: objeto de valor que lleva la velocidad y el instante
 * de cálculo para evaluar expiración del caché.
 *
 * Los meses históricos (pasados) no expiran.
 * El mes corriente tiene TTL configurable para reflejar datos recientes.
 */
public record MonthlySpeedResult(double avgSpeed, Instant computedAt) {

    public boolean isExpired(Duration ttl) {
        return Instant.now().isAfter(computedAt.plus(ttl));
    }
}
