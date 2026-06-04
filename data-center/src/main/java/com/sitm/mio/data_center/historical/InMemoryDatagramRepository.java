package com.sitm.mio.data_center.historical;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

/**
 * Implementación en memoria de IDatagramRepository (Null Object / fallback).
 * Permite que el Data Center arranque sin PostgreSQL (útil en desarrollo).
 * Los datos no persisten al reiniciar el proceso.
 */
public class InMemoryDatagramRepository implements IDatagramRepository {

    private static final Logger logger = LoggerFactory.getLogger(InMemoryDatagramRepository.class);

    private final List<DatagramEntity> store = new CopyOnWriteArrayList<>();

    @Override
    public void save(DatagramEntity entity) {
        store.add(entity);
        logger.debug("[in-memory] bus={} línea={}", entity.getBusId(), entity.getLineId());
    }

    @Override
    public void saveBatch(List<DatagramEntity> entities) {
        store.addAll(entities);
        logger.debug("[in-memory] batch={} datagramas", entities.size());
    }

    @Override
    public long count() {
        return store.size();
    }

    @Override
    public long sizeBytes() {
        return store.size() * 200L;  // estimado ~200 bytes/entidad
    }

    @Override
    public DatagramRepository.SpeedAggregation aggregateByRouteAndMonth(int lineId, int year, int month) {
        LocalDateTime start = LocalDateTime.of(year, month, 1, 0, 0);
        LocalDateTime end   = start.plusMonths(1);

        long count = store.stream()
            .filter(e -> e.getLineId() == lineId
                      && e.getDatagramDate() != null
                      && !e.getDatagramDate().isBefore(start)
                      && e.getDatagramDate().isBefore(end))
            .count();

        if (count == 0) return null;
        return new DatagramRepository.SpeedAggregation(0f, 0f, 0f);
    }

    @Override
    public int deleteOlderThan(long beforeTimestampMs) {
        LocalDateTime before = LocalDateTime.ofInstant(
            Instant.ofEpochMilli(beforeTimestampMs), ZoneOffset.UTC);
        List<DatagramEntity> toRemove = store.stream()
            .filter(e -> e.getDatagramDate() != null && e.getDatagramDate().isBefore(before))
            .collect(Collectors.toList());
        store.removeAll(toRemove);
        return toRemove.size();
    }
}
