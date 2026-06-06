package com.sitm.mio.aplication_server.analytics;

import java.time.YearMonth;

/**
 * Clave de caché para resultados de analítica mensual.
 * Combina lineId + YearMonth para identificar unívocamente un período por línea.
 *
 * Patrón DTO: objeto de valor inmutable sin lógica de negocio.
 */
public record AnalyticsKey(int lineId, YearMonth yearMonth) {}
