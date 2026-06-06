package com.sitm.mio.visualizer_client.controller;

import com.sitm.mio.visualizer_client.model.BusLocation;
import com.sitm.mio.visualizer_client.model.BusLocationModel;
import com.sitm.mio.visualizer_client.model.BusMarker;
import com.sitm.mio.visualizer_client.view.LeafletBridge;
import com.sitm.mio.visualizer_client.view.MapViewModel;
import javafx.application.Platform;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import sitm.mio.common.Location;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * MapController — orquesta el flujo ICE → modelo → vista.
 *
 * Los buses se detectan y aparecen en el ListView pero NO se pintan en el mapa
 * hasta que el usuario los selecciona o presiona "Mostrar todos".
 *
 * Hilo poller (scheduler):  polling de posiciones cada 1 s.
 * Hilo analytics:           consultas a AnalyticsService bajo demanda.
 */
public class MapController {

    private static final Logger logger = LoggerFactory.getLogger(MapController.class);
    private static final long   POLL_INTERVAL_MS = 1_000;

    private final sitm.mio.aplicationserver.VisualizationServicePrx vizService;
    private final sitm.mio.aplicationserver.AnalyticsServicePrx     analyticsService;
    private final BusLocationModel model;
    private final MapViewModel     viewModel;
    private final LeafletBridge    bridge;

    private final Set<String> queriedLineMonths = ConcurrentHashMap.newKeySet();

    private final ScheduledExecutorService scheduler =
        Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "sitm-map-poller");
            t.setDaemon(true);
            return t;
        });

    private final ExecutorService analyticsExecutor =
        Executors.newFixedThreadPool(2, r -> {
            Thread t = new Thread(r, "sitm-analytics");
            t.setDaemon(true);
            return t;
        });

    public MapController(
            sitm.mio.aplicationserver.VisualizationServicePrx vizService,
            sitm.mio.aplicationserver.AnalyticsServicePrx analyticsService,
            BusLocationModel model, MapViewModel viewModel, LeafletBridge bridge) {
        this.vizService       = vizService;
        this.analyticsService = analyticsService;
        this.model            = model;
        this.viewModel        = viewModel;
        this.bridge           = bridge;
    }

    public void start() {
        scheduler.scheduleAtFixedRate(this::poll, 0, POLL_INTERVAL_MS, TimeUnit.MILLISECONDS);
        logger.info("MapController iniciado — polling cada {} ms", POLL_INTERVAL_MS);
    }

    public void stop() {
        scheduler.shutdownNow();
        analyticsExecutor.shutdownNow();
        logger.info("MapController detenido");
    }

    // ── Polling de posiciones ─────────────────────────────────────

    private void poll() {
        try {
            Location[] locations = vizService.getAllCurrentLocations();
            if (locations.length > 0) {
                BusLocation[] locs    = new BusLocation[locations.length];
                BusMarker[]   markers = new BusMarker[locations.length];
                for (int i = 0; i < locations.length; i++) {
                    locs[i]    = BusLocation.fromIce(locations[i]);
                    markers[i] = model.updateAndGet(locs[i]);
                }
                Platform.runLater(() -> applyToView(locs, markers));
            }
            int  total = model.getBusCount();
            long onMap = model.getAllMarkers().stream().filter(BusMarker::isVisible).count();
            Platform.runLater(() ->
                viewModel.setStatus("🟢 " + total + " detectados · " + onMap + " en mapa"));
        } catch (com.zeroc.Ice.LocalException ex) {
            Platform.runLater(() ->
                viewModel.setStatus("🔴 Sin conexión (" + ex.getClass().getSimpleName() + ")"));
        } catch (java.lang.Exception ex) {
            logger.warn("Poll error: {}", ex.getMessage());
        }
    }

    private void applyToView(BusLocation[] locs, BusMarker[] markers) {
        for (int i = 0; i < locs.length; i++) {
            viewModel.updateBus(markers[i]);
            queryMonthlyAvgIfNeeded(locs[i].lineId(), locs[i].datagramDate());
            // Solo refrescar el marcador Leaflet para buses que el usuario activó.
            if (markers[i].isVisible()) {
                BusLocation loc = locs[i];
                bridge.updateBusMarker(
                    loc.busIdStr(), loc.latitude(), loc.longitude(),
                    loc.stopId(), loc.odometer(), loc.datagramDate(),
                    markers[i].getCurrentSpeedKmh(), markers[i].getMonthlyAvgKmh()
                );
            }
        }
    }

    // ── Control de visibilidad (llamado desde hilo FX) ────────────

    /**
     * Muestra un bus en el mapa y centra la vista sobre él.
     * Si es la primera vez, crea el marcador Leaflet; si ya existía, lo hace visible.
     * Debe llamarse desde el hilo JavaFX Application Thread.
     */
    public void showBusOnMap(String busId) {
        BusMarker marker = model.getMarker(busId);
        if (marker == null) return;

        marker.setVisible(true);
        if (!marker.isAddedToMap()) {
            marker.markAddedToMap();
            bridge.addBusMarker(marker);
        } else {
            BusLocation loc = marker.getLastLocation();
            bridge.setBusVisible(busId, true);
            bridge.updateBusMarker(busId, loc.latitude(), loc.longitude(),
                loc.stopId(), loc.odometer(), loc.datagramDate(),
                marker.getCurrentSpeedKmh(), marker.getMonthlyAvgKmh());
        }
        bridge.focusBus(busId);
        viewModel.refreshOnMap(busId, true);
    }

    /**
     * Muestra todos los buses detectados en el mapa.
     * Debe llamarse desde el hilo JavaFX Application Thread.
     */
    public void showAllBuses() {
        for (BusMarker marker : model.getAllMarkers()) {
            marker.setVisible(true);
            if (!marker.isAddedToMap()) {
                marker.markAddedToMap();
                bridge.addBusMarker(marker);
            } else {
                BusLocation loc = marker.getLastLocation();
                bridge.setBusVisible(marker.getBusId(), true);
                bridge.updateBusMarker(marker.getBusId(), loc.latitude(), loc.longitude(),
                    loc.stopId(), loc.odometer(), loc.datagramDate(),
                    marker.getCurrentSpeedKmh(), marker.getMonthlyAvgKmh());
            }
            viewModel.refreshOnMap(marker.getBusId(), true);
        }
    }

    /**
     * Oculta todos los buses del mapa (los marcadores se conservan en Leaflet).
     * Debe llamarse desde el hilo JavaFX Application Thread.
     */
    public void hideAllBuses() {
        for (BusMarker marker : model.getAllMarkers()) {
            marker.setVisible(false);
            if (marker.isAddedToMap()) {
                bridge.setBusVisible(marker.getBusId(), false);
            }
            viewModel.refreshOnMap(marker.getBusId(), false);
        }
    }

    // ── Consulta de velocidad promedio mensual (US07) ─────────────

    private void queryMonthlyAvgIfNeeded(int lineId, String datagramDate) {
        if (datagramDate == null || datagramDate.length() < 7) return;
        String month    = datagramDate.substring(0, 7);
        String cacheKey = lineId + "-" + month;
        if (queriedLineMonths.add(cacheKey)) {
            analyticsExecutor.submit(() -> fetchAndApplyMonthlyAvg(lineId, month, cacheKey));
        }
    }

    private void fetchAndApplyMonthlyAvg(int lineId, String month, String cacheKey) {
        try {
            double avgKmh = analyticsService.getMonthlyAverageSpeed(lineId, month);
            logger.info("Vel. promedio línea={} mes={}: {} km/h", lineId, month, avgKmh);
            for (BusMarker m : model.getAllMarkers()) {
                if (m.getLastLocation().lineId() == lineId) {
                    m.setMonthlyAvgSpeed(avgKmh);
                }
            }
            Platform.runLater(() -> {
                for (BusMarker m : model.getAllMarkers()) {
                    if (m.getLastLocation().lineId() == lineId) {
                        viewModel.refreshBusInfo(m.getBusId(), m);
                        if (m.isVisible()) {
                            BusLocation loc = m.getLastLocation();
                            bridge.updateBusMarker(
                                m.getBusId(), loc.latitude(), loc.longitude(),
                                loc.stopId(), loc.odometer(), loc.datagramDate(),
                                m.getCurrentSpeedKmh(), m.getMonthlyAvgKmh());
                        }
                    }
                }
            });
        } catch (sitm.mio.common.NotFoundException ex) {
            logger.debug("Sin datos mensuales línea={} mes={}", lineId, month);
            queriedLineMonths.remove(cacheKey);
        } catch (java.lang.Exception ex) {
            logger.warn("Analytics query falló línea={} mes={}: {}", lineId, month, ex.getMessage());
            queriedLineMonths.remove(cacheKey);
        }
    }

    public float queryLineSpeed(String lineId, int month) throws sitm.mio.common.NotFoundException {
        return analyticsService.getLineAverageSpeed(lineId, month);
    }

    public float queryTripEstimate(String lineId, float distKm)
            throws sitm.mio.common.NotFoundException {
        return analyticsService.estimateTripDuration(lineId, distKm);
    }
}
