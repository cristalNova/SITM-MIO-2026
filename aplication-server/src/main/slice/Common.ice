// Common types for SITM-MIO — ZeroC ICE Slice
// Datagrama real del bus MIO con todos los campos del sensor embebido.

module sitm {
    module mio {
        module common {

            struct Datagram {
                int    eventType;
                string registerDate;
                int    stopId;
                int    odometer;
                int    latitudeRaw;
                int    longitudeRaw;
                double latitude;
                double longitude;
                int    taskId;
                int    lineId;
                int    tripId;
                long   unknown1;
                string datagramDate;
                int    busId;
            };

            sequence<Datagram> DatagramSequence;

            struct Location {
                int    busId;
                int    lineId;
                int    tripId;
                int    stopId;
                int    odometer;
                string datagramDate;
                double latitude;
                double longitude;
                long   timestamp;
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
