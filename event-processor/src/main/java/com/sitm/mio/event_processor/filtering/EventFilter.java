package com.sitm.mio.event_processor.filtering;

/**
 * EventFilter — subcomponente `filtering` del Event Processor.
 *
 * Clasifica la criticidad del datagrama por eventType:
 *   0        → LOW     (actualización de posición GPS rutinaria)
 *   1 – 99   → MEDIUM  (evento operacional: cambio de parada, retraso, etc.)
 *   100+     → HIGH    (alerta crítica: falla, accidente, incidente de seguridad)
 *
 * El campo `speedKmh` fue eliminado del modelo real — no existe en los
 * datagramas del sensor embebido MIO. La velocidad se deriva en análisis
 * posteriores usando delta(odometer) / delta(datagramDate).
 */
public class EventFilter {

    public sitm.mio.common.EventCriticality classify(sitm.mio.common.Datagram datagram) {
        if (datagram.eventType <= 0) {
            return sitm.mio.common.EventCriticality.LOW;
        } else if (datagram.eventType < 100) {
            return sitm.mio.common.EventCriticality.MEDIUM;
        }
        return sitm.mio.common.EventCriticality.HIGH;
    }
}
