package org.mafia.server;

import java.io.*;
import java.net.*;

public class ProxyServer {
    private static final int PROXY_PORT = 9999;
    private static final String REAL_HOST = "localhost";
    private static final int REAL_PORT = 8888;

    public static void main(String[] args) {
        System.out.println("=== ПРОКСИ-СЕРВЕР запущен на порту " + PROXY_PORT + " ===");

        try (ServerSocket serverSocket = new ServerSocket(PROXY_PORT)) {
            while (true) {
                Socket client = serverSocket.accept();
                System.out.println("[ПРОКСИ] Клиент: " + client.getInetAddress());
                new Thread(() -> handle(client)).start();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static void handle(Socket client) {
        try (
                DataInputStream clientIn = new DataInputStream(client.getInputStream());
                DataOutputStream clientOut = new DataOutputStream(client.getOutputStream());
                Socket server = new Socket(REAL_HOST, REAL_PORT);
                DataInputStream serverIn = new DataInputStream(server.getInputStream());
                DataOutputStream serverOut = new DataOutputStream(server.getOutputStream())
        ) {
            System.out.println("[ПРОКСИ] Соединён с реальным сервером от имени клиента");

            Thread t1 = new Thread(() -> {
                try {
                    while (true) {
                        int len = clientIn.readInt();
                        byte[] data = new byte[len];
                        clientIn.readFully(data);
                        serverOut.writeInt(len);
                        serverOut.write(data);
                        serverOut.flush();
                        System.out.println("[ПРОКСИ] Переслано клиент→сервер: " + len + " байт");
                    }
                } catch (IOException e) {}
            });
            t1.start();

            while (true) {
                int len = serverIn.readInt();
                byte[] data = new byte[len];
                serverIn.readFully(data);
                clientOut.writeInt(len);
                clientOut.write(data);
                clientOut.flush();
                System.out.println("[ПРОКСИ] Переслано сервер→клиент: " + len + " байт");
            }
        } catch (IOException e) {
            System.out.println("[ПРОКСИ] Соединение закрыто.");
        }
    }
}