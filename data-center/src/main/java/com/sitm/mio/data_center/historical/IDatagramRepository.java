package com.sitm.mio.data_center.historical;

import java.util.List;

/**
 * Contrato de acceso a datos para datagramas.
 *
 * Patrón Separable Dependencies: desacopla HistoricalDataManager,
 * ReportProviderImpl y StorageManagerImpl de la implementación concreta
 * (Hibernate/PostgreSQL o en-memoria). Permite sustituir la capa de
 * persistencia sin modificar la lógica de negocio.
 */
public interface IDatagramRepository {

    void save(DatagramEntity entity);

    void saveBatch(List<DatagramEntity> entities);

    long count();

    long sizeBytes();

    /** Retorna null si no hay datos para el período solicitado. */
    DatagramRepository.SpeedAggregation aggregateByRouteAndMonth(int route, int year, int month);

    /**
     * Distancia histórica promedio entre dos paradas de una línea (metros).
     * Retorna -1f si no hay datos históricos suficientes.
     */
    float getStopDistance(int lineId, int originStop, int destinationStop);

    int deleteOlderThan(long beforeTimestampMs);
}
