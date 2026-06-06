package com.sitm.mio.bus_simulator;

import com.zeroc.Ice.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.Random;

/**
 * BusSimulatorApp - Main entry point for Bus Simulator
 * Role: Producer of events - reads CSV and sends datagrams to Event Processor
 */
public class BusSimulatorApp {
    private static final Logger logger = LoggerFactory.getLogger(BusSimulatorApp.class);
    
    public static void main(String[] args) {
        Communicator communicator = null;
        try {
            // Initialize ICE runtime
            InitializationData initData = new InitializationData();
            initData.properties = Util.createProperties();
            
            communicator = Util.initialize(initData);
            
            // Get Event Processor server details
            String eventProcessorHost = "localhost";
            int eventProcessorPort = 8081;
            
            if (args.length > 0) {
                eventProcessorHost = args[0];
            }
            if (args.length > 1) {
                try {
                    eventProcessorPort = Integer.parseInt(args[1]);
                } catch (NumberFormatException e) {
                    logger.warn("Invalid port, using default: " + eventProcessorPort);
                }
            }
            
            // Connect to Event Processor.
            // Identity format: category/name  →  EventProcessor/DatagramReceiver
            // (matches Identity("DatagramReceiver", "EventProcessor") in EventProcessorApp)
            String proxy = "EventProcessor/DatagramReceiver:tcp -h " + eventProcessorHost +
                          " -p " + eventProcessorPort;

            ObjectPrx obj = communicator.stringToProxy(proxy);
            sitm.mio.eventprocessor.DatagramReceiverPrx eventProcessor =
                sitm.mio.eventprocessor.DatagramReceiverPrx.uncheckedCast(obj);
            
            if (eventProcessor == null) {
                logger.error("Invalid proxy for Event Processor");
                System.exit(1);
            }
            
            logger.info("Connected to Event Processor at {}:{}", eventProcessorHost, eventProcessorPort);
            
            // Simulate bus data
            SimulatorEngine engine = new SimulatorEngine(eventProcessor);
            engine.simulateFromCSV("src/main/resources/line311.csv");
            
        } catch (java.lang.Exception e) {
            logger.error("Error in Bus Simulator", e);
            System.exit(1);
        } finally {
            if (communicator != null) {
                try {
                    communicator.destroy();
                } catch (java.lang.Exception e) {
                    logger.error("Error destroying communicator", e);
                }
            }
        }
    }
}
