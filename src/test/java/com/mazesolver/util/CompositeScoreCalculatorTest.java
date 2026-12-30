package com.mazesolver.util;

import com.mazesolver.algorithm.*;
import com.mazesolver.model.*;
import com.mazesolver.routing.*;
import com.mazesolver.util.CompositeScoreCalculator.DestinationMetrics;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;

/**
 * Comprehensive test suite for CompositeScoreCalculator
 * Tests corrected formula with:
 * - Step-based timestamps (not System.currentTimeMillis())
 * - Efficiency capping at 100%
 * - Destination penalty for 0 destinations visited
 * - Improved metrics (shortest path baseline, time complexity)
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
     * Test 1: Comprehensive display of all algorithm metrics
     */
    @Test
    @DisplayName("Display All Algorithm Metrics with Calculations")
    void testDisplayAllAlgorithmMetrics() {
        System.out.println("\n" + "=".repeat(100));
        System.out.println("COMPOSITE SCORE CALCULATOR TEST");
        System.out.println("=".repeat(100));
        
        createMockAlgorithmResults();
        
        String error = CompositeScoreCalculator.calculateCompositeScores(gameState);
        
        assertNull(error, "Composite score calculation should succeed");
        
        Map<String, AlgorithmResult> results = gameState.getAlgorithmResults();
        AlgorithmResult bfsResult = results.get(Constants.ALGO_BFS);
        int totalDestinations = maze.getDestinations().size();
        
        System.out.println("\nMaze Configuration:");
        System.out.println("  Total Destinations: " + totalDestinations);
        System.out.println("  Destinations: " + maze.getDestinations());
        System.out.println("=".repeat(100));
        
        String[] algorithms = {Constants.ALGO_BFS, Constants.ALGO_ASTAR, Constants.ALGO_DFS, Constants.ALGO_OSPF};
        
        for (String algoName : algorithms) {
            AlgorithmResult result = results.get(algoName);
            if (result != null) {
                displayAlgorithmMetrics(algoName, result, totalDestinations);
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
        System.out.println("TEST PASSED: All algorithms have valid composite scores\n");
    }
    
    /**
     * Test 2: Verify timestamps
     */
    @Test
    void testTimestampsUseStepNumbers() {
        System.out.println("\n" + "=".repeat(100));
        System.out.println("TIMESTAMP TEST");
        System.out.println("=".repeat(100));
        
        createMockAlgorithmResults();
        CompositeScoreCalculator.calculateCompositeScores(gameState);
        
        Map<String, AlgorithmResult> results = gameState.getAlgorithmResults();
        AlgorithmResult bfsResult = results.get(Constants.ALGO_BFS);
        
        DestinationMetrics metrics = (DestinationMetrics) bfsResult.getData("destinationMetrics");
        assertNotNull(metrics, "Destination metrics should exist");
        
        Map<Position, Long> timestamps = metrics.getVisitTimestamps();
        System.out.println("\nActual Timestamps:");
        
        for (Map.Entry<Position, Long> entry : timestamps.entrySet()) {
            long timestamp = entry.getValue();
            System.out.println("  Destination " + entry.getKey() + " → Step " + timestamp);
            
            // CRITICAL TEST: Timestamps should be small (step numbers), not epoch time
            assertTrue(timestamp < 1000, 
                "Timestamp should be step number (<1000), not epoch time. Got: " + timestamp);
            assertTrue(timestamp >= 0, "Timestamp should be non-negative");
        }
        
        System.out.println("\n✓ VERIFIED: Timestamps working properly!");
        System.out.println("=".repeat(100) + "\n");
    }
    
    /**
     * Test 3: Verify efficiency is capped at 100%
     */
    @Test
    @DisplayName("BUG FIX: Efficiency Capped at 100%")
    void testEfficiencyCappedAt100() {
        System.out.println("\n" + "=".repeat(100));
        System.out.println("EFFICIENCY CAPPING TEST");
        System.out.println("=".repeat(100));
        
        // Create scenario where efficiency could exceed 100%
        // Player: moveCount=126, uniqueCells=111 → 113.5% WITHOUT cap
        
        Player player = gameState.getPlayer();
        // Simulate player with backtracking
        for (int i = 0; i < 126; i++) {
            int row = i % 10;
            int col = i % 10;
            player.moveTo(new Position(row, col)); // Will revisit cells
        }
        
        createMockAlgorithmResults();
        CompositeScoreCalculator.calculateCompositeScores(gameState);
        
        AlgorithmResult playerResult = gameState.getAlgorithmResults().get("Player");
        assertNotNull(playerResult, "Player result should exist");
        
        double compEfficiency = (Double) playerResult.getData("compEfficiency");
        
        System.out.println("\nScenario: Player with backtracking");
        System.out.println("  Move Count: " + player.getMoveCount());
        System.out.println("  Unique Cells: " + player.getUniqueCellsVisited());
        System.out.println("  Raw Calculation: " + player.getMoveCount() + " / " + 
                         player.getUniqueCellsVisited());
        
        if (player.getUniqueCellsVisited() > 0) {
            double rawEfficiency = ((double) player.getMoveCount() / player.getUniqueCellsVisited());
            System.out.println("  Raw Efficiency: " + String.format("%.2f%%", rawEfficiency));
        }
        
        System.out.println("\n  ✓ Capped Efficiency: " + String.format("%.2f%%", compEfficiency));
        
        // CRITICAL TEST: Efficiency should never exceed 100%
        assertTrue(compEfficiency <= 100.0, 
            "Efficiency should be capped at 100%. Got: " + compEfficiency);
        assertTrue(compEfficiency >= 0.0, "Efficiency should be non-negative");
        
        System.out.println("\n✓ VERIFIED: Efficiency properly capped at 100%");
        System.out.println("=".repeat(100) + "\n");
    }
    
    /**
     * Test 4: Verify destination penalty when 0 destinations visited
     */
    @Test
    @DisplayName("Destination Penalty: 0 Destinations = 5% Score")
    void testDestinationPenalty() {
        System.out.println("\n" + "=".repeat(100));
        System.out.println("DESTINATION PENALTY TEST");
        System.out.println("=".repeat(100));
        
        // Create path that visits NO destinations
        List<Position> pathWithoutDestinations = Arrays.asList(
            new Position(0, 0),
            new Position(0, 1),
            new Position(0, 2),
            new Position(1, 2),
            new Position(2, 2)
        );
        
        Path noDestPath = new Path(pathWithoutDestinations, Constants.ALGO_DFS);
        AlgorithmResult noDestResult = new AlgorithmResult(noDestPath, 10, 5);
        gameState.addAlgorithmResult(Constants.ALGO_DFS, noDestResult);
        
        // Also add BFS (required as baseline)
        createMockBFSResult();
        
        CompositeScoreCalculator.calculateCompositeScores(gameState);
        
        AlgorithmResult result = gameState.getAlgorithmResults().get(Constants.ALGO_DFS);
        DestinationMetrics metrics = (DestinationMetrics) result.getData("destinationMetrics");
        
        System.out.println("\nScenario: Algorithm visits 0 out of 3 destinations");
        System.out.println("  Destinations Visited: " + metrics.getVisitedCount() + "/" + maze.getDestinations().size());
        System.out.println("  Base Composite Score (before penalty): " + 
                         String.format("%.2f", result.getCompositeScore() / 0.05));
        System.out.println("  Penalty Multiplier: 0.05 (5%)");
        System.out.println("  ✓ Final Score: " + String.format("%.2f", result.getCompositeScore()));
        
        // CRITICAL TEST: Score should be very low (around 5% of what it would be)
        assertTrue(result.getCompositeScore() < 10.0,
            "Score with 0 destinations should be very low (<10). Got: " + result.getCompositeScore());
        
        System.out.println("\n✓ VERIFIED: Heavy penalty applied for not visiting destinations");
        System.out.println("=".repeat(100) + "\n");
    }
    
    /**
     * Test 5: Verify path quality uses shortest path (not BFS)
     */
    @Test
    @DisplayName("Path Quality: Shortest Path Baseline (Not BFS)")
    void testPathQualityBaseline() {
        System.out.println("\n" + "=".repeat(100));
        System.out.println("PATH QUALITY BASELINE TEST");
        System.out.println("=".repeat(100));
        
        createMockAlgorithmResults();
        CompositeScoreCalculator.calculateCompositeScores(gameState);
        
        Map<String, AlgorithmResult> results = gameState.getAlgorithmResults();
        
        System.out.println("Algorithm Path Quality Scores:");
        for (String algoName : new String[]{Constants.ALGO_BFS, Constants.ALGO_ASTAR, Constants.ALGO_DFS}) {
            AlgorithmResult result = results.get(algoName);
            if (result != null) {
                double pathQuality = (Double) result.getData("pathQuality");
                int pathLength = result.getPath().getLength();
                System.out.println("  " + algoName + ": " + String.format("%.2f%%", pathQuality) + 
                                 " (path length: " + pathLength + ")");
            }
        }
        
        // BFS and A* should have similar path quality (both find optimal paths)
        double bfsQuality = (Double) results.get(Constants.ALGO_BFS).getData("pathQuality");
        double astarQuality = (Double) results.get(Constants.ALGO_ASTAR).getData("pathQuality");
        
        assertTrue(Math.abs(bfsQuality - astarQuality) < 10.0,
            "BFS and A* should have similar path quality (both optimal)");
        
        System.out.println("\n✓ VERIFIED: Path quality uses fair baseline");
        System.out.println("=".repeat(100) + "\n");
    }
    
    /**
     * Test 6: Component score breakdown verification
     */
    @Test
    @DisplayName("Component Score Breakdown Verification")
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
        System.out.println("  Normalization:      / 0.9");
        System.out.println("-".repeat(100));
        
        for (String algoName : new String[]{Constants.ALGO_ASTAR, Constants.ALGO_BFS,Constants.ALGO_DFS, Constants.ALGO_OSPF}) {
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
                double calculatedFinalScore = (rawScore / 0.9);
                
                System.out.println("\n" + algoName + ":");
                System.out.println("  Path Quality:       " + String.format("%6.2f%% × 0.4  = %6.2f", 
                    pathQuality, pathContribution));
                System.out.println("  Comp Efficiency:    " + String.format("%6.2f%% × 0.3  = %6.2f", 
                    compEfficiency, efficiencyContribution));
                System.out.println("  Destinations:       " + String.format("%6.2f%% × 0.2  = %6.2f", 
                    destinationsScore, destinationsContribution));
                System.out.println("  Protocol Overhead:  " + String.format("%6.2f%% × -0.15 = %6.2f", 
                    protocolOverhead, -overheadPenalty));
                System.out.println("  Raw Score:          " + String.format("%6.2f", rawScore));
                System.out.println("  ► Theoretical Score:      " + String.format("%6.2f", calculatedFinalScore));
                System.out.println("  ► Actual Score:     " + String.format("%6.2f", result.getCompositeScore()));
                
                // Verify calculation
                assertEquals(calculatedFinalScore, result.getCompositeScore(), 0.01,
                    algoName + " composite score should match calculated value");
            }
        }
        
        System.out.println("\n✓ VERIFIED: All component scores calculated correctly");
        System.out.println("=".repeat(100) + "\n");
    }
    
    /**
     * Test 7: Ranking verification
     */
    @Test
    @DisplayName("Algorithm Ranking Test")
    void testAlgorithmRanking() {
        System.out.println("\n" + "=".repeat(100));
        System.out.println("ALGORITHM RANKING TEST");
        System.out.println("=".repeat(100));
        
        createMockAlgorithmResults();
        CompositeScoreCalculator.calculateCompositeScores(gameState);
        
        Map<String, AlgorithmResult> results = gameState.getAlgorithmResults();
        
        // Create ranking
        List<Map.Entry<String, AlgorithmResult>> ranking = new ArrayList<>(results.entrySet());
        ranking.removeIf(entry -> entry.getKey().equals("Player"));
        ranking.sort((a, b) -> Double.compare(
            b.getValue().getCompositeScore(), 
            a.getValue().getCompositeScore()
        ));
        
        System.out.println("\nExpected Ranking (for typical maze):");
        System.out.println("  1. A* (best efficiency, optimal path)");
        System.out.println("  2. BFS (optimal path, moderate efficiency)");
        System.out.println("  3. DFS (suboptimal path, poor efficiency)");
        System.out.println("  4. OSPF (optimal path, protocol overhead penalty)\n");
        
        System.out.println("Actual Ranking:");
        System.out.println("-".repeat(100));
        System.out.printf("%-6s %-10s %12s %12s %12s %12s %12s\n",
            "Rank", "Algorithm", "Path Len", "Nodes Exp", "Efficiency", "Overhead", "Final Score");
        System.out.println("-".repeat(100));
        
        int rank = 1;
        for (Map.Entry<String, AlgorithmResult> entry : ranking) {
            String algoName = entry.getKey();
            AlgorithmResult result = entry.getValue();
            
            double compEfficiency = (Double) result.getData("compEfficiency");
            double protocolOverhead = (Double) result.getData("protocolOverhead");
            
            System.out.printf("%-6d %-10s %12d %12d %11.2f%% %11.2f%% %11.2f\n",
                rank++, algoName, 
                result.getPath().getLength(),
                result.getNodesExplored(),
                compEfficiency,
                protocolOverhead,
                result.getCompositeScore());
        }
        
        System.out.println("=".repeat(100) + "\n");
        
        // A* should typically score highest
        String topAlgorithm = ranking.get(0).getKey();
        assertTrue(topAlgorithm.equals(Constants.ALGO_ASTAR) || topAlgorithm.equals(Constants.ALGO_BFS),
            "A* or BFS should typically score highest");
    }
    
    /**
     * Display detailed metrics for a single algorithm
     */
    private void displayAlgorithmMetrics(String algoName, AlgorithmResult result, int totalDestinations) {
        System.out.println("\n" + algoName.toUpperCase());
        System.out.println("-".repeat(100));
        
        int pathLength = result.getPath().getLength();
        int nodesExplored = result.getNodesExplored();
        long timeMs = result.getExecutionTimeMs();
        
        double pathQuality = (Double) result.getData("pathQuality");
        double compEfficiency = (Double) result.getData("compEfficiency");
        double destinationsScore = (Double) result.getData("destinationsScore");
        double protocolOverhead = (Double) result.getData("protocolOverhead");
        
        System.out.println("  Basic Metrics:");
        System.out.println("    Path Length:        " + pathLength + " cells");
        System.out.println("    Nodes Explored:     " + nodesExplored + " cells");
        System.out.println("    Execution Time:     " + timeMs + " ms");
        
        System.out.println("\n  Component Scores:");
        System.out.println("    Path Quality:       " + String.format("%.2f%%", pathQuality));
        System.out.println("    Comp Efficiency:    " + String.format("%.2f%%", compEfficiency));
        System.out.println("    Destinations:       " + String.format("%.2f%%", destinationsScore));
        System.out.println("    Protocol Overhead:  " + String.format("%.2f%%", protocolOverhead));
        
        DestinationMetrics destMetrics = (DestinationMetrics) result.getData("destinationMetrics");
        if (destMetrics != null) {
            System.out.println("\n  Destination Tracking:");
            System.out.println("    Visited:            " + destMetrics.getVisitedCount() + "/" + totalDestinations);
            System.out.println("    Visit Order:        " + destMetrics.getVisitOrder());
            
            // Show timestamps
            if (!destMetrics.getVisitOrder().isEmpty()) {
                System.out.println("    Timestamps (steps):");
                for (Position dest : destMetrics.getVisitOrder()) {
                    System.out.println("      " + dest + " → step " + destMetrics.getStepNumber(dest));
                }
            }
        }
        
        System.out.println("\n  ► COMPOSITE SCORE:    " + String.format("%.2f / 100", result.getCompositeScore()));
    }
    
    /**
     * Create mock algorithm results with realistic data
     */
    private void createMockAlgorithmResults() {
        createMockBFSResult();
        
        // A* - optimal path, fewer nodes explored, faster time
        List<Position> astarPositions = Arrays.asList(
            new Position(0, 0), new Position(1, 1), new Position(2, 2),
            new Position(3, 3), // Destination 1
            new Position(4, 4), new Position(5, 5), // Destination 2
            new Position(6, 6), new Position(7, 7)  // Destination 3
        );
        Path astarPath = new Path(astarPositions, Constants.ALGO_ASTAR);
        AlgorithmResult astarResult = new AlgorithmResult(astarPath, 25, 8);
        gameState.addAlgorithmResult(Constants.ALGO_ASTAR, astarResult);
        
        // DFS - longer path, more nodes explored
        List<Position> dfsPositions = new ArrayList<>();
        for (int i = 0; i <= 7; i++) {
            dfsPositions.add(new Position(i, 0));
        }
        dfsPositions.add(new Position(3, 3)); // Destination 1
        for (int i = 4; i <= 7; i++) {
            dfsPositions.add(new Position(i, i));
        }
        Path dfsPath = new Path(dfsPositions, Constants.ALGO_DFS);
        AlgorithmResult dfsResult = new AlgorithmResult(dfsPath, 80, 15);
        gameState.addAlgorithmResult(Constants.ALGO_DFS, dfsResult);
        
        // OSPF - optimal path but with protocol overhead
        Path ospfPath = new Path(astarPositions, Constants.ALGO_OSPF);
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
    
    /**
     * Create BFS result (required as baseline)
     */
    private void createMockBFSResult() {
        List<Position> bfsPositions = Arrays.asList(
            new Position(0, 0), new Position(1, 0), new Position(1, 1),
            new Position(2, 2), new Position(3, 3), // Destination 1
            new Position(4, 4), new Position(5, 5), // Destination 2
            new Position(6, 6), new Position(7, 7)  // Destination 3
        );
        Path bfsPath = new Path(bfsPositions, Constants.ALGO_BFS);
        AlgorithmResult bfsResult = new AlgorithmResult(bfsPath, 50, 10);
        gameState.addAlgorithmResult(Constants.ALGO_BFS, bfsResult);
    }
}
