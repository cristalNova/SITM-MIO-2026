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

    /**
     * Agrega un bus nuevo con marcador + polilínea de ruta.
     * Pasa velocidad instantánea y promedio mensual al popup del mapa.
     */
    public void addBusMarker(BusMarker marker) {
        var loc = marker.getLastLocation();
        exec("addBusMarker('%s',%f,%f,'%s',%d,%d,%d,%d,'%s','%s','%s',%f,%f)",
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
            esc(marker.getRouteColor()),
            marker.getCurrentSpeedKmh(),
            marker.getMonthlyAvgKmh());
    }

    /**
     * Mueve el marcador existente, extiende la polilínea y actualiza velocidades
     * en el popup. NO recrea el marcador.
     *
     * @param speedKmh     velocidad instantánea (Δodometer/Δtime). -1 si no disponible.
     * @param monthlyAvgKmh velocidad promedio mensual de la línea. -1 si no disponible.
     */
    public void updateBusMarker(String busId, double lat, double lon,
                                int stopId, int odometer, String datagramDate,
                                double speedKmh, double monthlyAvgKmh) {
        exec("updateBusMarker('%s',%f,%f,%d,%d,'%s',%f,%f)",
            esc(busId), lat, lon, stopId, odometer,
            esc(datagramDate != null ? datagramDate : "—"),
            speedKmh, monthlyAvgKmh);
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

    /**
     * Fuerza a Leaflet a recalcular el tamaño del contenedor y recargar los tiles.
     * Se ejecuta incluso si el mapa no está completamente listo (JavaScript valida).
     */
    public void invalidateSize() {
        String script = "if(typeof invalidateSize === 'function') invalidateSize();";
        if (Platform.isFxApplicationThread()) {
            safeRun(script);
        } else {
            Platform.runLater(() -> safeRun(script));
        }
    }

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
            String msg = e.getMessage();
            // Si el contexto JS se reinició (recarga de página), resetear ready para
            // evitar tormentas de ReferenceError hasta que el mapa vuelva a estar listo.
            if (msg != null && msg.contains("Can't find variable")) {
                logger.warn("Contexto JS perdido — reseteando bridge. Script: '{}...'",
                    script.length() > 60 ? script.substring(0, 60) : script);
                ready = false;
            } else {
                logger.warn("JS error '{}...': {}",
                    script.length() > 60 ? script.substring(0, 60) : script, msg);
            }
        } catch (java.lang.Exception e) {
            logger.warn("executeScript error: {}", e.getMessage());
        }
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("'", "\\'");
    }
}
