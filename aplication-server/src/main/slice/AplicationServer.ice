// Aplication Server Service Interface
// Intermediary for communication, analytics and zone management

#include "Common.ice"

module sitm {
    module mio {
        module aplicationserver {

            // Sequences
            sequence<::sitm::mio::common::Location> LocationSequence;
            sequence<string> StringSequence;
            sequence<::sitm::mio::common::SpeedStatistics> SpeedStatisticsSequence;

            // Resultado de estimación de tiempo de viaje entre dos paradas (US08).
            struct TravelEstimation {
                int    lineId;
                int    originStop;
                int    destinationStop;
                double distanceMeters;
                double avgSpeedKmh;
                double estimatedMinutes;
                string message;
            };

            // Visualization service - real-time location updates
            interface VisualizationService {
                ::sitm::mio::common::Location getCurrentLocation(string busId)
                    throws ::sitm::mio::common::NotFoundException;

                LocationSequence getAllCurrentLocations();
            };

            // User management and zone assignment
            interface UserService {
                StringSequence getAssignedZones(string userId)
                    throws ::sitm::mio::common::NotFoundException;

                StringSequence getBusesInZones(string userId)
                    throws ::sitm::mio::common::NotFoundException;

                bool isBusInUserZone(string userId, string busId);
            };

            // Analytics and reporting service (US07).
            interface AnalyticsService {
                // Velocidad promedio del mes indicado (1-12) usando el año corriente.
                float getLineAverageSpeed(string lineId, int month)
                    throws ::sitm::mio::common::NotFoundException;

                // Velocidad promedio mensual. month en formato "YYYY-MM".
                // Regla de negocio: Δodometer / Δtime por viaje, promediado sobre la línea.
                double getMonthlyAverageSpeed(int lineId, string month)
                    throws ::sitm::mio::common::NotFoundException;

                // Estimación de duración dado distancia en km y velocidad histórica.
                float estimateTripDuration(string lineId, float distance)
                    throws ::sitm::mio::common::NotFoundException;

                // Últimas N estadísticas mensuales de una línea.
                SpeedStatisticsSequence getMonthlyTrend(string lineId, int months)
                    throws ::sitm::mio::common::NotFoundException;
            };

            // Estimación de tiempo de viaje entre dos paradas (US08).
            interface TravelEstimationService {
                TravelEstimation getTravelEstimation(int lineId, int originStop, int destinationStop)
                    throws ::sitm::mio::common::NotFoundException;
            };
        };
    };
};
