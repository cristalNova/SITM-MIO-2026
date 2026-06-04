package com.sitm.mio.data_center;

import com.sitm.mio.data_center.historical.DatagramRepository;
import com.sitm.mio.data_center.historical.IDatagramRepository;
import com.sitm.mio.data_center.historical.InMemoryDatagramRepository;
import com.sitm.mio.data_center.historical.HistoricalDataManager;
import com.sitm.mio.data_center.monitoring.MonitoringServiceImpl;
import com.sitm.mio.data_center.recent.RecentDataManager;
import com.zeroc.Ice.*;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * DataCenterApp — entry point for the Data Center service.
 *
 * Startup sequence:
 *  1. Build Hibernate SessionFactory (reads hibernate.cfg.xml; resolves env-var placeholders).
 *  2. Wire the dependency graph: SessionFactory → Repository → Managers → ICE servants.
 *  3. Register ICE servants and start accepting requests.
 */
public class DataCenterApp {

    private static final Logger logger = LoggerFactory.getLogger(DataCenterApp.class);

    public static void main(String[] args) {
        Communicator communicator = null;
        SessionFactory sessionFactory = null;
        HistoricalDataManager historicalDataManager = null;

        try {
            // --- 1. Repositorio de datos (PostgreSQL con fallback en-memoria) ---
            IDatagramRepository repository = buildRepository();
            historicalDataManager = new HistoricalDataManager(repository);
            RecentDataManager recentDataManager = new RecentDataManager();

            // --- 2. ICE runtime ---
            InitializationData initData = new InitializationData();
            initData.properties = Util.createProperties();
            initData.properties.setProperty("Ice.ThreadPool.Server.SizeMax", "50");
            communicator = com.zeroc.Ice.Util.initialize(initData);

            int port = resolvePort(args);

            ObjectAdapter adapter = communicator.createObjectAdapterWithEndpoints(
                "DataCenterAdapter", "default -p " + port);

            // --- 3. ICE servants ---
            ArchiveServiceImpl archiveService    = new ArchiveServiceImpl(historicalDataManager, recentDataManager);
            ReportProviderImpl reportProvider    = new ReportProviderImpl(repository);
            StorageManagerImpl storageManager    = new StorageManagerImpl(repository);
            MonitoringServiceImpl monitoringService = new MonitoringServiceImpl(recentDataManager);

            adapter.add(archiveService,    new Identity("ArchiveService",    "DataCenter"));
            adapter.add(reportProvider,    new Identity("ReportProvider",    "DataCenter"));
            adapter.add(storageManager,    new Identity("StorageManager",    "DataCenter"));
            adapter.add(monitoringService, new Identity("MonitoringService", "DataCenter"));

            adapter.activate();

            logger.info("Data Center started on port {}", port);
            logger.info("Services: ArchiveService | ReportProvider | StorageManager | MonitoringService");

            communicator.waitForShutdown();

        } catch (java.lang.Exception e) {
            logger.error("Fatal error starting Data Center", e);
            System.exit(1);
        } finally {
            if (historicalDataManager != null) historicalDataManager.shutdown();
            if (communicator != null) {
                try { communicator.destroy(); } catch (java.lang.Exception ignored) {}
            }
            if (sessionFactory != null) {
                try { sessionFactory.close(); } catch (java.lang.Exception ignored) {}
            }
        }
    }

    /**
     * Intenta construir un repositorio respaldado por PostgreSQL/Hibernate.
     * Si la conexión falla (DB no disponible), registra la advertencia y
     * retorna una implementación en memoria (Null Object / Separable Dependencies).
     * Esto permite que el Data Center arranque y opere en modo de prueba
     * sin requerir infraestructura de base de datos.
     */
    private static IDatagramRepository buildRepository() {
        try {
            SessionFactory sf = buildSessionFactory();
            logger.info("PostgreSQL conectado — usando DatagramRepository (Hibernate)");
            return new DatagramRepository(sf);
        } catch (java.lang.Exception ex) {
            logger.warn("PostgreSQL no disponible ({}). Usando repositorio en memoria — los datos NO persisten.", ex.getMessage());
            return new InMemoryDatagramRepository();
        }
    }

    private static SessionFactory buildSessionFactory() {
        Configuration cfg = new Configuration().configure();
        substituteEnvProperty(cfg, "hibernate.hikari.dataSource.serverName",   "DB_HOST", "10.147.19.38");
        substituteEnvProperty(cfg, "hibernate.hikari.dataSource.portNumber",   "DB_PORT", "5432");
        substituteEnvProperty(cfg, "hibernate.hikari.dataSource.databaseName", "DB_NAME", "sitm");
        substituteEnvProperty(cfg, "hibernate.hikari.dataSource.user",         "DB_USER", "sitm");
        substituteEnvProperty(cfg, "hibernate.hikari.dataSource.password",     "DB_PASS", "sitmMio");
        return cfg.buildSessionFactory();
    }

    private static void substituteEnvProperty(Configuration cfg, String propKey,
                                               String envVar, String defaultVal) {
        String envVal = System.getenv(envVar);
        if (envVal != null && !envVal.isBlank()) {
            cfg.setProperty(propKey, envVal);
        } else {
            // Keep default from cfg if it isn't the placeholder pattern
            String current = cfg.getProperty(propKey);
            if (current == null || current.startsWith("${")) {
                cfg.setProperty(propKey, defaultVal);
            }
        }
    }

    private static int resolvePort(String[] args) {
        int port = 10001;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                logger.warn("Invalid port argument '{}', using default {}", args[0], port);
            }
        }
        return port;
    }
}
