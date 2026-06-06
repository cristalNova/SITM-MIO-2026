// Data Center / Warehouse Service Interface

#include "Common.ice"

module sitm {
    module mio {
        module datacenter {

            sequence<::sitm::mio::common::Datagram> DatagramSequence;
            sequence<::sitm::mio::common::SpeedStatistics> SpeedStatisticsSequence;

            interface ArchiveService {
                void storeDatagram(::sitm::mio::common::Datagram datagram)
                    throws ::sitm::mio::common::StorageException;

                void storeDatagramBatch(DatagramSequence datagrams)
                    throws ::sitm::mio::common::StorageException;

                DatagramSequence getRecentData(string busId, int limit)
                    throws ::sitm::mio::common::NotFoundException;
            };

            interface ReportProvider {
                float getAverageSpeed(string lineId, int year, int month)
                    throws ::sitm::mio::common::NotFoundException;

                ::sitm::mio::common::SpeedStatistics getMonthlyStatistics(string lineId, int year, int month)
                    throws ::sitm::mio::common::NotFoundException;

                SpeedStatisticsSequence getYearlyStatistics(string lineId, int year)
                    throws ::sitm::mio::common::NotFoundException;

                // Distancia histórica promedio entre dos paradas de una línea (metros).
                // Retorna -1 si no hay datos históricos suficientes.
                float getStopDistance(int lineId, int originStop, int destinationStop)
                    throws ::sitm::mio::common::NotFoundException;
            };

            interface StorageManager {
                long getDatabaseSize();
                long getRecordCount();
                int cleanupOldRecords(long beforeTimestamp)
                    throws ::sitm::mio::common::StorageException;
            };

            // Sequence of locations for bulk queries
            sequence<::sitm::mio::common::Location> LocationSequence;

            /**
             * Callback interface implemented by external observers (e.g., aplication-server).
             * The data-center calls this proxy asynchronously when a bus updates its position.
             * Pattern: Observer over ICE (push-based, avoids polling).
             */
            interface MonitoringSubscriber {
                void onLocationUpdate(::sitm::mio::common::Location location);
            };

            /**
             * Subscription management service exposed by the data-center.
             * Allows external components to register/unregister for real-time
             * location updates and query a snapshot of all current positions.
             */
            interface MonitoringService {
                void subscribe(MonitoringSubscriber* subscriber);
                void unsubscribe(MonitoringSubscriber* subscriber);
                LocationSequence getAllCurrentLocations();
            };
        };
    };
};