package com.mazesolver.util;

import com.mazesolver.algorithm.*;
import com.mazesolver.model.*;
import com.mazesolver.routing.*;
import com.mazesolver.util.CompositeScoreCalculator.DestinationMetrics;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;

/**
 * Comprehensive test suite for CompositeScoreCalculator with destination tracking
 * Tests new formula: (0.4×PathQuality + 0.3×CompEfficiency + 0.2×Destinations - 0.15×Overhead) / 0.9 × 100
 */
class CompositeScoreCalculatorTest {
    
    private Maze maze;
    private GameState gameState;
    
    @BeforeEach
    void setUp() {
        maze = new Maze(10, 10);
        maze.setStartPosition(new Position(0, 0));
        // Add 3 destinations for testing
        maze.addDestination(new Position(3, 3));
        maze.addDestination(new Position(5, 5));
        maze.addDestination(new Position(7, 7));
        gameState = new GameState(maze);
    }
    
    /**
     * Comprehensive test that displays all metrics for each algorithm
     */
    @Test
    @DisplayName("Display Comprehensive Algorithm Metrics with Destinations")
    void testDisplayAllAlgorithmMetrics() {
        System.out.println("\n" + "=".repeat(100));
        System.out.println("COMPOSITE SCORE CALCULATOR - ALGORITHM COMPARISON (WITH DESTINATIONS)");
        System.out.println("=".repeat(100));
        
        // Create mock results for all algorithms (excluding RIP)
        createMockAlgorithmResults();
        
        // Calculate composite scores
        String error = CompositeScoreCalculator.calculateCompositeScores(gameState);
        
        // Should succeed
        assertNull(error, "Composite score calculation should succeed");
        
        // Get all results
        Map<String, AlgorithmResult> results = gameState.getAlgorithmResults();
        
        // Get BFS optimal path length for reference
        AlgorithmResult bfsResult = results.get(Constants.ALGO_BFS);
        int optimalPathLength = bfsResult.getPath().getLength();
        int totalDestinations = maze.getDestinations().size();
        
        System.out.println("\nMaze Configuration:");
        System.out.println("  Optimal Path Length (BFS baseline): " + optimalPathLength);
        System.out.println("  Total Destinations: " + totalDestinations);
        System.out.println("  Destinations: " + maze.getDestinations());
        
        System.out.println("\nNew Formula:");
        System.out.println("  Score = (0.4 × PathQuality + 0.3 × CompEfficiency + 0.2 × DestinationsVisited - 0.15 × ProtocolOverhead) / 0.9");
        System.out.println("=".repeat(100));
        
        // Display metrics for each algorithm
        String[] algorithms = {Constants.ALGO_BFS, Constants.ALGO_ASTAR, Constants.ALGO_DFS, Constants.ALGO_OSPF};
        
        for (String algoName : algorithms) {
            AlgorithmResult result = results.get(algoName);
            if (result != null) {
                displayAlgorithmMetrics(algoName, result, optimalPathLength, totalDestinations);
            }
        }
        
        // Verify all algorithms have valid scores
        for (String algoName : algorithms) {
            AlgorithmResult result = results.get(algoName);
            assertNotNull(result, "Result for " + algoName + " should exist");
            assertTrue(result.getCompositeScore() > 0, 
                      algoName + " should have positive composite score");
            assertTrue(result.getCompositeScore() <= 100, 
                      algoName + " composite score should not exceed 100");
        }
        
        System.out.println("=".repeat(100));
        System.out.println("TEST PASSED: All algorithms have valid composite scores with destination tracking\n");
    }
    
    /**
     * Test destination tracking and scoring
     */
    @Test
    @DisplayName("Destination Tracking and Scoring")
    void testDestinationTracking() {
        System.out.println("\n" + "=".repeat(100));
        System.out.println("DESTINATION TRACKING TEST");
        System.out.println("=".repeat(100));
        
        createMockAlgorithmResults();
        CompositeScoreCalculator.calculateCompositeScores(gameState);
        
        Map<String, AlgorithmResult> results = gameState.getAlgorithmResults();
        int totalDestinations = maze.getDestinations().size();
        
        System.out.println("\nTotal Destinations: " + totalDestinations);
        System.out.println("Score per Destination: " + (100.0 / totalDestinations) + "%");
        System.out.println("-".repeat(100));
        
        String[] algorithms = {Constants.ALGO_BFS, Constants.ALGO_ASTAR, Constants.ALGO_DFS, Constants.ALGO_OSPF};
        
        for (String algoName : algorithms) {
            AlgorithmResult result = results.get(algoName);
            if (result != null) {
                DestinationMetrics metrics = (DestinationMetrics) result.getData("destinationMetrics");
                
                if (metrics != null) {
                    System.out.printf("\n%s:\n", algoName);
                    System.out.printf("  Destinations Visited: %d/%d (%.1f%%)\n",
                        metrics.getVisitedCount(), totalDestinations, metrics.getVisitedPercentage());
                    System.out.printf("  Destination Score: %.2f/100\n", metrics.getScore());
                    System.out.printf("  Visit Order: %s\n", metrics.getVisitOrder());
                    
                    // Display timestamps for each destination
                    Map<Position, Integer> visitSteps = metrics.getVisitSteps();
                    if (!visitSteps.isEmpty()) {
                        System.out.println("  Visit Details:");
                        for (Position dest : metrics.getVisitOrder()) {
                            System.out.printf("    - %s at step %d\n", dest, visitSteps.get(dest));
                        }
                    }
                    
                    // Verify score calculation
                    double expectedScore = (100.0 / totalDestinations) * metrics.getVisitedCount();
                    assertEquals(expectedScore, metrics.getScore(), 0.01,
                        algoName + " destination score should match expected");
                }
            }
        }
        
        System.out.println("=".repeat(100) + "\n");
    }
    
    /**
     * Test component score breakdown with new weights
     */
    @Test
    @DisplayName("Component Score Breakdown (New Weights)")
    void testComponentScoreBreakdown() {
        System.out.println("\n" + "=".repeat(100));
        System.out.println("COMPONENT SCORE BREAKDOWN TEST");
        System.out.println("=".repeat(100));
        
        createMockAlgorithmResults();
        CompositeScoreCalculator.calculateCompositeScores(gameState);
        
        Map<String, AlgorithmResult> results = gameState.getAlgorithmResults();
        
        System.out.println("\nWeight Distribution:");
        System.out.println("  Path Quality:       40% (0.4)");
        System.out.println("  Comp Efficiency:    30% (0.3)");
        System.out.println("  Destinations:       20% (0.2)");
        System.out.println("  Protocol Overhead: -15% (0.15 penalty)");
        System.out.println("  Normalization:      0.9");
        System.out.println("-".repeat(100));
        
        String[] algorithms = {Constants.ALGO_BFS, Constants.ALGO_ASTAR, Constants.ALGO_DFS, Constants.ALGO_OSPF};
        
        for (String algoName : algorithms) {
            AlgorithmResult result = results.get(algoName);
            if (result != null) {
                double pathQuality = (Double) result.getData("pathQuality");
                double compEfficiency = (Double) result.getData("compEfficiency");
                double destinationsScore = (Double) result.getData("destinationsScore");
                double protocolOverhead = (Double) result.getData("protocolOverhead");
                
                double pathContribution = pathQuality * 0.4;
                double efficiencyContribution = compEfficiency * 0.3;
                double destinationsContribution = destinationsScore * 0.2;
                double overheadPenalty = protocolOverhead * 0.15;
                
                double rawScore = pathContribution + efficiencyContribution + 
                                destinationsContribution - overheadPenalty;
                double finalScore = (rawScore / 0.9);
                
                System.out.printf("\n%s:\n", algoName);
                System.out.printf("  Path Quality:       %6.2f%% × 0.4 = %6.2f\n", 
                    pathQuality, pathContribution);
                System.out.printf("  Comp Efficiency:    %6.2f%% × 0.3 = %6.2f\n", 
                    compEfficiency, efficiencyContribution);
                System.out.printf("  Destinations:       %6.2f%% × 0.2 = %6.2f\n", 
                    destinationsScore, destinationsContribution);
                System.out.printf("  Protocol Overhead:  %6.2f%% × -0.15 = %6.2f\n", 
                    protocolOverhead, -overheadPenalty);
                System.out.printf("  Raw Score:          %6.2f\n", rawScore);
                System.out.printf("  ► FINAL SCORE:      %6.2f * 0.9 (after normalization)\n", finalScore);
                
                // Verify calculation
                assertEquals(result.getCompositeScore(), finalScore, 0.01,
                    algoName + " composite score should match calculated value");
            }
        }
        
        System.out.println("=".repeat(100) + "\n");
    }
    
    /**
     * Test that algorithms visiting more destinations score higher
     */
    @Test
    @DisplayName("Destinations Impact on Score")
    void testDestinationsImpact() {
        System.out.println("\n" + "=".repeat(100));
        System.out.println("DESTINATIONS IMPACT TEST");
        System.out.println("=".repeat(100));
        
        createMockAlgorithmResults();
        CompositeScoreCalculator.calculateCompositeScores(gameState);
        
        Map<String, AlgorithmResult> results = gameState.getAlgorithmResults();
        
        // BFS visits all destinations, DFS visits only 1
        AlgorithmResult bfsResult = results.get(Constants.ALGO_BFS);
        AlgorithmResult dfsResult = results.get(Constants.ALGO_DFS);
        
        DestinationMetrics bfsMetrics = (DestinationMetrics) bfsResult.getData("destinationMetrics");
        DestinationMetrics dfsMetrics = (DestinationMetrics) dfsResult.getData("destinationMetrics");
        
        System.out.println("\nComparing BFS vs DFS destination impact:");
        System.out.printf("  BFS Destinations: %d/%d (%.2f score)\n",
            bfsMetrics.getVisitedCount(), maze.getDestinations().size(), bfsMetrics.getScore());
        System.out.printf("  DFS Destinations: %d/%d (%.2f score)\n",
            dfsMetrics.getVisitedCount(), maze.getDestinations().size(), dfsMetrics.getScore());
        
        assertTrue(bfsMetrics.getVisitedCount() > dfsMetrics.getVisitedCount(),
            "BFS should visit more destinations than DFS");
        assertTrue(bfsMetrics.getScore() > dfsMetrics.getScore(),
            "BFS should have higher destination score than DFS");
        
        System.out.println("\nDestination component contributes 20% to final score.");
        System.out.println("=".repeat(100) + "\n");
    }
    
    /**
     * Test composite score ranking with new formula
     */
    @Test
    @DisplayName("Composite Score Ranking (New Formula)")
    void testCompositeScoreRanking() {
        System.out.println("\n" + "=".repeat(100));
        System.out.println("COMPOSITE SCORE RANKING TEST (NEW FORMULA)");
        System.out.println("=".repeat(100));
        
        createMockAlgorithmResults();
        CompositeScoreCalculator.calculateCompositeScores(gameState);
        
        Map<String, AlgorithmResult> results = gameState.getAlgorithmResults();
        
        // Create ranking
        List<Map.Entry<String, AlgorithmResult>> ranking = new ArrayList<>(results.entrySet());
        ranking.removeIf(entry -> entry.getKey().equals("Player")); // Exclude player
        ranking.sort((a, b) -> Double.compare(
            b.getValue().getCompositeScore(), 
            a.getValue().getCompositeScore()
        ));
        
        System.out.println("\nAlgorithm Ranking (Best to Worst):");
        System.out.println("-".repeat(100));
        System.out.printf("%-6s %-10s %12s %12s %12s %12s %12s\n",
            "Rank", "Algorithm", "Path Quality", "Efficiency", "Destinations", "Overhead", "Final Score");
        System.out.println("-".repeat(100));
        
        int rank = 1;
        for (Map.Entry<String, AlgorithmResult> entry : ranking) {
            String algoName = entry.getKey();
            AlgorithmResult result = entry.getValue();
            
            double pathQuality = (Double) result.getData("pathQuality");
            double compEfficiency = (Double) result.getData("compEfficiency");
            double destinationsScore = (Double) result.getData("destinationsScore");
            double protocolOverhead = (Double) result.getData("protocolOverhead");
            
            System.out.printf("%-6d %-10s %11.2f%% %11.2f%% %11.2f%% %11.2f%% %11.2f\n",
                rank++, algoName, pathQuality, compEfficiency, 
                destinationsScore, protocolOverhead, result.getCompositeScore());
        }
        
        System.out.println("=".repeat(100) + "\n");
    }
    
    /**
     * Display detailed metrics for a single algorithm
     */
    private void displayAlgorithmMetrics(String algoName, AlgorithmResult result, 
                                        int optimalPathLength, int totalDestinations) {
        System.out.println("\n" + algoName.toUpperCase());
        System.out.println("-".repeat(100));
        
        // Basic metrics
        int pathLength = result.getPath().getLength();
        int nodesExplored = result.getNodesExplored();
        long timeMs = result.getExecutionTimeMs();
        
        System.out.printf("  Path Length:          %d cells\n", pathLength);
        System.out.printf("  Nodes Explored:       %d cells\n", nodesExplored);
        System.out.printf("  Execution Time:       %d ms\n", timeMs);
        
        // Component scores
        double pathQuality = (Double) result.getData("pathQuality");
        double compEfficiency = (Double) result.getData("compEfficiency");
        double destinationsScore = (Double) result.getData("destinationsScore");
        double protocolOverhead = (Double) result.getData("protocolOverhead");
        
        System.out.printf("  Path Quality:         %.2f%% (optimal: %d, actual: %d)\n", 
            pathQuality, optimalPathLength, pathLength);
        System.out.printf("  Comp. Efficiency:     %.2f%% (path/nodes ratio)\n", compEfficiency);
        
        // Destination metrics
        DestinationMetrics destMetrics = (DestinationMetrics) result.getData("destinationMetrics");
        if (destMetrics != null) {
            System.out.printf("  Destinations Visited: %d/%d (%.1f%%, score: %.2f)\n",
                destMetrics.getVisitedCount(), totalDestinations,
                destMetrics.getVisitedPercentage(), destinationsScore);
        }
        
        // Protocol overhead (OSPF only)
        if (algoName.equals(Constants.ALGO_OSPF) && protocolOverhead > 0) {
            System.out.printf("  Protocol Overhead:    %.2f%% (penalty)\n", protocolOverhead);
        } else {
            System.out.printf("  Protocol Overhead:    0.00%% (no protocol)\n");
        }
        
        // Composite score
        System.out.printf("  ► COMPOSITE SCORE:    %.2f / 100\n", result.getCompositeScore());
    }
    
    /**
     * Create mock algorithm results with destination coverage
     */
    private void createMockAlgorithmResults() {
        List<Position> allDestinations = maze.getDestinations();
        
        // BFS - optimal path, visits all destinations
        List<Position> bfsPositions = new ArrayList<>(Arrays.asList(
            new Position(0, 0),
            new Position(1, 0),
            new Position(2, 0),
            new Position(3, 0),
            new Position(3, 1),
            new Position(3, 2),
            new Position(3, 3), // Destination 1
            new Position(4, 3),
            new Position(5, 3),
            new Position(5, 4),
            new Position(5, 5), // Destination 2
            new Position(6, 5),
            new Position(7, 5),
            new Position(7, 6),
            new Position(7, 7)  // Destination 3
        ));
        Path bfsPath = new Path(bfsPositions, Constants.ALGO_BFS);
        AlgorithmResult bfsResult = new AlgorithmResult(bfsPath, 50, 10);
        gameState.addAlgorithmResult(Constants.ALGO_BFS, bfsResult);
        
        // A* - optimal path, visits all destinations, fewer nodes explored
        Path astarPath = new Path(bfsPositions, Constants.ALGO_ASTAR);
        AlgorithmResult astarResult = new AlgorithmResult(astarPath, 25, 8);
        gameState.addAlgorithmResult(Constants.ALGO_ASTAR, astarResult);
        
        // DFS - longer path, visits only 1 destination
        List<Position> dfsPositions = new ArrayList<>(Arrays.asList(
            new Position(0, 0),
            new Position(1, 0),
            new Position(2, 0),
            new Position(3, 0),
            new Position(3, 1),
            new Position(3, 2),
            new Position(3, 3), // Destination 1 only
            new Position(3, 4),
            new Position(3, 5),
            new Position(4, 5),
            new Position(4, 6),
            new Position(4, 7),
            new Position(5, 7),
            new Position(6, 7),
            new Position(7, 7)  // End but misses destination 2
        ));
        Path dfsPath = new Path(dfsPositions, Constants.ALGO_DFS);
        AlgorithmResult dfsResult = new AlgorithmResult(dfsPath, 80, 15);
        gameState.addAlgorithmResult(Constants.ALGO_DFS, dfsResult);
        
        // OSPF - optimal path but with protocol overhead
        Path ospfPath = new Path(bfsPositions, Constants.ALGO_OSPF);
        AlgorithmResult ospfResult = new AlgorithmResult(ospfPath, 60, 20);
        
        // Add OSPF protocol data
        Map<Position, Map<Position, Position>> spfTrees = new HashMap<>();
        for (int i = 0; i < 15; i++) {
            Map<Position, Position> tree = new HashMap<>();
            for (int j = 0; j < 10; j++) {
                tree.put(new Position(j, 0), new Position(j > 0 ? j-1 : 0, 0));
            }
            spfTrees.put(new Position(i, 0), tree);
        }
        ospfResult.addData("spfTrees", spfTrees);
        gameState.addAlgorithmResult(Constants.ALGO_OSPF, ospfResult);
    }
}
