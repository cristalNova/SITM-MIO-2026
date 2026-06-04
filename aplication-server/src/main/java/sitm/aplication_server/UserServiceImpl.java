package com.sitm.mio.aplication_server;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.*;

/**
 * UserServiceImpl - User management and zone assignment
 */
public class UserServiceImpl implements sitm.mio.aplicationserver.UserService {
    private static final Logger logger = LoggerFactory.getLogger(UserServiceImpl.class);
    
    private final Map<String, Set<String>> userZones = new HashMap<>();
    
    public UserServiceImpl() {
        initializeSampleUsers();
    }
    
    @Override
    public String[] getAssignedZones(String userId, com.zeroc.Ice.Current current)
            throws sitm.mio.common.NotFoundException {
        
        Set<String> zones = userZones.get(userId);
        if (zones == null) {
            throw new sitm.mio.common.NotFoundException("User not found: " + userId);
        }
        return zones.toArray(new String[0]);
    }
    
    @Override
    public String[] getBusesInZones(String userId, com.zeroc.Ice.Current current)
            throws sitm.mio.common.NotFoundException {
        
        Set<String> zones = userZones.get(userId);
        if (zones == null) {
            throw new sitm.mio.common.NotFoundException("User not found: " + userId);
        }
        
        // Return buses in assigned zones
        Set<String> buses = new HashSet<>();
        for (String zone : zones) {
            buses.addAll(getBusesForZone(zone));
        }
        return buses.toArray(new String[0]);
    }
    
    @Override
    public boolean isBusInUserZone(String userId, String busId, com.zeroc.Ice.Current current) {
        Set<String> zones = userZones.get(userId);
        if (zones == null) return false;
        
        for (String zone : zones) {
            if (getBusesForZone(zone).contains(busId)) {
                return true;
            }
        }
        return false;
    }
    
    private void initializeSampleUsers() {
        userZones.put("user_001", new HashSet<>(Arrays.asList("norte", "centro")));
        userZones.put("user_002", new HashSet<>(Arrays.asList("sur")));
        userZones.put("user_003", new HashSet<>(Arrays.asList("oriente", "occidente")));
    }
    
    private Set<String> getBusesForZone(String zone) {
        // Sample data - in production: query from database
        Map<String, Set<String>> zoneBuses = new HashMap<>();
        zoneBuses.put("norte", new HashSet<>(Arrays.asList("BUS001", "BUS002", "BUS003")));
        zoneBuses.put("sur", new HashSet<>(Arrays.asList("BUS004", "BUS005")));
        zoneBuses.put("centro", new HashSet<>(Arrays.asList("BUS006", "BUS007", "BUS008")));
        zoneBuses.put("oriente", new HashSet<>(Arrays.asList("BUS009")));
        zoneBuses.put("occidente", new HashSet<>(Arrays.asList("BUS010", "BUS011")));
        
        return zoneBuses.getOrDefault(zone, new HashSet<>());
    }
}
