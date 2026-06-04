package com.sitm.mio.visualizer_client.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Historial ordenado de posiciones GPS de un bus durante la sesión activa.
 *
 * Los puntos se agregan en orden de llegada. La ruta dibujada en Leaflet
 * debe construirse sobre esta secuencia, ordenada por datagramDate para
 * reflejar el recorrido cronológico real del bus.
 *
 * Limitado a MAX_POINTS para no consumir memoria ilimitada.
 */
public class RoutePath {

    private static final int MAX_POINTS = 500;

    public static class RoutePoint {
        public final double lat;
        public final double lon;
        public final String datagramDate;  // para ordenamiento cronológico

        RoutePoint(double lat, double lon, String datagramDate) {
            this.lat = lat;
            this.lon = lon;
            this.datagramDate = datagramDate;
        }
    }

    private final String busId;
    private final List<RoutePoint> points = new ArrayList<>();

    public RoutePath(String busId) {
        this.busId = busId;
    }

    public void addPoint(double lat, double lon, String datagramDate) {
        if (points.size() >= MAX_POINTS) points.remove(0);
        points.add(new RoutePoint(lat, lon, datagramDate));
    }

    /** Puntos ordenados cronológicamente por datagramDate. */
    public List<RoutePoint> getPointsSorted() {
        List<RoutePoint> sorted = new ArrayList<>(points);
        sorted.sort((a, b) -> {
            if (a.datagramDate == null && b.datagramDate == null) return 0;
            if (a.datagramDate == null) return -1;
            if (b.datagramDate == null) return 1;
            return a.datagramDate.compareTo(b.datagramDate);
        });
        return Collections.unmodifiableList(sorted);
    }

    public int    size()    { return points.size(); }
    public String getBusId(){ return busId; }
}
