package com.sitm.mio.visualizer_client.view;

import com.sitm.mio.visualizer_client.model.BusMarker;
import javafx.application.Platform;
import javafx.scene.web.WebEngine;
import netscape.javascript.JSException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Bridge Java ↔ JavaScript para el mapa Leaflet.
 * Todas las llamadas a engine.executeScript() se garantizan en el hilo FX.
 * Los strings se escapan para evitar errores de sintaxis JavaScript.
 */
public class LeafletBridge {

    private static final Logger logger = LoggerFactory.getLogger(LeafletBridge.class);

    private final WebEngine engine;
    private volatile boolean ready = false;

    public LeafletBridge(WebEngine engine) {
        this.engine = engine;
    }

    public void setReady(boolean ready) {
        this.ready = ready;
        if (ready) logger.info("LeafletBridge: mapa listo");
    }

    public boolean isReady() { return ready; }

    // ── API de mapa ──────────────────────────────────────────────

    /** Agrega un bus nuevo con marcador + polilínea de ruta. */
    public void addBusMarker(BusMarker marker) {
        var loc = marker.getLastLocation();
        exec("addBusMarker('%s',%f,%f,'%s',%d,%d,%d,%d,'%s','%s','%s')",
            esc(marker.getBusId()),
            loc.latitude(),
            loc.longitude(),
            esc(marker.getBusColor()),
            loc.lineId(),
            loc.tripId(),
            loc.stopId(),
            loc.odometer(),
            esc(loc.datagramDate() != null ? loc.datagramDate() : "—"),
            esc(marker.getBusColor()),
            esc(marker.getRouteColor()));
    }

    /** Mueve el marcador existente y extiende la polilínea. NO recrea el marcador. */
    public void updateBusMarker(String busId, double lat, double lon,
                                int stopId, int odometer, String datagramDate) {
        exec("updateBusMarker('%s',%f,%f,%d,%d,'%s')",
            esc(busId), lat, lon, stopId, odometer, esc(datagramDate != null ? datagramDate : "—"));
    }

    /** Centra el mapa en el bus y abre su popup. */
    public void focusBus(String busId) {
        exec("focusBus('%s')", esc(busId));
    }

    public void setBusVisible(String busId, boolean visible) {
        exec("setBusVisible('%s',%b)", esc(busId), visible);
    }

    public void resetView()   { exec("resetView()"); }
    public void fitAllBuses() { exec("fitAllBuses()"); }
    public void clearAll()    { exec("clearAll()"); }

    // ── Ejecución interna ────────────────────────────────────────

    private void exec(String fmt, Object... args) {
        if (!ready) return;
        String script = String.format(fmt, args);
        if (Platform.isFxApplicationThread()) {
            safeRun(script);
        } else {
            Platform.runLater(() -> safeRun(script));
        }
    }

    private void safeRun(String script) {
        try {
            engine.executeScript(script);
        } catch (JSException e) {
            logger.warn("JS error '{}...': {}", script.length() > 60 ? script.substring(0, 60) : script, e.getMessage());
        } catch (java.lang.Exception e) {
            logger.warn("executeScript error: {}", e.getMessage());
        }
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("'", "\\'");
    }
}
