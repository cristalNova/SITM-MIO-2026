package com.sitm.mio.aplication_server;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.ConcurrentHashMap;

/**
 * VisualizationServiceImpl — servant ICE que expone la última posición de cada bus.
 *
 * El cache se actualiza vía push desde el data-center (LocationSubscriber → US06).
 * El visualizer-client consulta este servant sin tocar directamente el data-center.
 *
 * Clave interna: String.valueOf(location.busId) para compatibilidad con la API ICE
 * que acepta String busId en getCurrentLocation(String busId, ...).
 */
public class VisualizationServiceImpl implements sitm.mio.aplicationserver.VisualizationService {

    private static final Logger logger = LoggerFactory.getLogger(VisualizationServiceImpl.class);

    private final ConcurrentHashMap<String, sitm.mio.common.Location> currentLocations =
        new ConcurrentHashMap<>();

    @Override
    public sitm.mio.common.Location getCurrentLocation(String busId, com.zeroc.Ice.Current current)
            throws sitm.mio.common.NotFoundException {

        sitm.mio.common.Location location = currentLocations.get(busId);
        if (location == null) throw new sitm.mio.common.NotFoundException(
            "Sin posición para bus: " + busId);
        return location;
    }

    @Override
    public sitm.mio.common.Location[] getAllCurrentLocations(com.zeroc.Ice.Current current) {
        return currentLocations.values().toArray(new sitm.mio.common.Location[0]);
    }

    /** Llamado por LocationSubscriber cuando el data-center envía un push. */
    public void updateLocation(sitm.mio.common.Location location) {
        String key = String.valueOf(location.busId);
        currentLocations.put(key, location);
        logger.debug("Posición actualizada bus={} línea={} ({:.6f},{:.6f})",
            location.busId, location.lineId, location.latitude, location.longitude);
    }
}
