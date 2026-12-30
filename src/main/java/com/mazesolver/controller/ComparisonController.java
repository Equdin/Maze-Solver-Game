package com.mazesolver.controller;

import javafx.geometry.*;
import javafx.scene.Scene;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import com.mazesolver.algorithm.*;
import com.mazesolver.model.*;
import com.mazesolver.view.ColorScheme;
import com.mazesolver.util.Constants;
import com.mazesolver.util.CompositeScoreCalculator.DestinationMetrics;
import java.util.*;

/**
 * Controller for algorithm comparison screen with time-series destination graph
 */
public class ComparisonController {
    
    private final Stage stage;
    private final BorderPane view;
    private final GameState gameState;
    
    public ComparisonController(Stage stage, GameState gameState) {
        this.stage = stage;
        this.gameState = gameState;
        this.view = createView();
    }
    
    private BorderPane createView() {
        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: " + toHex(ColorScheme.BACKGROUND));
        
        // Top: Title
        Label title = new Label("Algorithm Comparison");
        title.setStyle("-fx-font-size: 32px; -fx-font-weight: bold; -fx-text-fill: " + 
                      toHex(ColorScheme.TEXT_PRIMARY));
        title.setPadding(new Insets(20));
        HBox titleBox = new HBox(title);
        titleBox.setAlignment(Pos.CENTER);
        titleBox.setStyle("-fx-background-color: " + toHex(ColorScheme.PANEL_BG));
        root.setTop(titleBox);
        
        // Center: Split between metrics and time-series graph
        HBox centerContent = new HBox(10);
        centerContent.getChildren().addAll(createMetricsTable(), createDestinationTimeSeriesPanel());
        
        ScrollPane centerScroll = new ScrollPane(centerContent);
        centerScroll.setFitToWidth(true);
        centerScroll.setStyle("-fx-background: " + toHex(ColorScheme.BACKGROUND));
        root.setCenter(centerScroll);
        
        // Bottom: Buttons
        HBox buttonPanel = createButtonPanel();
        buttonPanel.setStyle("-fx-background-color: " + toHex(ColorScheme.PANEL_BG) + 
                           "; -fx-border-color: " + toHex(ColorScheme.BUTTON_PRIMARY) + 
                           "; -fx-border-width: 2 0 0 0;");
        root.setBottom(buttonPanel);
        
        return root;
    }
    
    private VBox createMetricsTable() {
        VBox container = new VBox(15);
        container.setPadding(new Insets(20));
        container.setAlignment(Pos.TOP_CENTER);
        container.setPrefWidth(750);
        container.setMaxWidth(750);
        
        // Check if composite scores were calculated successfully
        AlgorithmResult playerResult = gameState.getAlgorithmResults().get("Player");
        boolean scoresAvailable = playerResult != null && playerResult.getCompositeScore() > 0;
        
        // Player stats
        Label playerLabel = new Label("Your Performance:");
        playerLabel.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: " + 
                            toHex(ColorScheme.TEXT_PRIMARY));
        
        GridPane playerGrid = createStatsGrid(
            "Player",
            gameState.getPlayer().getMoveCount(),
            gameState.getPlayer().getUniqueCellsVisited(),
            scoresAvailable ? playerResult.getCompositeScore() : -1,
            scoresAvailable
        );
        
        // Separator
        Separator sep1 = new Separator();
        sep1.setPrefWidth(700);
        
        // Algorithm stats
        Label algoLabel = new Label("Algorithm Performance:");
        algoLabel.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: " + 
                          toHex(ColorScheme.TEXT_PRIMARY));
        
        VBox algorithmGrids = new VBox(10);
        Map<String, AlgorithmResult> results = gameState.getAlgorithmResults();
        
        for (String algoName : AlgorithmFactory.getAllAlgorithmNames()) {
            if (results.containsKey(algoName)) {
                AlgorithmResult result = results.get(algoName);
                
                GridPane grid = createStatsGrid(
                    algoName, 
                    result.getPath().getLength(), 
                    result.getNodesExplored(),
                    result.getCompositeScore(),
                    scoresAvailable
                );
                algorithmGrids.getChildren().add(grid);
            }
        }
        
        container.getChildren().addAll(playerLabel, playerGrid, sep1, algoLabel, algorithmGrids);
        
        return container;
    }
    
    private GridPane createStatsGrid(String name, int pathLength, int nodesExplored, 
                                     double compositeScore, boolean scoresAvailable) {
        GridPane grid = new GridPane();
        grid.setHgap(20);
        grid.setVgap(10);
        grid.setPadding(new Insets(10));
        grid.setStyle("-fx-background-color: " + toHex(ColorScheme.PANEL_BG) + 
                     "; -fx-background-radius: 5;");
        
        Label nameLabel = new Label(name);
        nameLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: " + 
                          toHex(ColorScheme.getAlgorithmColor(name)));
        
        Label pathLabel = new Label("Path: " + pathLength);
        Label nodesLabel = new Label("Nodes: " + nodesExplored);
        
        // Calculate computational efficiency
        double efficiency = 0.0;
        if (nodesExplored > 0) {
            efficiency = ((double) pathLength / nodesExplored) * 100.0;
        }
        
        Label efficiencyLabel = new Label(String.format("Eff: %.1f%%", efficiency));
        
        // Composite Score display
        Label scoreLabel;
        if (scoresAvailable) {
            scoreLabel = new Label(String.format("Score: %.1f", compositeScore));
        } else {
            scoreLabel = new Label("Score: N/A");
        }
        
        pathLabel.setStyle("-fx-text-fill: " + toHex(ColorScheme.TEXT_SECONDARY));
        nodesLabel.setStyle("-fx-text-fill: " + toHex(ColorScheme.TEXT_SECONDARY));
        efficiencyLabel.setStyle("-fx-text-fill: " + toHex(ColorScheme.TEXT_SECONDARY));
        scoreLabel.setStyle("-fx-text-fill: " + toHex(ColorScheme.TEXT_SECONDARY) + 
                           "; -fx-font-weight: bold;");
        
        grid.add(nameLabel, 0, 0);
        grid.add(pathLabel, 1, 0);
        grid.add(nodesLabel, 2, 0);
        grid.add(efficiencyLabel, 3, 0);
        grid.add(scoreLabel, 4, 0);
        
        return grid;
    }
    
    /**
     * Create simple time-series line chart for destination visiting
     */
    private VBox createDestinationTimeSeriesPanel() {
        VBox panel = new VBox(15);
        panel.setPadding(new Insets(20));
        panel.setPrefWidth(550);
        panel.setMaxWidth(550);
        panel.setStyle("-fx-background-color: " + toHex(ColorScheme.PANEL_BG));
        
        Label title = new Label("Destination Collection Over Time");
        title.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: " + 
                      toHex(ColorScheme.TEXT_PRIMARY));
        
        // Create the line chart
        LineChart<Number, Number> lineChart = createDestinationLineChart();
        lineChart.setPrefHeight(500);
        lineChart.setMaxHeight(Double.MAX_VALUE);
        
        panel.getChildren().addAll(title, lineChart);
        VBox.setVgrow(lineChart, Priority.ALWAYS);
        return panel;
    }
    
    /**
     * Create and populate the destination visiting line chart
     */
    private LineChart<Number, Number> createDestinationLineChart() {
        // Define axes
        NumberAxis xAxis = new NumberAxis();
        xAxis.setLabel("Time (ms)");
        
        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("Destinations Visited");
        yAxis.setAutoRanging(false);
        yAxis.setLowerBound(0);
        
        // Get total destinations
        int totalDestinations = gameState.getMaze().getDestinations().size();
        yAxis.setUpperBound(totalDestinations > 0 ? totalDestinations : 1);
        yAxis.setTickUnit(1);
        
        // Create chart
        LineChart<Number, Number> lineChart = new LineChart<>(xAxis, yAxis);
        lineChart.setTitle("Cumulative Destinations");
        lineChart.setCreateSymbols(true);
        lineChart.setLegendVisible(true);
        
        // Get algorithm results
        Map<String, AlgorithmResult> results = gameState.getAlgorithmResults();
        
        // Add series for each algorithm
        String[] algorithms = {Constants.ALGO_BFS, Constants.ALGO_ASTAR, 
                              Constants.ALGO_DFS, Constants.ALGO_OSPF};
        
        for (String algoName : algorithms) {
            AlgorithmResult result = results.get(algoName);
            if (result != null) {
                DestinationMetrics metrics = (DestinationMetrics) result.getData("destinationMetrics");
                if (metrics != null) {
                    XYChart.Series<Number, Number> series = createSeries(algoName, metrics);
                    lineChart.getData().add(series);
                } else {
			System.out.println(algoName + " metrics = NULL");
		}
	    } else {
		System.out.println(algoName + " result = NULL");
	    }
        }
        
        // Add player series
        AlgorithmResult playerResult = results.get("Player");
        if (playerResult != null) {
            DestinationMetrics playerMetrics = (DestinationMetrics) playerResult.getData("destinationMetrics");
            if (playerMetrics != null) {
                XYChart.Series<Number, Number> playerSeries = createSeries("Player", playerMetrics);
                lineChart.getData().add(playerSeries);
            }
        }
        
        return lineChart;
    }
    
    /**
     * Create a data series for showing cumulative destinations over time
     */
    private XYChart.Series<Number, Number> createSeries(String name, DestinationMetrics metrics) {
        XYChart.Series<Number, Number> series = new XYChart.Series<>();
        series.setName(name);
        
        // Add starting point (0 destinations at time 0)
        series.getData().add(new XYChart.Data<>(0, 0));
        
        // Get visit order and timestamps
        List<Position> visitOrder = metrics.getVisitOrder();
        Map<Position, Long> timestamps = metrics.getVisitTimestamps();
        
        // Add data points for each destination visited
        for (int i = 0; i < visitOrder.size(); i++) {
            Position dest = visitOrder.get(i);
            Long timestamp = timestamps.get(dest);
            
            if (timestamp != null) {
                series.getData().add(new XYChart.Data<>(timestamp, i + 1));
            }
        }
        
        return series;
    }
    
    private HBox createButtonPanel() {
        HBox panel = new HBox(15);
        panel.setPadding(new Insets(20));
        panel.setAlignment(Pos.CENTER);
        panel.setMinHeight(80);
        
        Button playAgainBtn = new Button("Play Again");
        Button menuBtn = new Button("Main Menu");
        Button exportBtn = new Button("Export Results");
        
        playAgainBtn.setPrefWidth(150);
        playAgainBtn.setPrefHeight(45);
        menuBtn.setPrefWidth(150);
        menuBtn.setPrefHeight(45);
        exportBtn.setPrefWidth(150);
        exportBtn.setPrefHeight(45);
        
        String buttonStyle = "-fx-font-size: 16px; -fx-font-weight: bold; " +
                           "-fx-background-color: " + toHex(ColorScheme.BUTTON_PRIMARY) + 
                           "; -fx-text-fill: white; -fx-background-radius: 5;";
        playAgainBtn.setStyle(buttonStyle);
        menuBtn.setStyle(buttonStyle);
        exportBtn.setStyle(buttonStyle);
        
        playAgainBtn.setOnMouseEntered(e -> playAgainBtn.setStyle(buttonStyle.replace(
            toHex(ColorScheme.BUTTON_PRIMARY), toHex(ColorScheme.BUTTON_HOVER))));
        playAgainBtn.setOnMouseExited(e -> playAgainBtn.setStyle(buttonStyle));
        
        menuBtn.setOnMouseEntered(e -> menuBtn.setStyle(buttonStyle.replace(
            toHex(ColorScheme.BUTTON_PRIMARY), toHex(ColorScheme.BUTTON_HOVER))));
        menuBtn.setOnMouseExited(e -> menuBtn.setStyle(buttonStyle));
        
        exportBtn.setOnMouseEntered(e -> exportBtn.setStyle(buttonStyle.replace(
            toHex(ColorScheme.BUTTON_PRIMARY), toHex(ColorScheme.BUTTON_HOVER))));
        exportBtn.setOnMouseExited(e -> exportBtn.setStyle(buttonStyle));
        
        playAgainBtn.setOnAction(e -> playAgain());
        menuBtn.setOnAction(e -> returnToMenu());
        exportBtn.setOnAction(e -> exportResults());
        
        panel.getChildren().addAll(playAgainBtn, menuBtn, exportBtn);
        return panel;
    }
    
    private void playAgain() {
        SettingsController settingsCtrl = new SettingsController(stage, true);
        Scene scene = new Scene(settingsCtrl.getView(),
				Constants.WINDOW_WIDTH,
				Constants.WINDOW_HEIGHT);
        stage.setScene(scene);
    }
    
    private void returnToMenu() {
        MainMenuController menuCtrl = new MainMenuController(stage);
        Scene scene = new Scene(menuCtrl.getView(),
        			Constants.WINDOW_WIDTH,
        			Constants.WINDOW_HEIGHT);
        stage.setScene(scene);
    }
    
    private void exportResults() {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Export");
        alert.setHeaderText("Export Results");
        alert.setContentText("Results export feature will be implemented here");
        alert.showAndWait();
    }
    
    private String toHex(javafx.scene.paint.Color color) {
        return String.format("#%02X%02X%02X",
            (int)(color.getRed() * 255),
            (int)(color.getGreen() * 255),
            (int)(color.getBlue() * 255));
    }
    
    public BorderPane getView() {
        return view;
    }
}
