package com.sitm.mio.event_processor;

import com.sitm.mio.event_processor.filtering.EventFilter;
import com.sitm.mio.event_processor.sender.AsyncDatagramSender;
import com.sitm.mio.event_processor.sender.DataCenterClient;
import com.zeroc.Ice.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * EventProcessorApp — entry point para el Event Processor.
 *
 * Startup sequence:
 *  1. Inicializar ICE Communicator.
 *  2. Crear DataCenterClient (proxy hacia ArchiveService del Data Center).
 *  3. Crear y arrancar AsyncDatagramSender (cola Producer-Consumer).
 *  4. Crear EventFilter (subcomponente filtering).
 *  5. Registrar DatagramReceiverImpl con las dependencias inyectadas.
 *  6. Activar adaptador y esperar solicitudes.
 *
 * Parámetros de arranque (todos opcionales):
 *   args[0] = puerto propio          (default 10000)
 *   args[1] = host del Data Center   (default localhost)
 *   args[2] = puerto del Data Center (default 10001)
 */
public class EventProcessorApp {

    private static final Logger logger = LoggerFactory.getLogger(EventProcessorApp.class);

    public static void main(String[] args) {
        Communicator communicator = null;
        AsyncDatagramSender sender = null;
        try {
            // --- 1. ICE runtime ---
            InitializationData initData = new InitializationData();
            initData.properties = Util.createProperties();
            initData.properties.setProperty("Ice.ThreadPool.Server.SizeMax", "50");
            initData.properties.setProperty("Ice.ThreadPool.Server.SizeWarn", "40");
            communicator = Util.initialize(initData);

            int  ownPort  = resolvePort(args, 0, 8081);
            String dcHost = args.length > 1 ? args[1] : "localhost";
            int  dcPort   = resolvePort(args, 2, 10001);

            // --- 2. Data Center connection ---
            DataCenterClient dcClient = new DataCenterClient(communicator, dcHost, dcPort);

            // --- 3. Async sender (Producer-Consumer) ---
            sender = new AsyncDatagramSender(dcClient.getProxy());
            sender.start();

            // --- 4. Event filter ---
            EventFilter filter = new EventFilter();

            // --- 5. Register ICE servant ---
            ObjectAdapter adapter = communicator.createObjectAdapterWithEndpoints(
                "EventProcessorAdapter", "default -p " + ownPort);

            DatagramReceiverImpl receiver = new DatagramReceiverImpl(sender, filter);
            Identity id = new Identity("DatagramReceiver", "EventProcessor");
            adapter.add(receiver, id);

            adapter.activate();

            logger.info("Event Processor started on port {}", ownPort);
            logger.info("Routing datagrams to DataCenter at {}:{}", dcHost, dcPort);

            communicator.waitForShutdown();

        } catch (java.lang.Exception e) {
            logger.error("Fatal error starting Event Processor", e);
            System.exit(1);
        } finally {
            if (sender != null) sender.stop();
            if (communicator != null) {
                try { communicator.destroy(); } catch (java.lang.Exception ignored) {}
            }
        }
    }

    private static int resolvePort(String[] args, int index, int defaultPort) {
        if (args.length > index) {
            try {
                return Integer.parseInt(args[index]);
            } catch (NumberFormatException e) {
                logger.warn("Invalid port at args[{}]: '{}', using default {}", index, args[index], defaultPort);
            }
        }
        return defaultPort;
    }
}
