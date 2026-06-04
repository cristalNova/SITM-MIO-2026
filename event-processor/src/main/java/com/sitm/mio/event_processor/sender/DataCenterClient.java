package com.sitm.mio.event_processor.sender;

import com.zeroc.Ice.Communicator;
import com.zeroc.Ice.ObjectPrx;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * DataCenterClient — subcomponente `datagram-sender`.
 *
 * Encapsula la creación y validación del proxy ICE hacia el ArchiveService
 * del Data Center. Aplicación del patrón Proxy: el resto del event-processor
 * no conoce ni el host, ni el puerto, ni la identidad ICE del servicio remoto.
 */
public class DataCenterClient {

    private static final Logger logger = LoggerFactory.getLogger(DataCenterClient.class);

    private final sitm.mio.datacenter.ArchiveServicePrx proxy;

    /**
     * @param communicator ICE communicator ya inicializado.
     * @param host         Host donde escucha el Data Center.
     * @param port         Puerto del Data Center (por defecto 10001).
     */
    public DataCenterClient(Communicator communicator, String host, int port) {
        // Identity format: category/name
        // DataCenterApp registra Identity(name="ArchiveService", category="DataCenter")
        // → proxy string correcto: "DataCenter/ArchiveService:tcp -h host -p port"
        String proxyStr = String.format(
            "DataCenter/ArchiveService:tcp -h %s -p %d", host, port);
        logger.info("Connecting to DataCenter ArchiveService at {}:{}", host, port);

        // uncheckedCast no hace llamada de red — la conexión real ocurre en el primer RPC.
        // Esto permite que el event-processor arranque aunque el data-center no esté listo aún.
        ObjectPrx base = communicator.stringToProxy(proxyStr);
        proxy = sitm.mio.datacenter.ArchiveServicePrx.uncheckedCast(base);
        logger.info("DataCenter ArchiveService proxy creado (conexión diferida hasta el primer RPC)");
    }

    public sitm.mio.datacenter.ArchiveServicePrx getProxy() {
        return proxy;
    }
}
