package com.p2p.ui;

import com.p2p.model.PeerInfo;
import com.p2p.network.MulticastDiscovery;
import com.p2p.network.TCPSignalHandler;
import com.p2p.network.UDPAudioStream;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import java.util.Timer;
import java.util.TimerTask;

public class MainController {

    private MulticastDiscovery discovery;
    private TCPSignalHandler tcpHandler;
    private UDPAudioStream udpStream;
    private PeerInfo currentCallPeer;
    private Timer callTimer;
    private long callStartTime;

    private ListView<String> peersList;
    private Label statusLabel;
    private Label timerLabel;
    private Label recordLabel;
    private TextArea logArea;
    private Button callButton;
    private Button endButton;
    private Button recordButton;

    // Поля для своего ника и порта
    private TextField myNickField;
    private TextField myPortField;

    // Поля для ручного ввода собеседника
    private TextField targetIpField;
    private TextField targetPortField;
    private TextField targetNickField;

    public void start(Stage stage) {
        VBox root = new VBox(5);
        root.setPadding(new Insets(10));

        // ===== СВОИ НАСТРОЙКИ =====
        HBox mySettings = new HBox(5);
        mySettings.setAlignment(Pos.CENTER_LEFT);
        mySettings.setStyle("-fx-padding: 5; -fx-border-color: #cccccc; -fx-border-radius: 5;");

        myNickField = new TextField("User");
        myNickField.setPrefWidth(100);
        myPortField = new TextField("5000");
        myPortField.setPrefWidth(80);

        Button startBtn = new Button("Запустить");
        Button stopBtn = new Button("Остановить");
        stopBtn.setDisable(true);

        mySettings.getChildren().addAll(
                new Label("Мой ник:"), myNickField,
                new Label("Мой порт:"), myPortField,
                startBtn, stopBtn
        );

        // ===== РУЧНОЙ ВВОД СОБЕСЕДНИКА =====
        TitledPane manualPane = new TitledPane();
        manualPane.setText("Ручной звонок");
        manualPane.setCollapsible(false);

        HBox manualBox = new HBox(5);
        manualBox.setAlignment(Pos.CENTER_LEFT);
        manualBox.setPadding(new Insets(5));

        targetNickField = new TextField();
        targetNickField.setPromptText("Ник");
        targetNickField.setPrefWidth(80);

        targetIpField = new TextField();
        targetIpField.setPromptText("IP адрес");
        targetIpField.setPrefWidth(120);

        targetPortField = new TextField();
        targetPortField.setPromptText("Порт");
        targetPortField.setPrefWidth(70);

        Button manualCallBtn = new Button("Позвонить вручную");
        manualCallBtn.setDisable(true);

        manualBox.getChildren().addAll(
                new Label("Собеседник:"),
                targetNickField, targetIpField, targetPortField,
                manualCallBtn
        );
        manualPane.setContent(manualBox);

        // ===== АВТООБНАРУЖЕННЫЕ ПОЛЬЗОВАТЕЛИ =====
        Label autoLabel = new Label("Доступные пользователи (multicast):");
        autoLabel.setStyle("-fx-font-weight: bold; -fx-padding: 5 0 0 0;");

        peersList = new ListView<>();
        peersList.setPrefHeight(150);

        // ===== КНОПКИ ЗВОНКА =====
        HBox buttons = new HBox(5);
        callButton = new Button("Позвонить выбранному");
        endButton = new Button("Завершить звонок");
        recordButton = new Button("Запись");
        callButton.setDisable(true);
        endButton.setDisable(true);
        recordButton.setDisable(true);
        buttons.getChildren().addAll(callButton, endButton, recordButton);

        // ===== СТАТУС =====
        HBox statusBox = new HBox(10);
        statusLabel = new Label("Не запущен");
        timerLabel = new Label("00:00");
        recordLabel = new Label("");
        statusBox.getChildren().addAll(new Label("Статус:"), statusLabel,
                new Label("Время:"), timerLabel, recordLabel);

        // ===== ЛОГ =====
        logArea = new TextArea();
        logArea.setEditable(false);
        logArea.setPrefHeight(120);

        // Собираем всё
        root.getChildren().addAll(
                mySettings,
                manualPane,
                new Separator(),
                autoLabel,
                peersList,
                buttons,
                new Separator(),
                statusBox,
                new Label("Лог:"),
                logArea
        );

        Scene scene = new Scene(root, 700, 550);
        stage.setTitle("lab8");
        stage.setScene(scene);
        stage.setOnCloseRequest(e -> shutdown());
        stage.show();

        // ===== ОБРАБОТЧИКИ =====

        // Запуск сервиса
        startBtn.setOnAction(e -> {
            String nickname = myNickField.getText().trim();
            if (nickname.isEmpty()) {
                log("Введите свой ник!");
                return;
            }

            int port;
            try {
                port = Integer.parseInt(myPortField.getText().trim());
                if (port < 1024 || port > 65535) throw new NumberFormatException();
            } catch (NumberFormatException ex) {
                log("Порт должен быть от 1024 до 65535");
                return;
            }

            udpStream = new UDPAudioStream(port);
            if (!udpStream.initialize()) {
                log("Ошибка инициализации аудио");
                return;
            }

            tcpHandler = new TCPSignalHandler(this::onIncomingCall, this::onCallEnd);
            if (!tcpHandler.startListening(port)) {
                log("Порт " + port + " уже используется");
                return;
            }

            discovery = new MulticastDiscovery(this::onPeerFound, this::onPeerLost);
            if (!discovery.initialize(nickname, port)) {
                log("Ошибка multicast обнаружения");
                return;
            }
            discovery.start();

            startBtn.setDisable(true);
            stopBtn.setDisable(false);
            callButton.setDisable(false);
            manualCallBtn.setDisable(false);
            myNickField.setDisable(true);
            myPortField.setDisable(true);

            log("Сервис запущен | Ник: " + nickname + " | Порт: " + port);
            statusLabel.setText("Активен");
        });

        // Остановка сервиса
        stopBtn.setOnAction(e -> {
            if (callTimer != null) callTimer.cancel();
            if (discovery != null) discovery.stop();
            if (tcpHandler != null) tcpHandler.stop();
            if (udpStream != null) {
                if (currentCallPeer != null) udpStream.endCall();
                udpStream.close();
            }

            startBtn.setDisable(false);
            stopBtn.setDisable(true);
            callButton.setDisable(true);
            manualCallBtn.setDisable(true);
            myNickField.setDisable(false);
            myPortField.setDisable(false);
            peersList.getItems().clear();

            currentCallPeer = null;
            timerLabel.setText("00:00");
            recordLabel.setText("");
            log("Сервис остановлен");
            statusLabel.setText("Не запущен");
        });

        // Звонок выбранному из списка (multicast)
        callButton.setOnAction(e -> {
            String selected = peersList.getSelectionModel().getSelectedItem();
            if (selected == null) {
                log("Выберите пользователя из списка");
                return;
            }

            String[] parts = selected.split("\\|");
            String nick = parts[0];
            String ip = parts[1];
            int port = Integer.parseInt(parts[2]);

            try {
                PeerInfo target = new PeerInfo(nick, java.net.InetAddress.getByName(ip), port);
                makeCall(target);
            } catch (Exception ex) {
                log("Ошибка: " + ex.getMessage());
            }
        });

        // Ручной звонок (ввод IP и порта)
        manualCallBtn.setOnAction(e -> {
            String nick = targetNickField.getText().trim();
            if (nick.isEmpty()) {
                log("Введите ник собеседника");
                return;
            }

            String ip = targetIpField.getText().trim();
            if (ip.isEmpty()) {
                log("Введите IP адрес собеседника");
                return;
            }

            int port;
            try {
                port = Integer.parseInt(targetPortField.getText().trim());
                if (port < 1024 || port > 65535) throw new NumberFormatException();
            } catch (NumberFormatException ex) {
                log("Введите корректный порт (1024-65535)");
                return;
            }

            try {
                PeerInfo target = new PeerInfo(nick, java.net.InetAddress.getByName(ip), port);
                log("Ручной звонок на " + nick + " (" + ip + ":" + port + ")");
                makeCall(target);
            } catch (Exception ex) {
                log("Неверный IP адрес: " + ip);
            }
        });

        // Завершить звонок
        endButton.setOnAction(e -> {
            if (currentCallPeer != null) {
                udpStream.endCall();
                tcpHandler.endCall();
                stopTimer();

                currentCallPeer = null;
                callButton.setDisable(false);
                endButton.setDisable(true);
                recordButton.setDisable(true);
                recordLabel.setText("");

                log("Звонок завершён");
                statusLabel.setText("Активен");
            }
        });

        // Запись разговора
        recordButton.setOnAction(e -> {
            if (currentCallPeer != null) {
                if (!udpStream.isRecording()) {
                    udpStream.startRecording(currentCallPeer.getNickname());
                    recordButton.setText("Стоп запись");
                    recordLabel.setText("ЗАПИСЬ");
                    log("Начата запись разговора");
                } else {
                    udpStream.stopRecording();
                    recordButton.setText("Запись");
                    recordLabel.setText("");
                    log("Запись сохранена в папку call_records");
                }
            }
        });
    }

    // Общий метод для звонка
    private void makeCall(PeerInfo target) {
        if (tcpHandler.initiateCall(target)) {
            currentCallPeer = target;
            udpStream.startCall(target.getAddress(), target.getPort());
            startTimer();

            callButton.setDisable(true);
            endButton.setDisable(false);
            recordButton.setDisable(false);

            log("Звонок -> " + target.getNickname() + " (" + target.getAddress().getHostAddress() + ":" + target.getPort() + ")");
            statusLabel.setText("В звонке с " + target.getNickname());
        } else {
            log("Не удалось дозвониться до " + target.getNickname());
        }
    }

    private void onIncomingCall(PeerInfo caller) {
        Platform.runLater(() -> {
            Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
            alert.setTitle("Входящий звонок");
            alert.setHeaderText("Звонок от " + caller.getNickname());
            alert.setContentText("Принять?");

            alert.showAndWait().ifPresent(response -> {
                if (response == ButtonType.OK) {
                    currentCallPeer = caller;
                    tcpHandler.acceptCall();
                    udpStream.startCall(caller.getAddress(), caller.getPort());
                    startTimer();

                    callButton.setDisable(true);
                    endButton.setDisable(false);
                    recordButton.setDisable(false);

                    log("Принят звонок от " + caller.getNickname());
                    statusLabel.setText("В звонке с " + caller.getNickname());
                } else {
                    tcpHandler.endCall();
                }
            });
        });
    }

    private void onCallEnd(String msg) {
        Platform.runLater(() -> {
            if (currentCallPeer != null) {
                udpStream.endCall();
                stopTimer();
                currentCallPeer = null;
                callButton.setDisable(false);
                endButton.setDisable(true);
                recordButton.setDisable(true);
                recordLabel.setText("");
                log("Звонок завершён");
                statusLabel.setText("Активен");
            }
        });
    }

    private void onPeerFound(PeerInfo peer) {
        Platform.runLater(() -> {
            String display = peer.getNickname() + "|" + peer.getAddress().getHostAddress() + "|" + peer.getPort();
            if (!peersList.getItems().contains(display)) {
                peersList.getItems().add(display);
                log("Обнаружен: " + peer.getNickname() + " (" + peer.getAddress().getHostAddress() + ":" + peer.getPort() + ")");
            }
        });
    }

    private void onPeerLost(PeerInfo peer) {
        Platform.runLater(() -> {
            String display = peer.getNickname() + "|" + peer.getAddress().getHostAddress() + "|" + peer.getPort();
            peersList.getItems().remove(display);
            log("Потерян: " + peer.getNickname());
        });
    }

    private void startTimer() {
        callStartTime = System.currentTimeMillis();
        callTimer = new Timer(true);
        callTimer.scheduleAtFixedRate(new TimerTask() {
            @Override
            public void run() {
                Platform.runLater(() -> {
                    long sec = (System.currentTimeMillis() - callStartTime) / 1000;
                    timerLabel.setText(String.format("%02d:%02d", sec / 60, sec % 60));
                });
            }
        }, 0, 1000);
    }

    private void stopTimer() {
        if (callTimer != null) {
            callTimer.cancel();
            callTimer = null;
            timerLabel.setText("00:00");
        }
    }

    private void log(String msg) {
        Platform.runLater(() -> {
            String time = java.time.LocalTime.now().toString().substring(0, 8);
            logArea.appendText("[" + time + "] " + msg + "\n");
        });
    }

    private void shutdown() {
        if (callTimer != null) callTimer.cancel();
        if (discovery != null) discovery.stop();
        if (tcpHandler != null) tcpHandler.stop();
        if (udpStream != null) udpStream.close();
    }
}