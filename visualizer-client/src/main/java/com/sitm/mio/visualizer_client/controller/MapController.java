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

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * MapController — orquesta el flujo ICE → modelo → vista.
 *
 * Responsabilidades:
 *  - Consultar VisualizationService cada 1 s (LocationService del aplication-server).
 *  - Detectar buses nuevos vs. actualizaciones de posición.
 *  - Actualizar BusLocationModel (thread-safe).
 *  - Notificar LeafletBridge y MapViewModel en hilo JavaFX.
 *
 * NO contiene código visual.
 * NO accede directamente al data-center.
 * La ruta en Leaflet se construye sobre puntos ordenados por datagramDate.
 */
public class MapController {

    private static final Logger logger = LoggerFactory.getLogger(MapController.class);
    private static final long   POLL_INTERVAL_MS = 1_000;

    private final sitm.mio.aplicationserver.VisualizationServicePrx vizService;
    private final sitm.mio.aplicationserver.AnalyticsServicePrx     analyticsService;
    private final BusLocationModel model;
    private final MapViewModel     viewModel;
    private final LeafletBridge    bridge;

    private final ScheduledExecutorService scheduler =
        Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "sitm-map-poller");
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
        logger.info("MapController detenido");
    }

    // ── Polling ───────────────────────────────────────────────────

    private void poll() {
        try {
            Location[] locations = vizService.getAllCurrentLocations();
            if (locations.length > 0) {
                // Pre-procesar en hilo background (model es thread-safe)
                String[]      ids     = new String[locations.length];
                boolean[]     isNew   = new boolean[locations.length];
                BusLocation[] locs    = new BusLocation[locations.length];
                BusMarker[]   markers = new BusMarker[locations.length];

                for (int i = 0; i < locations.length; i++) {
                    locs[i]    = BusLocation.fromIce(locations[i]);
                    ids[i]     = locs[i].busIdStr();
                    isNew[i]   = !model.containsBus(ids[i]);
                    markers[i] = model.updateAndGet(locs[i]);
                }
                Platform.runLater(() -> applyToView(locs, isNew, markers));
            }
            Platform.runLater(() ->
                viewModel.setStatus("🟢 " + model.getBusCount() + " buses en seguimiento"));
        } catch (com.zeroc.Ice.LocalException ex) {
            Platform.runLater(() ->
                viewModel.setStatus("🔴 Sin conexión (" + ex.getClass().getSimpleName() + ")"));
        } catch (java.lang.Exception ex) {
            logger.warn("Poll error: {}", ex.getMessage());
        }
    }

    private void applyToView(BusLocation[] locs, boolean[] isNew, BusMarker[] markers) {
        for (int i = 0; i < locs.length; i++) {
            viewModel.updateBus(markers[i]);

            if (isNew[i]) {
                bridge.addBusMarker(markers[i]);
            } else {
                BusLocation loc = locs[i];
                bridge.updateBusMarker(loc.busIdStr(), loc.latitude(), loc.longitude(),
                    loc.stopId(), loc.odometer(), loc.datagramDate());
            }
        }
    }

    // ── Consultas analíticas (US07 / US08) ───────────────────────

    public float queryLineSpeed(String lineId, int month) throws sitm.mio.common.NotFoundException {
        return analyticsService.getLineAverageSpeed(lineId, month);
    }

    public float queryTripEstimate(String lineId, float distKm)
            throws sitm.mio.common.NotFoundException {
        return analyticsService.estimateTripDuration(lineId, distKm);
    }
}
