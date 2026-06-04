package com.sitm.mio.aplication_server;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * AnalyticsServiceImpl - Analytics and reporting service
 */
public class AnalyticsServiceImpl implements sitm.mio.aplicationserver.AnalyticsService {
    private static final Logger logger = LoggerFactory.getLogger(AnalyticsServiceImpl.class);
    
    @Override
    public float getLineAverageSpeed(String lineId, int month, com.zeroc.Ice.Current current)
            throws sitm.mio.common.NotFoundException {
        
        logger.info("Getting average speed for line: {} month: {}", lineId, month);
        // In production: query from Data Center
        return 42.5f + (month % 10);
    }
    
    @Override
    public float estimateTripDuration(String lineId, float distance, com.zeroc.Ice.Current current)
            throws sitm.mio.common.NotFoundException {
        
        if (distance <= 0) {
            throw new sitm.mio.common.NotFoundException("Invalid distance");
        }
        
        // Simple estimate: average speed ~40 km/h
        float avgSpeed = 40.0f;
        return (distance / avgSpeed) * 60; // Return minutes
    }
    
    @Override
    public sitm.mio.common.SpeedStatistics[] getMonthlyTrend(String lineId, int months, 
                                                              com.zeroc.Ice.Current current)
            throws sitm.mio.common.NotFoundException {
        
        sitm.mio.common.SpeedStatistics[] trends = new sitm.mio.common.SpeedStatistics[months];
        for (int i = 0; i < months; i++) {
            sitm.mio.common.SpeedStatistics stat = new sitm.mio.common.SpeedStatistics();
            stat.lineId = lineId;
            stat.year = 2024;
            stat.month = (12 - months + i + 1) % 12;
            if (stat.month == 0) stat.month = 12;
            stat.averageSpeed = 35 + (float)(i % 5);
            stat.maxSpeed = stat.averageSpeed + 15;
            stat.minSpeed = stat.averageSpeed - 10;
            trends[i] = stat;
        }
        return trends;
    }
}
