package com.sitm.mio.visualizer_client.model;

import java.util.Collection;
import java.util.Collections;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cache local de ubicaciones — fuente de verdad del estado de todos los buses.
 * Thread-safe: el MapController escribe desde un hilo background;
 * la vista lee desde el hilo JavaFX Application Thread.
 * Clave: busIdStr() = String.valueOf(busId).
 */
public class BusLocationModel {

    private final ConcurrentHashMap<String, BusMarker> markers = new ConcurrentHashMap<>();

    /**
     * Crea o actualiza el BusMarker. Retorna el marker actualizado (nunca null).
     */
    public BusMarker updateAndGet(BusLocation location) {
        String key = location.busIdStr();
        return markers.compute(key, (id, existing) -> {
            if (existing == null) return new BusMarker(id, location);
            existing.updateLocation(location);
            return existing;
        });
    }

    public boolean containsBus(String busIdStr) {
        return markers.containsKey(busIdStr);
    }

    public BusMarker getMarker(String busIdStr) {
        return markers.get(busIdStr);
    }

    public Collection<BusMarker> getAllMarkers() {
        return Collections.unmodifiableCollection(markers.values());
    }

    public int getBusCount() {
        return markers.size();
    }
}
