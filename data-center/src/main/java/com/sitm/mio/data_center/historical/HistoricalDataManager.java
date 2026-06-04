package com.sitm.mio.data_center.historical;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Orchestrates persistence of datagrams to PostgreSQL.
 *
 * Patterns applied:
 *  - ThreadPool: a fixed pool handles individual persist tasks asynchronously.
 *  - Separable Dependencies: swapping the underlying DatagramRepository does not
 *    affect any other component.
 */
public class HistoricalDataManager {

    private static final Logger logger = LoggerFactory.getLogger(HistoricalDataManager.class);

    private final IDatagramRepository repository;
    private final ExecutorService threadPool;

    public HistoricalDataManager(IDatagramRepository repository) {
        this.repository = repository;
        this.threadPool = Executors.newFixedThreadPool(4, r -> {
            Thread t = new Thread(r, "historical-dm-worker");
            t.setDaemon(true);
            return t;
        });
    }

    /**
     * Submits a single datagram for asynchronous persistence.
     * The calling thread is never blocked.
     */
    public void persist(sitm.mio.common.Datagram datagram) {
        DatagramEntity entity = DatagramEntity.fromSlice(datagram);
        threadPool.submit(() -> {
            try {
                repository.save(entity);
            } catch (java.lang.Exception ex) {
                logger.error("Worker failed persisting datagram for bus {}: {}",
                    datagram.busId, ex.getMessage());
            }
        });
    }

    /**
     * Converts and persists a batch synchronously within the calling worker thread.
     * Called by AsyncDatagramSender which already runs on a background thread.
     */
    public void persistBatch(sitm.mio.common.Datagram[] datagrams) {
        List<DatagramEntity> entities = new ArrayList<>(datagrams.length);
        for (sitm.mio.common.Datagram d : datagrams) {
            entities.add(DatagramEntity.fromSlice(d));
        }
        try {
            repository.saveBatch(entities);
        } catch (java.lang.Exception ex) {
            logger.error("Batch persist failed for {} datagrams: {}", datagrams.length, ex.getMessage());
        }
    }

    public IDatagramRepository getRepository() {
        return repository;
    }

    public void shutdown() {
        threadPool.shutdown();
        try {
            if (!threadPool.awaitTermination(10, TimeUnit.SECONDS)) {
                threadPool.shutdownNow();
            }
        } catch (InterruptedException ie) {
            threadPool.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
