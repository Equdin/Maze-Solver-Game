package com.mazesolver.util;

import com.mazesolver.algorithm.AlgorithmResult;
import com.mazesolver.model.*;
import com.mazesolver.routing.*;
import java.util.*;

/**
 * Calculates composite scores for routing algorithm comparison
 * Updated Formula: Score = (0.4 × PathQuality + 0.3 × CompEfficiency + 0.2 × DestinationsVisited - 0.15 × ProtocolOverhead) / 0.9
 * 
 * Features:
 * - Tracks destination visit timestamps
 * - Assigns 1/n score per destination visited
 * - Measures time complexity
 */
public class CompositeScoreCalculator {
    
    // Updated weights for composite score
    private static final double WEIGHT_PATH_QUALITY = 0.4;
    private static final double WEIGHT_COMP_EFFICIENCY = 0.3;
    private static final double WEIGHT_DESTINATIONS = 0.2;
    private static final double WEIGHT_PROTOCOL_OVERHEAD = 0.15;
    private static final double NORMALIZATION_FACTOR = 0.9; // Max possible without overhead
    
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
        
        int optimalPathLength = bfsResult.getPath().getLength();
        int totalDestinations = maze.getDestinations().size();
        
        // Calculate protocol overhead maximums for normalization (per-game max)
        ProtocolOverheadMax overheadMax = calculateOverheadMaximums(results);
        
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
            double pathQuality = calculatePathQuality(optimalPathLength, result.getPath().getLength());
            double compEfficiency = calculateComputationalEfficiency(
                result.getPath().getLength(), 
                result.getNodesExplored()
            );
            double destinationsScore = destMetrics.getScore(); // 0-100 scale
            double protocolOverhead = calculateProtocolOverhead(algoName, result, overheadMax);
            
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

            result.setCompositeScore(finalScore);
        }
        
        // Calculate player composite score
        calculatePlayerCompositeScore(gameState, optimalPathLength, overheadMax);
        
        return null; // Success
    }
    
    /**
     * Calculate destination metrics including timestamps and visit order
     */
    private static DestinationMetrics calculateDestinationMetrics(Path path, 
                                                                   List<Position> destinations,
                                                                   int totalDestinations) {
        DestinationMetrics metrics = new DestinationMetrics(totalDestinations);
        
        List<Position> pathPositions = path.getPositions();
        long startTime = System.currentTimeMillis(); // In real implementation, should use actual algorithm start time
        
        // Track when each destination is visited
        for (int i = 0; i < pathPositions.size(); i++) {
            Position pos = pathPositions.get(i);
            
            if (destinations.contains(pos) && !metrics.hasVisited(pos)) {
                // Calculate timestamp (in real scenario, this would be actual execution time)
                // For now, we'll use step number as proxy for time
                long timestamp = startTime + i; // Each step represents 1ms (simplified)
                int stepNumber = i;
                
                metrics.recordVisit(pos, timestamp, stepNumber);
            }
        }
        
        return metrics;
    }
    
    /**
     * Calculate path quality metric (0-100)
     * Higher is better
     */
    private static double calculatePathQuality(int optimalLength, int algorithmLength) {
        if (algorithmLength == 0) return 0.0;
        return ((double) optimalLength / algorithmLength) * 100.0;
    }
    
    /**
     * Calculate computational efficiency metric (0-100)
     * Higher is better
     */
    private static double calculateComputationalEfficiency(int pathLength, int nodesExplored) {
        if (nodesExplored == 0) return 0.0;
        return ((double) pathLength / nodesExplored) * 100.0;
    }
    
    /**
     * Calculate protocol overhead penalty (0-100)
     * Higher is worse (this is a penalty)
     */
    private static double calculateProtocolOverhead(String algorithmName, 
                                                    AlgorithmResult result,
                                                    ProtocolOverheadMax maxValues) {
        // Non-protocol algorithms have zero overhead
        if (!algorithmName.equals(Constants.ALGO_OSPF)) {
            return 0.0;
        }
        
        return calculateOSPFOverhead(result, maxValues);
    }
    
    /**
     * Calculate OSPF protocol overhead using mode of two components
     */
    private static double calculateOSPFOverhead(AlgorithmResult result, ProtocolOverheadMax maxValues) {
        @SuppressWarnings("unchecked")
        Map<Position, Map<Position, Position>> spfTreesObj = 
            (Map<Position, Map<Position, Position>>) result.getData("spfTrees");
        
        if (spfTreesObj == null) {
            return 0.0;
        }
        
        // SPF count = number of nodes that ran Dijkstra
        int spfCount = spfTreesObj.size();
        
        // Collect SPF computation costs per node
        List<Integer> spfCosts = new ArrayList<>();
        for (Map<Position, Position> tree : spfTreesObj.values()) {
            spfCosts.add(tree.size()); // Size of SPF tree = nodes processed
        }
        
        // Normalize SPF count (0-100)
        double normalizedSPFCount = maxValues.ospfSPFCountMax > 0 ?
            ((double) spfCount / maxValues.ospfSPFCountMax) * 100.0 : 0.0;
        
        // Get mode of SPF costs and normalize
        double modeSPFCost = calculateMode(spfCosts);
        double normalizedSPFCost = maxValues.ospfSPFCostMax > 0 ?
            (modeSPFCost / maxValues.ospfSPFCostMax) * 100.0 : 0.0;
        
        // Return median of the two normalized components
        return calculateMedian(Arrays.asList(normalizedSPFCount, normalizedSPFCost));
    }
    
    /**
     * Calculate player composite score
     */
    private static void calculatePlayerCompositeScore(GameState gameState, 
                                                      int optimalPathLength,
                                                      ProtocolOverheadMax maxValues) {
        Player player = gameState.getPlayer();
        Maze maze = gameState.getMaze();
        int totalDestinations = maze.getDestinations().size();
        
        // Calculate destination metrics for player
        DestinationMetrics destMetrics = calculateDestinationMetrics(
            player.getTraveledPath(),
            maze.getDestinations(),
            totalDestinations
        );
        
        double pathQuality = calculatePathQuality(optimalPathLength, player.getMoveCount());
        double compEfficiency = calculateComputationalEfficiency(
            player.getMoveCount(),
            player.getUniqueCellsVisited()
        );
        double destinationsScore = destMetrics.getScore();
        double protocolOverhead = 0.0; // Player has no protocol overhead
        
        double rawScore = (WEIGHT_PATH_QUALITY * pathQuality) +
                        (WEIGHT_COMP_EFFICIENCY * compEfficiency) +
                        (WEIGHT_DESTINATIONS * destinationsScore) -
                        (WEIGHT_PROTOCOL_OVERHEAD * protocolOverhead);
        
        double finalScore = (rawScore / NORMALIZATION_FACTOR);
	
	if (destMetrics.getVisitedCount() == 0 && totalDestinations > 0) {
		finalScore = 5.0;
	}
        
        // Store in game state for retrieval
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
     * Calculate maximum overhead values across all algorithms (per-game)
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
    
    /**
     * Calculate mode of a list of integers
     * Falls back to median if no clear mode exists
     */
    private static double calculateMode(List<Integer> values) {
        if (values.isEmpty()) return 0.0;
        
        Map<Integer, Integer> frequencyMap = new HashMap<>();
        for (Integer value : values) {
            frequencyMap.put(value, frequencyMap.getOrDefault(value, 0) + 1);
        }
        
        int maxFrequency = Collections.max(frequencyMap.values());
        
        // Check if there's a clear mode (appears more than once and more than others)
        List<Integer> modes = new ArrayList<>();
        for (Map.Entry<Integer, Integer> entry : frequencyMap.entrySet()) {
            if (entry.getValue() == maxFrequency) {
                modes.add(entry.getKey());
            }
        }
        
        // If clear mode exists, return it
        if (maxFrequency > 1 && modes.size() == 1) {
            return modes.get(0);
        }
        
        // Otherwise fall back to median
        return calculateMedian(values.stream().map(Integer::doubleValue).toList());
    }
    
    /**
     * Calculate median of a list of values
     */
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
    
    /**
     * Helper class to store maximum overhead values
     */
    private static class ProtocolOverheadMax {
        int ospfSPFCountMax = 0;
        int ospfSPFCostMax = 0;
    }
    
    /**
     * Helper class to track destination visit metrics
     */
    public static class DestinationMetrics {
        private final int totalDestinations;
        private final Map<Position, Long> visitTimestamps;      // destination -> timestamp (ms)
        private final Map<Position, Integer> visitSteps;         // destination -> step number
        private final List<Position> visitOrder;                 // order of visits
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
        
        /**
         * Calculate score: each destination visited contributes 1/n to the total
         * Returns score on 0-100 scale
         */
        public double getScore() {
            if (totalDestinations == 0) return 100.0; // If no destinations, full score
            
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
        
        public long getTimeToFirstDestination() {
            if (visitOrder.isEmpty()) return 0;
            Position first = visitOrder.get(0);
            return visitTimestamps.get(first);
        }
        
        public double getAverageTimeBetweenDestinations() {
            if (visitOrder.size() < 2) return 0.0;
            
            long totalTime = 0;
            for (int i = 1; i < visitOrder.size(); i++) {
                long prevTime = visitTimestamps.get(visitOrder.get(i - 1));
                long currTime = visitTimestamps.get(visitOrder.get(i));
                totalTime += (currTime - prevTime);
            }
            
            return (double) totalTime / (visitOrder.size() - 1);
        }
        
        @Override
        public String toString() {
            return String.format("Destinations: %d/%d (%.1f%%), Score: %.2f",
                visitedDestinations.size(), totalDestinations, 
                getVisitedPercentage(), getScore());
        }
    }
}
