package com.sitm.mio.visualizer_client.model;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/**
 * Estado completo de un bus en el mapa: posición, ruta histórica y velocidades.
 *
 * Velocidades mantenidas:
 *  - currentSpeedKmh: velocidad instantánea calculada entre actualizaciones
 *    consecutivas usando Δodometer / Δtime (datagramDate). Se actualiza cada
 *    vez que llega una nueva posición del mismo viaje.
 *  - monthlyAvgKmh: velocidad promedio mensual de la línea, consultada al
 *    AnalyticsService y propagada por el MapController.
 */
public class BusMarker {

    private static final DateTimeFormatter DATE_FMT =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final String    busId;
    private final String    busColor;
    private final String    routeColor;
    private final RoutePath path;

    private volatile BusLocation lastLocation;
    private volatile boolean     visible          = false; // user-controlled: show on map
    private volatile boolean     addedToMap       = false; // bridge.addBusMarker was called
    private volatile double      currentSpeedKmh  = -1;
    private volatile double      monthlyAvgKmh    = -1;

    public BusMarker(String busId, BusLocation initial) {
        this.busId        = busId;
        this.busColor     = BusColorRegistry.getColor(busId);
        this.routeColor   = RouteColorRegistry.getColor(String.valueOf(initial.lineId()));
        this.lastLocation = initial;
        this.path         = new RoutePath(busId);
        this.path.addPoint(initial.latitude(), initial.longitude(), initial.datagramDate());
    }

    /**
     * Actualiza la posición y recalcula la velocidad instantánea.
     *
     * Fórmula: speed = (Δodometer_metros / Δtime_segundos) × 3.6 km/h
     *
     * Si Δodometer < 0 (el bus cruzó una parada y el odómetro se reinició),
     * se mantiene la velocidad previa para evitar mostrar datos incorrectos.
     * Se descarta si la velocidad resultante > 120 km/h (irreal para MIO urbano).
     */
    public void updateLocation(BusLocation newLoc) {
        BusLocation prev = this.lastLocation;

        if (prev != null) {
            long prevMs = parseEpochMs(prev.datagramDate());
            long newMs  = parseEpochMs(newLoc.datagramDate());
            long deltaMs = newMs - prevMs;
            int  deltaOdom = newLoc.odometer() - prev.odometer();

            if (deltaMs > 0 && deltaOdom >= 0) {
                double kmh = (deltaOdom / (deltaMs / 1000.0)) * 3.6;
                if (kmh >= 0 && kmh <= 120) {
                    this.currentSpeedKmh = kmh;
                }
            }
            // deltaOdom < 0 → el bus pasó por una parada; conservar velocidad previa.
        }

        this.lastLocation = newLoc;
        this.path.addPoint(newLoc.latitude(), newLoc.longitude(), newLoc.datagramDate());
    }

    /** Establece la velocidad promedio mensual de la línea (propagada por MapController). */
    public void setMonthlyAvgSpeed(double kmh) {
        this.monthlyAvgKmh = kmh;
    }

    public String      getBusId()            { return busId; }
    public String      getBusColor()         { return busColor; }
    public String      getRouteColor()       { return routeColor; }
    public RoutePath   getPath()             { return path; }
    public BusLocation getLastLocation()     { return lastLocation; }
    public boolean     isVisible()           { return visible; }
    public void        setVisible(boolean v) { this.visible = v; }
    public boolean     isAddedToMap()        { return addedToMap; }
    public void        markAddedToMap()      { this.addedToMap = true; }
    public double      getCurrentSpeedKmh()  { return currentSpeedKmh; }
    public double      getMonthlyAvgKmh()    { return monthlyAvgKmh; }

    private static long parseEpochMs(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) return -1;
        try {
            return LocalDateTime.parse(dateStr.trim(), DATE_FMT)
                                .toEpochSecond(ZoneOffset.UTC) * 1000L;
        } catch (java.lang.Exception ex) {
            return -1;
        }
    }
}
