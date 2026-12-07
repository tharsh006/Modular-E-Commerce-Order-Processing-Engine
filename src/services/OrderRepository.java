package services;

import models.Order;
import models.Product;
import models.User;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public class OrderRepository {
    private static final Path DB_PATH = Paths.get("data", "orders.csv");

    public static void saveAll(Collection<Order> orders) {
        try {
            Files.createDirectories(DB_PATH.getParent());
            List<String> lines = new ArrayList<>();
            for (Order o : orders) {
                String itemsSummary = o.getItems().stream()
                        .map(Product::getDescription)
                        .reduce((a, b) -> a + " | " + b)
                        .orElse("");
                lines.add(String.join(",",
                        o.getOrderId(),
                        o.getUser().getName().replace(",", " "),
                        String.format("%.2f", o.calculateTotal()),
                        o.getStatus(),
                        itemsSummary.replace(",", ";")
                ));
            }
            Files.write(DB_PATH, lines);
        } catch (IOException e) {
            System.err.println("Failed to persist orders: " + e.getMessage());
        }
    }

    public static List<Map<String, String>> loadHistory() {
        List<Map<String, String>> list = new ArrayList<>();
        if (!Files.exists(DB_PATH)) return list;
        try {
            for (String line : Files.readAllLines(DB_PATH)) {
                String[] parts = line.split(",", 5);
                if (parts.length == 5) {
                    Map<String, String> row = new LinkedHashMap<>();
                    row.put("order_id", parts[0]);
                    row.put("customer", parts[1]);
                    row.put("total", parts[2]);
                    row.put("status", parts[3]);
                    row.put("items", parts[4]);
                    list.add(row);
                }
            }
        } catch (IOException e) {
            System.err.println("Failed to load order history: " + e.getMessage());
        }
        return list;
    }
}
