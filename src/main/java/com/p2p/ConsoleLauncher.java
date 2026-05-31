package com.p2p;

import com.p2p.model.PeerInfo;
import com.p2p.network.MulticastDiscovery;
import com.p2p.network.TCPSignalHandler;
import com.p2p.network.UDPAudioStream;
import java.util.Scanner;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

public class ConsoleLauncher {

    private static MulticastDiscovery discovery;
    private static TCPSignalHandler tcpHandler;
    private static UDPAudioStream udpStream;
    private static PeerInfo currentCallPeer;
    private static boolean running = true;
    private static BlockingQueue<String> commandQueue = new LinkedBlockingQueue<>();
    private static Scanner scanner;

    public static void main(String[] args) {
        scanner = new Scanner(System.in);

        System.out.println("=== P2P Voice Chat (Консольная версия) ===");
        System.out.print("Введите ник: ");
        String nickname = scanner.nextLine();
        System.out.print("Введите порт: ");
        int port = scanner.nextInt();
        scanner.nextLine();

        // Инициализация
        udpStream = new UDPAudioStream(port);
        if (!udpStream.initialize()) {
            System.out.println("Ошибка аудио");
            return;
        }

        tcpHandler = new TCPSignalHandler(
                caller -> {
                    System.out.println("\n[Входящий звонок от " + caller.getNickname() + "]");
                    System.out.print("Принять? (y/n): ");
                    String answer = scanner.nextLine();
                    if (answer.equalsIgnoreCase("y")) {
                        currentCallPeer = caller;
                        tcpHandler.acceptCall();
                        udpStream.startCall(caller.getAddress(), caller.getPort());
                        System.out.println("Звонок принят. Говорите...");
                    } else {
                        tcpHandler.endCall();
                    }
                },
                msg -> {
                    System.out.println("\n[Звонок завершён]");
                    if (currentCallPeer != null) {
                        udpStream.endCall();
                        currentCallPeer = null;
                    }
                }
        );

        if (!tcpHandler.startListening(port)) {
            System.out.println("Порт " + port + " занят");
            return;
        }

        discovery = new MulticastDiscovery(
                peer -> System.out.println("[Обнаружен: " + peer.getNickname() + " (" + peer.getAddress().getHostAddress() + ")]"),
                peer -> System.out.println("[Потерян: " + peer.getNickname() + "]")
        );

        if (!discovery.initialize(nickname, port)) {
            System.out.println("Ошибка обнаружения");
            return;
        }
        discovery.start();

        System.out.println("\nСервис запущен. Ник: " + nickname + ":" + port);
        System.out.println("Команды:");
        System.out.println("  /list - показать доступных");
        System.out.println("  /call <ник> - позвонить");
        System.out.println("  /end - завершить звонок");
        System.out.println("  /exit - выход");
        System.out.println();

        // Запускаем поток обработки команд
        Thread commandThread = new Thread(() -> {
            while (running) {
                try {
                    String input = scanner.nextLine();
                    commandQueue.put(input);
                } catch (Exception e) {
                    break;
                }
            }
        });
        commandThread.start();

        // Основной цикл
        while (running) {
            try {
                String input = commandQueue.take();

                if (input.equals("/list")) {
                    System.out.println("\nДоступные пользователи:");
                    for (PeerInfo p : discovery.getDiscoveredPeers().values()) {
                        System.out.println("  - " + p.getNickname() + " (" + p.getAddress().getHostAddress() + ":" + p.getPort() + ")");
                    }
                    System.out.println();

                } else if (input.startsWith("/call")) {
                    String[] parts = input.split(" ");
                    if (parts.length < 2) {
                        System.out.println("Укажите ник: /call ник");
                        continue;
                    }
                    String targetNick = parts[1];

                    PeerInfo target = null;
                    for (PeerInfo p : discovery.getDiscoveredPeers().values()) {
                        if (p.getNickname().equals(targetNick)) {
                            target = p;
                            break;
                        }
                    }

                    if (target == null) {
                        System.out.println("Пользователь " + targetNick + " не найден");
                        continue;
                    }

                    System.out.println("Звонок " + target.getNickname() + "...");
                    if (tcpHandler.initiateCall(target)) {
                        currentCallPeer = target;
                        udpStream.startCall(target.getAddress(), target.getPort());
                        System.out.println("Говорите...");
                    } else {
                        System.out.println("Не удалось дозвониться");
                    }

                } else if (input.equals("/end")) {
                    if (currentCallPeer != null) {
                        udpStream.endCall();
                        tcpHandler.endCall();
                        currentCallPeer = null;
                        System.out.println("Звонок завершён");
                    } else {
                        System.out.println("Нет активного звонка");
                    }

                } else if (input.equals("/exit")) {
                    System.out.println("Выход...");
                    running = false;
                } else if (!input.isEmpty()) {
                    System.out.println("Неизвестная команда: " + input);
                }
            } catch (InterruptedException e) {
                break;
            }
        }

        // Очистка
        if (callTimer != null) callTimer.cancel();
        if (discovery != null) discovery.stop();
        if (tcpHandler != null) tcpHandler.stop();
        if (udpStream != null) {
            if (currentCallPeer != null) udpStream.endCall();
            udpStream.close();
        }
        scanner.close();
        System.out.println("Программа завершена");
    }

    private static java.util.Timer callTimer;

    private static void startTimer() {
    }
}