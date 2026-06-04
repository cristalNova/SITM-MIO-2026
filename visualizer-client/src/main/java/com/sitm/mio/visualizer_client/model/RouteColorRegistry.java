package com.sitm.mio.visualizer_client.model;

import java.util.Map;

/**
 * Asignación determinística de color por ruta.
 *
 * Las rutas conocidas del SITM-MIO tienen colores predefinidos.
 * Para rutas desconocidas se aplica el mismo hash determinístico.
 * El color de ruta se usa para la polilínea del recorrido en el mapa.
 */
public final class RouteColorRegistry {

    private static final Map<String, String> KNOWN_ROUTES = Map.of(
        "A01", "#1565C0",  // Azul
        "A02", "#C62828",  // Rojo
        "T31", "#2E7D32",  // Verde
        "P24", "#E65100",  // Naranja
        "131", "#6A1B9A",  // Púrpura
        "M70", "#00695C",  // Teal
        "B42", "#AD1457"   // Rosa
    );

    private static final String[] FALLBACK = {
        "#1565C0", "#C62828", "#2E7D32", "#E65100",
        "#6A1B9A", "#00695C", "#AD1457", "#4527A0",
        "#558B2F", "#00838F", "#BF360C", "#37474F"
    };

    private RouteColorRegistry() {}

    public static String getColor(String route) {
        if (route == null || route.isBlank() || "—".equals(route)) return FALLBACK[0];
        String known = KNOWN_ROUTES.get(route.trim());
        if (known != null) return known;
        int idx = Math.abs(route.hashCode()) % FALLBACK.length;
        return FALLBACK[idx];
    }
}
