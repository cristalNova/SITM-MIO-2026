// Common types for SITM-MIO — ZeroC ICE Slice
// Datagrama real del bus MIO con todos los campos del sensor embebido.

module sitm {
    module mio {
        module common {

            /**
             * Datagrama completo tal como lo emite el computador embebido del bus MIO.
             * CSV: eventType,registerDate,stopId,odometer,latitude,longitude,
             *      taskId,lineId,tripId,unknown1,datagramDate,busId
             *
             * Conversión de coordenadas (realizada por event-processor):
             *   latitude  = latitudeRaw  / 10_000_000.0
             *   longitude = longitudeRaw / 10_000_000.0
             */
            struct Datagram {
                int    eventType;      // Tipo de evento (0=GPS, otros=alertas operativas)
                string registerDate;   // Fecha registro en NetPeerManager "28-MAY-19"
                int    stopId;         // Última parada por la que pasó el bus (IVU)
                int    odometer;       // Metros recorridos desde la última parada
                int    latitudeRaw;    // Latitud escalada x10^7 (sensor embebido)
                int    longitudeRaw;   // Longitud escalada x10^7 (sensor embebido)
                double latitude;       // Latitud decimal (calculada por event-processor)
                double longitude;      // Longitud decimal (calculada por event-processor)
                int    taskId;         // Identificador de tarea IVU
                int    lineId;         // Identificador de línea/ruta
                int    tripId;         // Identificador de viaje activo
                long   unknown1;       // Campo sin documentar (long por desbordamiento de int)
                string datagramDate;   // Fecha/hora del evento en el bus "2019-05-27 20:14:43"
                int    busId;          // Identificador del bus en el sistema IVU
            };

            sequence<Datagram> DatagramSequence;

            /**
             * Posición enriquecida derivada del último datagrama de cada bus.
             * Expuesta por VisualizationService del aplication-server.
             * Coordenadas ya en decimal para uso directo en Leaflet.
             */
            struct Location {
                int    busId;
                int    lineId;
                int    tripId;
                int    stopId;
                int    odometer;
                string datagramDate;
                double latitude;
                double longitude;
                long   timestamp;   // Epoch ms al recibir (para ordenar la ruta)
            };

            enum EventCriticality { LOW, MEDIUM, HIGH, CRITICAL };

            struct ProcessedEvent {
                Datagram datagram;
                EventCriticality criticality;
                long processingTime;
            };

            struct SpeedStatistics {
                string lineId;
                int    year;
                int    month;
                float  averageSpeed;
                float  maxSpeed;
                float  minSpeed;
            };

            exception DataProcessingException { string message; };
            exception StorageException        { string message; };
            exception NotFoundException       { string message; };
        };
    };
};
