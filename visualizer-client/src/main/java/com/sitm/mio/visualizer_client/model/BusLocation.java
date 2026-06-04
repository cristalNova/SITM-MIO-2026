package com.sitm.mio.visualizer_client.model;

/**
 * Posición enriquecida de un bus derivada del datagrama MIO real.
 * Incluye todos los campos que el visualizador necesita mostrar.
 * Coordenadas ya en formato decimal (calculadas por event-processor).
 */
public record BusLocation(
    int    busId,
    int    lineId,
    int    tripId,
    int    stopId,
    int    odometer,
    String datagramDate,
    double latitude,
    double longitude,
    long   timestamp
) {
    /** Convierte desde el struct ICE Location que proviene del aplication-server. */
    public static BusLocation fromIce(sitm.mio.common.Location loc) {
        return new BusLocation(
            loc.busId,
            loc.lineId,
            loc.tripId,
            loc.stopId,
            loc.odometer,
            loc.datagramDate,
            loc.latitude,
            loc.longitude,
            loc.timestamp
        );
    }

    /** Clave String para usar como key en mapas Java. */
    public String busIdStr() {
        return String.valueOf(busId);
    }
}
