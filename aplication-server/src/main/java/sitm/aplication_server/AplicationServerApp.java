package com.sitm.mio.aplication_server;

import com.sitm.mio.aplication_server.travel.TravelEstimationServiceImpl;
import com.sitm.mio.aplication_server.visualization.LocationSubscriber;
import com.zeroc.Ice.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * AplicationServerApp — entry point del Aplication Server.
 *
 * Startup sequence:
 *  1. Inicializar ICE communicator.
 *  2. Construir proxy ReportProvider hacia el data-center (para analítica US07/US08).
 *  3. Crear servants: VisualizationService, UserService, AnalyticsService,
 *     TravelEstimationService.
 *  4. Activar adaptador principal (puerto 10002).
 *  5. Crear adaptador de callbacks (puerto 10003) para push del data-center (US06).
 *  6. Registrar LocationSubscriber con MonitoringService del data-center.
 *
 * Parámetros de arranque (todos opcionales):
 *   args[0] = puerto propio          (default 10002)
 *   args[1] = host del Data Center   (default localhost)
 *   args[2] = puerto del Data Center (default 10001)
 *   args[3] = puerto callback        (default 10003)
 */
public class AplicationServerApp {

    private static final Logger logger = LoggerFactory.getLogger(AplicationServerApp.class);

    public static void main(String[] args) {
        Communicator communicator = null;
        try {
            // --- 1. ICE runtime ---
            InitializationData initData = new InitializationData();
            initData.properties = Util.createProperties();
            initData.properties.setProperty("Ice.ThreadPool.Server.SizeMax", "100");
            communicator = Util.initialize(initData);

            int    ownPort      = resolvePort(args, 0, 10002);
            String dcHost       = args.length > 1 ? args[1] : "localhost";
            int    dcPort       = resolvePort(args, 2, 10001);
            int    callbackPort = resolvePort(args, 3, 10003);

            // --- 2. Proxy hacia ReportProvider del data-center (US07 / US08) ---
            sitm.mio.datacenter.ReportProviderPrx reportProvider =
                buildReportProviderProxy(communicator, dcHost, dcPort);

            // --- 3. Servants de negocio ---
            VisualizationServiceImpl   vizService          = new VisualizationServiceImpl();
            UserServiceImpl            userService         = new UserServiceImpl();
            AnalyticsServiceImpl       analyticsService    = new AnalyticsServiceImpl(reportProvider);
            TravelEstimationServiceImpl travelService      = new TravelEstimationServiceImpl(
                analyticsService, reportProvider);

            // --- 4. Adaptador principal: servicios para el visualizer-client ---
            ObjectAdapter mainAdapter = communicator.createObjectAdapterWithEndpoints(
                "AplicationServerAdapter", "default -p " + ownPort);

            mainAdapter.add(vizService,       new Identity("VisualizationService",    "AplicationServer"));
            mainAdapter.add(userService,      new Identity("UserService",             "AplicationServer"));
            mainAdapter.add(analyticsService, new Identity("AnalyticsService",        "AplicationServer"));
            mainAdapter.add(travelService,    new Identity("TravelEstimationService", "AplicationServer"));
            mainAdapter.activate();

            logger.info("Aplication Server iniciado en puerto {}", ownPort);
            logger.info("Servicios: VisualizationService | UserService | AnalyticsService | TravelEstimationService");

            // --- 5. Adaptador de callbacks: para recibir push del data-center ---
            ObjectAdapter callbackAdapter = communicator.createObjectAdapterWithEndpoints(
                "LocationCallbackAdapter", "default -p " + callbackPort);

            LocationSubscriber subscriber = new LocationSubscriber(vizService);
            callbackAdapter.add(subscriber, new Identity("LocationSubscriber", "AplicationServer"));
            callbackAdapter.activate();

            // --- 6. Registrar suscriptor con el MonitoringService del data-center ---
            registerWithDataCenter(communicator, callbackAdapter, dcHost, dcPort);

            communicator.waitForShutdown();

        } catch (java.lang.Exception e) {
            logger.error("Fatal error starting Aplication Server", e);
            System.exit(1);
        } finally {
            if (communicator != null) {
                try { communicator.destroy(); } catch (java.lang.Exception ignored) {}
            }
        }
    }

    /**
     * Crea el proxy ICE hacia ReportProvider del data-center.
     * Si el data-center no está disponible, retorna un proxy unchecked que fallará
     * en el momento de la llamada (lazy connection).
     */
    private static sitm.mio.datacenter.ReportProviderPrx buildReportProviderProxy(
            Communicator communicator, String dcHost, int dcPort) {
        String proxyStr = String.format(
            "DataCenter/ReportProvider:tcp -h %s -p %d", dcHost, dcPort);
        return sitm.mio.datacenter.ReportProviderPrx.uncheckedCast(
            communicator.stringToProxy(proxyStr));
    }

    /**
     * Conecta al MonitoringService del data-center y registra LocationSubscriber
     * para recibir notificaciones push (patrón Observer ICE, US06).
     */
    private static void registerWithDataCenter(Communicator communicator,
                                               ObjectAdapter callbackAdapter,
                                               String dcHost, int dcPort) {
        try {
            String proxyStr = String.format(
                "DataCenter/MonitoringService:tcp -h %s -p %d", dcHost, dcPort);
            sitm.mio.datacenter.MonitoringServicePrx monitoringService =
                sitm.mio.datacenter.MonitoringServicePrx.uncheckedCast(
                    communicator.stringToProxy(proxyStr));

            sitm.mio.datacenter.MonitoringSubscriberPrx subscriberProxy =
                sitm.mio.datacenter.MonitoringSubscriberPrx.uncheckedCast(
                    callbackAdapter.createProxy(
                        new Identity("LocationSubscriber", "AplicationServer")));

            monitoringService.subscribe(subscriberProxy);

            sitm.mio.common.Location[] initial = monitoringService.getAllCurrentLocations();
            logger.info("Suscriptor registrado con Data Center. Cache inicial: {} buses", initial.length);

        } catch (com.zeroc.Ice.LocalException ex) {
            logger.warn("Data Center no disponible al iniciar ({}). " +
                "El cache de ubicaciones se poblará cuando lleguen datagramas.",
                ex.getClass().getSimpleName());
        } catch (java.lang.Exception ex) {
            logger.warn("No se pudo registrar con Data Center: {}", ex.getMessage());
        }
    }

    private static int resolvePort(String[] args, int idx, int defaultPort) {
        if (args.length > idx) {
            try { return Integer.parseInt(args[idx]); }
            catch (NumberFormatException ignored) {}
        }
        return defaultPort;
    }
}
