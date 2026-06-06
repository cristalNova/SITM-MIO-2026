package com.sitm.mio.visualizer_client.view;

import javafx.concurrent.Worker;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URL;

/**
 * Envuelve el WebView de JavaFX para mostrar el mapa Leaflet.
 *
 * Problema conocido: el WebKit de JavaFX NO soporta Subresource Integrity (SRI).
 * Los atributos integrity/crossorigin en las etiquetas script/link causan que
 * el script se rechace silenciosamente, dejando L (Leaflet) undefined y map undefined.
 * Solución: map.html usa CDN sin atributos SRI.
 *
 * Al estado SUCCEEDED, verifica que Leaflet cargó realmente (isMapReady())
 * antes de habilitar el bridge y arrancar el polling del controller.
 */
public class MapView {

    private static final Logger logger = LoggerFactory.getLogger(MapView.class);

    private final WebView       webView;
    private final WebEngine     engine;
    private final LeafletBridge bridge;

    public MapView() {
        this.webView = new WebView();
        this.engine  = webView.getEngine();
        this.bridge  = new LeafletBridge(engine);

        engine.setJavaScriptEnabled(true);

        engine.setOnAlert(event ->
            logger.debug("[JS alert] {}", event.getData()));

        engine.setOnError(event ->
            logger.error("[WebView error] {}", event.getMessage()));

        // Propagar cambios de tamaño del WebView (layout JavaFX) a Leaflet.
        // El WebKit embebido en JavaFX NO dispara window.resize cuando el WebView
        // es redimensionado por el sistema de layout, por lo que Leaflet no recalcula
        // el área visible y deja tiles sin cargar (rectángulos azules/vacíos).
        // Se llama siempre (incluso si bridge no está listo) porque JavaScript valida.
        webView.widthProperty().addListener((obs, old, nw) -> {
            bridge.invalidateSize();
        });
        webView.heightProperty().addListener((obs, old, nh) -> {
            bridge.invalidateSize();
        });
    }

    /**
     * Carga map.html y activa el bridge sólo si Leaflet está realmente disponible.
     * Si el CDN no responde, el mapa mostrará un mensaje de error pero la app
     * no lanzará excepciones — el polling del controller NO arranca.
     *
     * @param onReady callback en el hilo FX cuando el mapa está funcional.
     */
    public void load(Runnable onReady) {
        engine.getLoadWorker().stateProperty().addListener((obs, oldState, newState) -> {

            if (newState == Worker.State.SUCCEEDED) {
                // Verificar que Leaflet (L) y el objeto map se inicializaron correctamente.
                // Si el CDN no cargó, L es undefined y map queda sin asignar.
                Object mapReady;
                try {
                    mapReady = engine.executeScript("isMapReady()");
                } catch (java.lang.Exception ex) {
                    mapReady = false;
                }

                if (Boolean.TRUE.equals(mapReady)) {
                    bridge.setReady(true);
                    logger.info("MapView: Leaflet y mapa inicializados correctamente.");
                    // Delay pequeño para permitir que Leaflet complete su inicialización interna.
                    // Luego invalidateSize() recalcula el área visible y fuerza la carga de tiles.
                    new Thread(() -> {
                        try {
                            Thread.sleep(50);
                            javafx.application.Platform.runLater(() -> {
                                bridge.invalidateSize();
                                if (onReady != null) onReady.run();
                            });
                        } catch (InterruptedException ignored) {}
                    }).start();
                } else {
                    logger.error("MapView: Leaflet no disponible — el CDN puede no ser accesible. " +
                        "Verifique conexión a https://unpkg.com/leaflet@1.9.4/dist/leaflet.js");
                    // bridge permanece en ready=false — no se llama onReady
                    // El polling no arranca; la vista muestra el panel de error
                }

            } else if (newState == Worker.State.FAILED) {
                logger.error("MapView: Falló la carga de map.html (verifique classpath).");
            }
        });

        URL mapUrl = getClass().getResource("/map.html");
        if (mapUrl == null) {
            logger.error("map.html no encontrado en classpath (src/main/resources/).");
            return;
        }
        engine.load(mapUrl.toExternalForm());
        logger.debug("MapView: cargando {}", mapUrl.toExternalForm());
    }

    public WebView       getWebView() { return webView; }
    public LeafletBridge getBridge()  { return bridge; }
}
