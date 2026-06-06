package com.sitm.mio.aplication_server.travel;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Caché en memoria de distancias históricas entre paradas.
 *
 * Patrón Proxy Caché:
 *  Las distancias entre paradas se derivan de datos históricos inmutables,
 *  por lo que se cachean indefinidamente una vez calculadas.
 *
 * Thread-safety: ConcurrentHashMap garantiza lecturas y escrituras concurrentes
 * sin bloqueos explícitos.
 */
public class StopDistanceCache {

    private final ConcurrentHashMap<StopDistanceKey, Float> store = new ConcurrentHashMap<>();

    /**
     * Retorna la distancia cacheada en metros, si existe.
     */
    public Optional<Float> get(StopDistanceKey key) {
        return Optional.ofNullable(store.get(key));
    }

    /**
     * Almacena la distancia en metros para el par de paradas dado.
     */
    public void put(StopDistanceKey key, float distanceMeters) {
        store.put(key, distanceMeters);
    }

    public int size() { return store.size(); }
}
