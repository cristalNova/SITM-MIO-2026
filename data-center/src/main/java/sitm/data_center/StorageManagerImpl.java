package com.sitm.mio.data_center;

import com.sitm.mio.data_center.historical.IDatagramRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * StorageManagerImpl — ICE servant for DB maintenance operations.
 * Delegates all queries to DatagramRepository.
 */
public class StorageManagerImpl implements sitm.mio.datacenter.StorageManager {

    private static final Logger logger = LoggerFactory.getLogger(StorageManagerImpl.class);

    private final IDatagramRepository repository;

    public StorageManagerImpl(IDatagramRepository repository) {
        this.repository = repository;
    }

    @Override
    public long getDatabaseSize(com.zeroc.Ice.Current current) {
        long bytes = repository.sizeBytes();
        logger.info("Database size: {} bytes", bytes);
        return bytes;
    }

    @Override
    public long getRecordCount(com.zeroc.Ice.Current current) {
        long count = repository.count();
        logger.info("Record count: {}", count);
        return count;
    }

    @Override
    public int cleanupOldRecords(long beforeTimestamp, com.zeroc.Ice.Current current)
            throws sitm.mio.common.StorageException {

        logger.info("Cleaning up records before timestamp {}", beforeTimestamp);
        try {
            int deleted = repository.deleteOlderThan(beforeTimestamp);
            logger.info("Deleted {} old records", deleted);
            return deleted;
        } catch (java.lang.Exception ex) {
            throw new sitm.mio.common.StorageException("Cleanup failed: " + ex.getMessage());
        }
    }
}
