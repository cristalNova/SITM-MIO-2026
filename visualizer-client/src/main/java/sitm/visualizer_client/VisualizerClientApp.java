package com.sitm.mio.visualizer_client;

import com.sitm.mio.visualizer_client.controller.MapController;
import com.sitm.mio.visualizer_client.model.BusLocationModel;
import com.sitm.mio.visualizer_client.view.LeafletBridge;
import com.sitm.mio.visualizer_client.view.MainWindow;
import com.sitm.mio.visualizer_client.view.MapView;
import com.sitm.mio.visualizer_client.view.MapViewModel;
import com.zeroc.Ice.Communicator;
import com.zeroc.Ice.InitializationData;
import com.zeroc.Ice.Util;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Entry point del SITM-MIO CCO Monitor.
 *
 * Ciclo de vida JavaFX:
 *  1. main()   → Application.launch()
 *  2. init()   → ICE communicator + proxies (hilo Launcher, no FX)
 *  3. start()  → UI + MVC (hilo FX Application Thread)
 *  4. stop()   → cleanup ICE + controller (hilo FX)
 *
 * El cliente NO se comunica con data-center directamente (CA US10).
 * Toda la información viene del VisualizationService del aplication-server.
 *
 * Uso:
 *   ./gradlew :visualizer-client:run [--args="<host> <port>"]
 *   host: hostname del aplication-server  (default: localhost)
 *   port: puerto del aplication-server    (default: 10002)
 */
public class VisualizerClientApp extends Application {

    private static final Logger logger = LoggerFactory.getLogger(VisualizerClientApp.class);

    private Communicator communicator;
    private sitm.mio.aplicationserver.VisualizationServicePrx vizProxy;
    private sitm.mio.aplicationserver.AnalyticsServicePrx     analyticsProxy;
    private MapController mapController;

    // ── Entry point ───────────────────────────────────────────────

    public static void main(String[] args) {
        launch(args);
    }

    // ── Ciclo de vida Application ─────────────────────────────────

    @Override
    public void init() throws java.lang.Exception {
        // Hilo Launcher — NO FX thread. Inicializar ICE aquí.
        List<String> unnamed = getParameters().getUnnamed();
        String host = unnamed.size() > 0 ? unnamed.get(0) : "localhost";
        int    port = 10002;
        if (unnamed.size() > 1) {
            try { port = Integer.parseInt(unnamed.get(1)); }
            catch (NumberFormatException e) {
                logger.warn("Puerto inválido '{}', usando 10002", unnamed.get(1));
            }
        }

        InitializationData initData = new InitializationData();
        initData.properties = Util.createProperties();
        communicator = Util.initialize(initData);

        // Proxy strings correctos: category/name = AplicationServer/<ServiceName>
        String vizStr = String.format(
            "AplicationServer/VisualizationService:tcp -h %s -p %d", host, port);
        String analyticsStr = String.format(
            "AplicationServer/AnalyticsService:tcp -h %s -p %d", host, port);

        // uncheckedCast: conexión diferida al primer RPC
        vizProxy = sitm.mio.aplicationserver.VisualizationServicePrx.uncheckedCast(
            communicator.stringToProxy(vizStr));
        analyticsProxy = sitm.mio.aplicationserver.AnalyticsServicePrx.uncheckedCast(
            communicator.stringToProxy(analyticsStr));

        logger.info("ICE inicializado. Aplication Server: {}:{}", host, port);
    }

    @Override
    public void start(Stage primaryStage) throws java.lang.Exception {
        // ── Ensamblar MVC ──────────────────────────────────────────
        BusLocationModel model     = new BusLocationModel();
        MapViewModel     viewModel = new MapViewModel();
        MapView          mapView   = new MapView();
        LeafletBridge    bridge    = mapView.getBridge();

        mapController = new MapController(
            vizProxy, analyticsProxy, model, viewModel, bridge);

        // ── Cargar FXML con MainWindow como controlador ────────────
        MainWindow mainWindow = new MainWindow();
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/main.fxml"));
        loader.setController(mainWindow);
        Parent root = loader.load();

        // Inyectar dependencias DESPUÉS de que FXML haya inyectado los @FXML fields
        mainWindow.setup(viewModel, mapController, mapView);

        // ── Escena y Stage ─────────────────────────────────────────
        Scene scene = new Scene(root, 1280, 800);
        scene.getStylesheets().add(
            getClass().getResource("/styles.css").toExternalForm());

        primaryStage.setTitle("SITM-MIO — Centro de Control de Operación");
        primaryStage.setScene(scene);
        primaryStage.setMinWidth(900);
        primaryStage.setMinHeight(600);
        primaryStage.show();

        // ── Cargar mapa e iniciar polling cuando Leaflet esté listo ─
        mapView.load(mapController::start);

        logger.info("SITM-MIO CCO Monitor iniciado");
    }

    @Override
    public void stop() throws java.lang.Exception {
        logger.info("Cerrando SITM-MIO CCO Monitor...");
        if (mapController != null) mapController.stop();
        if (communicator  != null) communicator.destroy();
    }
}
