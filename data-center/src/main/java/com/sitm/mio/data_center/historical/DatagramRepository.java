package com.sitm.mio.data_center.historical;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Repositorio Hibernate para datagramas MIO completos.
 * Patrón Repository: aísla el acceso a datos del HistoricalDataManager.
 */
public class DatagramRepository implements IDatagramRepository {

    private static final Logger logger = LoggerFactory.getLogger(DatagramRepository.class);
    private static final int FLUSH_EVERY = 50;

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
     * Agrega registros por lineId y mes para estadísticas de la ruta.
     *
     * Nota: el campo speedKmh no existe en el modelo real MIO — la velocidad
     * se deriva de odometer/tiempo en análisis posteriores. Este método
     * retorna SpeedAggregation(0,0,0) cuando existen registros para indicar
     * que hay datos pero la velocidad aún no se ha calculado.
     */
    @Override
    public SpeedAggregation aggregateByRouteAndMonth(int lineId, int year, int month) {
        LocalDateTime start = LocalDateTime.of(year, month, 1, 0, 0);
        LocalDateTime end   = start.plusMonths(1);

        try (Session s = sessionFactory.openSession()) {
            Long count = s.createQuery(
                    "SELECT COUNT(d) FROM DatagramEntity d " +
                    "WHERE d.lineId = :lineId AND d.datagramDate >= :start AND d.datagramDate < :end",
                    Long.class)
                .setParameter("lineId", lineId)
                .setParameter("start",  start)
                .setParameter("end",    end)
                .getSingleResult();

            if (count == null || count == 0L) return null;
            // Velocidad no disponible sin análisis odómetro/tiempo (US05 pendiente)
            return new SpeedAggregation(0f, 0f, 0f);
        }
    }

    /**
     * Elimina registros anteriores a la fecha indicada (epoch ms).
     * Usa datagram_date para la comparación temporal.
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
