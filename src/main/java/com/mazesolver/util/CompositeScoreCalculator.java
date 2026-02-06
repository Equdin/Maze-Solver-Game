package com.mazesolver.util;

import com.mazesolver.algorithm.AlgorithmResult;
import com.mazesolver.model.*;
import com.mazesolver.routing.*;
import java.util.*;

/**
 * Calculates composite scores for routing algorithm comparison
 * Formula: Score = (0.4 × PathQuality + 0.3 × CompEfficiency + 0.2 × DestinationsVisited - 0.15 × ProtocolOverhead) / 0.9 × 100
 * 
 * BUG FIXES:
 * - Fixed timestamp calculation (use step numbers, not System.currentTimeMillis())
 * - Cap efficiency at 100% (pathLength can't be > nodesExplored in valid paths)
 * - Fixed destination penalty application
 */
public class CompositeScoreCalculator {
    
    // Weights for composite score
    private static final double WEIGHT_PATH_QUALITY = 0.4;
    private static final double WEIGHT_COMP_EFFICIENCY = 0.3;
    private static final double WEIGHT_DESTINATIONS = 0.2;
    private static final double WEIGHT_PROTOCOL_OVERHEAD = 0.15;
    private static final double NORMALIZATION_FACTOR = 0.9;
    
    // Penalty constants
    private static final double NO_DESTINATIONS_PENALTY = 0.05; // 5% score if no destinations visited
    
    /**
     * Calculate composite scores for all algorithms and player
     * Returns error message if BFS fails, null if successful
     */
    public static String calculateCompositeScores(GameState gameState) {
        Map<String, AlgorithmResult> results = gameState.getAlgorithmResults();
        Maze maze = gameState.getMaze();
        
        // Get BFS as baseline
        AlgorithmResult bfsResult = results.get(Constants.ALGO_BFS);
        if (bfsResult == null || bfsResult.getPath().getLength() == 0) {
            return "unsolvable maze"; // Error: BFS failed
        }
        
        // Calculate shortest path ignoring destinations (start to goal only)
        int shortestPathLength = calculateShortestPathLength(maze);
        int totalDestinations = maze.getDestinations().size();
        
        // Calculate protocol overhead and time baselines for normalization
        ProtocolOverheadMax overheadMax = calculateOverheadMaximums(results);
        long fastestTime = calculateFastestTime(results);
        
        // Calculate composite scores for each algorithm
        for (Map.Entry<String, AlgorithmResult> entry : results.entrySet()) {
            String algoName = entry.getKey();
            AlgorithmResult result = entry.getValue();
            
            // Calculate destination tracking for this algorithm
            DestinationMetrics destMetrics = calculateDestinationMetrics(
                result.getPath(), 
                maze.getDestinations(),
                totalDestinations
            );
            
            // Store destination metrics in result
            result.addData("destinationMetrics", destMetrics);
            result.addData("timeComplexityMs", result.getExecutionTimeMs());
            
            // Calculate component scores
            double pathQuality = calculatePathQuality(shortestPathLength, result.getPath().getLength());
            double compEfficiency = calculateComputationalEfficiency(
                result.getPath().getLength(), 
                result.getNodesExplored(),
                result.getExecutionTimeMs(),
                fastestTime
            );
            double destinationsScore = destMetrics.getScore();
            double protocolOverhead = calculateProtocolOverhead(
                algoName, 
                result, 
                overheadMax,
                fastestTime
            );
            
            // Store individual component scores
            result.addData("pathQuality", pathQuality);
            result.addData("compEfficiency", compEfficiency);
            result.addData("destinationsScore", destinationsScore);
            result.addData("protocolOverhead", protocolOverhead);
            
            // Calculate raw weighted score
            double rawScore = (WEIGHT_PATH_QUALITY * pathQuality) +
                            (WEIGHT_COMP_EFFICIENCY * compEfficiency) +
                            (WEIGHT_DESTINATIONS * destinationsScore) -
                            (WEIGHT_PROTOCOL_OVERHEAD * protocolOverhead);
            
            // Normalize to 0-100 scale
            double finalScore = (rawScore / NORMALIZATION_FACTOR);
            
            // Apply destination penalty: if no destinations visited, score = 5%
            if (totalDestinations > 0 && destMetrics.getVisitedCount() == 0) {
                finalScore *= NO_DESTINATIONS_PENALTY;
            }
            
            result.setCompositeScore(finalScore);
        }
        
        // Calculate player composite score
        calculatePlayerCompositeScore(gameState, shortestPathLength, overheadMax, fastestTime);
        
        return null; // Success
    }
    
    /**
     * Calculate shortest path from start to goal ignoring destinations
     * Uses simple BFS to find unobstructed shortest path
     */
    private static int calculateShortestPathLength(Maze maze) {
        Position start = maze.getStartPosition();
        List<Position> destinations = maze.getDestinations();
        
        if (destinations.isEmpty()) {
            return maze.getRows() + maze.getColumns();
        }
        
        // Find shortest path to any destination
        int minDistance = Integer.MAX_VALUE;
        
        for (Position dest : destinations) {
            int distance = bfsDistance(maze, start, dest);
            if (distance > 0 && distance < minDistance) {
                minDistance = distance;
            }
        }
        
        return minDistance == Integer.MAX_VALUE ? 
               (maze.getRows() + maze.getColumns()) : minDistance;
    }
    
    /**
     * BFS to find shortest distance between two points
     */
    private static int bfsDistance(Maze maze, Position start, Position goal) {
        Queue<Position> queue = new LinkedList<>();
        Map<Position, Integer> distances = new HashMap<>();
        
        queue.offer(start);
        distances.put(start, 0);
        
        while (!queue.isEmpty()) {
            Position current = queue.poll();
            int currentDist = distances.get(current);
            
            if (current.equals(goal)) {
                return currentDist;
            }
            
            for (Position neighbor : maze.getNeighbors(current)) {
                if (!distances.containsKey(neighbor)) {
                    distances.put(neighbor, currentDist + 1);
                    queue.offer(neighbor);
                }
            }
        }
        
        return -1; // No path found
    }
    
    /**
     * Calculate fastest execution time for normalization
     */
    private static long calculateFastestTime(Map<String, AlgorithmResult> results) {
        return results.values().stream()
            .mapToLong(AlgorithmResult::getExecutionTimeMs)
            .filter(time -> time > 0)
            .min()
            .orElse(1L);
    }
    
    /**
     * BUG FIX: Calculate destination metrics using STEP NUMBERS not System.currentTimeMillis()
     */
    private static DestinationMetrics calculateDestinationMetrics(Path path, 
                                                                   List<Position> destinations,
                                                                   int totalDestinations) {
        DestinationMetrics metrics = new DestinationMetrics(totalDestinations);
        
        List<Position> pathPositions = path.getPositions();
        
        // Track when each destination is visited
        for (int i = 0; i < pathPositions.size(); i++) {
            Position pos = pathPositions.get(i);
            
            if (destinations.contains(pos) && !metrics.hasVisited(pos)) {
                // FIX: Use step number directly as timestamp (0, 1, 2, 3...)
                // This makes graph X-axis readable (0-200 instead of billions)
                long timestamp = i;  // Step number
                int stepNumber = i;
                metrics.recordVisit(pos, timestamp, stepNumber);
            }
        }
        
        return metrics;
    }
    
    /**
     * Calculate path quality metric (0-100)
     * Baseline: Shortest path from start to goal (ignoring destinations)
     */
    private static double calculatePathQuality(int shortestPathLength, int algorithmLength) {
        if (algorithmLength == 0) return 0.0;
        
        double quality = ((double) shortestPathLength / algorithmLength) * 100.0;
        
        // Cap at 100%
        return Math.min(100.0, quality);
    }
    
    /**
     * BUG FIX: Calculate computational efficiency metric (0-100) with proper capping
     * Combines space efficiency (nodes explored) and time efficiency
     */
    private static double calculateComputationalEfficiency(int pathLength, 
                                                           int nodesExplored,
                                                           long executionTimeMs,
                                                           long fastestTimeMs) {
        if (nodesExplored == 0) return 0.0;
        
        // Space efficiency: path length vs nodes explored
        // FIX: Cap at 100% (pathLength can never be > nodesExplored in valid algorithms)
        double spaceEfficiency = Math.min(100.0, ((double) pathLength / nodesExplored) * 100.0);
        
        // Time efficiency: relative to fastest algorithm
        double timeRatio = (double) fastestTimeMs / Math.max(executionTimeMs, 1);
        double timeEfficiency = Math.min(100.0, timeRatio * 100.0);
        
        // Combined efficiency: 60% space, 40% time
        double combined = (spaceEfficiency * 0.6) + (timeEfficiency * 0.4);
        
        // FIX: Ensure final efficiency never exceeds 100%
        return Math.min(100.0, combined);
    }
    
    /**
     * Calculate protocol overhead penalty (0-100)
     */
    private static double calculateProtocolOverhead(String algorithmName, 
                                                    AlgorithmResult result,
                                                    ProtocolOverheadMax maxValues,
                                                    long fastestTimeMs) {
        if (!algorithmName.equals(Constants.ALGO_OSPF)) {
            return 0.0;
        }
        
        return calculateOSPFOverhead(result, maxValues, fastestTimeMs);
    }
    
    /**
     * Calculate OSPF protocol overhead
     */
    private static double calculateOSPFOverhead(AlgorithmResult result, 
                                                 ProtocolOverheadMax maxValues,
                                                 long fastestTimeMs) {
        @SuppressWarnings("unchecked")
        Map<Position, Map<Position, Position>> spfTreesObj = 
            (Map<Position, Map<Position, Position>>) result.getData("spfTrees");
        
        if (spfTreesObj == null) {
            return 0.0;
        }
        
        int spfCount = spfTreesObj.size();
        List<Integer> spfCosts = new ArrayList<>();
        for (Map<Position, Position> tree : spfTreesObj.values()) {
            spfCosts.add(tree.size());
        }
        
        double normalizedSPFCount = maxValues.ospfSPFCountMax > 0 ?
            ((double) spfCount / maxValues.ospfSPFCountMax) * 100.0 : 0.0;
        
        double modeSPFCost = calculateMode(spfCosts);
        double normalizedSPFCost = maxValues.ospfSPFCostMax > 0 ?
            (modeSPFCost / maxValues.ospfSPFCostMax) * 100.0 : 0.0;
        
        double computationalOverhead = (normalizedSPFCount + normalizedSPFCost) / 2.0;
        
        long executionTime = result.getExecutionTimeMs();
        double timeOverhead = executionTime > 0 && fastestTimeMs > 0 ?
            ((double) executionTime / fastestTimeMs - 1.0) * 100.0 : 0.0;
        timeOverhead = Math.max(0, Math.min(100, timeOverhead));
        
        return (computationalOverhead * 0.7) + (timeOverhead * 0.3);
    }
    
    /**
     * Calculate player composite score
     */
    private static void calculatePlayerCompositeScore(GameState gameState, 
                                                      int shortestPathLength,
                                                      ProtocolOverheadMax maxValues,
                                                      long fastestTimeMs) {
        Player player = gameState.getPlayer();
        Maze maze = gameState.getMaze();
        int totalDestinations = maze.getDestinations().size();
        
        // Calculate destination metrics for player
        DestinationMetrics destMetrics = calculateDestinationMetrics(
            player.getTraveledPath(),
            maze.getDestinations(),
            totalDestinations
        );
        
        double pathQuality = calculatePathQuality(shortestPathLength, player.getMoveCount());
        double compEfficiency = calculateComputationalEfficiency(
            player.getMoveCount(),
            player.getUniqueCellsVisited(),
            0,
            Math.max(fastestTimeMs, 1)
        );
        double destinationsScore = destMetrics.getScore();
        double protocolOverhead = 0.0;
        
        double rawScore = (WEIGHT_PATH_QUALITY * pathQuality) +
                        (WEIGHT_COMP_EFFICIENCY * compEfficiency) +
                        (WEIGHT_DESTINATIONS * destinationsScore) -
                        (WEIGHT_PROTOCOL_OVERHEAD * protocolOverhead);
        
        double finalScore = (rawScore / NORMALIZATION_FACTOR);
        
        // Apply destination penalty
        if (totalDestinations > 0 && destMetrics.getVisitedCount() == 0) {
            finalScore *= NO_DESTINATIONS_PENALTY;
        }
        
        AlgorithmResult playerResult = new AlgorithmResult(
            player.getTraveledPath(),
            player.getUniqueCellsVisited(),
            0
        );
        playerResult.setCompositeScore(finalScore);
        playerResult.addData("destinationMetrics", destMetrics);
        playerResult.addData("pathQuality", pathQuality);
        playerResult.addData("compEfficiency", compEfficiency);
        playerResult.addData("destinationsScore", destinationsScore);
        playerResult.addData("protocolOverhead", protocolOverhead);
        
        gameState.addAlgorithmResult("Player", playerResult);
    }
    
    /**
     * Calculate maximum overhead values
     */
    private static ProtocolOverheadMax calculateOverheadMaximums(Map<String, AlgorithmResult> results) {
        ProtocolOverheadMax max = new ProtocolOverheadMax();
        
        for (Map.Entry<String, AlgorithmResult> entry : results.entrySet()) {
            String algoName = entry.getKey();
            AlgorithmResult result = entry.getValue();
            
            if (algoName.equals(Constants.ALGO_OSPF)) {
                @SuppressWarnings("unchecked")
                Map<Position, Map<Position, Position>> spfTreesObj = 
                    (Map<Position, Map<Position, Position>>) result.getData("spfTrees");
                
                if (spfTreesObj != null) {
                    max.ospfSPFCountMax = Math.max(max.ospfSPFCountMax, spfTreesObj.size());
                    
                    for (Map<Position, Position> tree : spfTreesObj.values()) {
                        max.ospfSPFCostMax = Math.max(max.ospfSPFCostMax, tree.size());
                    }
                }
            }
        }
        
        return max;
    }
    
    private static double calculateMode(List<Integer> values) {
        if (values.isEmpty()) return 0.0;
        
        Map<Integer, Integer> frequencyMap = new HashMap<>();
        for (Integer value : values) {
            frequencyMap.put(value, frequencyMap.getOrDefault(value, 0) + 1);
        }
        
        int maxFrequency = Collections.max(frequencyMap.values());
        
        List<Integer> modes = new ArrayList<>();
        for (Map.Entry<Integer, Integer> entry : frequencyMap.entrySet()) {
            if (entry.getValue() == maxFrequency) {
                modes.add(entry.getKey());
            }
        }
        
        if (maxFrequency > 1 && modes.size() == 1) {
            return modes.get(0);
        }
        
        return calculateMedian(values.stream().map(Integer::doubleValue).toList());
    }
    
    private static double calculateMedian(List<Double> values) {
        if (values.isEmpty()) return 0.0;
        
        List<Double> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        
        int size = sorted.size();
        if (size % 2 == 0) {
            return (sorted.get(size / 2 - 1) + sorted.get(size / 2)) / 2.0;
        } else {
            return sorted.get(size / 2);
        }
    }
    
    private static class ProtocolOverheadMax {
        int ospfSPFCountMax = 0;
        int ospfSPFCostMax = 0;
    }
    
    /**
     * Helper class to track destination visit metrics
     */
    public static class DestinationMetrics {
        private final int totalDestinations;
        private final Map<Position, Long> visitTimestamps;
        private final Map<Position, Integer> visitSteps;
        private final List<Position> visitOrder;
        private final Set<Position> visitedDestinations;
        
        public DestinationMetrics(int totalDestinations) {
            this.totalDestinations = totalDestinations;
            this.visitTimestamps = new HashMap<>();
            this.visitSteps = new HashMap<>();
            this.visitOrder = new ArrayList<>();
            this.visitedDestinations = new HashSet<>();
        }
        
        public void recordVisit(Position destination, long timestamp, int stepNumber) {
            if (!visitedDestinations.contains(destination)) {
                visitTimestamps.put(destination, timestamp);
                visitSteps.put(destination, stepNumber);
                visitOrder.add(destination);
                visitedDestinations.add(destination);
            }
        }
        
        public boolean hasVisited(Position destination) {
            return visitedDestinations.contains(destination);
        }
        
        public int getVisitedCount() {
            return visitedDestinations.size();
        }
        
        public double getVisitedPercentage() {
            if (totalDestinations == 0) return 0.0;
            return ((double) visitedDestinations.size() / totalDestinations) * 100.0;
        }
        
        public double getScore() {
            if (totalDestinations == 0) return 100.0;
            double scorePerDestination = 100.0 / totalDestinations;
            return visitedDestinations.size() * scorePerDestination;
        }
        
        public Map<Position, Long> getVisitTimestamps() {
            return new HashMap<>(visitTimestamps);
        }
        
        public Map<Position, Integer> getVisitSteps() {
            return new HashMap<>(visitSteps);
        }
        
        public List<Position> getVisitOrder() {
            return new ArrayList<>(visitOrder);
        }
        
        public Long getTimestamp(Position destination) {
            return visitTimestamps.get(destination);
        }
        
        public Integer getStepNumber(Position destination) {
            return visitSteps.get(destination);
        }
        
        @Override
        public String toString() {
            return String.format("Destinations: %d/%d (%.1f%%), Score: %.2f",
                visitedDestinations.size(), totalDestinations, 
                getVisitedPercentage(), getScore());
        }
    }
}
