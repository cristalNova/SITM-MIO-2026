package com.sitm.mio.visualizer_client.view;

import com.sitm.mio.visualizer_client.controller.MapController;
import com.sitm.mio.visualizer_client.model.BusMarker;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Controlador FXML de la ventana principal del CCO Monitor.
 * Subcomponente: view (visualizer-client).
 *
 * Patrón MVC:
 *  - Lee del MapViewModel (datos observables).
 *  - Delega acciones al MapController.
 *  - No contiene lógica de negocio ni llamadas ICE.
 *
 * El FXML inyecta los campos @FXML durante loader.load().
 * El método setup() conecta el ViewModel y el Controller DESPUÉS de la inyección.
 */
public class MainWindow {

    private static final Logger logger = LoggerFactory.getLogger(MainWindow.class);

    // ── FXML injections ──────────────────────────────────────────
    @FXML private Label      lblStatus;
    @FXML private Label      lblBusCount;
    @FXML private Label      lblCoords;
    @FXML private TextField  tfFilter;
    @FXML private ListView<MapViewModel.BusInfo> lvBuses;
    @FXML private StackPane  mapContainer;
    @FXML private Button     btnResetView;
    @FXML private Button     btnFitAll;

    // ── Dependencias externas (inyectadas vía setup()) ───────────
    private MapViewModel viewModel;
    private MapController controller;
    private MapView      mapView;

    // ── Lifecycle FXML ───────────────────────────────────────────

    @FXML
    void initialize() {
        // Llamado automáticamente por FXMLLoader — dependencias aún no disponibles.
        // El wiring real ocurre en setup().
    }

    /**
     * Conecta el ViewModel, Controller y MapView al árbol de componentes FXML.
     * Debe llamarse desde VisualizerClientApp.start() DESPUÉS de loader.load().
     */
    public void setup(MapViewModel vm, MapController ctrl, MapView mv) {
        this.viewModel  = vm;
        this.controller = ctrl;
        this.mapView    = mv;

        bindViewModel();
        setupBusList();
        injectMapView();
    }

    // ── Setup interno ─────────────────────────────────────────────

    private void bindViewModel() {
        // Estado en toolbar y barra inferior
        lblStatus.textProperty().bind(viewModel.statusText);
        lblBusCount.textProperty().bind(viewModel.busCountText);

        // Barra de coords como status secundario
        lblCoords.textProperty().bind(viewModel.statusText);
    }

    private void setupBusList() {
        // Lista filtrada ligada al TextField de búsqueda
        FilteredList<MapViewModel.BusInfo> filtered =
            viewModel.filteredList(tfFilter.textProperty());

        lvBuses.setItems(filtered);
        lvBuses.setCellFactory(lv -> new BusListCell());

        // Selección en lista → centrar mapa en el bus
        lvBuses.getSelectionModel().selectedItemProperty().addListener((obs, old, sel) -> {
            if (sel != null) {
                mapView.getBridge().focusBus(sel.busId);
                logger.debug("Focus en bus: {}", sel.busId);
            }
        });

        // Doble click en lista → centra y enfoca
        lvBuses.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                var sel = lvBuses.getSelectionModel().getSelectedItem();
                if (sel != null) mapView.getBridge().focusBus(sel.busId);
            }
        });

        // Placeholder cuando no hay buses
        lvBuses.setPlaceholder(new Label("Sin buses activos\nEsperando datos..."));
    }

    private void injectMapView() {
        WebViewWrapper wvWrapper = new WebViewWrapper(mapView.getWebView());
        mapContainer.getChildren().add(wvWrapper);
    }

    // ── Acciones FXML ────────────────────────────────────────────

    @FXML
    void onResetView() {
        mapView.getBridge().resetView();
        lvBuses.getSelectionModel().clearSelection();
    }

    @FXML
    void onFitAll() {
        mapView.getBridge().fitAllBuses();
        lvBuses.getSelectionModel().clearSelection();
    }

    // ── Celda personalizada del ListView ────────────────────────

    /**
     * Celda MIO: ● color | Bus ID | Línea + Viaje | Odómetro + Fecha.
     */
    private static class BusListCell extends ListCell<MapViewModel.BusInfo> {

        private final HBox   card     = new HBox(10);
        private final Circle dot      = new Circle(6);
        private final VBox   textBox  = new VBox(3);
        private final Label  lblId    = new Label();
        private final Label  lblLine  = new Label();
        private final HBox   footer   = new HBox(8);
        private final Label  lblOdm   = new Label();
        private final Label  lblDate  = new Label();

        BusListCell() {
            lblId.getStyleClass().add("bus-card-id");
            lblLine.getStyleClass().add("bus-card-route");
            lblOdm.getStyleClass().add("bus-card-speed");
            lblDate.getStyleClass().add("bus-card-update");

            footer.getChildren().addAll(lblOdm, lblDate);
            textBox.getChildren().addAll(lblId, lblLine, footer);
            textBox.setAlignment(Pos.CENTER_LEFT);

            VBox dotBox = new VBox(dot);
            dotBox.setAlignment(Pos.CENTER);

            card.getStyleClass().add("bus-card");
            card.getChildren().addAll(dotBox, textBox);
            card.setAlignment(Pos.CENTER_LEFT);
        }

        @Override
        protected void updateItem(MapViewModel.BusInfo item, boolean empty) {
            super.updateItem(item, empty);

            lblId.textProperty().unbind();
            lblLine.textProperty().unbind();
            lblOdm.textProperty().unbind();
            lblDate.textProperty().unbind();

            if (empty || item == null) { setGraphic(null); return; }

            try { dot.setFill(Color.web(item.busColor)); }
            catch (Exception ignored) { dot.setFill(Color.STEELBLUE); }

            lblId.setText("Bus " + item.busId);
            lblLine.textProperty().bind(item.lineId.concat(" · ").concat(item.tripId));
            lblOdm.textProperty().bind(item.odometer.map(o -> "🛣 " + o));
            lblDate.textProperty().bind(item.lastUpdate.map(d -> "🕐 " + d));

            setGraphic(card);
        }
    }

    /**
     * Envuelve el WebView para que ocupe todo el StackPane disponible.
     */
    private static class WebViewWrapper extends Region {
        private final javafx.scene.web.WebView wv;

        WebViewWrapper(javafx.scene.web.WebView wv) {
            this.wv = wv;
            getChildren().add(wv);
        }

        @Override
        protected void layoutChildren() {
            wv.resize(getWidth(), getHeight());
            wv.relocate(0, 0);
        }
    }
}
