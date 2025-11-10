package org.example.demo1;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import javafx.animation.*;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.effect.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.Duration;
import okhttp3.Request;
import org.example.demo1.model.FocusSession;
import org.example.demo1.model.Task;
import org.example.demo1.spotify.SpotifyAuthServer;
import org.example.demo1.spotify.SpotifyClient;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.io.File;
import java.io.FileWriter;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

public class Main extends Application {
    private static final String CLIENT_ID = "d54271900c9f4a2fb3febbe0d1f78993";
    private static final String CLIENT_SECRET = "ac1f88cef1ba48b891f9ebe6bfa12f85";

    // Spotify OAuth
    // Theme colors and management
    private String currentTheme = "Midnight Blue";
    private Map<String, ThemeColors> themes = new HashMap<>();

    static class ThemeColors {
        String bgGradient;
        String accentColor;

        ThemeColors(String bgGradient, String accentColor) {
            this.bgGradient = bgGradient;
            this.accentColor = accentColor;
        }
    }

    // Spotify OAuth
    private SpotifyClient spotifyClient;
    private String spotifyRedirectUri = "http://127.0.0.1:8888/callback";
    private String spotifyRefreshTokenPersist = null;

    // Timer Components
    private ProgressIndicator progressIndicator;
    private Label progressLabel, statusLabel, timerLabel, statsLabel;
    private Button startBtn, pauseBtn, resetBtn, skipBreakBtn;
    private Spinner<Integer> durationSpinner;
    private Timeline timerTimeline;
    private int totalSeconds, elapsedSeconds;
    private boolean isPaused = false;
    private int pomodoroCount = 0;
    private boolean isBreakTime = false;

    // Task Components
    private ListView<Task> taskListView;
    private TextField taskDescField, taskSearchField;
    private Spinner<Integer> prioritySpinner;
    private DatePicker deadlinePicker;
    private ComboBox<String> taskFilterCombo, taskSortCombo;
    private Label taskStatsLabel;

    // Spotify Components
    private ListView<String> spotifyListView;
    private Label spotifyStatus;
    private Button playMusicBtn, stopMusicBtn;
    private String currentPlaylist = "";

    // Feature Components
    private Label streakLabel, productivityScoreLabel, motivationalLabel;
    private ProgressBar weeklyGoalBar, dailyGoalBar;
    private ListView<String> achievementsList;
    private TextArea notesArea;
    private ComboBox<String> moodCombo;
    private Label weatherLabel, timeBlockLabel;
    private CheckBox pomodoroModeCheck, whitenoisCheck, notificationsCheck;
    private Slider volumeSlider;
    private TabPane mainTabPane;
    private Label pomodoroCounterLabel;

    // Analytics
    private int currentStreak = 0;
    private int longestStreak = 0;
    private double productivityScore = 0.0;
    private List<String> achievements = new ArrayList<>();
    private int todayMinutes = 0;
    private int weekMinutes = 0;
    private int totalSessions = 0;

    // Settings
    private int dailyGoalMinutes = 120;
    private int weeklyGoalMinutes = 600;
    private boolean autoStartBreak = true;

    // Charts Data
    private Map<String, Integer> weeklyData = new LinkedHashMap<>();
    private Label chartLabel;

    // Root container
    private StackPane rootPane;

    @Override
    public void start(Stage stage) {
        initializeThemes();
        initializeWeeklyData();

        rootPane = new StackPane();
        applyTheme();
        rootPane.setPadding(new Insets(28));

        Rectangle glassBg = new Rectangle(1400, 900);
        glassBg.setArcWidth(36);
        glassBg.setArcHeight(36);
        glassBg.setFill(Color.web("#0e111a", 0.25));
        glassBg.setEffect(new BoxBlur(10, 10, 2));
        glassBg.setMouseTransparent(true);

        VBox mainLayout = new VBox(20);
        mainLayout.setPadding(new Insets(16));

        HBox header = createEnhancedHeader();

        mainTabPane = new TabPane();
        mainTabPane.setStyle("-fx-background-color: transparent;");
        mainTabPane.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        Tab focusTab = new Tab("🎯 Focus Dashboard");
        focusTab.setContent(createFocusDashboard());

        Tab analyticsTab = new Tab("📊 Analytics");
        analyticsTab.setContent(createAnalyticsDashboard());

        Tab settingsTab = new Tab("⚙️ Settings");
        settingsTab.setContent(createSettingsPanel());

        mainTabPane.getTabs().addAll(focusTab, analyticsTab, settingsTab);

        mainLayout.getChildren().addAll(header, mainTabPane);
        rootPane.getChildren().addAll(glassBg, mainLayout);

        Scene scene = new Scene(rootPane, 1400, 900);
        stage.setTitle("FocusDesk Ultimate — Your Productivity Command Center");
        stage.setScene(scene);
        stage.show();

        animateEntrance(rootPane);
        setupTimer();
        loadTasksFromDB();
        refreshAnalyticsComplete();
        loadSpotifyPlaylists();
        showMotivationalQuote();
        startLiveClock();
        startPeriodicRefresh();
    }

    private void initializeThemes() {
        themes.put("Midnight Blue", new ThemeColors(
                "linear-gradient(to bottom right, #0a0d1a, #121526, #1a1533)",
                "#66ffda"
        ));
        themes.put("Deep Ocean", new ThemeColors(
                "linear-gradient(to bottom right, #0f2027, #203a43, #2c5364)",
                "#64c8ff"
        ));
        themes.put("Forest Night", new ThemeColors(
                "linear-gradient(to bottom right, #0a3d0c, #1a5c1e, #2d7a31)",
                "#66ff99"
        ));
        themes.put("Purple Dream", new ThemeColors(
                "linear-gradient(to bottom right, #2d1b4e, #4a2c6f, #6b3d91)",
                "#ba68ff"
        ));
        themes.put("Sunset Blaze", new ThemeColors(
                "linear-gradient(to bottom right, #4a1f0f, #7d3520, #b04a2f)",
                "#ff8a65"
        ));
    }

    private void applyTheme() {
        ThemeColors theme = themes.get(currentTheme);
        rootPane.setStyle("-fx-background-color: " + theme.bgGradient + ";");
    }

    private void initializeWeeklyData() {
        LocalDate today = LocalDate.now();
        for (int i = 6; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            weeklyData.put(date.format(DateTimeFormatter.ofPattern("EEE")), 0);
        }
    }

    private HBox createEnhancedHeader() {
        HBox header = new HBox(30);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(10));

        VBox titleBox = new VBox(5);
        Label title = new Label("FocusDesk Ultimate");
        title.setFont(Font.font("Segoe UI", 40));
        title.setTextFill(Color.web("#66ffda"));
        title.setEffect(new DropShadow(10, Color.web("#66ffda", 0.5)));

        Label subtitle = new Label("Master Your Time, Amplify Your Focus");
        subtitle.setFont(Font.font("Segoe UI Light", 13));
        subtitle.setTextFill(Color.web("#b0c4de"));
        titleBox.getChildren().addAll(title, subtitle);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox statsBar = new HBox(20);
        statsBar.setAlignment(Pos.CENTER_RIGHT);

        streakLabel = createStatBadge("🔥 0 Day", "#ff6b6b");
        productivityScoreLabel = createStatBadge("⭐ 0", "#ffd93d");
        timeBlockLabel = createStatBadge("🕐 " + getCurrentTimeBlock(), "#6bcf7f");
        weatherLabel = createStatBadge("☀️ Focus", "#7dd3fc");

        statsBar.getChildren().addAll(streakLabel, productivityScoreLabel, timeBlockLabel, weatherLabel);
        header.getChildren().addAll(titleBox, spacer, statsBar);
        return header;
    }

    private ScrollPane createFocusDashboard() {
        VBox dashboard = new VBox(24);
        dashboard.setPadding(new Insets(20));

        motivationalLabel = new Label();
        motivationalLabel.setFont(Font.font("Segoe UI Italic", 16));
        motivationalLabel.setTextFill(Color.web("#ffd93d"));
        motivationalLabel.setWrapText(true);
        motivationalLabel.setMaxWidth(1300);

        HBox topRow = new HBox(24);
        topRow.setAlignment(Pos.CENTER_LEFT);

        VBox timerCard = makeGlassCard(520);
        Label timerTitle = makeCardTitle("⏱️ Focus Timer");

        HBox timerMode = new HBox(15);
        pomodoroModeCheck = new CheckBox("Pomodoro (25/5/15)");
        pomodoroModeCheck.setTextFill(Color.WHITE);
        pomodoroModeCheck.setSelected(true);

        pomodoroCounterLabel = new Label("Session: 0/4");
        pomodoroCounterLabel.setTextFill(Color.web("#66ffda"));
        timerMode.getChildren().addAll(pomodoroModeCheck, pomodoroCounterLabel);

        durationSpinner = new Spinner<>(5, 180, 25, 5);
        durationSpinner.setPrefWidth(130);
        durationSpinner.setStyle("-fx-background-color: rgba(255,255,255,0.1);");

        HBox controls = new HBox(10);
        startBtn = neonButton("▶ Start", "#4ade80");
        pauseBtn = neonButton("⏸ Pause", "#fbbf24");
        pauseBtn.setDisable(true);
        resetBtn = neonButton("↻ Reset", "#f87171");
        resetBtn.setDisable(true);
        skipBreakBtn = neonButton("⏭ Skip", "#a78bfa");
        skipBreakBtn.setDisable(true);
        controls.getChildren().addAll(startBtn, pauseBtn, resetBtn, skipBreakBtn);

        timerLabel = new Label("25:00");
        timerLabel.setFont(Font.font("Consolas", 56));
        timerLabel.setTextFill(Color.WHITE);

        statusLabel = new Label("Ready to conquer your goals");
        statusLabel.setTextFill(Color.web("#8be98b"));
        statusLabel.setFont(Font.font(14));

        HBox moodBox = new HBox(10);
        Label moodLbl = new Label("Mood:");
        moodLbl.setTextFill(Color.WHITE);
        moodCombo = new ComboBox<>();
        moodCombo.getItems().addAll("😊 Energized", "😌 Calm", "😤 Determined", "😫 Tired", "🤔 Distracted");
        moodCombo.setValue("😊 Energized");
        moodCombo.setPrefWidth(150);
        moodBox.getChildren().addAll(moodLbl, moodCombo);

        timerCard.getChildren().addAll(timerTitle, timerMode, durationSpinner, controls, timerLabel, statusLabel, moodBox);

        VBox progressCard = makeGlassCard(420);
        Label progTitle = makeCardTitle("📊 Progress");

        progressIndicator = new ProgressIndicator(0);
        progressIndicator.setPrefSize(160, 160);
        progressIndicator.setStyle("-fx-progress-color: #66ffda;");

        progressLabel = new Label("0 / 0 mins");
        progressLabel.setTextFill(Color.WHITE);
        progressLabel.setFont(Font.font(15));

        statsLabel = new Label("Sessions: 0 | Total: 0 | Today: 0");
        statsLabel.setTextFill(Color.WHITE);
        statsLabel.setFont(Font.font(12));

        Label dailyGoalLbl = new Label("Daily Goal (" + dailyGoalMinutes + " min):");
        dailyGoalLbl.setTextFill(Color.web("#fbbf24"));
        dailyGoalBar = new ProgressBar(0);
        dailyGoalBar.setPrefWidth(350);
        dailyGoalBar.setStyle("-fx-accent: #4ade80;");

        Label weeklyGoalLbl = new Label("Weekly Goal (" + weeklyGoalMinutes + " min):");
        weeklyGoalLbl.setTextFill(Color.web("#60a5fa"));
        weeklyGoalBar = new ProgressBar(0);
        weeklyGoalBar.setPrefWidth(350);
        weeklyGoalBar.setStyle("-fx-accent: #60a5fa;");

        progressCard.getChildren().addAll(progTitle, progressIndicator, progressLabel, statsLabel,
                dailyGoalLbl, dailyGoalBar, weeklyGoalLbl, weeklyGoalBar);

        VBox notesCard = makeGlassCard(400);
        Label notesTitle = makeCardTitle("📝 Quick Notes");

        notesArea = new TextArea();
        notesArea.setPromptText("Jot down ideas...");
        notesArea.setPrefHeight(150);
        notesArea.setWrapText(true);
        notesArea.setStyle("-fx-control-inner-background: rgba(255,255,255,0.1); -fx-text-fill: white;");
        loadNotes();

        Button saveNotesBtn = iconButton("💾 Save");
        saveNotesBtn.setOnAction(e -> saveNotes());

        notesCard.getChildren().addAll(notesTitle, notesArea, saveNotesBtn);

        topRow.getChildren().addAll(timerCard, progressCard, notesCard);

        HBox middleRow = new HBox(24);

        VBox tasksCard = makeGlassCard(960);
        Label tasksTitle = makeCardTitle("✅ Task Manager");

        HBox searchRow = new HBox(10);
        taskSearchField = createTextField("🔍 Search...");
        taskSearchField.setPrefWidth(250);
        taskSearchField.textProperty().addListener((obs, old, val) -> filterAndSortTasks());

        taskFilterCombo = new ComboBox<>();
        taskFilterCombo.getItems().addAll("All Tasks", "Active", "Completed", "High Priority", "Due Today", "Overdue");
        taskFilterCombo.setValue("All Tasks");
        taskFilterCombo.setOnAction(e -> filterAndSortTasks());

        taskSortCombo = new ComboBox<>();
        taskSortCombo.getItems().addAll("Sort: Priority", "Sort: Deadline", "Sort: Created");
        taskSortCombo.setValue("Sort: Priority");
        taskSortCombo.setOnAction(e -> filterAndSortTasks());

        searchRow.getChildren().addAll(taskSearchField, taskFilterCombo, taskSortCombo);

        taskDescField = createTextField("Add task...");
        taskDescField.setPrefWidth(350);
        taskDescField.setOnAction(e -> addTask());

        prioritySpinner = new Spinner<>(1, 5, 3);
        prioritySpinner.setPrefWidth(80);
        prioritySpinner.setStyle("-fx-background-color: rgba(255,255,255,0.1);");

        deadlinePicker = new DatePicker();
        deadlinePicker.setValue(LocalDate.now().plusDays(1));

        Button addBtn = neonButton("➕ Add", "#4ade80");
        addBtn.setOnAction(e -> addTask());

        HBox addRow = new HBox(10, taskDescField, prioritySpinner, deadlinePicker, addBtn);
        addRow.setAlignment(Pos.CENTER_LEFT);

        taskListView = new ListView<>();
        taskListView.setPrefHeight(280);
        taskListView.setStyle("-fx-background-color: transparent;");
        taskListView.setCellFactory(lv -> new EnhancedTaskCell());

        taskStatsLabel = new Label("📈 0 tasks | 0 completed");
        taskStatsLabel.setTextFill(Color.WHITE);

        tasksCard.getChildren().addAll(tasksTitle, searchRow, addRow, taskListView, taskStatsLabel);

        VBox achievementsCard = makeGlassCard(380);
        Label achTitle = makeCardTitle("🏆 Achievements");

        achievementsList = new ListView<>();
        achievementsList.setPrefHeight(280);
        achievementsList.setStyle("-fx-background-color: transparent;");
        achievementsList.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : item);
                setTextFill(Color.WHITE);
                setStyle("-fx-background-color: transparent;");
            }
        });

        updateAchievements();
        achievementsCard.getChildren().addAll(achTitle, achievementsList);

        middleRow.getChildren().addAll(tasksCard, achievementsCard);

        HBox bottomRow = new HBox(24);

        VBox spotifyCard = makeGlassCard(680);
        Label spTitle = makeCardTitle("🎵 Focus Music");

        HBox spotifyControls = new HBox(10);
        playMusicBtn = neonButton("▶ Play", "#22c55e");
        playMusicBtn.setOnAction(e -> playMusic());

        stopMusicBtn = neonButton("⏹ Stop", "#ef4444");
        stopMusicBtn.setDisable(true);
        stopMusicBtn.setOnAction(e -> stopMusic());

        whitenoisCheck = new CheckBox("White Noise");
        whitenoisCheck.setTextFill(Color.WHITE);

        Label volLbl = new Label("🔊");
        volLbl.setTextFill(Color.WHITE);
        volumeSlider = new Slider(0, 100, 70);
        volumeSlider.setPrefWidth(120);

        spotifyControls.getChildren().addAll(playMusicBtn, stopMusicBtn, whitenoisCheck, volLbl, volumeSlider);

        spotifyStatus = new Label("Loading playlists...");
        spotifyStatus.setTextFill(Color.web("#66ffda"));
        spotifyStatus.setFont(Font.font(12));

        spotifyListView = new ListView<>();
        spotifyListView.setPrefHeight(180);
        spotifyListView.setStyle("-fx-background-color: transparent;");
        spotifyListView.setCellFactory(lv -> new SpotifyPlaylistCell());

        Button connectBtn = neonButton("🔗 Connect", "#1db954");
        connectBtn.setOnAction(e -> connectSpotify());

        spotifyCard.getChildren().addAll(spTitle, spotifyControls, spotifyStatus, spotifyListView, connectBtn);

        VBox quickCard = makeGlassCard(640);
        Label quickTitle = makeCardTitle("⚙️ Quick Settings");

        notificationsCheck = new CheckBox("🔔 Notifications");
        notificationsCheck.setTextFill(Color.WHITE);
        notificationsCheck.setSelected(true);

        CheckBox autoBreakCheck = new CheckBox("☕ Auto-start Breaks");
        autoBreakCheck.setTextFill(Color.WHITE);
        autoBreakCheck.setSelected(true);
        autoBreakCheck.selectedProperty().addListener((obs, old, val) -> autoStartBreak = val);

        Button exportBtn = iconButton("📤 Export");
        exportBtn.setOnAction(e -> exportData());

        Button clearBtn = iconButton("🗑️ Clear Data");
        clearBtn.setOnAction(e -> clearAllData());

        VBox settingsVBox = new VBox(12, notificationsCheck, autoBreakCheck, new Separator(), exportBtn, clearBtn);
        quickCard.getChildren().addAll(quickTitle, settingsVBox);

        bottomRow.getChildren().addAll(spotifyCard, quickCard);

        dashboard.getChildren().addAll(motivationalLabel, topRow, middleRow, bottomRow);

        ScrollPane scroll = new ScrollPane(dashboard);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        return scroll;
    }

    private ScrollPane createAnalyticsDashboard() {
        VBox analytics = new VBox(24);
        analytics.setPadding(new Insets(20));

        Label title = makeCardTitle("📈 Your Productivity Analytics");
        title.setFont(Font.font(24));

        GridPane statsGrid = new GridPane();
        statsGrid.setHgap(20);
        statsGrid.setVgap(20);

        VBox sessionsCard = createStatCard("Sessions", String.valueOf(totalSessions), "#4ade80");
        VBox timeCard = createStatCard("Total Time", todayMinutes + " min", "#60a5fa");
        VBox weekCard = createStatCard("This Week", weekMinutes + " min", "#fbbf24");
        VBox streakCard = createStatCard("Best Streak", longestStreak + " days", "#f87171");

        statsGrid.add(sessionsCard, 0, 0);
        statsGrid.add(timeCard, 1, 0);
        statsGrid.add(weekCard, 2, 0);
        statsGrid.add(streakCard, 3, 0);

        VBox chartCard = makeGlassCard(1300);
        Label chartTitle = makeCardTitle("📊 7-Day Focus Trend");

        chartLabel = new Label();
        chartLabel.setTextFill(Color.WHITE);
        chartLabel.setFont(Font.font("Consolas", 12));
        updateWeeklyChart();

        chartCard.getChildren().addAll(chartTitle, chartLabel);

        VBox insightsCard = makeGlassCard(1300);
        Label insightsTitle = makeCardTitle("💡 Productivity Insights");

        ListView<String> insightsList = new ListView<>();
        insightsList.setPrefHeight(200);
        insightsList.setStyle("-fx-background-color: transparent;");
        insightsList.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : item);
                setTextFill(Color.WHITE);
                setStyle("-fx-background-color: transparent;");
            }
        });
        updateInsights(insightsList);

        insightsCard.getChildren().addAll(insightsTitle, insightsList);

        Button refreshBtn = neonButton("🔄 Refresh", "#60a5fa");
        refreshBtn.setOnAction(e -> {
            refreshAnalyticsComplete();
            updateInsights(insightsList);
            showNotification("Refreshed", "Analytics updated!");
        });

        analytics.getChildren().addAll(title, statsGrid, chartCard, insightsCard, refreshBtn);

        ScrollPane scroll = new ScrollPane(analytics);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        return scroll;
    }

    private VBox createStatCard(String label, String value, String color) {
        VBox card = makeGlassCard(300);
        card.setPrefHeight(100);
        card.setAlignment(Pos.CENTER);

        Label valLabel = new Label(value);
        valLabel.setFont(Font.font("Consolas", 28));
        valLabel.setTextFill(Color.web(color));

        Label lblLabel = new Label(label);
        lblLabel.setTextFill(Color.WHITE);

        card.getChildren().addAll(valLabel, lblLabel);
        return card;
    }

    private ScrollPane createSettingsPanel() {
        VBox settings = new VBox(24);
        settings.setPadding(new Insets(20));

        Label title = makeCardTitle("⚙️ Settings");
        title.setFont(Font.font(24));

        // Theme Selector
        VBox themeCard = makeGlassCard(600);
        Label themeTitle = makeCardTitle("🎨 Theme");

        ComboBox<String> themeCombo = new ComboBox<>();
        themeCombo.getItems().addAll("Midnight Blue", "Deep Ocean", "Forest Night", "Purple Dream", "Sunset Blaze");
        themeCombo.setValue(currentTheme);
        themeCombo.setStyle("-fx-background-color: rgba(255,255,255,0.1);");
        themeCombo.setOnAction(e -> {
            currentTheme = themeCombo.getValue();
            applyTheme();
            showNotification("Theme Changed", currentTheme + " applied!");
        });

        themeCard.getChildren().addAll(themeTitle, themeCombo);

        VBox goalsCard = makeGlassCard(600);
        Label goalsTitle = makeCardTitle("🎯 Goals");

        HBox dailyBox = new HBox(10);
        Label dailyLbl = new Label("Daily (minutes):");
        dailyLbl.setTextFill(Color.WHITE);
        Spinner<Integer> dailySpinner = new Spinner<>(30, 480, dailyGoalMinutes, 30);
        dailySpinner.setStyle("-fx-background-color: rgba(255,255,255,0.1);");
        dailySpinner.valueProperty().addListener((obs, old, val) -> {
            dailyGoalMinutes = val;
            updateGoalBars();
        });
        dailyBox.getChildren().addAll(dailyLbl, dailySpinner);

        HBox weeklyBox = new HBox(10);
        Label weeklyLbl = new Label("Weekly (minutes):");
        weeklyLbl.setTextFill(Color.WHITE);
        Spinner<Integer> weeklySpinner = new Spinner<>(120, 2400, weeklyGoalMinutes, 60);
        weeklySpinner.setStyle("-fx-background-color: rgba(255,255,255,0.1);");
        weeklySpinner.valueProperty().addListener((obs, old, val) -> {
            weeklyGoalMinutes = val;
            updateGoalBars();
        });
        weeklyBox.getChildren().addAll(weeklyLbl, weeklySpinner);

        Button saveBtn = neonButton("💾 Save", "#4ade80");
        saveBtn.setOnAction(e -> {
            showNotification("Saved", "Goals updated!");
            updateGoalBars();
        });

        goalsCard.getChildren().addAll(goalsTitle, dailyBox, weeklyBox, saveBtn);

        // Focus Mode Settings
        VBox focusModeCard = makeGlassCard(600);
        Label focusModeTitle = makeCardTitle("🔕 Focus Mode");

        CheckBox muteNotifications = new CheckBox("Mute laptop notifications during focus sessions");
        muteNotifications.setTextFill(Color.WHITE);
        muteNotifications.setSelected(true);

        Label focusInfo = new Label("Note: This will minimize distractions when timer is running");
        focusInfo.setTextFill(Color.web("#aaa"));
        focusInfo.setFont(Font.font(11));
        focusInfo.setWrapText(true);

        focusModeCard.getChildren().addAll(focusModeTitle, muteNotifications, focusInfo);

        settings.getChildren().addAll(title, themeCard, goalsCard, focusModeCard);

        ScrollPane scroll = new ScrollPane(settings);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        return scroll;
    }

    private class EnhancedTaskCell extends ListCell<Task> {
        @Override
        protected void updateItem(Task task, boolean empty) {
            super.updateItem(task, empty);
            if (empty || task == null) {
                setGraphic(null);
                setStyle("-fx-background-color: transparent;");
                return;
            }

            CheckBox cb = new CheckBox();
            cb.setSelected(task.isCompleted());
            cb.selectedProperty().addListener((obs, was, is) -> {
                task.setCompleted(is);
                updateTask(task);
                Platform.runLater(() -> {
                    checkAchievements();
                    updateTaskStats();
                    calculateProductivityScore();
                    if (is) showNotification("✅ Done", task.getDescription());
                });
            });

            Label desc = new Label(task.getDescription());
            desc.setTextFill(task.isCompleted() ? Color.web("#888") : Color.WHITE);
            desc.setFont(Font.font(14));
            if (task.isCompleted()) desc.setStyle("-fx-strikethrough: true;");

            String emoji = getPriorityEmoji(task.getPriority());
            Label meta = new Label(emoji + " P:" + task.getPriority());
            meta.setTextFill(Color.web("#aaa"));
            meta.setFont(Font.font(11));

            Button edit = iconButton("✏️");
            edit.setOnAction(e -> editTask(task));

            Button del = iconButton("🗑️");
            del.setOnAction(e -> deleteTask(task));

            HBox row = new HBox(12, cb, desc, meta, edit, del);
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(8));

            setGraphic(row);
            setStyle("-fx-background-color: transparent;");
        }
    }

    private class SpotifyPlaylistCell extends ListCell<String> {
        @Override
        protected void updateItem(String item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setGraphic(null);
                setStyle("-fx-background-color: transparent;");
                return;
            }

            Label label = new Label("🎵 " + item);
            label.setTextFill(Color.WHITE);
            label.setFont(Font.font(13));

            Button playBtn = new Button("▶");
            playBtn.setStyle("-fx-background-color: #1db954; -fx-text-fill: white; -fx-background-radius: 15;");
            playBtn.setPrefSize(30, 30);
            playBtn.setOnAction(e -> {
                currentPlaylist = item;
                playMusic();
            });

            HBox row = new HBox(10, label, playBtn);
            row.setAlignment(Pos.CENTER_LEFT);
            setGraphic(row);
            setStyle("-fx-background-color: transparent;");
        }
    }

    private void setupTimer() {
        startBtn.setOnAction(e -> startTimer());
        pauseBtn.setOnAction(e -> togglePause());
        resetBtn.setOnAction(e -> resetTimer());
        skipBreakBtn.setOnAction(e -> skipBreak());
    }

    private void startTimer() {
        if (isPaused) {
            // Resume from pause
            if (timerTimeline != null) {
                timerTimeline.play();
                isPaused = false;
                pauseBtn.setText("⏸ Pause");
                statusLabel.setText(isBreakTime ? "☕ Break Time!" : "🎯 Focusing...");
            }
            return;
        }

        int minutes = pomodoroModeCheck.isSelected() && !isBreakTime ? 25 :
                pomodoroModeCheck.isSelected() && isBreakTime ? (pomodoroCount % 4 == 0 ? 15 : 5) :
                        durationSpinner.getValue();

        totalSeconds = minutes * 60;
        elapsedSeconds = 0;
        isPaused = false;

        startBtn.setDisable(true);
        pauseBtn.setDisable(false);
        resetBtn.setDisable(false);
        skipBreakBtn.setDisable(!isBreakTime);

        statusLabel.setText(isBreakTime ? "☕ Break Time!" : "🎯 Focusing...");
        statusLabel.setTextFill(isBreakTime ? Color.web("#fbbf24") : Color.web("#8be98b"));

        timerTimeline = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            elapsedSeconds++;
            int remaining = totalSeconds - elapsedSeconds;
            timerLabel.setText(String.format("%02d:%02d", remaining / 60, remaining % 60));
            progressIndicator.setProgress((double) elapsedSeconds / totalSeconds);
            progressLabel.setText((elapsedSeconds / 60) + " / " + (totalSeconds / 60) + " mins");
        }));
        timerTimeline.setCycleCount(totalSeconds);
        timerTimeline.setOnFinished(e -> completeSession());
        timerTimeline.play();
    }

    private void togglePause() {
        if (isPaused) {
            timerTimeline.play();
            isPaused = false;
            pauseBtn.setText("⏸ Pause");
            statusLabel.setText(isBreakTime ? "☕ Break Time!" : "🎯 Focusing...");
        } else {
            timerTimeline.pause();
            isPaused = true;
            pauseBtn.setText("▶ Resume");
            statusLabel.setText("⏸️ Paused");
        }
    }

    private void resetTimer() {
        if (timerTimeline != null) timerTimeline.stop();
        elapsedSeconds = 0;
        isPaused = false;
        startBtn.setDisable(false);
        pauseBtn.setDisable(true);
        resetBtn.setDisable(true);
        skipBreakBtn.setDisable(true);
        pauseBtn.setText("⏸ Pause");

        int minutes = pomodoroModeCheck.isSelected() ? 25 : durationSpinner.getValue();
        timerLabel.setText(String.format("%02d:00", minutes));
        progressIndicator.setProgress(0);
        progressLabel.setText("0 / 0 mins");
        statusLabel.setText("Ready to focus");
        statusLabel.setTextFill(Color.web("#8be98b"));
    }

    private void skipBreak() {
        if (timerTimeline != null) timerTimeline.stop();
        isBreakTime = false;
        resetTimer();
        showNotification("Break Skipped", "Back to work!");
    }

    private void completeSession() {
        startBtn.setDisable(false);
        pauseBtn.setDisable(true);
        resetBtn.setDisable(true);

        if (!isBreakTime) {
            pomodoroCount++;
            pomodoroCounterLabel.setText("Session: " + (pomodoroCount % 4 == 0 ? 4 : pomodoroCount % 4) + "/4");

            int sessionMins = totalSeconds / 60;
            FocusSession session = new FocusSession();
            session.setStartTime(LocalDateTime.now().minusMinutes(sessionMins));
            session.setEndTime(LocalDateTime.now());
            session.setDurationMinutes(sessionMins);

            new Thread(() -> {
                try (Session s = DBUtil.getSessionFactory().openSession()) {
                    Transaction tx = s.beginTransaction();
                    s.persist(session);
                    tx.commit();

                    Platform.runLater(() -> {
                        todayMinutes += sessionMins;
                        weekMinutes += sessionMins;
                        totalSessions++;
                        refreshAnalyticsComplete();
                        celebrationAnimation(timerLabel);
                        showNotification("🎉 Complete!", "Focused for " + sessionMins + " mins!");
                    });
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }).start();

            if (pomodoroModeCheck.isSelected() && autoStartBreak) {
                isBreakTime = true;
                new Thread(() -> {
                    try {
                        Thread.sleep(2000);
                        Platform.runLater(() -> {
                            resetTimer();
                            startTimer();
                        });
                    } catch (InterruptedException ex) {
                        ex.printStackTrace();
                    }
                }).start();
            } else {
                isBreakTime = false;
                resetTimer();
            }
        } else {
            isBreakTime = false;
            resetTimer();
            showNotification("Break Over", "Ready to focus!");
        }
    }

    private void loadTasksFromDB() {
        new Thread(() -> {
            try (Session s = DBUtil.getSessionFactory().openSession()) {
                List<Task> tasks = s.createQuery("from Task order by priority desc, deadline asc", Task.class).list();
                Platform.runLater(() -> {
                    taskListView.getItems().setAll(tasks);
                    updateTaskStats();
                });
            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    private void addTask() {
        String desc = taskDescField.getText().trim();
        if (desc.isEmpty()) {
            showAlert("Empty Task", "Please enter a description.");
            return;
        }

        Task task = new Task();
        task.setDescription(desc);
        task.setPriority(prioritySpinner.getValue());
        task.setDeadline(deadlinePicker.getValue());
        task.setCompleted(false);

        new Thread(() -> {
            try (Session s = DBUtil.getSessionFactory().openSession()) {
                Transaction tx = s.beginTransaction();
                s.persist(task);
                tx.commit();
                Platform.runLater(() -> {
                    taskListView.getItems().add(task);
                    taskDescField.clear();
                    deadlinePicker.setValue(LocalDate.now().plusDays(1));
                    updateTaskStats();
                    calculateProductivityScore();
                    showNotification("Task Added", desc);
                });
            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    private void updateTask(Task task) {
        new Thread(() -> {
            try (Session s = DBUtil.getSessionFactory().openSession()) {
                Transaction tx = s.beginTransaction();
                s.merge(task);
                tx.commit();
                Platform.runLater(() -> taskListView.refresh());
            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    private void deleteTask(Task task) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Task");
        confirm.setContentText("Delete: " + task.getDescription() + "?");

        confirm.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                new Thread(() -> {
                    try (Session s = DBUtil.getSessionFactory().openSession()) {
                        Transaction tx = s.beginTransaction();
                        s.remove(s.merge(task));
                        tx.commit();
                        Platform.runLater(() -> {
                            taskListView.getItems().remove(task);
                            updateTaskStats();
                            showNotification("Deleted", "Task removed");
                        });
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }).start();
            }
        });
    }

    private void editTask(Task task) {
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Edit Task");

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20));

        TextField descF = createTextField(task.getDescription());
        descF.setPrefWidth(300);
        Spinner<Integer> pr = new Spinner<>(1, 5, task.getPriority());
        DatePicker dp = new DatePicker(task.getDeadline());

        grid.addRow(0, new Label("Description:"), descF);
        grid.addRow(1, new Label("Priority:"), pr);
        grid.addRow(2, new Label("Deadline:"), dp);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        dialog.setResultConverter(btn -> {
            if (btn == ButtonType.OK) {
                task.setDescription(descF.getText());
                task.setPriority(pr.getValue());
                task.setDeadline(dp.getValue());
                updateTask(task);
                showNotification("Updated", "Task saved");
            }
            return null;
        });

        dialog.showAndWait();
    }

    private void filterAndSortTasks() {
        List<Task> allTasks = new ArrayList<>(taskListView.getItems());
        String filter = taskFilterCombo.getValue();
        String searchText = taskSearchField.getText().toLowerCase().trim();

        List<Task> filtered = allTasks.stream()
                .filter(t -> {
                    boolean matchesSearch = searchText.isEmpty() || t.getDescription().toLowerCase().contains(searchText);
                    boolean matchesFilter = switch(filter) {
                        case "Active" -> !t.isCompleted();
                        case "Completed" -> t.isCompleted();
                        case "High Priority" -> t.getPriority() >= 4;
                        case "Due Today" -> t.getDeadline() != null && t.getDeadline().equals(LocalDate.now());
                        case "Overdue" -> t.getDeadline() != null && t.getDeadline().isBefore(LocalDate.now()) && !t.isCompleted();
                        default -> true;
                    };
                    return matchesSearch && matchesFilter;
                })
                .collect(Collectors.toList());

        String sortBy = taskSortCombo.getValue();
        if (sortBy.contains("Priority")) {
            filtered.sort((a, b) -> Integer.compare(b.getPriority(), a.getPriority()));
        } else if (sortBy.contains("Deadline")) {
            filtered.sort((a, b) -> {
                if (a.getDeadline() == null) return 1;
                if (b.getDeadline() == null) return -1;
                return a.getDeadline().compareTo(b.getDeadline());
            });
        }

        taskListView.getItems().setAll(filtered);
    }

    private void updateTaskStats() {
        int total = taskListView.getItems().size();
        long completed = taskListView.getItems().stream().filter(Task::isCompleted).count();
        taskStatsLabel.setText(String.format("📈 %d tasks | %d completed", total, completed));
    }

    private void loadSpotifyPlaylists() {
        new Thread(() -> {
            try {
                if (spotifyClient == null) spotifyClient = new SpotifyClient(CLIENT_ID, CLIENT_SECRET);

                String token = spotifyClient.getClientCredentialsToken();
                Request request = new Request.Builder()
                        .url("https://api.spotify.com/v1/browse/featured-playlists?limit=20")
                        .header("Authorization", "Bearer " + token)
                        .build();

                try (okhttp3.Response response = spotifyClient.client.newCall(request).execute()) {
                    if (response.isSuccessful()) {
                        JsonObject json = JsonParser.parseString(response.body().string()).getAsJsonObject();
                        JsonArray items = json.getAsJsonObject("playlists").getAsJsonArray("items");

                        List<String> list = new ArrayList<>();
                        for (JsonElement e : items) {
                            JsonObject obj = e.getAsJsonObject();
                            String name = obj.get("name").getAsString();
                            String id = obj.get("id").getAsString();
                            list.add(name + " — " + id);
                        }

                        Platform.runLater(() -> {
                            spotifyListView.getItems().setAll(list);
                            spotifyStatus.setText("✅ Playlists Loaded");
                            spotifyStatus.setTextFill(Color.web("#4ade80"));
                        });
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
                Platform.runLater(() -> {
                    spotifyStatus.setText("⚠️ Unavailable");
                    spotifyListView.getItems().setAll("Deep Focus", "Peaceful Piano", "Chill Vibes");
                });
            }
        }).start();
    }

    private void playMusic() {
        String sel = currentPlaylist.isEmpty() && spotifyListView.getSelectionModel().getSelectedItem() != null ?
                spotifyListView.getSelectionModel().getSelectedItem() : currentPlaylist;

        if (sel == null || sel.isEmpty()) {
            showAlert("No Selection", "Select a playlist first");
            return;
        }

        playMusicBtn.setDisable(true);
        stopMusicBtn.setDisable(false);
        spotifyStatus.setText("🎵 Playing: " + sel.split(" — ")[0]);
        showNotification("Music", "Now playing");
    }

    private void stopMusic() {
        playMusicBtn.setDisable(false);
        stopMusicBtn.setDisable(true);
        spotifyStatus.setText("⏹️ Stopped");
        currentPlaylist = "";
    }

    private void connectSpotify() {
        new Thread(() -> {
            try {
                if (spotifyClient == null) spotifyClient = new SpotifyClient(CLIENT_ID, CLIENT_SECRET);
                SpotifyAuthServer server = new SpotifyAuthServer(8888, "/callback");
                server.start();

                String state = UUID.randomUUID().toString();
                String authUrl = spotifyClient.getAuthorizationUrl(spotifyRedirectUri, state);

                if (java.awt.Desktop.isDesktopSupported())
                    java.awt.Desktop.getDesktop().browse(new java.net.URI(authUrl));

                String code = server.waitForCode();
                server.stop();

                spotifyClient.requestAccessTokenWithCode(code, spotifyRedirectUri);
                List<String> playlists = spotifyClient.getUserPlaylists();

                Platform.runLater(() -> {
                    spotifyListView.getItems().setAll(playlists);
                    spotifyStatus.setText("✅ Connected!");
                    showNotification("Spotify", "Connected successfully!");
                });
            } catch (Exception ex) {
                ex.printStackTrace();
                Platform.runLater(() -> showAlert("Failed", "Could not connect"));
            }
        }).start();
    }

    private void refreshAnalyticsComplete() {
        new Thread(() -> {
            try (Session s = DBUtil.getSessionFactory().openSession()) {
                Long count = s.createQuery("select coalesce(count(*),0) from FocusSession", Long.class).uniqueResult();
                Long totalMins = s.createQuery("select coalesce(sum(durationMinutes),0) from FocusSession", Long.class).uniqueResult();

                LocalDateTime todayStart = LocalDate.now().atStartOfDay();
                Long todayMins = s.createQuery("select coalesce(sum(durationMinutes),0) from FocusSession where startTime >= :today", Long.class)
                        .setParameter("today", todayStart).uniqueResult();

                LocalDateTime weekStart = LocalDate.now().minusDays(6).atStartOfDay();
                Long weekMins = s.createQuery("select coalesce(sum(durationMinutes),0) from FocusSession where startTime >= :week", Long.class)
                        .setParameter("week", weekStart).uniqueResult();

                totalSessions = count.intValue();
                todayMinutes = todayMins.intValue();
                weekMinutes = weekMins.intValue();

                Platform.runLater(() -> {
                    statsLabel.setText(String.format("Sessions: %d | Total: %d | Today: %d", totalSessions, totalMins.intValue(), todayMinutes));
                    updateGoalBars();
                    updateStreak();
                    calculateProductivityScore();
                    updateWeeklyData();
                    checkAchievements();
                });
            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    private void updateGoalBars() {
        double daily = Math.min(1.0, (double) todayMinutes / dailyGoalMinutes);
        dailyGoalBar.setProgress(daily);

        double weekly = Math.min(1.0, (double) weekMinutes / weeklyGoalMinutes);
        weeklyGoalBar.setProgress(weekly);
    }

    private void updateStreak() {
        new Thread(() -> {
            try (Session s = DBUtil.getSessionFactory().openSession()) {
                @SuppressWarnings("unchecked")
                List<Object[]> dates = s.createQuery("select date(startTime) from FocusSession group by date(startTime) order by date(startTime) desc").list();

                List<LocalDate> workDates = new ArrayList<>();
                for (Object[] row : dates) {
                    if (row[0] instanceof java.sql.Date) {
                        workDates.add(((java.sql.Date) row[0]).toLocalDate());
                    }
                }

                currentStreak = calculateStreak(workDates);
                longestStreak = Math.max(longestStreak, currentStreak);

                Platform.runLater(() -> {
                    streakLabel.setText("🔥 " + currentStreak + " Day");
                });
            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    private int calculateStreak(List<LocalDate> dates) {
        if (dates.isEmpty()) return 0;
        int streak = 0;
        LocalDate expected = LocalDate.now();
        for (LocalDate date : dates) {
            if (date.equals(expected) || date.equals(expected.minusDays(1))) {
                streak++;
                expected = date.minusDays(1);
            } else break;
        }
        return streak;
    }

    private void calculateProductivityScore() {
        double score = totalSessions * 5 + (todayMinutes / 10.0) + currentStreak * 20;
        if (weekMinutes >= weeklyGoalMinutes) score += 50;
        if (todayMinutes >= dailyGoalMinutes) score += 25;

        long completed = taskListView.getItems().stream().filter(Task::isCompleted).count();
        score += completed * 10;

        productivityScore = Math.min(100, Math.max(0, score));
        productivityScoreLabel.setText(String.format("⭐ %.0f", productivityScore));
    }

    private void updateWeeklyData() {
        new Thread(() -> {
            try (Session s = DBUtil.getSessionFactory().openSession()) {
                LocalDate today = LocalDate.now();
                weeklyData.clear();

                for (int i = 6; i >= 0; i--) {
                    LocalDate date = today.minusDays(i);
                    String dayName = date.format(DateTimeFormatter.ofPattern("EEE"));
                    LocalDateTime start = date.atStartOfDay();
                    LocalDateTime end = date.plusDays(1).atStartOfDay();

                    Long mins = s.createQuery("select coalesce(sum(durationMinutes),0) from FocusSession where startTime >= :start and startTime < :end", Long.class)
                            .setParameter("start", start)
                            .setParameter("end", end)
                            .uniqueResult();

                    weeklyData.put(dayName, mins.intValue());
                }

                Platform.runLater(this::updateWeeklyChart);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    private void updateWeeklyChart() {
        if (chartLabel == null) return;

        StringBuilder chart = new StringBuilder("\n");
        int max = weeklyData.values().stream().max(Integer::compare).orElse(1);

        for (Map.Entry<String, Integer> entry : weeklyData.entrySet()) {
            chart.append(String.format("%-5s | ", entry.getKey()));
            int bars = (int) ((entry.getValue() / (double) max) * 30);
            chart.append("█".repeat(Math.max(0, bars)));
            chart.append(String.format(" %d min\n", entry.getValue()));
        }

        chartLabel.setText(chart.toString());
    }

    private void updateInsights(ListView<String> list) {
        List<String> insights = new ArrayList<>();

        if (currentStreak > 0) insights.add("🔥 " + currentStreak + " day streak!");
        if (todayMinutes >= dailyGoalMinutes) insights.add("🎯 Daily goal achieved!");
        else insights.add("⏰ " + (dailyGoalMinutes - todayMinutes) + " mins to goal");
        if (weekMinutes >= weeklyGoalMinutes) insights.add("🏆 Weekly goal done!");
        if (totalSessions > 0) insights.add("📊 Avg: " + (weekMinutes / Math.max(1, totalSessions)) + " min/session");

        long active = taskListView.getItems().stream().filter(t -> !t.isCompleted()).count();
        long done = taskListView.getItems().stream().filter(Task::isCompleted).count();
        if (active > 0) insights.add("✅ " + active + " pending, " + done + " done");
        if (pomodoroCount > 0) insights.add("🍅 " + pomodoroCount + " Pomodoros");

        if (insights.isEmpty()) insights.add("Start your first session!");
        list.getItems().setAll(insights);
    }

    private void checkAchievements() {
        List<String> newAch = new ArrayList<>();

        if (pomodoroCount >= 4 && !achievements.contains("Pomodoro")) {
            newAch.add("🍅 First Pomodoro Cycle");
            achievements.add("Pomodoro");
        }
        if (totalSessions >= 1 && !achievements.contains("First")) {
            newAch.add("🎯 First Session");
            achievements.add("First");
        }
        if (totalSessions >= 10 && !achievements.contains("10")) {
            newAch.add("⭐ 10 Sessions");
            achievements.add("10");
        }
        if (totalSessions >= 50 && !achievements.contains("50")) {
            newAch.add("🌟 50 Sessions");
            achievements.add("50");
        }
        if (currentStreak >= 7 && !achievements.contains("Week")) {
            newAch.add("🔥 Week Warrior");
            achievements.add("Week");
        }
        if (todayMinutes >= dailyGoalMinutes && !achievements.contains("Daily" + LocalDate.now())) {
            newAch.add("🎯 Daily Goal!");
            achievements.add("Daily" + LocalDate.now());
        }

        long done = taskListView.getItems().stream().filter(Task::isCompleted).count();
        if (done >= 10 && !achievements.contains("Tasks")) {
            newAch.add("✅ 10 Tasks Done");
            achievements.add("Tasks");
        }

        for (String ach : newAch) showNotification("🏆 Achievement!", ach);
        updateAchievements();
    }

    private void updateAchievements() {
        if (achievementsList == null) return;

        Platform.runLater(() -> {
            List<String> display = new ArrayList<>();
            display.add("🏆 Unlocked:");
            display.add("");

            if (achievements.isEmpty()) {
                display.add("Start focusing!");
            } else {
                display.addAll(achievements);
            }

            display.add("");
            display.add("🔒 Locked:");
            if (!achievements.contains("Pomodoro")) display.add("🍅 Pomodoro Cycle");
            if (!achievements.contains("10")) display.add("⭐ 10 Sessions");
            if (!achievements.contains("Week")) display.add("🔥 7 Day Streak");

            achievementsList.getItems().setAll(display);
        });
    }

    private void showMotivationalQuote() {
        String[] quotes = {
                "\"Focus is the art of knowing what to ignore.\" - James Clear",
                "\"The key is to prioritize your schedule.\" - Stephen Covey",
                "\"You must make time.\" - Charles Buxton",
                "\"Stay focused.\" - Bruce Lee"
        };
        motivationalLabel.setText("💡 " + quotes[new Random().nextInt(quotes.length)]);
    }

    private String getCurrentTimeBlock() {
        int hour = LocalDateTime.now().getHour();
        if (hour >= 6 && hour < 12) return "Morning";
        if (hour >= 12 && hour < 17) return "Afternoon";
        if (hour >= 17 && hour < 21) return "Evening";
        return "Night";
    }

    private void startLiveClock() {
        Timeline clock = new Timeline(new KeyFrame(Duration.minutes(1), e -> {
            timeBlockLabel.setText("🕐 " + getCurrentTimeBlock());
        }));
        clock.setCycleCount(Timeline.INDEFINITE);
        clock.play();
    }

    private void startPeriodicRefresh() {
        Timeline refresh = new Timeline(new KeyFrame(Duration.minutes(5), e -> {
            refreshAnalyticsComplete();
        }));
        refresh.setCycleCount(Timeline.INDEFINITE);
        refresh.play();
    }

    private String getPriorityEmoji(int priority) {
        return switch (priority) {
            case 5 -> "🔴";
            case 4 -> "🟠";
            case 3 -> "🟡";
            case 2 -> "🟢";
            case 1 -> "🔵";
            default -> "⚪";
        };
    }

    private void saveNotes() {
        try {
            FileWriter writer = new FileWriter("focusdesk_notes.txt");
            writer.write(notesArea.getText());
            writer.close();
            showNotification("Saved", "Notes saved!");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void loadNotes() {
        try {
            File file = new File("focusdesk_notes.txt");
            if (file.exists()) {
                Scanner scanner = new Scanner(file);
                StringBuilder content = new StringBuilder();
                while (scanner.hasNextLine()) content.append(scanner.nextLine()).append("\n");
                scanner.close();
                notesArea.setText(content.toString());
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void exportData() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Export Data");
        fileChooser.setInitialFileName("focusdesk_export_" + LocalDate.now() + ".csv");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));

        File file = fileChooser.showSaveDialog(null);
        if (file != null) {
            new Thread(() -> {
                try (Session s = DBUtil.getSessionFactory().openSession()) {
                    List<FocusSession> sessions = s.createQuery("from FocusSession order by startTime", FocusSession.class).list();
                    FileWriter writer = new FileWriter(file);
                    writer.write("Start,End,Minutes,Date\n");
                    for (FocusSession sess : sessions) {
                        writer.write(String.format("%s,%s,%d,%s\n", sess.getStartTime(), sess.getEndTime(),
                                sess.getDurationMinutes(), sess.getStartTime().toLocalDate()));
                    }
                    writer.close();
                    Platform.runLater(() -> showNotification("Exported", "Data saved!"));
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }).start();
        }
    }

    private void clearAllData() {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Clear All Data");
        confirm.setContentText("Delete all sessions and tasks?");

        confirm.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                new Thread(() -> {
                    try (Session s = DBUtil.getSessionFactory().openSession()) {
                        Transaction tx = s.beginTransaction();
                        s.createQuery("delete from FocusSession").executeUpdate();
                        s.createQuery("delete from Task").executeUpdate();
                        tx.commit();

                        Platform.runLater(() -> {
                            taskListView.getItems().clear();
                            pomodoroCount = 0;
                            currentStreak = 0;
                            achievements.clear();
                            todayMinutes = 0;
                            weekMinutes = 0;
                            totalSessions = 0;
                            refreshAnalyticsComplete();
                            showNotification("Cleared", "All data deleted");
                        });
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }).start();
            }
        });
    }

    private void showNotification(String title, String message) {
        if (notificationsCheck != null && notificationsCheck.isSelected()) {
            Platform.runLater(() -> {
                Alert alert = new Alert(Alert.AlertType.INFORMATION);
                alert.setTitle(title);
                alert.setContentText(message);
                alert.setHeaderText(null);
                alert.show();
                new Timeline(new KeyFrame(Duration.seconds(2), e -> alert.close())).play();
            });
        }
    }

    private void showAlert(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private void animateEntrance(Pane root) {
        root.setOpacity(0);
        FadeTransition ft = new FadeTransition(Duration.millis(800), root);
        ft.setFromValue(0);
        ft.setToValue(1);
        ft.play();
    }

    private void celebrationAnimation(Label label) {
        ScaleTransition st = new ScaleTransition(Duration.millis(400), label);
        st.setFromX(1); st.setFromY(1);
        st.setToX(1.3); st.setToY(1.3);
        st.setAutoReverse(true);
        st.setCycleCount(4);
        st.play();
        st.setOnFinished(e -> {
            label.setScaleX(1);
            label.setScaleY(1);
        });
    }

    private VBox makeGlassCard(double width) {
        VBox box = new VBox(14);
        box.setPrefWidth(width);
        box.setPadding(new Insets(20));
        box.setStyle("-fx-background-color: rgba(255,255,255,0.08); -fx-background-radius: 20; " +
                "-fx-border-radius: 20; -fx-border-color: rgba(255,255,255,0.15); -fx-border-width: 1;");
        box.setEffect(new DropShadow(15, Color.rgb(0, 0, 0, 0.7)));
        return box;
    }

    private Label makeCardTitle(String text) {
        Label l = new Label(text);
        l.setFont(Font.font("Segoe UI Semibold", 17));
        l.setTextFill(Color.web("#66ffda"));
        return l;
    }

    private Label createStatBadge(String text, String color) {
        Label badge = new Label(text);
        badge.setFont(Font.font("Segoe UI Semibold", 12));
        badge.setTextFill(Color.WHITE);
        badge.setPadding(new Insets(6, 12, 6, 12));
        badge.setStyle("-fx-background-color: " + color + "; -fx-background-radius: 15;");
        badge.setEffect(new DropShadow(6, Color.rgb(0, 0, 0, 0.4)));
        return badge;
    }

    private TextField createTextField(String prompt) {
        TextField tf = new TextField();
        tf.setPromptText(prompt);
        tf.setStyle("-fx-background-radius: 10; -fx-background-color: rgba(255,255,255,0.1); " +
                "-fx-text-fill: white; -fx-prompt-text-fill: rgba(255,255,255,0.5); -fx-padding: 8;");
        return tf;
    }

    private Button neonButton(String text, String color) {
        Button b = new Button(text);
        b.setFont(Font.font("Segoe UI Semibold", 13));
        b.setPrefWidth(110);
        String baseStyle = "-fx-background-color: " + color + "; -fx-text-fill: white; " +
                "-fx-background-radius: 12; -fx-padding: 10;";
        b.setStyle(baseStyle);

        b.setOnMouseEntered(e -> {
            b.setStyle(baseStyle + "-fx-cursor: hand; -fx-opacity: 0.85;");
            b.setEffect(new DropShadow(10, Color.web(color, 0.5)));
        });
        b.setOnMouseExited(e -> {
            b.setStyle(baseStyle);
            b.setEffect(null);
        });

        return b;
    }

    private Button iconButton(String icon) {
        Button b = new Button(icon);
        String baseStyle = "-fx-background-color: rgba(255,255,255,0.1); -fx-text-fill: white; " +
                "-fx-background-radius: 8; -fx-padding: 6 12 6 12;";
        b.setStyle(baseStyle);

        b.setOnMouseEntered(e -> {
            b.setStyle("-fx-background-color: rgba(255,255,255,0.2); -fx-text-fill: white; " +
                    "-fx-background-radius: 8; -fx-padding: 6 12 6 12; -fx-cursor: hand;");
        });
        b.setOnMouseExited(e -> b.setStyle(baseStyle));
        return b;
    }

    public static void main(String[] args) {
        launch();
    }
}