package com.sitm.mio.data_center;

import com.sitm.mio.data_center.historical.HistoricalDataManager;
import com.sitm.mio.data_center.recent.RecentDataManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * ArchiveServiceImpl — servant ICE que recibe datagramas MIO completos.
 *
 * Delega a:
 *  - RecentDataManager: cache en memoria + notificación Observer (posición actual).
 *  - HistoricalDataManager: persistencia asíncrona en PostgreSQL.
 *
 * Validación: busId > 0 (entero positivo en el modelo MIO real).
 */
public class ArchiveServiceImpl implements sitm.mio.datacenter.ArchiveService {

    private static final Logger logger = LoggerFactory.getLogger(ArchiveServiceImpl.class);

    private final HistoricalDataManager historical;
    private final RecentDataManager     recent;

    public ArchiveServiceImpl(HistoricalDataManager historical, RecentDataManager recent) {
        this.historical = historical;
        this.recent     = recent;
    }

    @Override
    public void storeDatagram(sitm.mio.common.Datagram d, com.zeroc.Ice.Current current)
            throws sitm.mio.common.StorageException {

        if (d == null || d.busId <= 0) {
            throw new sitm.mio.common.StorageException(
                "busId inválido: " + (d == null ? "null" : d.busId));
        }
        try {
            recent.update(d);
            historical.persist(d);
            logger.debug("Datagrama aceptado bus={} línea={} viaje={}", d.busId, d.lineId, d.tripId);
        } catch (java.lang.Exception ex) {
            logger.error("storeDatagram falló bus={}: {}", d.busId, ex.getMessage());
            throw new sitm.mio.common.StorageException("Storage error: " + ex.getMessage());
        }
    }

    @Override
    public void storeDatagramBatch(sitm.mio.common.Datagram[] datagrams, com.zeroc.Ice.Current current)
            throws sitm.mio.common.StorageException {

        if (datagrams == null || datagrams.length == 0) return;
        try {
            for (sitm.mio.common.Datagram d : datagrams) recent.update(d);
            historical.persistBatch(datagrams);
            logger.info("Batch de {} datagramas aceptado", datagrams.length);
        } catch (java.lang.Exception ex) {
            logger.error("storeDatagramBatch falló: {}", ex.getMessage());
            throw new sitm.mio.common.StorageException("Batch storage error: " + ex.getMessage());
        }
    }

    @Override
    public sitm.mio.common.Datagram[] getRecentData(String busId, int limit, com.zeroc.Ice.Current current)
            throws sitm.mio.common.NotFoundException {

        sitm.mio.common.Datagram latest = recent.getLatest(busId);
        return new sitm.mio.common.Datagram[]{latest};
    }

    public RecentDataManager getRecentDataManager() { return recent; }
}
