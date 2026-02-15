package com.example;

import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.GDI32;
import javafx.animation.AnimationTimer;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Shape;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Modality;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.WindowEvent;
import javafx.util.Duration;

import java.io.*;
import java.util.*;
import java.util.prefs.Preferences;

public class MainApp extends Application {

    private static final String SCRCPY_TITLE = "AndroidMirrorScrcpy";
    private static final String PREF_SCRCPY_PATH = "scrcpy_path";
    private static final String PREF_ADB_PATH = "adb_path";
    private static final String PREF_SOUND_ENABLED = "sound_enabled";
    private static final String PREF_ALWAYS_ON_TOP = "always_on_top";
    private static final String PREF_FULLSCREEN = "fullscreen";
    private static final String PREF_WIFI_ADDR = "wifi_addr";
    private static final String PREF_SCREEN_SCALE = "screen_scale";
    private static final String PREF_SHOW_BUTTONS = "show_buttons";
    private static final String PREF_SELECTED_DEVICE = "selected_device";
    private static final String PREF_STAY_AWAKE = "stay_awake";
    private static final String PREF_DISABLED_BUTTONS = "disabled_buttons";
    private static final String PREF_CUSTOM_BUTTONS = "custom_buttons";
    private static final String PREF_SETTINGS_ON_SIDEBAR = "settings_on_sidebar";
    private static final String PREF_FRAME_ENABLED = "frame_enabled";
    private static final String PREF_SELECTED_FRAME = "selected_frame";

    private static final String DARK_BG = "#1a1a2e";
    private static final String ACCENT = "#0f3460";
    private static final String ACCENT_LIGHT = "#e94560";
    private static final String TEXT_PRIMARY = "#ffffff";
    private static final String TEXT_SECONDARY = "#a0a0b0";

    private static final String DARK_SCROLLBAR_CSS =
            ".scroll-bar { -fx-background-color: #1a1a2e; }" +
                    ".scroll-bar .thumb { -fx-background-color: #2a3a5e; -fx-background-radius: 4; }" +
                    ".scroll-bar .thumb:hover { -fx-background-color: #3a4a7e; }" +
                    ".scroll-bar .increment-button, .scroll-bar .decrement-button { -fx-background-color: transparent; -fx-padding: 0; }" +
                    ".scroll-bar .increment-arrow, .scroll-bar .decrement-arrow { -fx-shape: \"\"; -fx-padding: 0; }" +
                    ".scroll-bar .track { -fx-background-color: #111128; }" +
                    ".scroll-pane { -fx-background-color: transparent; }" +
                    ".scroll-pane .viewport { -fx-background-color: transparent; }" +
                    ".text-area { -fx-background-color: #0d0d1a; }" +
                    ".text-area .content { -fx-background-color: #0d0d1a; }" +
                    ".text-area .scroll-bar { -fx-background-color: #0d0d1a; }" +
                    ".text-area .scroll-bar .thumb { -fx-background-color: #2a3a5e; -fx-background-radius: 4; }" +
                    ".text-area .scroll-bar .thumb:hover { -fx-background-color: #3a4a7e; }" +
                    ".text-area .scroll-bar .track { -fx-background-color: #0d0d1a; }" +
                    ".text-area .scroll-bar .increment-button, .text-area .scroll-bar .decrement-button { -fx-background-color: transparent; -fx-padding: 0; }" +
                    ".text-area .scroll-bar .increment-arrow, .text-area .scroll-bar .decrement-arrow { -fx-shape: \"\"; -fx-padding: 0; }";

    private Stage primaryStage;
    private boolean stageStyleSet = false;
    private WinDef.HWND scrcpyHwnd;
    private Process scrcpyProcess;
    private String selectedDevice;
    private boolean soundEnabled = true;
    private boolean alwaysOnTop = false;
    private boolean fullscreen = false;
    private boolean showHwButtons = true;
    private boolean stayAwake = true;
    private boolean settingsOnSidebar = true;
    private boolean frameEnabled = false;
    private String selectedFrameId = "default";
    private boolean landscapeMode = false;
    private double actualDeviceWidth = 1080;
    private double actualDeviceHeight = 2392;
    private final Preferences prefs = Preferences.userNodeForPackage(MainApp.class);
    private String scrcpyPath;
    private String adbPath;
    private final TextArea logArea = new TextArea();
    private double mouseXOffset = 0;
    private double mouseYOffset = 0;
    private AnimationTimer syncTimer;
    private PhoneFrame activeFrame;
    private Timeline devicePollTimeline;
    private Thread deviceWatchThread;

    private static final double[] SCALE_VALUES = {0.25, 0.35, 0.45, 0.55, 0.70};
    private static final String[] SCALE_NAMES = {"Мелкий", "Небольшой", "Средний", "Крупный", "Огромный"};
    private int scaleIndex = 2;

    private double frameWidth;
    private double frameHeight;
    private double innerOffsetX;
    private double innerOffsetY;
    private double innerWidth;
    private double innerHeight;

    private int lastSyncX = Integer.MIN_VALUE;
    private int lastSyncY = Integer.MIN_VALUE;
    private int lastSyncW = Integer.MIN_VALUE;
    private int lastSyncH = Integer.MIN_VALUE;
    private boolean scrcpyRegionSet = false;

    private static final int GWL_EXSTYLE = -20;
    private static final int WS_EX_TOOLWINDOW = 0x00000080;
    private static final int WS_EX_APPWINDOW = 0x00040000;
    private Stage loadingStage;

    // ========================================================================
    // Hardware Buttons
    // ========================================================================

    static class HwButton {
        final String id;
        final String label;
        final String icon;
        final int keyCode;
        boolean enabled;

        HwButton(String id, String label, String icon, int keyCode, boolean enabled) {
            this.id = id; this.label = label; this.icon = icon; this.keyCode = keyCode; this.enabled = enabled;
        }
    }

    private final List<HwButton> hwButtons = new ArrayList<>();

    private void initHwButtons() {
        hwButtons.clear();
        hwButtons.add(new HwButton("power", "Power", "⏻", 26, true));
        hwButtons.add(new HwButton("vol_up", "Громкость +", "🔊", 24, true));
        hwButtons.add(new HwButton("vol_down", "Громкость −", "🔉", 25, true));
        hwButtons.add(new HwButton("back", "Назад", "◀", 4, true));
        hwButtons.add(new HwButton("home", "Домой", "●", 3, true));
        hwButtons.add(new HwButton("recent", "Недавние", "■", 187, true));
        hwButtons.add(new HwButton("rotate", "Повернуть экран", "↻", -1, true));

        String custom = prefs.get(PREF_CUSTOM_BUTTONS, "");
        if (!custom.isBlank()) {
            for (String entry : custom.split(";")) {
                String[] parts = entry.split(",", 3);
                if (parts.length >= 2) {
                    try {
                        int kc = Integer.parseInt(parts[0].trim());
                        String name = parts[1].trim();
                        hwButtons.add(new HwButton("custom_" + kc, name, "◆", kc, true));
                    } catch (NumberFormatException ignored) {}
                }
            }
        }

        String disabled = prefs.get(PREF_DISABLED_BUTTONS, "");
        if (!disabled.isBlank()) {
            Set<String> disabledSet = new HashSet<>(Arrays.asList(disabled.split(",")));
            for (HwButton btn : hwButtons) {
                if (disabledSet.contains(btn.id)) btn.enabled = false;
            }
        }
    }

    private void saveHwButtonPrefs() {
        StringBuilder disabled = new StringBuilder();
        StringBuilder custom = new StringBuilder();
        for (HwButton btn : hwButtons) {
            if (!btn.enabled) {
                if (disabled.length() > 0) disabled.append(",");
                disabled.append(btn.id);
            }
            if (btn.id.startsWith("custom_")) {
                if (custom.length() > 0) custom.append(";");
                custom.append(btn.keyCode).append(",").append(btn.label);
            }
        }
        prefs.put(PREF_DISABLED_BUTTONS, disabled.toString());
        prefs.put(PREF_CUSTOM_BUTTONS, custom.toString());
    }

    // ========================================================================
    // Phone Frames
    // ========================================================================

    static class PhoneFrame {
        final String id, displayName, pngResource;
        final double pngWidth, pngHeight, screenX, screenY, screenW, screenH, cornerRadius;

        PhoneFrame(String id, String displayName, String pngResource,
                   double pngWidth, double pngHeight,
                   double screenX, double screenY, double screenW, double screenH,
                   double cornerRadius) {
            this.id = id; this.displayName = displayName; this.pngResource = pngResource;
            this.pngWidth = pngWidth; this.pngHeight = pngHeight;
            this.screenX = screenX; this.screenY = screenY;
            this.screenW = screenW; this.screenH = screenH;
            this.cornerRadius = cornerRadius;
        }
    }

    private static final List<PhoneFrame> ALL_FRAMES = new ArrayList<>();
    static {
        ALL_FRAMES.add(new PhoneFrame("nothing_3a", "Nothing Phone 3a", "/phone_frame.png",
                493, 1020, 22, 12, 450, 996, 50));
    }

    private static final Map<String, String> DEVICE_TO_FRAME = new HashMap<>();
    static { DEVICE_TO_FRAME.put("A059", "nothing_3a"); }

    private PhoneFrame findFrameForDevice() {
        if (!frameEnabled) return null;
        if (selectedDevice == null) return getFrameById(selectedFrameId);
        String model = AdbManager.executeAdb(adbPath, selectedDevice, "shell", "getprop", "ro.product.model");
        if (model != null) {
            model = model.trim();
            log("Device model: " + model);
            String frameId = DEVICE_TO_FRAME.get(model);
            if (frameId != null) { PhoneFrame f = getFrameById(frameId); if (f != null) return f; }
            for (Map.Entry<String, String> entry : DEVICE_TO_FRAME.entrySet()) {
                if (model.contains(entry.getKey())) { PhoneFrame f = getFrameById(entry.getValue()); if (f != null) return f; }
            }
        }
        return getFrameById(selectedFrameId);
    }

    private static PhoneFrame getFrameById(String id) {
        for (PhoneFrame f : ALL_FRAMES) { if (f.id.equals(id)) return f; }
        return ALL_FRAMES.isEmpty() ? null : ALL_FRAMES.get(0);
    }

    // ========================================================================
    // mDNS filter
    // ========================================================================

    private boolean isRealDevice(String deviceId) {
        if (deviceId == null) return false;
        if (deviceId.contains("._adb-tls-connect.") || deviceId.contains("._tcp")) return false;
        if (deviceId.contains("._adb-tls-pairing.")) return false;
        return true;
    }

    private List<String> filterDevices(List<String> devices) {
        List<String> filtered = new ArrayList<>();
        for (String d : devices) { if (isRealDevice(d)) filtered.add(d); }
        return filtered;
    }

    private Map<String, String> filterDevicesWithStatus(Map<String, String> devices) {
        Map<String, String> filtered = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : devices.entrySet()) {
            if (isRealDevice(e.getKey())) filtered.put(e.getKey(), e.getValue());
        }
        return filtered;
    }

    // ========================================================================
    // Lifecycle
    // ========================================================================

    @Override
    public void start(Stage stage) {
        primaryStage = stage;
        loadPrefs();
        initHwButtons();

        if (scrcpyPath == null || scrcpyPath.isBlank()) {
            scrcpyPath = resolveDefaultPath("scrcpy.exe");
        }
        if (adbPath == null || adbPath.isBlank()) {
            adbPath = resolveDefaultPath("adb.exe");
        }

        log("Using scrcpy: " + scrcpyPath);
        log("Using adb: " + adbPath);

        activeFrame = frameEnabled ? getFrameById(selectedFrameId) : null;
        showWelcomeScreen();
        stage.setOnCloseRequest(this::handleClose);
    }


    private String resolveDefaultPath(String exeName) {
        String baseDir = System.getProperty("user.dir");
        File scrcpyDir = new File(baseDir, "scrcpy");
        File exe = new File(scrcpyDir, exeName);
        if (exe.exists()) {
            return exe.getAbsolutePath();
        }

        return "C:\\Users\\Maxim\\Desktop\\Projects\\scrcpy-win64-v3.3.4\\" + exeName;
    }

    private void loadPrefs() {
        soundEnabled = prefs.getBoolean(PREF_SOUND_ENABLED, true);
        alwaysOnTop = prefs.getBoolean(PREF_ALWAYS_ON_TOP, false);
        fullscreen = prefs.getBoolean(PREF_FULLSCREEN, false);
        showHwButtons = prefs.getBoolean(PREF_SHOW_BUTTONS, true);
        stayAwake = prefs.getBoolean(PREF_STAY_AWAKE, true);
        settingsOnSidebar = prefs.getBoolean(PREF_SETTINGS_ON_SIDEBAR, true);
        frameEnabled = prefs.getBoolean(PREF_FRAME_ENABLED, false);
        selectedFrameId = prefs.get(PREF_SELECTED_FRAME, "nothing_3a");
        scrcpyPath = prefs.get(PREF_SCRCPY_PATH, "");
        adbPath = prefs.get(PREF_ADB_PATH, "");
        scaleIndex = prefs.getInt(PREF_SCREEN_SCALE, 1);
        if (scaleIndex < 0 || scaleIndex >= SCALE_VALUES.length) scaleIndex = 1;
        landscapeMode = prefs.getBoolean("landscape_mode", false);
    }

    private void savePrefs() {
        prefs.putBoolean(PREF_SOUND_ENABLED, soundEnabled);
        prefs.putBoolean(PREF_ALWAYS_ON_TOP, alwaysOnTop);
        prefs.putBoolean(PREF_FULLSCREEN, fullscreen);
        prefs.putBoolean(PREF_SHOW_BUTTONS, showHwButtons);
        prefs.putBoolean(PREF_STAY_AWAKE, stayAwake);
        prefs.putBoolean(PREF_SETTINGS_ON_SIDEBAR, settingsOnSidebar);
        prefs.putBoolean(PREF_FRAME_ENABLED, frameEnabled);
        prefs.put(PREF_SELECTED_FRAME, selectedFrameId);
        prefs.put(PREF_SCRCPY_PATH, scrcpyPath);
        prefs.put(PREF_ADB_PATH, adbPath);
        prefs.putInt(PREF_SCREEN_SCALE, scaleIndex);
        prefs.putBoolean("landscape_mode", landscapeMode);
        if (selectedDevice != null) prefs.put(PREF_SELECTED_DEVICE, selectedDevice);
        saveHwButtonPrefs();
    }


    private double getScreenScale() { return SCALE_VALUES[scaleIndex]; }

    private File cssTempFile;

    private void applyDarkScrollbarCSS(Scene scene) {
        try {
            if (cssTempFile == null || !cssTempFile.exists()) {
                cssTempFile = File.createTempFile("transphonator_dark_", ".css");
                cssTempFile.deleteOnExit();
                try (PrintWriter pw = new PrintWriter(cssTempFile)) { pw.print(DARK_SCROLLBAR_CSS); }
            }
            scene.getStylesheets().clear();
            scene.getStylesheets().add(cssTempFile.toURI().toString());
        } catch (IOException ignored) {}
    }

    // ========================================================================
    // Loading overlay
    // ========================================================================

    private void showLoading(String message) {
        hideLoading();
        loadingStage = new Stage();
        loadingStage.initStyle(StageStyle.TRANSPARENT);
        loadingStage.initOwner(primaryStage);
        loadingStage.initModality(Modality.NONE);

        VBox box = new VBox(14);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(20));
        box.setStyle("-fx-background-color: transparent;");

        ProgressIndicator spinner = new ProgressIndicator();
        spinner.setMaxSize(40, 40);
        spinner.setStyle("-fx-progress-color: #4a7aff;");

        Label label = new Label(message);
        label.setFont(Font.font("Segoe UI", 13));
        label.setTextFill(Color.web("#ccccdd"));
        label.setWrapText(true);
        label.setMaxWidth(280);
        label.setAlignment(Pos.CENTER);

        box.getChildren().addAll(spinner, label);

        Scene scene = new Scene(box, 300, 100, Color.TRANSPARENT);
        loadingStage.setScene(scene);
        loadingStage.show();

        double cx = primaryStage.getX() + primaryStage.getWidth() / 2;
        double cy = primaryStage.getY() + primaryStage.getHeight() / 2;
        loadingStage.setX(cx - 150);
        loadingStage.setY(cy - 50);
    }

    private void hideLoading() {
        if (loadingStage != null) {
            loadingStage.close();
            loadingStage = null;
        }
    }

    // ========================================================================
    // Welcome Screen
    // ========================================================================

    private void showWelcomeScreen() {
        if (!stageStyleSet) {
            primaryStage.initStyle(StageStyle.TRANSPARENT);
            stageStyleSet = true;
        }

        VBox root = new VBox(12);
        root.setAlignment(Pos.TOP_CENTER);
        root.setPadding(new Insets(12, 28, 20, 28));
        root.setStyle("-fx-background-color: " + DARK_BG + "; -fx-background-radius: 16;");

        HBox topBar = new HBox();
        topBar.setAlignment(Pos.CENTER_RIGHT);
        topBar.setPrefHeight(28);
        topBar.setMinHeight(28);
        topBar.setMaxHeight(28);
        topBar.setStyle("-fx-background-color: transparent;");

        Region dragSpacer = new Region();
        HBox.setHgrow(dragSpacer, Priority.ALWAYS);
        Button closeX = new Button("✕");
        closeX.setStyle("-fx-background-color: transparent; -fx-text-fill: " + TEXT_SECONDARY + "; -fx-font-size: 16; -fx-cursor: hand;");
        closeX.setOnAction(e -> { handleClose(null); Platform.exit(); System.exit(0); });
        topBar.getChildren().addAll(dragSpacer, closeX);

        topBar.setOnMousePressed(ev -> { mouseXOffset = ev.getScreenX() - primaryStage.getX(); mouseYOffset = ev.getScreenY() - primaryStage.getY(); });
        topBar.setOnMouseDragged(ev -> { primaryStage.setX(ev.getScreenX() - mouseXOffset); primaryStage.setY(ev.getScreenY() - mouseYOffset); });

        Label title = new Label("Transphonator");
        title.setFont(Font.font("Segoe UI", FontWeight.BOLD, 26));
        title.setTextFill(Color.web(TEXT_PRIMARY));

        Label subtitle = new Label("Зеркало Android на ваш ПК");
        subtitle.setFont(Font.font("Segoe UI", 13));
        subtitle.setTextFill(Color.web(TEXT_SECONDARY));

        Label statusLabel = new Label("Поиск устройств...");
        statusLabel.setFont(Font.font("Segoe UI", 12));
        statusLabel.setTextFill(Color.web(TEXT_SECONDARY));

        VBox deviceList = new VBox(6);
        deviceList.setAlignment(Pos.CENTER);
        deviceList.setMaxWidth(380);

        Button wifiBtn = createWelcomeButton("📶  Подключить по WiFi", ACCENT);
        wifiBtn.setOnAction(e -> showWiFiDialog(() -> {}));

        Button settingsBtn = createWelcomeButton("⚙  Настройки", "#2a2a4a");
        settingsBtn.setOnAction(e -> showSettings());

        root.getChildren().addAll(topBar, title, subtitle, statusLabel, deviceList, wifiBtn, settingsBtn);

        root.setOnMousePressed(ev -> { mouseXOffset = ev.getScreenX() - primaryStage.getX(); mouseYOffset = ev.getScreenY() - primaryStage.getY(); });
        root.setOnMouseDragged(ev -> { primaryStage.setX(ev.getScreenX() - mouseXOffset); primaryStage.setY(ev.getScreenY() - mouseYOffset); });

        Scene scene = new Scene(root, 420, 420, Color.TRANSPARENT);
        applyDarkScrollbarCSS(scene);
        primaryStage.setScene(scene);
        primaryStage.setTitle("Transphonator");
        primaryStage.show();
        primaryStage.centerOnScreen();

        refreshDeviceList(deviceList, statusLabel);

        if (devicePollTimeline != null) devicePollTimeline.stop();
        devicePollTimeline = new Timeline(new KeyFrame(Duration.seconds(2.5), ev -> refreshDeviceList(deviceList, statusLabel)));
        devicePollTimeline.setCycleCount(Timeline.INDEFINITE);
        devicePollTimeline.play();
    }

    private void refreshDeviceList(VBox deviceList, Label statusLabel) {
        new Thread(() -> {
            Map<String, String> devicesRaw = AdbManager.listDevicesWithStatus(adbPath);
            Map<String, String> devices = filterDevicesWithStatus(devicesRaw);

            Map<String, String> models = new LinkedHashMap<>();
            for (Map.Entry<String, String> entry : devices.entrySet()) {
                String devId = entry.getKey();
                String status = entry.getValue();
                String displayName = devId;
                if ("device".equals(status)) {
                    String model = AdbManager.executeAdb(adbPath, devId, "shell", "getprop", "ro.product.model");
                    if (model != null && !model.isBlank()) displayName = model.trim() + "  (" + devId + ")";
                }
                models.put(devId, status + "|" + displayName);
            }

            Platform.runLater(() -> {
                deviceList.getChildren().clear();
                if (devices.isEmpty()) {
                    statusLabel.setText("Устройства не найдены.\nПодключите телефон по USB или нажмите «WiFi».");
                    return;
                }
                statusLabel.setText("Найдено устройств: " + devices.size());
                for (Map.Entry<String, String> entry : models.entrySet()) {
                    String devId = entry.getKey();
                    String[] meta = entry.getValue().split("\\|", 2);
                    String status = meta[0];
                    String displayName = meta.length > 1 ? meta[1] : devId;
                    boolean authorized = "device".equals(status);

                    String icon = authorized ? "📱" : "🔒";
                    boolean isWifi = devId.contains(":") && devId.matches("\\d+\\.\\d+\\.\\d+\\.\\d+:\\d+");
                    if (authorized && isWifi) icon = "📶";

                    Button devBtn = createWelcomeButton(icon + "  " + displayName, authorized ? "#0f3460" : "#3a3a5a");
                    if (!authorized) {
                        devBtn.setDisable(true);
                        devBtn.setTooltip(new Tooltip("Устройство не авторизовано. Разрешите отладку на телефоне."));
                    }

                    final String fDevId = devId;
                    devBtn.setOnAction(e -> {
                        if (devicePollTimeline != null) devicePollTimeline.stop();
                        selectedDevice = fDevId;
                        savePrefs();
                        connectToDevice();
                    });
                    deviceList.getChildren().add(devBtn);
                }
            });
        }).start();
    }

    private void connectToDevice() {
        showLoading("Подключение к устройству...");

        new Thread(() -> {
            updateDeviceSize();
            PhoneFrame frame = findFrameForDevice();

            if (stayAwake && selectedDevice != null) {
                AdbManager.executeAdb(adbPath, selectedDevice, "shell", "svc", "power", "stayon", "true");
                AdbManager.executeAdb(adbPath, selectedDevice, "shell", "settings", "put", "system", "screen_off_timeout", "2147483647");
                log("Stay awake enabled on device");
            }

            Platform.runLater(() -> {
                activeFrame = frame;
                buildUI();
                launchScrcpyWithLoading();
            });
        }).start();
    }


    private void launchScrcpyWithLoading() {
        killScrcpySync();
        showLoading("Запуск трансляции...");

        final int maxAttempts = 5;

        Runnable attemptRunner = new Runnable() {
            int attempt = 1;

            @Override
            public void run() {
                new Thread(() -> {
                    for (int i = 0; i < 60; i++) {
                        WinDef.HWND old = User32.INSTANCE.FindWindow(null, SCRCPY_TITLE);
                        if (old == null) break;
                        try { Thread.sleep(200); } catch (InterruptedException ignored) {}
                    }
                    try { Thread.sleep(800); } catch (InterruptedException ignored) {}
                    Platform.runLater(() -> {
                        log("⏳ Запуск scrcpy, попытка " + attempt + "...");
                        launchScrcpy();
                    });
                    WinDef.HWND found = null;
                    for (int i = 0; i < 100 && found == null; i++) {
                        found = User32.INSTANCE.FindWindow(null, SCRCPY_TITLE);
                        try { Thread.sleep(100); } catch (InterruptedException ignored) {}
                    }

                    final WinDef.HWND hwnd = found;
                    Platform.runLater(() -> {
                        if (hwnd == null) {
                            log("❌ Scrcpy HWND not found (попытка " + attempt + ")");
                            if (attempt < maxAttempts) {
                                attempt++;
                                new Timeline(new KeyFrame(Duration.millis(800), ev -> run())).play();
                            } else {
                                hideLoading();
                                showRetryDialog();
                            }
                            return;
                        }

                        scrcpyHwnd = hwnd;
                        log("✅ Scrcpy HWND found (попытка " + attempt + ")");
                        hideScrcpyFromTaskbar();
                        Timeline stabilizeTimeline = new Timeline();
                        stabilizeTimeline.setCycleCount(Timeline.INDEFINITE);

                        final int[] stableCount = {0};
                        final WinDef.RECT rect = new WinDef.RECT();
                        final int[] lastW = {0};
                        final int[] lastH = {0};

                        stabilizeTimeline.getKeyFrames().add(new KeyFrame(Duration.millis(300), ev -> {
                            if (scrcpyHwnd == null || !User32.INSTANCE.IsWindow(scrcpyHwnd)) {
                                log("⚠ Scrcpy окно исчезло во время стабилизации (попытка " + attempt + ")");
                                stabilizeTimeline.stop();
                                if (attempt < maxAttempts) {
                                    attempt++;
                                    killScrcpySync();
                                    new Timeline(new KeyFrame(Duration.millis(800), ev2 -> run())).play();
                                } else {
                                    hideLoading();
                                    showRetryDialog();
                                }
                                return;
                            }

                            User32.INSTANCE.GetWindowRect(scrcpyHwnd, rect);
                            int w = rect.right - rect.left;
                            int h = rect.bottom - rect.top;
                            log("Scrcpy rect check: " + w + "x" + h);

                            if (w <= 0 || h <= 0) {
                                stableCount[0] = 0;
                            } else if (w == lastW[0] && h == lastH[0]) {
                                stableCount[0]++;
                            } else {
                                stableCount[0] = 1;
                            }

                            lastW[0] = w;
                            lastH[0] = h;

                            if (stableCount[0] >= 2) {
                                stabilizeTimeline.stop();
                                applyScrcpyRoundedCorners();
                                WinDef.HWND jfx = User32.INSTANCE.FindWindow(null, "Transphonator");
                                if (jfx != null) {
                                    User32.INSTANCE.SetWindowPos(scrcpyHwnd, jfx,
                                            0, 0, 0, 0,
                                            WinUser.SWP_NOMOVE | WinUser.SWP_NOSIZE | WinUser.SWP_NOACTIVATE);
                                }
                                User32.INSTANCE.ShowWindow(scrcpyHwnd, WinUser.SW_SHOWNOACTIVATE);
                                forceSync();
                                new Timeline(new KeyFrame(Duration.millis(500), ev2 -> {
                                    if (scrcpyHwnd != null) {
                                        forceSync();
                                        User32.INSTANCE.ShowWindow(scrcpyHwnd, WinUser.SW_SHOWNOACTIVATE);
                                    }
                                })).play();

                                hideLoading();
                                startSyncTimer();
                                startDeviceWatcher();
                            } else if (stableCount[0] == 0 && w <= 0 && h <= 0 && stabilizeTimeline.getCurrentTime().greaterThan(Duration.seconds(5))) {
                                log("⚠ Scrcpy окно так и не стабилизировалось (попытка " + attempt + ")");
                                stabilizeTimeline.stop();
                                if (attempt < maxAttempts) {
                                    attempt++;
                                    killScrcpySync();
                                    new Timeline(new KeyFrame(Duration.millis(800), ev2 -> run())).play();
                                } else {
                                    hideLoading();
                                    showRetryDialog();
                                }
                            }
                        }));

                        stabilizeTimeline.play();
                    });
                }).start();
            }
        };

        attemptRunner.run();
    }

    private void showRetryDialog() {
        Stage dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.initOwner(primaryStage);
        dialog.initStyle(StageStyle.TRANSPARENT);

        VBox root = new VBox(14);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(28));
        root.setStyle("-fx-background-color: " + DARK_BG + "; -fx-background-radius: 14;");
        root.setOnMousePressed(ev -> { mouseXOffset = ev.getScreenX() - dialog.getX(); mouseYOffset = ev.getScreenY() - dialog.getY(); });
        root.setOnMouseDragged(ev -> { dialog.setX(ev.getScreenX() - mouseXOffset); dialog.setY(ev.getScreenY() - mouseYOffset); });

        Label titleLbl = new Label("⚠ Не удалось запустить трансляцию");
        titleLbl.setFont(Font.font("Segoe UI", FontWeight.BOLD, 16));
        titleLbl.setTextFill(Color.web(TEXT_PRIMARY));

        Label msg = new Label("Попробуйте ещё раз или выберите другое устройство.");
        msg.setFont(Font.font("Segoe UI", 13));
        msg.setTextFill(Color.web(TEXT_SECONDARY));
        msg.setWrapText(true);

        Button retryBtn = createWelcomeButton("🔄  Повторить", ACCENT);
        retryBtn.setOnAction(e -> { dialog.close(); launchScrcpyWithLoading(); });

        Button backBtn = createWelcomeButton("↩  К выбору устройства", "#2a2a4a");
        backBtn.setOnAction(e -> { dialog.close(); killScrcpySync(); showWelcomeScreen(); });

        root.getChildren().addAll(titleLbl, msg, retryBtn, backBtn);
        Scene scene = new Scene(root, 380, 240, Color.TRANSPARENT);
        applyDarkScrollbarCSS(scene);
        dialog.setScene(scene);
        dialog.show();
        dialog.centerOnScreen();
    }

    private Button createWelcomeButton(String text, String bgColor) {
        Button btn = new Button(text);
        String base = "-fx-background-color: " + bgColor + "; -fx-text-fill: " + TEXT_PRIMARY +
                "; -fx-font-size: 13px; -fx-padding: 10 20; -fx-background-radius: 10;" +
                " -fx-cursor: hand; -fx-min-width: 340; -fx-alignment: center;";
        btn.setStyle(base);
        btn.setOnMouseEntered(e -> btn.setStyle(base + "-fx-opacity: 0.85;"));
        btn.setOnMouseExited(e -> btn.setStyle(base));
        return btn;
    }

    // ========================================================================
    // WiFi Dialog
    // ========================================================================

    private void showWiFiDialog(Runnable onDone) {
        Stage dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.initOwner(primaryStage);
        dialog.initStyle(StageStyle.TRANSPARENT);

        VBox root = new VBox(12);
        root.setAlignment(Pos.CENTER_LEFT);
        root.setPadding(new Insets(24));
        root.setStyle("-fx-background-color: " + DARK_BG + "; -fx-background-radius: 14;");
        root.setOnMousePressed(ev -> { mouseXOffset = ev.getScreenX() - dialog.getX(); mouseYOffset = ev.getScreenY() - dialog.getY(); });
        root.setOnMouseDragged(ev -> { dialog.setX(ev.getScreenX() - mouseXOffset); dialog.setY(ev.getScreenY() - mouseYOffset); });

        // --- Top bar with close X button ---
        HBox topBar = new HBox();
        topBar.setAlignment(Pos.CENTER_RIGHT);
        topBar.setPrefHeight(24);
        topBar.setMinHeight(24);
        topBar.setMaxHeight(24);
        topBar.setStyle("-fx-background-color: transparent;");
        Region topDrag = new Region();
        HBox.setHgrow(topDrag, Priority.ALWAYS);
        topBar.setOnMousePressed(ev -> { mouseXOffset = ev.getScreenX() - dialog.getX(); mouseYOffset = ev.getScreenY() - dialog.getY(); });
        topBar.setOnMouseDragged(ev -> { dialog.setX(ev.getScreenX() - mouseXOffset); dialog.setY(ev.getScreenY() - mouseYOffset); });
        Button topCloseX = new Button("✕");
        topCloseX.setStyle("-fx-background-color: transparent; -fx-text-fill: " + TEXT_SECONDARY + "; -fx-font-size: 15; -fx-cursor: hand;");
        topCloseX.setOnAction(e -> dialog.close());
        topBar.getChildren().addAll(topDrag, topCloseX);

        Label titleLbl = new Label("📶  WiFi подключение");
        titleLbl.setFont(Font.font("Segoe UI", FontWeight.BOLD, 18));
        titleLbl.setTextFill(Color.web(TEXT_PRIMARY));

        Label instructions = new Label(
                "На телефоне: Настройки → Для разработчиков → Отладка по WiFi\n" +
                        "→ Сопряжение устройства с помощью кода\n\n" +
                        "⚠ Отключите VPN на телефоне!\nПК и телефон должны быть в одной WiFi-сети.\n\n" +
                        "💡 Если телефон подключён по USB, WiFi-отладка\n" +
                        "настроится автоматически после ввода адреса.");
        instructions.setFont(Font.font("Segoe UI", 12));
        instructions.setTextFill(Color.web(TEXT_SECONDARY));
        instructions.setWrapText(true);

        Label pairTitle = new Label("Шаг 1: Сопряжение (только при первом подключении)");
        pairTitle.setFont(Font.font("Segoe UI", FontWeight.BOLD, 13));
        pairTitle.setTextFill(Color.web(TEXT_PRIMARY));

        Label pairNote = new Label("⏩ Если устройство уже сопрягалось ранее — пропустите этот шаг и сразу переходите к шагу 2.");
        pairNote.setFont(Font.font("Segoe UI", 11));
        pairNote.setTextFill(Color.web("#7a9abb"));
        pairNote.setWrapText(true);

        TextField pairAddr = createStyledField("IP:PORT из окна сопряжения");
        TextField pairCode = createStyledField("6-значный код");
        Label pairStatus = new Label("");
        pairStatus.setTextFill(Color.web(TEXT_SECONDARY));
        pairStatus.setFont(Font.font("Segoe UI", 11));
        pairStatus.setWrapText(true);

        Button pairBtn = createWelcomeButton("Сопряжение (Pair)", ACCENT);
        pairBtn.setOnAction(e -> {
            String addr = pairAddr.getText().trim();
            String code = pairCode.getText().trim();
            if (addr.isBlank() || code.isBlank() || !addr.contains(":")) {
                pairStatus.setText("❌ Заполните IP:PORT и код");
                pairStatus.setTextFill(Color.web(ACCENT_LIGHT));
                return;
            }
            pairBtn.setDisable(true);
            pairStatus.setText("⏳ Сопряжение...");
            pairStatus.setTextFill(Color.web(TEXT_SECONDARY));
            new Thread(() -> {
                String result = AdbManager.pairDevice(adbPath, addr, code);
                Platform.runLater(() -> {
                    pairBtn.setDisable(false);
                    log("Pair: " + result);
                    if (result.toLowerCase().contains("success")) {
                        pairStatus.setText("✅ Успешно! Теперь перейдите к шагу 2.");
                        pairStatus.setTextFill(Color.LIMEGREEN);
                    } else {
                        pairStatus.setText("❌ " + result + "\n💡 Отключите VPN, проверьте WiFi-сеть.");
                        pairStatus.setTextFill(Color.web(ACCENT_LIGHT));
                    }
                });
            }).start();
        });

        Label connectTitle = new Label("Шаг 2: Подключение");
        connectTitle.setFont(Font.font("Segoe UI", FontWeight.BOLD, 13));
        connectTitle.setTextFill(Color.web(TEXT_PRIMARY));

        Label connectHint = new Label("IP:PORT с основного экрана «Отладка по WiFi» (порт ДРУГОЙ чем в шаге 1!)");
        connectHint.setFont(Font.font("Segoe UI", 11));
        connectHint.setTextFill(Color.web(TEXT_SECONDARY));
        connectHint.setWrapText(true);

        String savedAddr = prefs.get(PREF_WIFI_ADDR, "");
        TextField connectAddr = createStyledField("IP:PORT для подключения");
        if (!savedAddr.isBlank()) connectAddr.setText(savedAddr);

        Label connectStatus = new Label("");
        connectStatus.setTextFill(Color.web(TEXT_SECONDARY));
        connectStatus.setFont(Font.font("Segoe UI", 11));
        connectStatus.setWrapText(true);

        Button connectBtn = createWelcomeButton("Подключить (Connect)", ACCENT);
        connectBtn.setOnAction(e -> {
            String addr = connectAddr.getText().trim();
            if (addr.isBlank() || !addr.contains(":")) {
                connectStatus.setText("❌ Введите IP:PORT");
                connectStatus.setTextFill(Color.web(ACCENT_LIGHT));
                return;
            }
            prefs.put(PREF_WIFI_ADDR, addr);
            connectBtn.setDisable(true);
            connectStatus.setText("⏳ Подключение...");
            connectStatus.setTextFill(Color.web(TEXT_SECONDARY));
            final String connectAddrFinal = addr;
            new Thread(() -> {
                String checkResult = AdbManager.connectDevice(adbPath, connectAddrFinal);
                log("Connect attempt: " + checkResult);
                String result = checkResult;
                if (checkResult.toLowerCase().contains("already connected")) {
                    result = "connected to " + connectAddrFinal;
                    log("Already connected — treating as success");
                }
                final String finalResult = result;
                Platform.runLater(() -> {
                    connectBtn.setDisable(false);
                    if (finalResult.toLowerCase().contains("connected")) {
                        connectStatus.setText("✅ Подключено! Автоподключение...");
                        connectStatus.setTextFill(Color.LIMEGREEN);
                        if (onDone != null) onDone.run();
                        // Auto-connect: close dialog and connect to device
                        if (devicePollTimeline != null) devicePollTimeline.stop();
                        selectedDevice = connectAddrFinal;
                        savePrefs();
                        dialog.close();
                        connectToDevice();
                    } else {
                        connectStatus.setText("❌ " + finalResult + "\n💡 Отключите VPN. Убедитесь в одной WiFi-сети.");
                        connectStatus.setTextFill(Color.web(ACCENT_LIGHT));
                    }
                });
            }).start();
        });

        Button closeBtn = createWelcomeButton("Закрыть", "#2a2a4a");
        closeBtn.setOnAction(e -> dialog.close());

        root.getChildren().addAll(
                topBar, titleLbl, instructions, new Separator() {{ setStyle("-fx-background-color: #333;"); }},
                pairTitle, pairNote, pairAddr, pairCode, pairBtn, pairStatus,
                new Separator() {{ setStyle("-fx-background-color: #333;"); }},
                connectTitle, connectHint, connectAddr, connectBtn, connectStatus,
                closeBtn);

        ScrollPane scroll = new ScrollPane(root);
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        scroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");

        StackPane wrapper = new StackPane(scroll);
        wrapper.setStyle("-fx-background-color: transparent;");

        Scene scene = new Scene(wrapper, 480, 660, Color.TRANSPARENT);
        applyDarkScrollbarCSS(scene);
        dialog.setScene(scene);
        dialog.show();
        dialog.centerOnScreen();
    }

    private TextField createStyledField(String prompt) {
        TextField field = new TextField();
        field.setPromptText(prompt);
        field.setStyle(
                "-fx-background-color: #2a2a4a; -fx-text-fill: white; -fx-prompt-text-fill: #666;" +
                        "-fx-background-radius: 8; -fx-padding: 10; -fx-font-size: 13;");
        field.setMaxWidth(420);
        return field;
    }

    // ========================================================================
    // Device Watcher
    // ========================================================================

    private void startDeviceWatcher() {
        if (deviceWatchThread != null && deviceWatchThread.isAlive()) deviceWatchThread.interrupt();
        deviceWatchThread = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try { Thread.sleep(3000); } catch (InterruptedException e) { break; }
                if (selectedDevice == null) continue;
                Map<String, String> devices = filterDevicesWithStatus(AdbManager.listDevicesWithStatus(adbPath));
                boolean alive = devices.containsKey(selectedDevice) && "device".equals(devices.get(selectedDevice));
                if (!alive) {
                    Platform.runLater(() -> {
                        log("⚠ Device disconnected: " + selectedDevice);
                        showDisconnectedDialog();
                    });
                    break;
                }
            }
        });
        deviceWatchThread.setDaemon(true);
        deviceWatchThread.start();
    }

    private void showDisconnectedDialog() {
        Stage dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.initOwner(primaryStage);
        dialog.initStyle(StageStyle.TRANSPARENT);

        VBox root = new VBox(14);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(28));
        root.setStyle("-fx-background-color: " + DARK_BG + "; -fx-background-radius: 14;");
        root.setOnMousePressed(ev -> { mouseXOffset = ev.getScreenX() - dialog.getX(); mouseYOffset = ev.getScreenY() - dialog.getY(); });
        root.setOnMouseDragged(ev -> { dialog.setX(ev.getScreenX() - mouseXOffset); dialog.setY(ev.getScreenY() - mouseYOffset); });

        Label titleLbl = new Label("📱 Устройство отключено");
        titleLbl.setFont(Font.font("Segoe UI", FontWeight.BOLD, 18));
        titleLbl.setTextFill(Color.web(TEXT_PRIMARY));

        Label msg = new Label("Подключите устройство снова.");
        msg.setFont(Font.font("Segoe UI", 13));
        msg.setTextFill(Color.web(TEXT_SECONDARY));

        Button wifiBtn = createWelcomeButton("📶  WiFi", ACCENT);
        wifiBtn.setOnAction(e -> {
            dialog.close();
            showWiFiDialog(() -> {
                Map<String, String> devs = filterDevicesWithStatus(AdbManager.listDevicesWithStatus(adbPath));
                for (Map.Entry<String, String> entry : devs.entrySet()) {
                    if ("device".equals(entry.getValue())) { selectedDevice = entry.getKey(); break; }
                }
                if (selectedDevice != null) { buildUI(); launchScrcpyWithLoading(); startDeviceWatcher(); }
            });
        });

        Button retryBtn = createWelcomeButton("🔄  Повторить", "#2a2a4a");
        retryBtn.setOnAction(e -> {
            Map<String, String> devs = filterDevicesWithStatus(AdbManager.listDevicesWithStatus(adbPath));
            for (Map.Entry<String, String> entry : devs.entrySet()) {
                if ("device".equals(entry.getValue())) {
                    selectedDevice = entry.getKey();
                    dialog.close();
                    buildUI();
                    launchScrcpyWithLoading();
                    startDeviceWatcher();
                    return;
                }
            }
            msg.setText("Устройства не найдены.");
        });

        Button backBtn = createWelcomeButton("↩  К выбору устройства", "#2a2a4a");
        backBtn.setOnAction(e -> { dialog.close(); killScrcpySync(); showWelcomeScreen(); });

        root.getChildren().addAll(titleLbl, msg, wifiBtn, retryBtn, backBtn);
        Scene scene = new Scene(root, 380, 320, Color.TRANSPARENT);
        applyDarkScrollbarCSS(scene);
        dialog.setScene(scene);
        dialog.show();
        dialog.centerOnScreen();
    }

    // ========================================================================
    // Layout & Main UI
    // ========================================================================

    private void calculateLayout() {
        // Базовые размеры устройства с учётом поворота
        double devW = landscapeMode ? actualDeviceHeight : actualDeviceWidth;
        double devH = landscapeMode ? actualDeviceWidth : actualDeviceHeight;
        double deviceAspect = devW / devH;
        double sc = getScreenScale();

        if (activeFrame != null) {
            PhoneFrame f = activeFrame;

            // Геометрия рамки/экрана в НЕРАЗВЁРНУТОЙ системе координат картинки (портрет)
            double baseFrameW = f.pngWidth;
            double baseFrameH = f.pngHeight;
            double baseScreenX = f.screenX;
            double baseScreenY = f.screenY;
            double baseScreenW = f.screenW;
            double baseScreenH = f.screenH;

            // Если мы в landscape — меняем местами оси, но считаем всё как "повёрнутый портрет"
            boolean rotated = landscapeMode;
            double logicalFrameW = rotated ? baseFrameH : baseFrameW;
            double logicalFrameH = rotated ? baseFrameW : baseFrameH;
            double logicalScreenW = rotated ? baseScreenH : baseScreenW;
            double logicalScreenH = rotated ? baseScreenW : baseScreenH;

            // Масштаб: сначала считаем "желательную" высоту экрана по scale,
            // затем подгоняем под отверстие рамки, чтобы картинка всегда входила внутрь
            double desiredScreenH = devH * sc;
            double fitScale = desiredScreenH / logicalScreenH;
            if (logicalScreenW * fitScale < devW * sc) {
                fitScale = (devW * sc) / logicalScreenW;
            }

            double frameW = logicalFrameW * fitScale;
            double frameH = logicalFrameH * fitScale;

            double holeW = logicalScreenW * fitScale;
            double holeH = logicalScreenH * fitScale;

            double holeAspect = holeW / holeH;

            double targetW, targetH;
            if (holeAspect > deviceAspect) {
                targetH = holeH;
                targetW = targetH * deviceAspect;
            } else {
                targetW = holeW;
                targetH = targetW / deviceAspect;
            }

            // Чуть увеличиваем, чтобы избежать белых краёв из-за округления
            double oversizeFactor = 1.01;
            targetW *= oversizeFactor;
            targetH *= oversizeFactor;

            // Чётные размеры под scrcpy, чтобы не смазывало
            targetW = Math.round(targetW / 2.0) * 2.0;
            targetH = Math.round(targetH / 2.0) * 2.0;

            // Центрируем "экран" ВНУТРИ рамки
            double offsetX = (frameW - targetW) / 2.0;
            double offsetY = (frameH - targetH) / 2.0;

            frameWidth = Math.round(frameW);
            frameHeight = Math.round(frameH);
            innerWidth = Math.round(targetW);
            innerHeight = Math.round(targetH);
            innerOffsetX = Math.round(offsetX);
            innerOffsetY = Math.round(offsetY);
        } else {
            // Режим без рамки — ободок строго по размеру трансляции
            double desiredH = devH * sc;
            double desiredW = desiredH * deviceAspect;
            desiredW = Math.round(desiredW / 2.0) * 2.0;
            desiredH = Math.round(desiredH / 2.0) * 2.0;

            innerWidth = desiredW;
            innerHeight = desiredH;

            // Ободок по 6px со всех сторон, чтобы не было визуального зазора
            double bezelPad = 6.0;
            frameWidth = innerWidth + bezelPad * 2.0;
            frameHeight = innerHeight + bezelPad * 2.0;
            innerOffsetX = bezelPad;
            innerOffsetY = bezelPad;
        }

        log("Layout: " + (int) frameWidth + "x" + (int) frameHeight +
                " inner=" + (int) innerWidth + "x" + (int) innerHeight +
                " scale=" + SCALE_NAMES[scaleIndex] +
                " landscape=" + landscapeMode +
                " frame=" + (activeFrame != null ? activeFrame.id : "none"));
    }


    private void buildUI() {
        calculateLayout();

        StackPane phoneStack = new StackPane();
        phoneStack.setStyle("-fx-background-color: transparent;");

        if (activeFrame != null) {
            PhoneFrame f = activeFrame;
            double fitScale;
            if (landscapeMode) {
                fitScale = frameWidth / f.pngHeight;
            } else {
                fitScale = frameWidth / f.pngWidth;
            }

            Image frameImage = new Image(getClass().getResourceAsStream(f.pngResource));
            ImageView frameView = new ImageView(frameImage);

            if (landscapeMode) {
                frameView.setFitWidth(frameHeight);
                frameView.setFitHeight(frameWidth);
                frameView.setRotate(-90);
                frameView.setPreserveRatio(false);
                frameView.setSmooth(true);
                frameView.setMouseTransparent(true);

                double fScreenX = f.screenY;
                double fScreenY = f.pngWidth - f.screenX - f.screenW;
                double fScreenW = f.screenH;
                double fScreenH = f.screenW;

                double holePxX = Math.round(fScreenX * fitScale);
                double holePxY = Math.round(fScreenY * fitScale);
                double holePxW = Math.round(fScreenW * fitScale);
                double holePxH = Math.round(fScreenH * fitScale);
                double cornerR = f.cornerRadius * fitScale;

                // Clip in the rotated frame's original coordinate space
                double origFitScale = frameHeight / f.pngWidth;
                double origW = f.pngWidth * origFitScale;
                double origH = f.pngHeight * origFitScale;
                double origHoleX = Math.round(f.screenX * origFitScale);
                double origHoleY = Math.round(f.screenY * origFitScale);
                double origHoleW = Math.round(f.screenW * origFitScale);
                double origHoleH = Math.round(f.screenH * origFitScale);
                double origCornerR = f.cornerRadius * origFitScale;

                Rectangle fullRect = new Rectangle(origW, origH);
                Rectangle holeRect = new Rectangle(origHoleX, origHoleY, origHoleW, origHoleH);
                holeRect.setArcWidth(origCornerR * 2);
                holeRect.setArcHeight(origCornerR * 2);
                frameView.setClip(Shape.subtract(fullRect, holeRect));

                Pane dragPane = new Pane();
                dragPane.setPrefSize(frameWidth, frameHeight);
                dragPane.setMaxSize(frameWidth, frameHeight);
                dragPane.setStyle("-fx-background-color: transparent;");
                Rectangle dragFull = new Rectangle(frameWidth, frameHeight);
                Rectangle dragHole = new Rectangle(holePxX, holePxY, holePxW, holePxH);
                dragHole.setArcWidth(cornerR * 2);
                dragHole.setArcHeight(cornerR * 2);
                dragPane.setClip(Shape.subtract(dragFull, dragHole));

                dragPane.setOnMousePressed(ev -> { mouseXOffset = ev.getScreenX() - primaryStage.getX(); mouseYOffset = ev.getScreenY() - primaryStage.getY(); });
                dragPane.setOnMouseDragged(ev -> { primaryStage.setX(ev.getScreenX() - mouseXOffset); primaryStage.setY(ev.getScreenY() - mouseYOffset); });

                phoneStack.getChildren().addAll(frameView, dragPane);
            } else {
                frameView.setFitWidth(frameWidth);
                frameView.setFitHeight(frameHeight);
                frameView.setPreserveRatio(false);
                frameView.setSmooth(true);
                frameView.setMouseTransparent(true);

                double holePxX = Math.round(f.screenX * fitScale);
                double holePxY = Math.round(f.screenY * fitScale);
                double holePxW = Math.round(f.screenW * fitScale);
                double holePxH = Math.round(f.screenH * fitScale);
                double cornerR = f.cornerRadius * fitScale;

                Rectangle fullRect = new Rectangle(frameWidth, frameHeight);
                Rectangle holeRect = new Rectangle(holePxX, holePxY, holePxW, holePxH);
                holeRect.setArcWidth(cornerR * 2);
                holeRect.setArcHeight(cornerR * 2);
                frameView.setClip(Shape.subtract(fullRect, holeRect));

                Pane dragPane = new Pane();
                dragPane.setPrefSize(frameWidth, frameHeight);
                dragPane.setMaxSize(frameWidth, frameHeight);
                dragPane.setStyle("-fx-background-color: transparent;");
                Rectangle dragFull = new Rectangle(frameWidth, frameHeight);
                Rectangle dragHole = new Rectangle(holePxX, holePxY, holePxW, holePxH);
                dragHole.setArcWidth(cornerR * 2);
                dragHole.setArcHeight(cornerR * 2);
                dragPane.setClip(Shape.subtract(dragFull, dragHole));

                dragPane.setOnMousePressed(ev -> { mouseXOffset = ev.getScreenX() - primaryStage.getX(); mouseYOffset = ev.getScreenY() - primaryStage.getY(); });
                dragPane.setOnMouseDragged(ev -> { primaryStage.setX(ev.getScreenX() - mouseXOffset); primaryStage.setY(ev.getScreenY() - mouseYOffset); });

                phoneStack.getChildren().addAll(frameView, dragPane);
            }

            if (!settingsOnSidebar) {
                double fitScaleBtn = landscapeMode ? (frameWidth / f.pngHeight) : (frameWidth / f.pngWidth);
                double baseBtn = 24;
                double baseFont = 14;
                double btnSizeD = baseBtn * fitScaleBtn;
                double fontSizeD = baseFont * fitScaleBtn;

                int btnSize = (int) Math.round(btnSizeD);
                int fontSize = (int) Math.round(fontSizeD);
                if (btnSize < 20) btnSize = 20;
                if (btnSize > 36) btnSize = 36;
                if (fontSize < 12) fontSize = 12;
                if (fontSize > 20) fontSize = 20;

                Button menuButton = new Button("⚙");
                String mbs = String.format(
                        "-fx-background-color: transparent; -fx-text-fill: rgba(255,255,255,0.7);" +
                                "-fx-font-size: %dpx; -fx-min-width: %d; -fx-min-height: %d;" +
                                "-fx-max-width: %d; -fx-max-height: %d; -fx-cursor: hand; -fx-padding: 0;",
                        fontSize, btnSize, btnSize, btnSize, btnSize);
                String mbh = mbs.replace("0.7", "1.0");
                menuButton.setStyle(mbs);
                menuButton.setOnMouseEntered(e -> menuButton.setStyle(mbh));
                menuButton.setOnMouseExited(e -> menuButton.setStyle(mbs));
                menuButton.setOnAction(e -> showSettings());
                phoneStack.getChildren().add(menuButton);

                StackPane.setAlignment(menuButton, Pos.TOP_RIGHT);
                StackPane.setMargin(menuButton, new Insets(innerOffsetY + 10, frameWidth - innerOffsetX - innerWidth + 10, 0, 0));
            }
        } else {
            // No frame — «голый» режим.
            // Полупрозрачный ( ~90% прозрачности ) и слегка блюреный ободок вокруг трансляции,
            // строго под размер scrcpy-экрана (innerWidth/innerHeight).

            double bezelPad = innerOffsetX; // 6px из calculateLayout()
            double totalW = frameWidth;
            double totalH = frameHeight;
            double cornerOuter = 26;
            double cornerInner = 18;

            // Полупрозрачный ободок (10% непрозрачности)
            Region bezel = new Region();
            bezel.setPrefSize(totalW, totalH);
            bezel.setMaxSize(totalW, totalH);
            bezel.setMinSize(totalW, totalH);
            bezel.setStyle(
                    "-fx-background-color: rgba(0,0,0,0.1); " +
                            "-fx-background-radius: " + (int) cornerOuter + ";"
            );
            bezel.setMouseTransparent(true);

            // Лёгкий блюр по краю
            javafx.scene.effect.GaussianBlur blur = new javafx.scene.effect.GaussianBlur(8);
            bezel.setEffect(blur);

            // Clip с дыркой по размеру трансляции
            Rectangle outerRect = new Rectangle(totalW, totalH);
            outerRect.setArcWidth(cornerOuter * 2);
            outerRect.setArcHeight(cornerOuter * 2);

            Rectangle holeRect = new Rectangle(bezelPad, bezelPad, innerWidth, innerHeight);
            holeRect.setArcWidth(cornerInner * 2);
            holeRect.setArcHeight(cornerInner * 2);

            bezel.setClip(Shape.subtract(outerRect, holeRect));

            // Drag-панель — прозрачная, с такой же дыркой (чтобы не ловить клики по экрану)
            Pane dragPane = new Pane();
            dragPane.setPrefSize(totalW, totalH);
            dragPane.setMaxSize(totalW, totalH);
            dragPane.setMinSize(totalW, totalH);
            dragPane.setStyle("-fx-background-color: transparent;");

            Rectangle dragOuter = new Rectangle(totalW, totalH);
            Rectangle dragHole = new Rectangle(bezelPad, bezelPad, innerWidth, innerHeight);
            dragHole.setArcWidth(cornerInner * 2);
            dragHole.setArcHeight(cornerInner * 2);
            dragPane.setClip(Shape.subtract(dragOuter, dragHole));

            dragPane.setOnMousePressed(ev -> {
                mouseXOffset = ev.getScreenX() - primaryStage.getX();
                mouseYOffset = ev.getScreenY() - primaryStage.getY();
            });
            dragPane.setOnMouseDragged(ev -> {
                primaryStage.setX(ev.getScreenX() - mouseXOffset);
                primaryStage.setY(ev.getScreenY() - mouseYOffset);
            });

            phoneStack.getChildren().addAll(bezel, dragPane);

            if (!settingsOnSidebar) {
                Button menuButton = new Button("⚙");
                String mbs = "-fx-background-color: transparent; -fx-text-fill: rgba(255,255,255,0.7);" +
                        "-fx-font-size: 14px; -fx-min-width: 24; -fx-min-height: 24;" +
                        "-fx-max-width: 24; -fx-max-height: 24; -fx-cursor: hand; -fx-padding: 0;";
                String mbh = mbs.replace("0.7", "1.0");
                menuButton.setStyle(mbs);
                menuButton.setOnMouseEntered(e -> menuButton.setStyle(mbh));
                menuButton.setOnMouseExited(e -> menuButton.setStyle(mbs));
                menuButton.setOnAction(e -> showSettings());
                phoneStack.getChildren().add(menuButton);
                StackPane.setAlignment(menuButton, Pos.TOP_RIGHT);
                StackPane.setMargin(menuButton, new Insets(2, 2, 0, 0));
            }
        }



        double fitScaleSidebar = activeFrame != null
                ? (landscapeMode ? frameWidth / activeFrame.pngHeight : frameWidth / activeFrame.pngWidth)
                : 0.45;
        VBox sidebar = createSidebarPanel(fitScaleSidebar);

        HBox rootBox = new HBox(0);
        rootBox.setAlignment(Pos.CENTER);
        rootBox.setStyle("-fx-background-color: transparent;");
        rootBox.getChildren().add(phoneStack);
        if (showHwButtons || settingsOnSidebar) {
            rootBox.getChildren().add(sidebar);
        }

        double sidebarWidth = (showHwButtons || settingsOnSidebar) ? 38 : 0;
        double totalWidth = frameWidth + sidebarWidth;
        Scene scene = new Scene(rootBox, totalWidth, frameHeight, Color.TRANSPARENT);
        applyDarkScrollbarCSS(scene);

        primaryStage.setScene(scene);
        primaryStage.setAlwaysOnTop(alwaysOnTop);
        primaryStage.setTitle("Transphonator");
        primaryStage.show();

        if (fullscreen) {
            Rectangle2D screen = Screen.getPrimary().getVisualBounds();
            primaryStage.setX((screen.getWidth() - totalWidth) / 2);
            primaryStage.setY((screen.getHeight() - frameHeight) / 2);
        }

        lastSyncX = Integer.MIN_VALUE;
        scrcpyRegionSet = false;
    }

    // ========================================================================
    // Sidebar
    // ========================================================================

    private VBox createSidebarPanel(double fitScale) {
        VBox panel = new VBox(5);
        panel.setAlignment(Pos.CENTER);
        panel.setPadding(new Insets(0, 3, 0, 3));

        int iconSize = (int) Math.max(12, 16 * fitScale);
        int btnW = (int) Math.max(24, 30 * fitScale);

        if (settingsOnSidebar) {
            Button sb = createSidebarBtn("⚙", "Настройки", iconSize, btnW);
            sb.setOnAction(e -> showSettings());
            panel.getChildren().add(sb);
            panel.getChildren().add(createThinSeparator());
        }

        if (showHwButtons) {
            boolean addedTop = false;
            for (HwButton hb : hwButtons) {
                if (!hb.enabled) continue;

                if (hb.id.equals("rotate")) {
                    if (addedTop) panel.getChildren().add(createThinSeparator());
                    Button b = createSidebarBtn(hb.icon, hb.label, iconSize, btnW);
                    b.setOnAction(ev -> {
                        if (selectedDevice == null) return;
                        new Thread(() -> {
                            try {
                                String rotStr = AdbManager.executeAdb(adbPath, selectedDevice,
                                        "shell", "settings", "get", "system", "user_rotation");
                                int rot = 0;
                                try { rot = Integer.parseInt(rotStr.trim()); } catch (Exception ignored) {}
                                int newRot = (rot == 0) ? 1 : 0;
                                AdbManager.executeAdb(adbPath, selectedDevice, "shell", "settings", "put",
                                        "system", "accelerometer_rotation", "0");
                                AdbManager.executeAdb(adbPath, selectedDevice, "shell", "settings", "put",
                                        "system", "user_rotation", String.valueOf(newRot));
                                log("ROTATE_CMD_SENT: old=" + rot + " new=" + newRot);
                                // После смены ориентации даём телефону чуть времени перестроиться
                                try { Thread.sleep(500); } catch (InterruptedException ignored2) {}
                                // Обновляем размеры и нашу локальную ориентацию
                                updateDeviceSize();
                                Platform.runLater(() -> {
                                    killScrcpySync();
                                    buildUI();
                                    launchScrcpyWithLoading();
                                });
                            } catch (Exception ex) {
                                log("SCRCPY_ROTATE_ADB_ERROR: " + ex.getMessage());
                            }
                        }).start();
                    });
                    panel.getChildren().add(b);
                    addedTop = true;
                    continue;
                }

                if (hb.id.equals("back") && addedTop) panel.getChildren().add(createThinSeparator());

                Button b = createSidebarBtn(hb.icon, hb.label, iconSize, btnW);
                final int kc = hb.keyCode;
                Timeline longPress = new Timeline(new KeyFrame(Duration.millis(150), ev -> sendKeyEvent(kc)));
                longPress.setCycleCount(Timeline.INDEFINITE);
                b.addEventHandler(MouseEvent.MOUSE_PRESSED, ev -> { if (ev.getButton() == MouseButton.PRIMARY) { sendKeyEvent(kc); longPress.playFromStart(); } });
                b.addEventHandler(MouseEvent.MOUSE_RELEASED, ev -> longPress.stop());
                b.addEventHandler(MouseEvent.MOUSE_EXITED, ev -> longPress.stop());

                panel.getChildren().add(b);
                addedTop = true;
            }
        }

        return panel;
    }

    private Button createSidebarBtn(String icon, String tooltip, int iconSize, int btnW) {
        Button b = new Button(icon);
        String style = String.format(
                "-fx-background-color: rgba(255,255,255,0.08); -fx-text-fill: rgba(255,255,255,0.7);" +
                        "-fx-font-size: %dpx; -fx-background-radius: 8; -fx-cursor: hand;" +
                        "-fx-min-width: %d; -fx-min-height: %d; -fx-max-width: %d; -fx-max-height: %d; -fx-padding: 0;",
                iconSize, btnW, btnW, btnW, btnW);
        String hover = style.replace("0.08", "0.22").replace("0.7", "1.0");
        b.setStyle(style);
        b.setTooltip(new Tooltip(tooltip));
        b.setOnMouseEntered(e -> b.setStyle(hover));
        b.setOnMouseExited(e -> b.setStyle(style));
        return b;
    }

    private Region createThinSeparator() {
        Region sep = new Region();
        sep.setMinHeight(1); sep.setMaxHeight(1); sep.setPrefWidth(24);
        sep.setStyle("-fx-background-color: rgba(255,255,255,0.12);");
        VBox.setMargin(sep, new Insets(3, 2, 3, 2));
        return sep;
    }

    private void sendKeyEvent(int keyCode) {
        if (selectedDevice == null) return;
        new Thread(() -> AdbManager.executeAdb(adbPath, selectedDevice, "shell", "input", "keyevent", String.valueOf(keyCode))).start();
    }

    // ========================================================================
    // Scrcpy Management
    // ========================================================================

    private void killScrcpySync() {
        if (syncTimer != null) { syncTimer.stop(); syncTimer = null; }
        if (scrcpyProcess != null && scrcpyProcess.isAlive()) {
            scrcpyProcess.destroyForcibly();
            try { scrcpyProcess.waitFor(); } catch (InterruptedException ignored) {}
        }
        WinDef.HWND leftover = User32.INSTANCE.FindWindow(null, SCRCPY_TITLE);
        if (leftover != null) {
            User32.INSTANCE.PostMessage(leftover, WinUser.WM_CLOSE, null, null);
        }
        scrcpyProcess = null;
        scrcpyHwnd = null;
        scrcpyRegionSet = false;
    }

    private void launchScrcpy() {
        scrcpyHwnd = null;
        scrcpyRegionSet = false;

        int startX = (int) (primaryStage.getX() + innerOffsetX);
        int startY = (int) (primaryStage.getY() + innerOffsetY);
        int startW = (int) innerWidth;
        int startH = (int) innerHeight;

        if (startW <= 0 || startH <= 0) {
            log("ERROR: Invalid scrcpy size " + startW + "x" + startH);
            return;
        }

        List<String> cmd = new ArrayList<>();
        cmd.add(scrcpyPath);
        if (selectedDevice != null && !selectedDevice.isBlank()) { cmd.add("-s"); cmd.add(selectedDevice); }
        cmd.add("--window-title=" + SCRCPY_TITLE);
        cmd.add("--window-borderless");
        cmd.add("--window-x=" + startX);
        cmd.add("--window-y=" + startY);
        cmd.add("--window-width=" + startW);
        cmd.add("--window-height=" + startH);
        if (alwaysOnTop) cmd.add("--always-on-top");
        if (!soundEnabled) cmd.add("--no-audio");
        if (stayAwake) cmd.add("--stay-awake");
        cmd.add("--prefer-text");

        try {
            log("Launching scrcpy: " + String.join(" ", cmd));
            ProcessBuilder pb = new ProcessBuilder(cmd);
            File scrcpyDir = new File(scrcpyPath).getParentFile();
            if (scrcpyDir != null) pb.directory(scrcpyDir);
            scrcpyProcess = pb.start();
            log("Scrcpy PID: " + scrcpyProcess.pid());
            new Thread(() -> logStream(scrcpyProcess.getInputStream(), false)).start();
            new Thread(() -> logStream(scrcpyProcess.getErrorStream(), true)).start();
        } catch (IOException e) {
            log("Error launching scrcpy: " + e.getMessage());
        }
    }

    private void hideScrcpyFromTaskbar() {
        if (scrcpyHwnd == null) return;
        int ex = User32.INSTANCE.GetWindowLong(scrcpyHwnd, GWL_EXSTYLE);
        ex = (ex | WS_EX_TOOLWINDOW) & ~WS_EX_APPWINDOW;
        User32.INSTANCE.SetWindowLong(scrcpyHwnd, GWL_EXSTYLE, ex);
        User32.INSTANCE.ShowWindow(scrcpyHwnd, WinUser.SW_HIDE);
        User32.INSTANCE.ShowWindow(scrcpyHwnd, WinUser.SW_SHOW);
    }

    private void applyScrcpyRoundedCorners() {
        if (scrcpyHwnd == null) return;
        int w = (int) innerWidth, h = (int) innerHeight;
        if (w <= 0 || h <= 0) return;

        int cornerPx = 0;
        if (activeFrame != null) {
            double fitScale = landscapeMode
                    ? frameWidth / activeFrame.pngHeight
                    : frameWidth / activeFrame.pngWidth;
            cornerPx = (int) (activeFrame.cornerRadius * fitScale);
        } else {
            cornerPx = 12; // small rounding for frameless mode
        }

        WinDef.HRGN hrgn = GDI32.INSTANCE.CreateRoundRectRgn(0, 0, w + 1, h + 1, cornerPx * 2, cornerPx * 2);
        if (hrgn != null) { User32.INSTANCE.SetWindowRgn(scrcpyHwnd, hrgn, true); scrcpyRegionSet = true; }
    }

    private void startSyncTimer() {
        if (syncTimer != null) syncTimer.stop();
        syncTimer = new AnimationTimer() {
            @Override public void handle(long now) { syncScrcpyPosition(); }
        };
        syncTimer.start();
    }

    private void forceSync() { lastSyncX = Integer.MIN_VALUE; syncScrcpyPosition(); }

    private void syncScrcpyPosition() {
        if (scrcpyHwnd == null) return;
        double sx = primaryStage.getX(), sy = primaryStage.getY();
        if (Double.isNaN(sx) || Double.isNaN(sy)) return;

        int tx = (int)(sx + innerOffsetX), ty = (int)(sy + innerOffsetY);
        int tw = (int) innerWidth, th = (int) innerHeight;
        boolean moved = (tx != lastSyncX || ty != lastSyncY);
        boolean resized = (tw != lastSyncW || th != lastSyncH);

        if (moved || resized) {
            User32.INSTANCE.MoveWindow(scrcpyHwnd, tx, ty, tw, th, true);
            if (resized || !scrcpyRegionSet) applyScrcpyRoundedCorners();
            lastSyncX = tx; lastSyncY = ty; lastSyncW = tw; lastSyncH = th;
        }

        WinDef.HWND jfx = User32.INSTANCE.FindWindow(null, "Transphonator");
        if (jfx != null) {
            User32.INSTANCE.SetWindowPos(scrcpyHwnd, jfx, 0, 0, 0, 0,
                    WinUser.SWP_NOMOVE | WinUser.SWP_NOSIZE | WinUser.SWP_NOACTIVATE);
        }

        if (primaryStage.isIconified()) {
            if (User32.INSTANCE.IsWindowVisible(scrcpyHwnd)) User32.INSTANCE.ShowWindow(scrcpyHwnd, WinUser.SW_HIDE);
        } else {
            if (!User32.INSTANCE.IsWindowVisible(scrcpyHwnd)) User32.INSTANCE.ShowWindow(scrcpyHwnd, WinUser.SW_SHOWNOACTIVATE);
        }
    }

    private void updateDeviceSize() {
        String sizeStr = AdbManager.executeAdb(adbPath, selectedDevice, "shell", "wm", "size");
        log("ADB wm size: " + sizeStr);
        if (sizeStr != null && sizeStr.contains("Physical size:")) {
            String[] parts = sizeStr.split("Physical size:")[1].trim().split("x");
            try {
                double w = Double.parseDouble(parts[0].trim());
                double h = Double.parseDouble(parts[1].trim());
                actualDeviceWidth = w;
                actualDeviceHeight = h;
                log("Device size: " + (int)actualDeviceWidth + "x" + (int)actualDeviceHeight);
            } catch (Exception ignored) {
                log("WM_SIZE_PARSE_ERROR: " + ignored.getMessage());
            }
        } else {
            log("Using default size: " + (int)actualDeviceWidth + "x" + (int)actualDeviceHeight);
        }

        // Дополнительно читаем ориентацию устройства и синхронизируем landscapeMode
        try {
            String rotStr = AdbManager.executeAdb(adbPath, selectedDevice,
                    "shell", "settings", "get", "system", "user_rotation");
            String accelStr = AdbManager.executeAdb(adbPath, selectedDevice,
                    "shell", "settings", "get", "system", "accelerometer_rotation");
            log("ADB user_rotation=" + rotStr + " accel_rotation=" + accelStr);
            int rot = -1;
            try {
                rot = Integer.parseInt(rotStr.trim());
            } catch (Exception ignored) {}
            boolean accelOn = "1".equals(accelStr != null ? accelStr.trim() : "");
            // Если авто‑поворот выключен — считаем ориентацию по user_rotation.
            // 0 = портрет, 1 = landscape.
            if (!accelOn && (rot == 0 || rot == 1)) {
                landscapeMode = (rot == 1);
                log("SYNC_ORIENTATION_FROM_DEVICE: landscapeMode=" + landscapeMode);
            } else {
                log("SYNC_ORIENTATION_SKIPPED: accelOn=" + accelOn + " rot=" + rot);
            }
        } catch (Exception ex) {
            log("SYNC_ORIENTATION_ERROR: " + ex.getMessage());
        }
    }


    // ========================================================================
    // Settings
    // ========================================================================

    private void showSettings() {
        Stage s = new Stage();
        s.initModality(Modality.APPLICATION_MODAL);
        s.initOwner(primaryStage);
        s.initStyle(StageStyle.TRANSPARENT);

        VBox root = new VBox(10);
        root.setPadding(new Insets(22));
        root.setStyle("-fx-background-color: " + DARK_BG + "; -fx-background-radius: 14;");

        HBox topBar = new HBox();
        topBar.setAlignment(Pos.CENTER_RIGHT);
        topBar.setPrefHeight(24);
        Region drag = new Region();
        HBox.setHgrow(drag, Priority.ALWAYS);
        topBar.setOnMousePressed(ev -> { mouseXOffset = ev.getScreenX() - s.getX(); mouseYOffset = ev.getScreenY() - s.getY(); });
        topBar.setOnMouseDragged(ev -> { s.setX(ev.getScreenX() - mouseXOffset); s.setY(ev.getScreenY() - mouseYOffset); });
        Button closeX = new Button("✕");
        closeX.setStyle("-fx-background-color: transparent; -fx-text-fill: " + TEXT_SECONDARY + "; -fx-font-size: 15; -fx-cursor: hand;");
        closeX.setOnAction(e -> s.close());
        topBar.getChildren().addAll(drag, closeX);

        Label titleLbl = new Label("⚙  Настройки");
        titleLbl.setFont(Font.font("Segoe UI", FontWeight.BOLD, 20));
        titleLbl.setTextFill(Color.web(TEXT_PRIMARY));

        Label devLabel = new Label("Устройство:");
        devLabel.setTextFill(Color.web(TEXT_SECONDARY));
        ComboBox<String> deviceCombo = new ComboBox<>();
        deviceCombo.getItems().addAll(filterDevices(AdbManager.listDevices(adbPath)));
        deviceCombo.setValue(selectedDevice);
        deviceCombo.setStyle("-fx-background-color: #2a2a4a;");
        deviceCombo.setButtonCell(new ListCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty); setText(empty ? null : item);
                setTextFill(Color.WHITE); setStyle("-fx-background-color: #2a2a4a;");
            }
        });
        deviceCombo.setCellFactory(lv -> new ListCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty); setText(empty ? null : item);
                setTextFill(Color.WHITE); setStyle("-fx-background-color: #2a2a4a;");
            }
        });
        deviceCombo.setMaxWidth(450);

        HBox devRow = new HBox(8);
        Button refreshBtn = createSettingsBtn("🔄");
        refreshBtn.setOnAction(e -> deviceCombo.getItems().setAll(filterDevices(AdbManager.listDevices(adbPath))));
        Button wifiBtn = createSettingsBtn("📶 WiFi");
        wifiBtn.setOnAction(e -> showWiFiDialog(() -> deviceCombo.getItems().setAll(filterDevices(AdbManager.listDevices(adbPath)))));
        Button forgetBtn = createSettingsBtn("🗑 Забыть WiFi");
        forgetBtn.setTooltip(new Tooltip("Отключить выбранное устройство и забыть"));
        forgetBtn.setOnAction(e -> {
            String selected = deviceCombo.getValue();
            if (selected == null || selected.isBlank()) return;
            new Thread(() -> {
                if (selected.matches("\\d+\\.\\d+\\.\\d+\\.\\d+:\\d+")) {
                    AdbManager.executeAdb(adbPath, null, "disconnect", selected);
                    String savedWifi = prefs.get(PREF_WIFI_ADDR, "");
                    if (selected.equals(savedWifi)) {
                        prefs.remove(PREF_WIFI_ADDR);
                    }
                    Platform.runLater(() -> log("Disconnected & forgotten: " + selected));
                } else {
                    Platform.runLater(() -> log("USB устройства нельзя забыть — просто отключите кабель."));
                }
                Platform.runLater(() -> deviceCombo.getItems().setAll(filterDevices(AdbManager.listDevices(adbPath))));
            }).start();
        });

        devRow.getChildren().addAll(deviceCombo, refreshBtn, wifiBtn, forgetBtn);
        devRow.setAlignment(Pos.CENTER_LEFT);

        Label restartHint = new Label("");
        restartHint.setFont(Font.font("Segoe UI", 11));
        restartHint.setTextFill(Color.web("#ffaa44"));
        restartHint.setWrapText(true);
        restartHint.setMaxWidth(550);

        Label scaleLabel = new Label("Масштаб: " + SCALE_NAMES[scaleIndex] + "  ⟳");
        scaleLabel.setTextFill(Color.web(TEXT_SECONDARY));
        Slider scaleSlider = new Slider(0, SCALE_VALUES.length - 1, scaleIndex);
        scaleSlider.setMajorTickUnit(1); scaleSlider.setMinorTickCount(0);
        scaleSlider.setBlockIncrement(1); scaleSlider.setSnapToTicks(true);
        scaleSlider.setMaxWidth(400);
        scaleSlider.valueProperty().addListener((obs, old, val) -> {
            int idx = (int) Math.round(val.doubleValue());
            if (idx >= 0 && idx < SCALE_NAMES.length) {
                scaleLabel.setText("Масштаб: " + SCALE_NAMES[idx] + "  ⟳");
                restartHint.setText("⟳ Масштаб применится после перезапуска");
            }
        });

        CheckBox topCb = createDarkCheckbox("Поверх всех окон", alwaysOnTop);
        topCb.selectedProperty().addListener((obs, old, val) -> {
            alwaysOnTop = val;
            primaryStage.setAlwaysOnTop(val);
            savePrefs();
        });

        CheckBox btnCb = createDarkCheckbox("Кнопки управления (сбоку)", showHwButtons);
        btnCb.selectedProperty().addListener((obs, old, val) -> {
            restartHint.setText("⟳ Изменение панели кнопок применится после перезапуска");
        });

        CheckBox sidebarSettingsCb = createDarkCheckbox("Кнопка ⚙ на боковой панели (рекомендуется)", settingsOnSidebar);
        sidebarSettingsCb.selectedProperty().addListener((obs, old, val) -> {
            restartHint.setText("⟳ Позиция кнопки ⚙ применится после перезапуска");
        });

        CheckBox awakeCb = createDarkCheckbox("Не давать устройству засыпать", stayAwake);
        awakeCb.selectedProperty().addListener((obs, old, val) -> {
            stayAwake = val;
            savePrefs();
            if (selectedDevice != null) {
                new Thread(() -> AdbManager.executeAdb(adbPath, selectedDevice, "shell", "svc", "power", "stayon", val ? "true" : "false")).start();
            }
        });

        CheckBox soundCb = createDarkCheckbox("Звук телефона  ⟳", soundEnabled);
        soundCb.selectedProperty().addListener((obs, old, val) -> {
            restartHint.setText("⟳ Звук применится после перезапуска");
        });

        // --- Frame settings ---
        CheckBox frameCb = createDarkCheckbox("Показывать рамку телефона", frameEnabled);
        frameCb.selectedProperty().addListener((obs, old, val) -> {
            restartHint.setText("⟳ Рамка применится после перезапуска");
        });

        Label frameLabel = new Label("Рамка:");
        frameLabel.setTextFill(Color.web(TEXT_SECONDARY));
        frameLabel.setFont(Font.font("Segoe UI", 12));
        ComboBox<String> frameCombo = new ComboBox<>();
        for (PhoneFrame pf : ALL_FRAMES) {
            frameCombo.getItems().add(pf.displayName);
        }
        // Select current
        PhoneFrame currentFrame = getFrameById(selectedFrameId);
        if (currentFrame != null) {
            frameCombo.setValue(currentFrame.displayName);
        } else if (!ALL_FRAMES.isEmpty()) {
            frameCombo.setValue(ALL_FRAMES.get(0).displayName);
        }
        frameCombo.setStyle("-fx-background-color: #2a2a4a;");
        frameCombo.setButtonCell(new ListCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty); setText(empty ? null : item);
                setTextFill(Color.WHITE); setStyle("-fx-background-color: #2a2a4a;");
            }
        });
        frameCombo.setCellFactory(lv -> new ListCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty); setText(empty ? null : item);
                setTextFill(Color.WHITE); setStyle("-fx-background-color: #2a2a4a;");
            }
        });
        frameCombo.setMaxWidth(350);
        frameCombo.disableProperty().bind(frameCb.selectedProperty().not());

        HBox frameRow = new HBox(8, frameLabel, frameCombo);
        frameRow.setAlignment(Pos.CENTER_LEFT);

        Button customizeBtns = createSettingsBtn("🔧 Настроить кнопки...");
        customizeBtns.setOnAction(e -> showButtonCustomizer());

        Label pathLabel = new Label("Пути (для разработчиков):");
        pathLabel.setTextFill(Color.web(TEXT_SECONDARY));
        pathLabel.setFont(Font.font("Segoe UI", 11));
        TextField scrcpyField = createStyledField("scrcpy.exe");
        scrcpyField.setText(scrcpyPath); scrcpyField.setMaxWidth(550);
        TextField adbField = createStyledField("adb.exe");
        adbField.setText(adbPath); adbField.setMaxWidth(550);

        logArea.setEditable(false);
        logArea.setPrefHeight(120);
        logArea.setMaxWidth(550);
        logArea.setStyle("-fx-control-inner-background: #0d0d1a; -fx-text-fill: #a0a0b0; -fx-font-size: 11;");

        Button saveBtn = createWelcomeButton("💾  Сохранить и перезапустить", ACCENT);
        saveBtn.setMinWidth(350);
        saveBtn.setOnAction(e -> {
            selectedDevice = deviceCombo.getValue();
            soundEnabled = soundCb.isSelected();
            alwaysOnTop = topCb.isSelected();
            showHwButtons = btnCb.isSelected();
            stayAwake = awakeCb.isSelected();
            settingsOnSidebar = sidebarSettingsCb.isSelected();
            frameEnabled = frameCb.isSelected();
            // Resolve selected frame id from combo
            String selectedFrameName = frameCombo.getValue();
            if (selectedFrameName != null) {
                for (PhoneFrame pf : ALL_FRAMES) {
                    if (pf.displayName.equals(selectedFrameName)) {
                        selectedFrameId = pf.id;
                        break;
                    }
                }
            }
            scaleIndex = (int) Math.round(scaleSlider.getValue());
            scrcpyPath = scrcpyField.getText().trim();
            adbPath = adbField.getText().trim();
            savePrefs();
            primaryStage.setAlwaysOnTop(alwaysOnTop);
            s.close();

            if (selectedDevice != null) {
                killScrcpySync();
                // НЕ сбрасываем landscapeMode — читаем актуальную ориентацию с устройства
                updateDeviceSize();
                activeFrame = findFrameForDevice();
                if (stayAwake) {
                    new Thread(() -> AdbManager.executeAdb(adbPath, selectedDevice, "shell", "svc", "power", "stayon", "true")).start();
                }
                buildUI();
                launchScrcpyWithLoading();
                startDeviceWatcher();
            }
        });


        Button closeBtn = createWelcomeButton("Закрыть без перезапуска", "#2a2a4a");
        closeBtn.setMinWidth(350);
        closeBtn.setOnAction(e -> {
            showHwButtons = btnCb.isSelected();
            settingsOnSidebar = sidebarSettingsCb.isSelected();
            soundEnabled = soundCb.isSelected();
            frameEnabled = frameCb.isSelected();
            String selectedFrameName = frameCombo.getValue();
            if (selectedFrameName != null) {
                for (PhoneFrame pf : ALL_FRAMES) {
                    if (pf.displayName.equals(selectedFrameName)) {
                        selectedFrameId = pf.id;
                        break;
                    }
                }
            }
            scaleIndex = (int) Math.round(scaleSlider.getValue());
            scrcpyPath = scrcpyField.getText().trim();
            adbPath = adbField.getText().trim();
            savePrefs();
            s.close();
        });

        Button closeAppBtn = createWelcomeButton("✕ Закрыть приложение", "#3a1a1a");
        closeAppBtn.setMinWidth(350);
        closeAppBtn.setOnAction(e -> { s.close(); handleClose(null); Platform.exit(); System.exit(0); });

        root.getChildren().addAll(
                topBar, titleLbl,
                devLabel, devRow,
                new Separator() {{ setStyle("-fx-background-color: #333;"); }},
                scaleLabel, scaleSlider,
                topCb, awakeCb, soundCb, btnCb, sidebarSettingsCb,
                frameCb, frameRow,
                customizeBtns,
                restartHint,
                new Separator() {{ setStyle("-fx-background-color: #333;"); }},
                pathLabel, scrcpyField, adbField,
                new Label("Логи:") {{ setTextFill(Color.web(TEXT_SECONDARY)); setFont(Font.font("Segoe UI", 11)); }},
                logArea,
                saveBtn, closeBtn, closeAppBtn
        );

        ScrollPane scroll = new ScrollPane(root);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        StackPane wrapper = new StackPane(scroll);
        wrapper.setStyle("-fx-background-color: transparent;");

        Scene scene = new Scene(wrapper, 676, 1170, Color.TRANSPARENT);
        applyDarkScrollbarCSS(scene);
        s.setScene(scene);
        s.show();
        s.centerOnScreen();
    }

    private CheckBox createDarkCheckbox(String text, boolean selected) {
        CheckBox cb = new CheckBox(text);
        cb.setSelected(selected);
        cb.setTextFill(Color.web(TEXT_PRIMARY));
        cb.setFont(Font.font("Segoe UI", 13));
        return cb;
    }

    private Button createSettingsBtn(String text) {
        Button btn = new Button(text);
        String base = "-fx-background-color: #2a2a4a; -fx-text-fill: " + TEXT_PRIMARY +
                "; -fx-font-size: 12; -fx-background-radius: 8; -fx-cursor: hand; -fx-padding: 6 14;";
        btn.setStyle(base);
        btn.setOnMouseEntered(e -> btn.setStyle(base + "-fx-opacity: 0.8;"));
        btn.setOnMouseExited(e -> btn.setStyle(base));
        return btn;
    }

    // ========================================================================
    // Button Customizer
    // ========================================================================

    private void showButtonCustomizer() {
        Stage dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.initOwner(primaryStage);
        dialog.initStyle(StageStyle.TRANSPARENT);

        VBox root = new VBox(10);
        root.setPadding(new Insets(22));
        root.setStyle("-fx-background-color: " + DARK_BG + "; -fx-background-radius: 14;");
        root.setOnMousePressed(ev -> { mouseXOffset = ev.getScreenX() - dialog.getX(); mouseYOffset = ev.getScreenY() - dialog.getY(); });
        root.setOnMouseDragged(ev -> { dialog.setX(ev.getScreenX() - mouseXOffset); dialog.setY(ev.getScreenY() - mouseYOffset); });

        Label titleLbl = new Label("🔧  Настройка кнопок");
        titleLbl.setFont(Font.font("Segoe UI", FontWeight.BOLD, 18));
        titleLbl.setTextFill(Color.web(TEXT_PRIMARY));

        Label hint = new Label("Включите/отключите кнопки:");
        hint.setFont(Font.font("Segoe UI", 12));
        hint.setTextFill(Color.web(TEXT_SECONDARY));

        VBox buttonsList = new VBox(6);
        rebuildButtonsList(buttonsList);

        Label addLabel = new Label("Добавить кнопку:");
        addLabel.setTextFill(Color.web(TEXT_SECONDARY));
        addLabel.setFont(Font.font("Segoe UI", FontWeight.BOLD, 13));

        TextField nameField = createStyledField("Название (напр. Camera)");
        TextField keycodeField = createStyledField("Android keycode (напр. 27)");
        keycodeField.setMaxWidth(200);

        Button addBtn = createWelcomeButton("➕  Добавить", ACCENT);
        addBtn.setMinWidth(200);
        addBtn.setOnAction(e -> {
            String name = nameField.getText().trim();
            String kcStr = keycodeField.getText().trim();
            if (name.isBlank() || kcStr.isBlank()) return;
            try {
                int kc = Integer.parseInt(kcStr);
                HwButton newBtn = new HwButton("custom_" + kc, name, "◆", kc, true);
                hwButtons.add(newBtn);
                rebuildButtonsList(buttonsList);
                nameField.clear(); keycodeField.clear();
            } catch (NumberFormatException ignored) {}
        });

        Label keycodeHint = new Label(
                "Популярные: Camera=27, Menu=82, Search=84\n" +
                        "Play/Pause=85, Mute=91, Assistant=231, Screenshot=120");
        keycodeHint.setFont(Font.font("Segoe UI", 11));
        keycodeHint.setTextFill(Color.web(TEXT_SECONDARY));

        Button saveBtn = createWelcomeButton("💾  Сохранить", ACCENT);
        saveBtn.setMinWidth(200);
        saveBtn.setOnAction(e -> { saveHwButtonPrefs(); dialog.close(); });

        Button closeBtn = createWelcomeButton("Закрыть", "#2a2a4a");
        closeBtn.setMinWidth(200);
        closeBtn.setOnAction(e -> dialog.close());

        root.getChildren().addAll(titleLbl, hint, buttonsList,
                new Separator() {{ setStyle("-fx-background-color: #333;"); }},
                addLabel, nameField, keycodeField, addBtn, keycodeHint, saveBtn, closeBtn);

        ScrollPane scroll = new ScrollPane(root);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        StackPane wrapper = new StackPane(scroll);
        wrapper.setStyle("-fx-background-color: transparent;");

        Scene scene = new Scene(wrapper, 460, 640, Color.TRANSPARENT);
        applyDarkScrollbarCSS(scene);
        dialog.setScene(scene);
        dialog.show();
        dialog.centerOnScreen();
    }

    private void rebuildButtonsList(VBox buttonsList) {
        buttonsList.getChildren().clear();
        for (HwButton hb : new ArrayList<>(hwButtons)) {
            HBox row = new HBox(8);
            row.setAlignment(Pos.CENTER_LEFT);

            String label;
            if (hb.id.equals("rotate")) {
                label = hb.icon + "  " + hb.label;
            } else {
                label = hb.icon + "  " + hb.label + "  (keycode " + hb.keyCode + ")";
            }
            CheckBox cb = createDarkCheckbox(label, hb.enabled);
            cb.selectedProperty().addListener((obs, old, val) -> hb.enabled = val);
            row.getChildren().add(cb);

            if (hb.id.startsWith("custom_")) {
                Button delBtn = new Button("🗑");
                delBtn.setStyle("-fx-background-color: transparent; -fx-text-fill: #ff6666; -fx-font-size: 13; -fx-cursor: hand; -fx-padding: 2 6;");
                delBtn.setTooltip(new Tooltip("Удалить кнопку"));
                delBtn.setOnAction(e -> {
                    hwButtons.remove(hb);
                    rebuildButtonsList(buttonsList);
                });
                row.getChildren().add(delBtn);
            }

            buttonsList.getChildren().add(row);
        }
    }


    // ========================================================================

    private void logStream(InputStream stream, boolean error) {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream))) {
            String line;
            while ((line = reader.readLine()) != null) {
                final String msg = line;
                Platform.runLater(() -> logArea.appendText((error ? "ERR: " : "") + msg + "\n"));
            }
        } catch (IOException ignored) {}
    }

    private void log(String msg) {
        Platform.runLater(() -> logArea.appendText(msg + "\n"));
    }

    private void handleClose(WindowEvent event) {
        log("APP_EXIT: handleClose invoked, cleaning up...");

        if (devicePollTimeline != null) {
            devicePollTimeline.stop();
            devicePollTimeline = null;
        }
        if (deviceWatchThread != null) {
            deviceWatchThread.interrupt();
            deviceWatchThread = null;
        }
        if (syncTimer != null) {
            syncTimer.stop();
            syncTimer = null;
        }

        if (scrcpyProcess != null && scrcpyProcess.isAlive()) {
            try {
                log("APP_EXIT: destroying scrcpy process pid=" + scrcpyProcess.pid());
                scrcpyProcess.destroy();
                if (!scrcpyProcess.waitFor(1500, java.util.concurrent.TimeUnit.MILLISECONDS)) {
                    log("APP_EXIT: scrcpy did not exit, destroying forcibly");
                    scrcpyProcess.destroyForcibly();
                    scrcpyProcess.waitFor(1500, java.util.concurrent.TimeUnit.MILLISECONDS);
                }
            } catch (Exception ex) {
                log("APP_EXIT_SCRCPY_KILL_ERROR: " + ex.getMessage());
            }
        }

        WinDef.HWND leftover = User32.INSTANCE.FindWindow(null, SCRCPY_TITLE);
        if (leftover != null) {
            log("APP_EXIT: sending WM_CLOSE to scrcpy hwnd=" + leftover);
            User32.INSTANCE.PostMessage(leftover, WinUser.WM_CLOSE, null, null);
        }

        if (stayAwake && selectedDevice != null) {
            try {
                log("APP_EXIT: resetting stay-awake on device " + selectedDevice);
                AdbManager.executeAdb(adbPath, selectedDevice, "shell", "svc", "power", "stayon", "false");
            } catch (Exception ex) {
                log("APP_EXIT_STAY_AWAKE_RESET_ERROR: " + ex.getMessage());
            }
        }

        try {
            savePrefs();
        } catch (Exception ex) {
            log("APP_EXIT_SAVE_PREFS_ERROR: " + ex.getMessage());
        }

        log("APP_EXIT: calling Platform.exit() and System.exit(0)");
        Platform.exit();
        System.exit(0);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
