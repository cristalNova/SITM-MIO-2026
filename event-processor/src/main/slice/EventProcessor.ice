// Event Processor Service Interface
// Receives datagrams from Bus Simulator and routes to Data Center and Visualizer

#include "Common.ice"

module sitm {
    module mio {
        module eventprocessor {

            // Sequences
            sequence<::sitm::mio::common::Datagram> DatagramSequence;

            // Main service interface for receiving datagrams
            interface DatagramReceiver {
                // Receive and process a single datagram
                void receiveDatagram(::sitm::mio::common::Datagram datagram)
                    throws ::sitm::mio::common::DataProcessingException;

                // Receive batch of datagrams
                void receiveDatagramBatch(DatagramSequence datagrams)
                    throws ::sitm::mio::common::DataProcessingException;

                // Get processor status
                string getStatus();

                // Get statistics
                string getStatistics();
            };

            // Callback interface for real-time updates (subscribers)
            interface MonitoringSubscriber {
                // Notify about location update
                void onLocationUpdate(::sitm::mio::common::Location location);

                // Notify about processed event
                void onEventProcessed(::sitm::mio::common::ProcessedEvent event);
            };
        };
    };
};