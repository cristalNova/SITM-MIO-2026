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

            // Analytics and reporting service
            interface AnalyticsService {
                float getLineAverageSpeed(string lineId, int month)
                    throws ::sitm::mio::common::NotFoundException;

                float estimateTripDuration(string lineId, float distance)
                    throws ::sitm::mio::common::NotFoundException;

                SpeedStatisticsSequence getMonthlyTrend(string lineId, int months)
                    throws ::sitm::mio::common::NotFoundException;
            };
        };
    };
};