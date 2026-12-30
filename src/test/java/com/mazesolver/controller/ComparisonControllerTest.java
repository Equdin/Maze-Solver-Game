package com.mazesolver.controller;

import com.mazesolver.algorithm.*;
import com.mazesolver.model.*;
import com.mazesolver.util.Constants;
import com.mazesolver.util.CompositeScoreCalculator;
import javafx.application.Platform;
//import javafx.embed.swing.JFXPanel;
import javafx.stage.Stage;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;

/**
 * Test suite for ComparisonController
 */
class ComparisonControllerTest {
    
    private Stage stage;
    private GameState gameState;
    private Maze maze;
    
//    @BeforeAll
//    static void initJavaFX() {
//        new JFXPanel(); // Initialize JavaFX toolkit
//    }
    
    @BeforeEach
    void setUp() {
        maze = new Maze(10, 10);
        maze.setStartPosition(new Position(0, 0));
        maze.addDestination(new Position(3, 3));
        maze.addDestination(new Position(5, 5));
        maze.addDestination(new Position(7, 7));
        gameState = new GameState(maze);
        
        createMockAlgorithmResults();
        CompositeScoreCalculator.calculateCompositeScores(gameState);
    }
    
//    @Test
//    @DisplayName("Test Controller Creation")
//    void testControllerCreation() {
//        Platform.runLater(() -> {
//            stage = new Stage();
//            ComparisonController controller = new ComparisonController(stage, gameState);
//            assertNotNull(controller);
//            assertNotNull(controller.getView());
//        });
//    }
    
    @Test
    @DisplayName("Display all algorithms")
    void testDisplayAllAlgorithmsResults() {
        Map<String, AlgorithmResult> results = gameState.getAlgorithmResults();

        // The comparison screen shows one entry per algorithm offered by the factory
        for (String algoName : AlgorithmFactory.getAllAlgorithmNames()) {
            AlgorithmResult result = results.get(algoName);
            assertNotNull(result, algoName + " should have a result to display");
            assertEquals(algoName, result.getPath().getAlgorithmName(), "Result should belong to " + algoName);
            assertTrue(result.getCompositeScore() > 0, algoName + " should have a score to display");
        }
    }

    @Test
    @DisplayName("Test All Algorithms Have Results")
    void testAllAlgorithmsHaveResults() {
        Map<String, AlgorithmResult> results = gameState.getAlgorithmResults();
        
        assertTrue(results.containsKey(Constants.ALGO_BFS), "BFS should have results");
        assertTrue(results.containsKey(Constants.ALGO_ASTAR), "A* should have results");
        assertTrue(results.containsKey(Constants.ALGO_DFS), "DFS should have results");
        assertTrue(results.containsKey(Constants.ALGO_OSPF), "OSPF should have results");
        assertTrue(results.containsKey("Player"), "Player should have results");
    }
    
    @Test
    @DisplayName("Test Metrics Display Data")
    void testMetricsDisplayData() {
        Map<String, AlgorithmResult> results = gameState.getAlgorithmResults();
        
        for (String algoName : AlgorithmFactory.getAllAlgorithmNames()) {
            AlgorithmResult result = results.get(algoName);
            assertNotNull(result, algoName + " should have result");
            assertTrue(result.getPath().getLength() > 0, algoName + " should have path");
            assertTrue(result.getNodesExplored() > 0, algoName + " should have explored nodes");
            assertTrue(result.getCompositeScore() >= 0, algoName + " should have valid score");
            assertTrue(result.getCompositeScore() <= 100, algoName + " score should be <= 100");
        }
    }
    
    @Test
    @DisplayName("Test Destination Metrics Exist")
    void testDestinationMetricsExist() {
        Map<String, AlgorithmResult> results = gameState.getAlgorithmResults();
        
        String[] algorithms = {Constants.ALGO_BFS, Constants.ALGO_ASTAR, 
                              Constants.ALGO_DFS, Constants.ALGO_OSPF, "Player"};
        
        for (String algoName : algorithms) {
            AlgorithmResult result = results.get(algoName);
            assertNotNull(result, algoName + " should have result");
            
            Object metricsObj = result.getData("destinationMetrics");
            assertNotNull(metricsObj, algoName + " should have destination metrics");
        }
    }
    
    @Test
    @DisplayName("Test Graph Series Creation")
    void testGraphSeriesCreation() {
        Map<String, AlgorithmResult> results = gameState.getAlgorithmResults();
        int seriesCount = 0;
        
        String[] algorithms = {Constants.ALGO_BFS, Constants.ALGO_ASTAR, 
                              Constants.ALGO_DFS, Constants.ALGO_OSPF};
        
        for (String algoName : algorithms) {
            AlgorithmResult result = results.get(algoName);
            if (result != null && result.getData("destinationMetrics") != null) {
                seriesCount++;
            }
        }
        
        AlgorithmResult playerResult = results.get("Player");
        if (playerResult != null && playerResult.getData("destinationMetrics") != null) {
            seriesCount++;
        }
        
        assertEquals(5, seriesCount, "Should have 5 series (4 algorithms + player)");
    }
    
    @Test
    @DisplayName("Test Player Performance Metrics")
    void testPlayerPerformanceMetrics() {
        Player player = gameState.getPlayer();
        AlgorithmResult playerResult = gameState.getAlgorithmResults().get("Player");
        
        assertNotNull(playerResult, "Player should have result");
        assertTrue(playerResult.getCompositeScore() >= 0, "Player score should be >= 0");
        assertTrue(playerResult.getCompositeScore() <= 100, "Player score should be <= 100");
    }
    
    @Test
    @DisplayName("Test Composite Scores Calculated")
    void testCompositeScoresCalculated() {
        Map<String, AlgorithmResult> results = gameState.getAlgorithmResults();
        
        for (Map.Entry<String, AlgorithmResult> entry : results.entrySet()) {
            AlgorithmResult result = entry.getValue();
            assertTrue(result.getCompositeScore() > 0 || 
                      (entry.getKey().equals("Player") && result.getCompositeScore() >= 0),
                      entry.getKey() + " should have calculated composite score");
        }
    }
    
    @Test
    @DisplayName("Test Algorithm Ranking")
    void testAlgorithmRanking() {
        Map<String, AlgorithmResult> results = gameState.getAlgorithmResults();
        
        List<Map.Entry<String, AlgorithmResult>> ranking = new ArrayList<>(results.entrySet());
        ranking.removeIf(entry -> entry.getKey().equals("Player"));
        ranking.sort((a, b) -> Double.compare(
            b.getValue().getCompositeScore(), 
            a.getValue().getCompositeScore()
        ));
        
        assertEquals(4, ranking.size(), "Should have 4 algorithms in ranking");
        
        String topAlgorithm = ranking.get(0).getKey();
        assertTrue(topAlgorithm.equals(Constants.ALGO_ASTAR) || 
                  topAlgorithm.equals(Constants.ALGO_BFS),
                  "A* or BFS should typically score highest");
    }
    
    private void createMockAlgorithmResults() {
        List<Position> bfsPositions = Arrays.asList(
            new Position(0, 0), new Position(1, 0), new Position(1, 1),
            new Position(2, 2), new Position(3, 3),
            new Position(4, 4), new Position(5, 5),
            new Position(6, 6), new Position(7, 7)
        );
        Path bfsPath = new Path(bfsPositions, Constants.ALGO_BFS);
        AlgorithmResult bfsResult = new AlgorithmResult(bfsPath, 50, 10);
        gameState.addAlgorithmResult(Constants.ALGO_BFS, bfsResult);
        
        List<Position> astarPositions = Arrays.asList(
            new Position(0, 0), new Position(1, 1), new Position(2, 2),
            new Position(3, 3), new Position(4, 4), new Position(5, 5),
            new Position(6, 6), new Position(7, 7)
        );
        Path astarPath = new Path(astarPositions, Constants.ALGO_ASTAR);
        AlgorithmResult astarResult = new AlgorithmResult(astarPath, 25, 8);
        gameState.addAlgorithmResult(Constants.ALGO_ASTAR, astarResult);
        
        List<Position> dfsPositions = new ArrayList<>();
        for (int i = 0; i <= 7; i++) {
            dfsPositions.add(new Position(i, 0));
        }
        dfsPositions.add(new Position(3, 3));
        for (int i = 4; i <= 7; i++) {
            dfsPositions.add(new Position(i, i));
        }
        Path dfsPath = new Path(dfsPositions, Constants.ALGO_DFS);
        AlgorithmResult dfsResult = new AlgorithmResult(dfsPath, 80, 15);
        gameState.addAlgorithmResult(Constants.ALGO_DFS, dfsResult);
        
        Path ospfPath = new Path(astarPositions, Constants.ALGO_OSPF);
        AlgorithmResult ospfResult = new AlgorithmResult(ospfPath, 60, 20);
        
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
