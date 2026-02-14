package com.example;

import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

public class AdbManager {

    public static List<String> listDevices(String adbPath) {
        return new ArrayList<>(listDevicesWithStatus(adbPath).keySet());
    }

    public static Map<String, String> listDevicesWithStatus(String adbPath) {
        Map<String, String> devices = new HashMap<>();
        try {
            ProcessBuilder pb = new ProcessBuilder(adbPath, "devices");
            pb.redirectErrorStream(true);
            Process p = pb.start();
            BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line;
            reader.readLine();
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                String[] parts = line.split("\\s+");
                if (parts.length >= 2) {
                    devices.put(parts[0], parts[1]);
                }
            }
            p.waitFor(5, TimeUnit.SECONDS);
        } catch (IOException | InterruptedException e) {
            System.err.println("ADB list devices error: " + e.getMessage());
        }
        return devices;
    }

    /**
     * Android 11+ wireless debugging: pair.
     *
     * Алгоритм:
     * 1. На телефоне: Настройки → Для разработчиков → Отладка по WiFi → включить
     * 2. Нажать «Сопряжение устройства с помощью кода»
     * 3. Телефон покажет: IP:PORT и 6-значный код
     * 4. В приложении: ввести IP:PORT в первое поле, код во второе, нажать Pair
     * 5. После успешного pair: взять основной IP:PORT с экрана «Отладка по WiFi» (другой порт!)
     * 6. Ввести в поле Connect, нажать Connect
     *
     * adb pair ожидает код через stdin (интерактивно).
     */
    public static String pairDevice(String adbPath, String addr, String code) {
        try {
            System.out.println("[ADB] pair " + addr + " with code " + code);
            ProcessBuilder pb = new ProcessBuilder(adbPath, "pair", addr);
            pb.redirectErrorStream(true);
            Process p = pb.start();
            StringBuilder output = new StringBuilder();
            Thread reader = new Thread(() -> {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        output.append(line).append("\n");
                        System.out.println("[ADB pair] " + line);
                    }
                } catch (IOException ignored) { }
            });
            reader.start();
            Thread.sleep(500);
            OutputStream stdin = p.getOutputStream();
            stdin.write((code + "\n").getBytes());
            stdin.flush();
            stdin.close();
            System.out.println("[ADB] Sent pair code via stdin");

            boolean finished = p.waitFor(20, TimeUnit.SECONDS);
            reader.join(2000);

            if (!finished) {
                p.destroyForcibly();
                return "Pair timeout (20s). Проверьте: телефон и ПК в одной WiFi-сети? Код и адрес верные?";
            }

            String result = output.toString().trim();
            if (result.isEmpty()) {
                return "Pair: пустой ответ (exit code " + p.exitValue() + "). Попробуйте снова.";
            }
            return result;
        } catch (IOException | InterruptedException e) {
            return "Pair error: " + e.getMessage();
        }
    }

    /**
     * Подключение к устройству после pair.
     * Адрес берётся с экрана «Отладка по WiFi» (НЕ из окна сопряжения — порт другой!).
     */
    public static String connectDevice(String adbPath, String addr) {
        try {
            System.out.println("[ADB] connect " + addr);
            ProcessBuilder pb = new ProcessBuilder(adbPath, "connect", addr);
            pb.redirectErrorStream(true);
            Process p = pb.start();
            BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream()));
            StringBuilder output = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                output.append(line).append("\n");
                System.out.println("[ADB connect] " + line);
            }
            boolean finished = p.waitFor(10, TimeUnit.SECONDS);
            if (!finished) {
                p.destroyForcibly();
                return "Connect timeout. Убедитесь что телефон и ПК в одной сети.";
            }
            String result = output.toString().trim();
            if (result.isEmpty()) {
                return "Connect: пустой ответ (exit code " + p.exitValue() + ")";
            }
            return result;
        } catch (IOException | InterruptedException e) {
            return "Connect error: " + e.getMessage();
        }
    }

    public static String executeAdb(String adbPath, String device, String... args) {
        List<String> cmd = new ArrayList<>();
        cmd.add(adbPath);
        if (device != null && !device.isBlank()) {
            cmd.add("-s");
            cmd.add(device);
        }
        Collections.addAll(cmd, args);
        try {
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);
            Process p = pb.start();
            BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream()));
            StringBuilder output = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                output.append(line).append("\n");
            }
            p.waitFor(10, TimeUnit.SECONDS);
            return output.toString().trim();
        } catch (IOException | InterruptedException e) {
            System.err.println("ADB execute error: " + e.getMessage());
            return "";
        }
    }
}
