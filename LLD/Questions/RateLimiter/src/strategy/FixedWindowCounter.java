package strategy;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

public class FixedWindowCounter implements RateLimiter{
    // client is allowed 3 requests per minute
    private static final int MAX_LIMIT = 3;
    private final Map<String, Integer> clientWindow;

    public FixedWindowCounter() {
        this.clientWindow = new ConcurrentHashMap<>();
    }

    @Override
    public boolean isAllowed(String clientId, long timestamp) {
    
        // timestamp = epoch timestamp
        long window = timestamp / 60;
        String key = String.format("%s:%d", clientId, window);

        AtomicBoolean allowed = new AtomicBoolean(false);

        clientWindow.compute(key, (k, count) -> {

            if(count == null) {
                allowed.set(true);
                return 1;
            }
            if(count < MAX_LIMIT) {
                allowed.set(true);
                return count + 1;
            }

            return count;
        });

        return allowed.get();
    }

    private void clearOldRequests() {
        // this method will run on a schedule to delete old requests from 'clientwindow'
    }
}
