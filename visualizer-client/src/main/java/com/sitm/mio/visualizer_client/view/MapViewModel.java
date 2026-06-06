package com.sitm.mio.visualizer_client.view;

import com.sitm.mio.visualizer_client.model.BusMarker;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;

import java.util.HashMap;
import java.util.Map;

/**
 * ViewModel MVC: datos observables para la UI JavaFX.
 * Todas las modificaciones DEBEN realizarse en el hilo FX.
 */
public class MapViewModel {

    // ── BusInfo — clase observable por celda en el ListView ──────

    public static class BusInfo {
        public final String busId;
        public final String busColor;
        public final StringProperty  lineId       = new SimpleStringProperty("—");
        public final StringProperty  tripId       = new SimpleStringProperty("—");
        public final StringProperty  stopId       = new SimpleStringProperty("—");
        public final StringProperty  odometer     = new SimpleStringProperty("—");
        public final StringProperty  lastUpdate   = new SimpleStringProperty("—");
        public final StringProperty  coords       = new SimpleStringProperty("—");
        public final StringProperty  currentSpeed = new SimpleStringProperty("—");
        public final StringProperty  monthlyAvg   = new SimpleStringProperty("—");
        public final BooleanProperty onMap        = new SimpleBooleanProperty(false);

        BusInfo(BusMarker marker) {
            this.busId    = marker.getBusId();
            this.busColor = marker.getBusColor();
            refresh(marker);
        }

        void refresh(BusMarker marker) {
            var loc = marker.getLastLocation();
            lineId.set("Línea " + loc.lineId());
            tripId.set("Viaje " + loc.tripId());
            stopId.set("Parada " + loc.stopId());
            odometer.set(loc.odometer() + " m");
            lastUpdate.set(loc.datagramDate() != null ? loc.datagramDate() : "—");
            coords.set(String.format("%.6f, %.6f", loc.latitude(), loc.longitude()));

            double spd = marker.getCurrentSpeedKmh();
            currentSpeed.set(spd >= 0 ? String.format("%.1f km/h", spd) : "—");

            double avg = marker.getMonthlyAvgKmh();
            monthlyAvg.set(avg >= 0 ? String.format("%.1f km/h", avg) : "—");
        }
    }

    // ── Estado observable ────────────────────────────────────────

    private final ObservableList<BusInfo> allBuses = FXCollections.observableArrayList();
    private final Map<String, BusInfo>    index    = new HashMap<>();

    public final StringProperty statusText   = new SimpleStringProperty("Conectando...");
    public final StringProperty busCountText = new SimpleStringProperty("0 buses");

    // ── API ──────────────────────────────────────────────────────

    /**
     * Añade un bus nuevo o refresca el existente.
     * @return true si el bus es nuevo
     */
    public boolean updateBus(BusMarker marker) {
        String id = marker.getBusId();
        BusInfo existing = index.get(id);
        if (existing == null) {
            BusInfo info = new BusInfo(marker);
            allBuses.add(info);
            index.put(id, info);
            busCountText.set(allBuses.size() + " bus" + (allBuses.size() == 1 ? "" : "es"));
            return true;
        }
        existing.refresh(marker);
        return false;
    }

    /**
     * Refresca todas las propiedades observables del bus indicado.
     * Llamado desde MapController cuando llega el promedio mensual de analytics.
     */
    public void refreshBusInfo(String busId, BusMarker marker) {
        BusInfo info = index.get(busId);
        if (info != null) info.refresh(marker);
    }

    /** Actualiza la propiedad onMap de la celda del ListView. */
    public void refreshOnMap(String busId, boolean onMap) {
        BusInfo info = index.get(busId);
        if (info != null) info.onMap.set(onMap);
    }

    public FilteredList<BusInfo> filteredList(StringProperty filterText) {
        FilteredList<BusInfo> filtered = new FilteredList<>(allBuses, b -> true);
        filterText.addListener((obs, old, text) ->
            filtered.setPredicate(b -> {
                if (text == null || text.isBlank()) return true;
                String lo = text.toLowerCase();
                return b.busId.contains(lo)
                    || b.lineId.get().toLowerCase().contains(lo);
            })
        );
        return filtered;
    }

    public void setStatus(String text) { statusText.set(text); }
}
