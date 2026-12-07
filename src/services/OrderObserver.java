package services;

import java.util.List;

public interface OrderObserver {
    void update(String orderId, String status, List<String> logs);

    class EmailNotifier implements OrderObserver {
        public void update(String orderId, String status, List<String> logs) {
            logs.add("[Observer -> Email] Order #" + orderId + " moved to " + status);
        }
    }
}

