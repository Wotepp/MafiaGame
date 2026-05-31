package org.mafia;

import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.stage.Stage;
import org.mafia.protobuf.MafiaMessages;
import java.io.*;
import java.net.Socket;

public class MafiaClient extends Application {
    private Socket socket;
    private DataOutputStream dataOut;
    private PrintWriter textOut;
    private BufferedReader textIn;
    private DataInputStream dataIn;
    private TextArea outputArea;
    private TextField nameField, roleField, actionField;
    private ChoiceBox<String> levelChoice;
    private boolean isProtobufMode;

    public static void main(String[] args) { launch(args); }

    @Override
    public void start(Stage stage) {
        stage.setTitle("Мафия-клиент (Защита анонимности)");

        GridPane grid = new GridPane();
        grid.setPadding(new Insets(10));
        grid.setVgap(8);
        grid.setHgap(10);

        Label lvlLabel = new Label("Уровень защиты:");
        GridPane.setConstraints(lvlLabel, 0, 0);
        levelChoice = new ChoiceBox<>(FXCollections.observableArrayList(
                "0: Без защиты",
                "1: Прокси",
                "2: Туннель (Protobuf)",
                "3: Прокси + Туннель"
        ));
        levelChoice.setValue("0: Без защиты");
        GridPane.setConstraints(levelChoice, 1, 0);
        Button connectBtn = new Button("Подключить");
        GridPane.setConstraints(connectBtn, 2, 0);

        Label nameLabel = new Label("Ваше имя:");
        GridPane.setConstraints(nameLabel, 0, 1);
        nameField = new TextField();
        GridPane.setConstraints(nameField, 1, 1);
        Button regBtn = new Button("REGISTER");
        GridPane.setConstraints(regBtn, 2, 1);

        Label roleLabel = new Label("Роль:");
        GridPane.setConstraints(roleLabel, 0, 2);
        roleField = new TextField();
        roleField.setPromptText("мирный / мафия / доктор");
        GridPane.setConstraints(roleField, 1, 2);
        Button assignBtn = new Button("ASSIGN_ROLE");
        GridPane.setConstraints(assignBtn, 2, 2);

        Label actionLabel = new Label("Действие:");
        GridPane.setConstraints(actionLabel, 0, 3);
        actionField = new TextField();
        actionField.setPromptText("вылечить 3 / убить 1");
        GridPane.setConstraints(actionField, 1, 3);
        Button actionBtn = new Button("ACTION");
        GridPane.setConstraints(actionBtn, 2, 3);

        Button revealBtn = new Button("REVEAL");
        GridPane.setConstraints(revealBtn, 0, 4, 3, 1);

        outputArea = new TextArea();
        outputArea.setEditable(false);
        outputArea.setPromptText("Ответы сервера...");
        GridPane.setConstraints(outputArea, 0, 5, 3, 1);

        grid.getChildren().addAll(lvlLabel, levelChoice, connectBtn,
                nameLabel, nameField, regBtn,
                roleLabel, roleField, assignBtn,
                actionLabel, actionField, actionBtn,
                revealBtn, outputArea);

        connectBtn.setOnAction(e -> connect());
        regBtn.setOnAction(e -> send("REGISTER", nameField.getText(), "", ""));
        assignBtn.setOnAction(e -> send("ASSIGN_ROLE", nameField.getText(), roleField.getText(), ""));
        actionBtn.setOnAction(e -> send("ACTION", nameField.getText(), "", actionField.getText()));
        revealBtn.setOnAction(e -> send("REVEAL", "", "", ""));

        stage.setScene(new Scene(grid, 550, 450));
        stage.show();
    }

    private void connect() {
        try {
            if (socket != null) socket.close();

            int level = Integer.parseInt(levelChoice.getValue().substring(0, 1));
            int port;
            String mode;

            switch (level) {
                case 0: port = 8888; mode = "Прямое (текст)"; break;
                case 1: port = 9999; mode = "Прокси (текст)"; break;
                case 2: port = 8888; mode = "Туннель (Protobuf)"; break;
                case 3: port = 9999; mode = "Прокси + Туннель"; break;
                default: port = 8888; mode = "По умолчанию";
            }

            isProtobufMode = (level == 2 || level == 3);
            socket = new Socket("localhost", port);

            if (isProtobufMode) {
                dataOut = new DataOutputStream(socket.getOutputStream());
                dataIn = new DataInputStream(socket.getInputStream());
                log("Подключено: " + mode + " (Protobuf, порт " + port + ")");
                startProtobufReader();
            } else {
                textOut = new PrintWriter(socket.getOutputStream(), true);
                textIn = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                log("Подключено: " + mode + " (Текст, порт " + port + ")");
                startTextReader();
            }
        } catch (IOException ex) {
            log("ОШИБКА подключения: " + ex.getMessage());
        }
    }

    private void startTextReader() {
        new Thread(() -> {
            try {
                String line;
                while ((line = textIn.readLine()) != null) {
                    String finalLine = line;
                    javafx.application.Platform.runLater(() -> log("← " + finalLine));
                }
            } catch (IOException e) { log("Соединение закрыто."); }
        }).start();
    }

    private void startProtobufReader() {
        new Thread(() -> {
            try {
                while (true) {
                    int len = dataIn.readInt();
                    byte[] data = new byte[len];
                    dataIn.readFully(data);
                    MafiaMessages.ServerResponse resp = MafiaMessages.ServerResponse.parseFrom(data);
                    javafx.application.Platform.runLater(() -> log("← " + resp.getText()));
                }
            } catch (IOException e) { log("Соединение закрыто."); }
        }).start();
    }

    private void send(String command, String name, String role, String action) {
        try {
            if (isProtobufMode) {
                MafiaMessages.MafiaCommand.Builder b = MafiaMessages.MafiaCommand.newBuilder()
                        .setCommand(command);
                if (!name.isEmpty()) b.setPlayerName(name);
                if (!role.isEmpty()) b.setRole(role);
                if (!action.isEmpty()) b.setAction(action);

                byte[] bytes = b.build().toByteArray();
                dataOut.writeInt(bytes.length);
                dataOut.write(bytes);
                dataOut.flush();
                log("→ [" + command + "] " + name + " " + role + " " + action);
            } else {
                String msg = command + "|" + name + "|" + role + "|" + action;
                textOut.println(msg);
                log("→ " + msg);
            }
        } catch (IOException ex) {
            log("ОШИБКА отправки: " + ex.getMessage());
        }
    }

    private void log(String msg) {
        javafx.application.Platform.runLater(() -> outputArea.appendText(msg + "\n"));
    }
}