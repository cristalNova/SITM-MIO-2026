package com.sitm.mio.visualizer_client.view;

import com.sitm.mio.visualizer_client.controller.MapController;
import javafx.beans.binding.Bindings;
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
 *
 * Patrón MVC:
 *  - Lee del MapViewModel (datos observables).
 *  - Delega acciones al MapController.
 *  - No contiene lógica de negocio ni llamadas ICE.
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
    @FXML private Button     btnShowAll;
    @FXML private Button     btnHideAll;

    // ── Dependencias externas ────────────────────────────────────
    private MapViewModel  viewModel;
    private MapController controller;
    private MapView       mapView;

    @FXML
    void initialize() {}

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
        lblStatus.textProperty().bind(viewModel.statusText);
        lblBusCount.textProperty().bind(viewModel.busCountText);
        lblCoords.textProperty().bind(viewModel.statusText);
    }

    private void setupBusList() {
        FilteredList<MapViewModel.BusInfo> filtered =
            viewModel.filteredList(tfFilter.textProperty());

        lvBuses.setItems(filtered);
        lvBuses.setCellFactory(lv -> new BusListCell());

        // Selección → mostrar el bus en el mapa y centrar la vista.
        lvBuses.getSelectionModel().selectedItemProperty().addListener((obs, old, sel) -> {
            if (sel != null) {
                controller.showBusOnMap(sel.busId);
                logger.debug("Bus seleccionado: {}", sel.busId);
            }
        });

        // Clic sobre el mismo bus ya seleccionado → refoco sin cambio de selección.
        lvBuses.setOnMouseClicked(e -> {
            var sel = lvBuses.getSelectionModel().getSelectedItem();
            if (sel != null) controller.showBusOnMap(sel.busId);
        });

        lvBuses.setPlaceholder(new Label(
            "Sin buses detectados\nEsperando datos del servidor..."));
    }

    private void injectMapView() {
        WebViewWrapper wvWrapper = new WebViewWrapper(mapView.getWebView());
        mapContainer.getChildren().add(wvWrapper);
    }

    // ── Acciones FXML ────────────────────────────────────────────

    @FXML void onResetView() {
        mapView.getBridge().resetView();
        lvBuses.getSelectionModel().clearSelection();
    }

    @FXML void onFitAll() {
        mapView.getBridge().fitAllBuses();
        lvBuses.getSelectionModel().clearSelection();
    }

    @FXML void onShowAll() {
        controller.showAllBuses();
    }

    @FXML void onHideAll() {
        controller.hideAllBuses();
        lvBuses.getSelectionModel().clearSelection();
    }

    // ── Celda del ListView ────────────────────────────────────────

    private static class BusListCell extends ListCell<MapViewModel.BusInfo> {

        private final HBox   card       = new HBox(10);
        private final Circle dot        = new Circle(6);
        private final VBox   textBox    = new VBox(2);
        private final Label  lblId      = new Label();
        private final Label  lblLine    = new Label();
        private final HBox   speedRow   = new HBox(10);
        private final Label  lblSpeed   = new Label();
        private final Label  lblMonthly = new Label();
        private final HBox   footer     = new HBox(8);
        private final Label  lblOdm     = new Label();
        private final Label  lblDate    = new Label();

        BusListCell() {
            lblId.getStyleClass().add("bus-card-id");
            lblLine.getStyleClass().add("bus-card-route");
            lblSpeed.getStyleClass().add("bus-card-speed");
            lblMonthly.getStyleClass().add("bus-card-speed");
            lblOdm.getStyleClass().add("bus-card-speed");
            lblDate.getStyleClass().add("bus-card-update");

            speedRow.getChildren().addAll(lblSpeed, lblMonthly);
            footer.getChildren().addAll(lblOdm, lblDate);
            textBox.getChildren().addAll(lblId, lblLine, speedRow, footer);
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
            lblSpeed.textProperty().unbind();
            lblMonthly.textProperty().unbind();
            lblOdm.textProperty().unbind();
            lblDate.textProperty().unbind();

            if (empty || item == null) { setGraphic(null); return; }

            try { dot.setFill(Color.web(item.busColor)); }
            catch (Exception ignored) { dot.setFill(Color.STEELBLUE); }

            // Indicador 📍 junto al ID cuando el bus está pintado en el mapa.
            String idBase = "Bus " + item.busId;
            lblId.textProperty().bind(
                Bindings.when(item.onMap).then(idBase + "  📍").otherwise(idBase)
            );
            lblLine.textProperty().bind(item.lineId.concat(" · ").concat(item.tripId));
            lblSpeed.textProperty().bind(item.currentSpeed.map(s -> "🚀 " + s));
            lblMonthly.textProperty().bind(item.monthlyAvg.map(s -> "📊 " + s + "/mes"));
            lblOdm.textProperty().bind(item.odometer.map(o -> "🛣 " + o));
            lblDate.textProperty().bind(item.lastUpdate.map(d -> "🕐 " + d));

            setGraphic(card);
        }
    }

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
