package com.sitm.mio.data_center.historical;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
        return store.size() * 200L;
    }

    @Override
    public DatagramRepository.SpeedAggregation aggregateByRouteAndMonth(int lineId, int year, int month) {
        LocalDateTime start = LocalDateTime.of(year, month, 1, 0, 0);
        LocalDateTime end   = start.plusMonths(1);

        // Agrupa por tripId y calcula Δodometer / Δtime igual que el SQL del DatagramRepository.
        Map<Integer, LocalDateTime> firstDate = new HashMap<>();
        Map<Integer, LocalDateTime> lastDate  = new HashMap<>();
        Map<Integer, Integer>       firstOdom = new HashMap<>();
        Map<Integer, Integer>       lastOdom  = new HashMap<>();

        for (DatagramEntity e : store) {
            if (e.getLineId() != lineId || e.getOdometer() < 0
                    || e.getTripId() <= 0 || e.getDatagramDate() == null) continue;
            LocalDateTime dt = e.getDatagramDate();
            if (dt.isBefore(start) || !dt.isBefore(end)) continue;

            int trip = e.getTripId();
            int odom = e.getOdometer();

            firstDate.merge(trip, dt, (a, b) -> a.isBefore(b) ? a : b);
            lastDate.merge(trip,  dt, (a, b) -> a.isAfter(b)  ? a : b);
            firstOdom.merge(trip, odom, Math::min);
            lastOdom.merge(trip,  odom, Math::max);
        }

        double sumSpeed = 0;
        double maxSpeed = 0;
        double minSpeed = Double.MAX_VALUE;
        int    valid    = 0;

        for (int trip : firstDate.keySet()) {
            long deltaOdom = (long) lastOdom.get(trip) - firstOdom.get(trip);
            long deltaSecs = java.time.Duration.between(firstDate.get(trip), lastDate.get(trip)).getSeconds();
            if (deltaSecs <= 0 || deltaOdom < 0) continue;
            double kmh = (deltaOdom / (double) deltaSecs) * 3.6;
            if (kmh <= 0 || kmh >= 200) continue;
            sumSpeed += kmh;
            maxSpeed = Math.max(maxSpeed, kmh);
            minSpeed = Math.min(minSpeed, kmh);
            valid++;
        }

        if (valid == 0) return null;
        float avg = (float) (sumSpeed / valid);
        return new DatagramRepository.SpeedAggregation(avg, (float) maxSpeed, (float) minSpeed);
    }

    @Override
    public float getStopDistance(int lineId, int originStop, int destinationStop) {
        if (originStop == destinationStop) return 0f;

        Map<Integer, Integer> originOdometers = new HashMap<>();
        Map<Integer, Integer> destOdometers   = new HashMap<>();

        for (DatagramEntity e : store) {
            if (e.getLineId() != lineId || e.getOdometer() < 0 || e.getTripId() <= 0) continue;
            if (e.getStopId() == originStop) {
                originOdometers.merge(e.getTripId(), e.getOdometer(), Math::min);
            }
            if (e.getStopId() == destinationStop) {
                destOdometers.merge(e.getTripId(), e.getOdometer(), Math::min);
            }
        }

        double sum   = 0;
        int    count = 0;
        for (Map.Entry<Integer, Integer> entry : originOdometers.entrySet()) {
            Integer destOdom = destOdometers.get(entry.getKey());
            if (destOdom != null && destOdom > entry.getValue()) {
                sum += (destOdom - entry.getValue());
                count++;
            }
        }

        if (count == 0) return -1f;
        return (float) (sum / count);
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
