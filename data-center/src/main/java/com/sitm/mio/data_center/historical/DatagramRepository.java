package com.sitm.mio.data_center.historical;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Repositorio Hibernate para datagramas MIO completos.
 *
 * Patrones aplicados:
 *  - Repository: aísla el acceso a datos del HistoricalDataManager.
 *  - Separable Dependencies: IDatagramRepository permite sustituir esta
 *    implementación sin afectar la lógica de negocio.
 */
public class DatagramRepository implements IDatagramRepository {

    private static final Logger logger = LoggerFactory.getLogger(DatagramRepository.class);
    private static final int    FLUSH_EVERY = 50;

    private final SessionFactory sessionFactory;

    public DatagramRepository(SessionFactory sessionFactory) {
        this.sessionFactory = sessionFactory;
    }

    @Override
    public void save(DatagramEntity entity) {
        Transaction tx = null;
        try (Session session = sessionFactory.openSession()) {
            tx = session.beginTransaction();
            session.persist(entity);
            tx.commit();
        } catch (java.lang.Exception ex) {
            if (tx != null) tx.rollback();
            logger.error("Fallo persisting bus={}: {}", entity.getBusId(), ex.getMessage());
            throw new RuntimeException("DB insert failed", ex);
        }
    }

    @Override
    public void saveBatch(List<DatagramEntity> entities) {
        if (entities.isEmpty()) return;
        Transaction tx = null;
        try (Session session = sessionFactory.openSession()) {
            tx = session.beginTransaction();
            for (int i = 0; i < entities.size(); i++) {
                session.persist(entities.get(i));
                if ((i + 1) % FLUSH_EVERY == 0) { session.flush(); session.clear(); }
            }
            session.flush();
            tx.commit();
            logger.debug("Batch de {} datagramas persistido", entities.size());
        } catch (java.lang.Exception ex) {
            if (tx != null) tx.rollback();
            logger.error("Batch insert falló: {}", ex.getMessage());
            throw new RuntimeException("Batch DB insert failed", ex);
        }
    }

    @Override
    public long count() {
        try (Session s = sessionFactory.openSession()) {
            return s.createQuery("SELECT COUNT(d) FROM DatagramEntity d", Long.class)
                    .getSingleResult();
        }
    }

    @Override
    public long sizeBytes() {
        try (Session s = sessionFactory.openSession()) {
            Object r = s.createNativeQuery(
                "SELECT pg_total_relation_size('datagram')", Long.class).getSingleResult();
            return ((Number) r).longValue();
        } catch (java.lang.Exception ex) {
            logger.warn("No se pudo obtener tamaño de tabla: {}", ex.getMessage());
            return -1L;
        }
    }

    /**
     * Calcula la velocidad promedio mensual usando Δodometer / Δtime por viaje.
     *
     * Regla de negocio US07:
     *  Para cada tripId en el período, obtiene primer y último datagrama.
     *  speed_kmh = (Δodometer_metros / Δtime_segundos) × 3.6
     *  Se filtra: Δtime > 0, Δodometer ≥ 0, 0 < speed < 200 km/h.
     *  La velocidad de la línea es el promedio de todos los viajes válidos.
     *
     * Se usa SQL nativo por compatibilidad con funciones PostgreSQL de ventana
     * y extracción de epoch temporal.
     */
    @Override
    public SpeedAggregation aggregateByRouteAndMonth(int lineId, int year, int month) {
        LocalDateTime start = LocalDateTime.of(year, month, 1, 0, 0);
        LocalDateTime end   = start.plusMonths(1);

        // CTE trip_bounds: primer y último odómetro/fecha por viaje.
        // CTE trip_speeds: velocidad en km/h por viaje.
        // Resultado: promedio, máximo, mínimo de velocidades válidas.
        String sql = """
            WITH trip_bounds AS (
                SELECT trip_id,
                       MIN(odometer)      AS first_odom,
                       MAX(odometer)      AS last_odom,
                       MIN(datagram_date) AS first_date,
                       MAX(datagram_date) AS last_date
                FROM datagram
                WHERE line_id      = :lineId
                  AND datagram_date >= :start
                  AND datagram_date  < :end
                  AND odometer      >= 0
                  AND trip_id       >  0
                GROUP BY trip_id
                HAVING COUNT(*) >= 2
            ),
            trip_speeds AS (
                SELECT
                    CASE
                        WHEN EXTRACT(EPOCH FROM (last_date - first_date)) > 0
                         AND (last_odom - first_odom) >= 0
                        THEN CAST(last_odom - first_odom AS float8)
                             / EXTRACT(EPOCH FROM (last_date - first_date)) * 3.6
                        ELSE NULL
                    END AS speed_kmh
                FROM trip_bounds
            )
            SELECT CAST(COALESCE(AVG(speed_kmh), 0) AS float4) AS avg_speed,
                   CAST(COALESCE(MAX(speed_kmh), 0) AS float4) AS max_speed,
                   CAST(COALESCE(MIN(speed_kmh), 0) AS float4) AS min_speed
            FROM trip_speeds
            WHERE speed_kmh > 0 AND speed_kmh < 200
            """;

        try (Session s = sessionFactory.openSession()) {
            Object[] row = s.createNativeQuery(sql, Object[].class)
                .setParameter("lineId", lineId)
                .setParameter("start",  Timestamp.valueOf(start))
                .setParameter("end",    Timestamp.valueOf(end))
                .getSingleResult();

            if (row == null || row[0] == null) return null;
            float avg = ((Number) row[0]).floatValue();
            if (avg <= 0f) return null;
            float max = ((Number) row[1]).floatValue();
            float min = ((Number) row[2]).floatValue();
            logger.info("Velocidad línea={} {}/{}: avg={}  max={}  min={} km/h",
                lineId, year, month, avg, max, min);
            return new SpeedAggregation(avg, max, min);
        } catch (java.lang.Exception ex) {
            logger.error("aggregateByRouteAndMonth falló línea={} {}/{}: {}",
                lineId, year, month, ex.getMessage());
            return null;
        }
    }

    /**
     * Distancia histórica promedio (metros) entre dos paradas de una línea.
     *
     * Por cada tripId donde aparezcan ambas paradas, toma el odómetro mínimo
     * registrado en cada una y calcula Δodometer = odomDestino - odomOrigen.
     * Solo considera trayectos donde destino > origen (dirección correcta).
     *
     * Retorna -1f si no hay datos suficientes (US08 reporta "no disponible").
     */
    @Override
    public float getStopDistance(int lineId, int originStop, int destinationStop) {
        if (originStop == destinationStop) return 0f;

        String sql = """
            WITH origin_odoms AS (
                SELECT trip_id, MIN(odometer) AS origin_odometer
                FROM datagram
                WHERE line_id = :lineId AND stop_id = :originStop AND odometer >= 0
                GROUP BY trip_id
            ),
            dest_odoms AS (
                SELECT trip_id, MIN(odometer) AS dest_odometer
                FROM datagram
                WHERE line_id = :lineId AND stop_id = :destStop AND odometer >= 0
                GROUP BY trip_id
            )
            SELECT CAST(AVG(d.dest_odometer - o.origin_odometer) AS float4) AS avg_dist
            FROM origin_odoms o
            JOIN dest_odoms d ON o.trip_id = d.trip_id
            WHERE d.dest_odometer > o.origin_odometer
            """;

        try (Session s = sessionFactory.openSession()) {
            Float result = s.createNativeQuery(sql, Float.class)
                .setParameter("lineId",      lineId)
                .setParameter("originStop",  originStop)
                .setParameter("destStop",    destinationStop)
                .getSingleResult();

            if (result == null) return -1f;
            float dist = result;
            logger.info("Distancia paradas línea={} {}→{}: {} m", lineId, originStop, destinationStop, dist);
            return dist;
        } catch (java.lang.Exception ex) {
            logger.error("getStopDistance falló línea={} {}→{}: {}",
                lineId, originStop, destinationStop, ex.getMessage());
            return -1f;
        }
    }

    /**
     * Elimina registros anteriores a la fecha indicada (epoch ms).
     */
    @Override
    public int deleteOlderThan(long beforeTimestampMs) {
        LocalDateTime before =
            java.time.LocalDateTime.ofInstant(
                Instant.ofEpochMilli(beforeTimestampMs),
                java.time.ZoneOffset.UTC);
        Transaction tx = null;
        try (Session s = sessionFactory.openSession()) {
            tx = s.beginTransaction();
            int deleted = s.createMutationQuery(
                "DELETE FROM DatagramEntity d WHERE d.datagramDate < :before")
                .setParameter("before", before)
                .executeUpdate();
            tx.commit();
            return deleted;
        } catch (java.lang.Exception ex) {
            if (tx != null) tx.rollback();
            logger.error("Cleanup falló: {}", ex.getMessage());
            throw new RuntimeException("Cleanup failed", ex);
        }
    }

    public record SpeedAggregation(float avgSpeed, float maxSpeed, float minSpeed) {}
}
