package com.sitm.mio.visualizer_client.model;

/**
 * Asignación determinística de color por busId.
 *
 * Patrón: color = palette[abs(hash(busId)) % palette.length]
 * La asignación es estable: el mismo busId siempre obtiene el mismo color.
 * Los colores son oscuros y de alto contraste para ser legibles sobre el mapa.
 */
public final class BusColorRegistry {

    private static final String[] PALETTE = {
        "#1A237E",  // Azul marino
        "#4A148C",  // Morado oscuro
        "#880E4F",  // Rosa intenso
        "#B71C1C",  // Rojo oscuro
        "#BF360C",  // Naranja oscuro
        "#1B5E20",  // Verde oscuro
        "#006064",  // Teal oscuro
        "#0D47A1",  // Azul real
        "#4E342E",  // Marrón oscuro
        "#37474F",  // Gris azulado
        "#311B92",  // Violeta oscuro
        "#33691E",  // Verde oliva
    };

    private BusColorRegistry() {}

    public static String getColor(String busId) {
        if (busId == null || busId.isBlank()) return PALETTE[0];
        int idx = Math.abs(busId.hashCode()) % PALETTE.length;
        return PALETTE[idx];
    }
}
