package com.sitm.mio.data_center.monitoring;

import com.sitm.mio.data_center.recent.RecentDataManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Servant ICE para MonitoringService.
 *
 * Patrón Observer sobre ICE (push-based):
 *  - Se registra como LocationUpdateListener en RecentDataManager (in-process).
 *  - Cuando llega un nuevo datagrama, notifica a cada suscriptor remoto
 *    via AMI (onLocationUpdateAsync) sin bloquear el hilo de recepción.
 *  - Si un suscriptor falla repetidamente se elimina automáticamente.
 *
 * Subcomponente: recent-data-manager (bridge hacia aplication-server).
 */
public class MonitoringServiceImpl implements sitm.mio.datacenter.MonitoringService {

    private static final Logger logger = LoggerFactory.getLogger(MonitoringServiceImpl.class);

    private final RecentDataManager recentDataManager;
    private final CopyOnWriteArrayList<sitm.mio.datacenter.MonitoringSubscriberPrx> subscribers =
        new CopyOnWriteArrayList<>();

    public MonitoringServiceImpl(RecentDataManager recentDataManager) {
        this.recentDataManager = recentDataManager;

        // Bridge: cuando RecentDataManager actualiza una posición, notifica a todos
        // los suscriptores ICE registrados mediante callbacks AMI asíncronos.
        recentDataManager.addListener(location -> {
            if (subscribers.isEmpty()) return;
            for (sitm.mio.datacenter.MonitoringSubscriberPrx sub : subscribers) {
                sub.onLocationUpdateAsync(location)
                   .whenComplete((r, ex) -> {
                       if (ex != null) {
                           logger.warn("Subscriber callback failed [{}] — removing dead proxy: {}",
                               ex.getClass().getSimpleName(), sub);
                           subscribers.remove(sub);
                       }
                   });
            }
        });
        logger.info("MonitoringServiceImpl initialized — bridge to RecentDataManager active");
    }

    @Override
    public void subscribe(sitm.mio.datacenter.MonitoringSubscriberPrx subscriber,
                          com.zeroc.Ice.Current current) {
        subscribers.add(subscriber);
        logger.info("Suscriptor ICE registrado. Total activos: {}", subscribers.size());
    }

    @Override
    public void unsubscribe(sitm.mio.datacenter.MonitoringSubscriberPrx subscriber,
                            com.zeroc.Ice.Current current) {
        subscribers.remove(subscriber);
        logger.info("Suscriptor ICE eliminado. Total activos: {}", subscribers.size());
    }

    /**
     * Retorna una instantánea de todas las últimas posiciones conocidas.
     * Permite que los suscriptores recién conectados hagan una carga inicial.
     */
    @Override
    public sitm.mio.common.Location[] getAllCurrentLocations(com.zeroc.Ice.Current current) {
        sitm.mio.common.Datagram[] datagrams = recentDataManager.getAllLatest();
        sitm.mio.common.Location[] locations = new sitm.mio.common.Location[datagrams.length];
        for (int i = 0; i < datagrams.length; i++) {
            sitm.mio.common.Datagram d = datagrams[i];
            locations[i] = new sitm.mio.common.Location(
                d.busId, d.lineId, d.tripId, d.stopId, d.odometer,
                d.datagramDate, d.latitude, d.longitude, System.currentTimeMillis());
        }
        return locations;
    }
}
