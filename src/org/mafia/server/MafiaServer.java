package org.mafia.server;

import org.mafia.protobuf.MafiaMessages;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public class MafiaServer {
    private static final int PORT = 8888;
    private static final Map<String, String> players = new ConcurrentHashMap<>();

    public static void main(String[] args) {
        System.out.println("=== МАФИЯ-СЕРВЕР запущен на порту " + PORT + " ===");
        ExecutorService pool = Executors.newCachedThreadPool();

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            while (true) {
                Socket clientSocket = serverSocket.accept();
                System.out.println("[СЕРВЕР] Подключён клиент: " + clientSocket.getInetAddress());
                pool.execute(new ClientHandler(clientSocket));
            }
        } catch (IOException e) {
            System.err.println("Ошибка сервера: " + e.getMessage());
        }
    }

    private static class ClientHandler implements Runnable {
        private final Socket socket;

        public ClientHandler(Socket socket) { this.socket = socket; }

        @Override
        public void run() {
            try (
                    DataInputStream in = new DataInputStream(socket.getInputStream());
                    DataOutputStream out = new DataOutputStream(socket.getOutputStream())
            ) {
                while (true) {
                    int length = in.readInt();
                    byte[] data = new byte[length];
                    in.readFully(data);

                    MafiaMessages.MafiaCommand cmd = MafiaMessages.MafiaCommand.parseFrom(data);
                    System.out.println("[СЕРВЕР] Получено: " + cmd.getCommand() + " от " + cmd.getPlayerName());

                    String result = processCommand(cmd);

                    MafiaMessages.ServerResponse response = MafiaMessages.ServerResponse.newBuilder()
                            .setStatus("OK")
                            .setText(result)
                            .build();

                    byte[] responseBytes = response.toByteArray();
                    out.writeInt(responseBytes.length);
                    out.write(responseBytes);
                    out.flush();
                }
            } catch (IOException e) {
                System.out.println("[СЕРВЕР] Клиент отключился: " + socket.getInetAddress());
            }
        }

        private String processCommand(MafiaMessages.MafiaCommand cmd) {
            switch (cmd.getCommand()) {
                case "REGISTER":
                    String name = cmd.getPlayerName();
                    if (players.containsKey(name))
                        return "Игрок " + name + " уже зарегистрирован!";
                    players.put(name, null);
                    return "Игрок " + name + " зарегистрирован.";

                case "ASSIGN_ROLE":
                    name = cmd.getPlayerName();
                    String role = cmd.getRole();
                    if (!players.containsKey(name))
                        return "Игрок " + name + " не найден!";
                    players.put(name, role);
                    return "Роль \"" + role + "\" назначена игроку " + name + ".";

                case "ACTION":
                    name = cmd.getPlayerName();
                    String action = cmd.getAction();
                    if (!players.containsKey(name))
                        return "Игрок " + name + " не найден!";
                    return "Игрок " + name + " делает ход: " + action;

                case "REVEAL":
                    StringBuilder sb = new StringBuilder("=== РАСКРЫТИЕ РОЛЕЙ ===\n");
                    players.forEach((n, r) -> sb.append(n).append(" : ").append(r != null ? r : "не назначена").append("\n"));
                    players.clear();
                    return sb.toString();

                default:
                    return "Неизвестная команда: " + cmd.getCommand();
            }
        }
    }
}