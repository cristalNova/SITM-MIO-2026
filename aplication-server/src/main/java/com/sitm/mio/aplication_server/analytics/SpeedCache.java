package com.sitm.mio.aplication_server.analytics;

import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Caché en memoria de velocidades promedio mensuales.
 *
 * Patrón Proxy Caché:
 *  - Meses históricos (pasados): se cachean indefinidamente; los datos
 *    históricos son inmutables una vez que el mes ha concluido.
 *  - Mes corriente: TTL de 1 hora para reflejar datagramas recientes
 *    que aún se están recibiendo.
 *
 * Thread-safety: ConcurrentHashMap garantiza acceso concurrente seguro
 * sin bloqueos explícitos en lecturas.
 */
public class SpeedCache {

    private static final Duration CURRENT_MONTH_TTL = Duration.ofHours(1);

    private final ConcurrentHashMap<AnalyticsKey, MonthlySpeedResult> store = new ConcurrentHashMap<>();

    /**
     * Retorna la velocidad cacheada si existe y no ha expirado.
     */
    public Optional<Double> get(AnalyticsKey key) {
        MonthlySpeedResult result = store.get(key);
        if (result == null) return Optional.empty();

        // El mes corriente puede recibir nuevos datagramas — aplica TTL.
        if (key.yearMonth().equals(YearMonth.now()) && result.isExpired(CURRENT_MONTH_TTL)) {
            store.remove(key);
            return Optional.empty();
        }
        return Optional.of(result.avgSpeed());
    }

    /**
     * Almacena el resultado de velocidad para la clave dada.
     */
    public void put(AnalyticsKey key, double avgSpeed) {
        store.put(key, new MonthlySpeedResult(avgSpeed, Instant.now()));
    }

    public int size() { return store.size(); }

    public void invalidate(AnalyticsKey key) { store.remove(key); }
}
