package com.sitm.mio.aplication_server.travel;

/**
 * Clave de caché para distancias históricas entre paradas.
 * Identifica unívocamente el par (lineId, originStop, destinationStop).
 *
 * Patrón DTO: objeto de valor inmutable, seguro como clave de Map.
 */
public record StopDistanceKey(int lineId, int originStop, int destinationStop) {}
