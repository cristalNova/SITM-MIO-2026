package com.sitm.mio.visualizer_client.model;

/**
 * Estado completo de un bus en el mapa, incluyendo colores y ruta histórica.
 * El busId se guarda como String para usar como clave en mapas Java.
 */
public class BusMarker {

    private final String    busId;       // String.valueOf(int busId)
    private final String    busColor;
    private final String    routeColor;
    private final RoutePath path;
    private volatile BusLocation lastLocation;
    private volatile boolean visible = true;

    public BusMarker(String busId, BusLocation initial) {
        this.busId         = busId;
        this.busColor      = BusColorRegistry.getColor(busId);
        this.routeColor    = RouteColorRegistry.getColor(String.valueOf(initial.lineId()));
        this.lastLocation  = initial;
        this.path          = new RoutePath(busId);
        this.path.addPoint(initial.latitude(), initial.longitude(), initial.datagramDate());
    }

    public void updateLocation(BusLocation location) {
        this.lastLocation = location;
        this.path.addPoint(location.latitude(), location.longitude(), location.datagramDate());
    }

    public String      getBusId()        { return busId; }
    public String      getBusColor()     { return busColor; }
    public String      getRouteColor()   { return routeColor; }
    public RoutePath   getPath()         { return path; }
    public BusLocation getLastLocation() { return lastLocation; }
    public boolean     isVisible()       { return visible; }
    public void        setVisible(boolean v) { this.visible = v; }
}
