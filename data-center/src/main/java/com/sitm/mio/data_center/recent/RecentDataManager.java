package com.sitm.mio.data_center.recent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collection;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Cache en memoria del último datagrama MIO por bus.
 *
 * Patrones:
 *  - Proxy Cache: sirve la última posición conocida sin tocar la DB.
 *  - Observer: notifica listeners (Java) cuando cambia la posición.
 *    Los callbacks ICE (MonitoringSubscriberPrx) son gestionados
 *    por MonitoringServiceImpl para evitar dependencia circular.
 *
 * Clave del mapa: String.valueOf(busId) para compatibilidad con API ICE
 * que acepta String en getRecentData(String busId, ...).
 */
public class RecentDataManager {

    private static final Logger logger = LoggerFactory.getLogger(RecentDataManager.class);

    private final ConcurrentHashMap<String, sitm.mio.common.Datagram> cache =
        new ConcurrentHashMap<>();

    private final List<LocationUpdateListener> listeners = new CopyOnWriteArrayList<>();

    public interface LocationUpdateListener {
        void onLocationUpdate(sitm.mio.common.Location location);
    }

    /** Actualiza el cache y notifica listeners con la nueva ubicación. */
    public void update(sitm.mio.common.Datagram datagram) {
        String key = String.valueOf(datagram.busId);
        cache.put(key, datagram);
        notifyListeners(datagram);
    }

    /** Retorna el último datagrama del bus, o lanza NotFoundException. */
    public sitm.mio.common.Datagram getLatest(String busId)
            throws sitm.mio.common.NotFoundException {
        sitm.mio.common.Datagram d = cache.get(busId);
        if (d == null) throw new sitm.mio.common.NotFoundException(
            "Sin datos recientes para bus: " + busId);
        return d;
    }

    /** Instantánea de todos los últimos datagramas (uno por bus). */
    public sitm.mio.common.Datagram[] getAllLatest() {
        Collection<sitm.mio.common.Datagram> values = cache.values();
        return values.toArray(new sitm.mio.common.Datagram[0]);
    }

    public void addListener(LocationUpdateListener listener) {
        listeners.add(listener);
        logger.info("LocationUpdateListener registrado. Total: {}", listeners.size());
    }

    public void removeListener(LocationUpdateListener listener) {
        listeners.remove(listener);
    }

    private void notifyListeners(sitm.mio.common.Datagram d) {
        if (listeners.isEmpty()) return;
        // Crea Location enriquecida con todos los campos del datagrama MIO
        sitm.mio.common.Location location = new sitm.mio.common.Location(
            d.busId,
            d.lineId,
            d.tripId,
            d.stopId,
            d.odometer,
            d.datagramDate,
            d.latitude,
            d.longitude,
            System.currentTimeMillis()
        );
        for (LocationUpdateListener listener : listeners) {
            try {
                listener.onLocationUpdate(location);
            } catch (java.lang.Exception ex) {
                logger.warn("LocationUpdateListener lanzó excepción: {}", ex.getMessage());
            }
        }
    }
}
