package com.sitm.mio.aplication_server.visualization;

import com.sitm.mio.aplication_server.VisualizationServiceImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Subcomponente visualization del aplication-server.
 *
 * Patrón Observer (ICE push callback):
 *  Implementa el servant MonitoringSubscriber definido en DataCenter.ice.
 *  El data-center llama a onLocationUpdate() vía AMI cada vez que un bus
 *  actualiza su posición. Este servant actualiza el cache en VisualizationServiceImpl
 *  de forma inmediata (< 1 segundo), garantizando el CA de US06.
 *
 * El visualizer-client consume VisualizationService sin conocer que la fuente
 * real es el data-center (Proxy Cache + Separable Dependencies).
 */
public class LocationSubscriber implements sitm.mio.datacenter.MonitoringSubscriber {

    private static final Logger logger = LoggerFactory.getLogger(LocationSubscriber.class);

    private final VisualizationServiceImpl vizService;

    public LocationSubscriber(VisualizationServiceImpl vizService) {
        this.vizService = vizService;
    }

    @Override
    public void onLocationUpdate(sitm.mio.common.Location location, com.zeroc.Ice.Current current) {
        vizService.updateLocation(location);
        logger.debug("Push recibido — bus {} en ({:.6f}, {:.6f})",
            location.busId, location.latitude, location.longitude);
    }
}
