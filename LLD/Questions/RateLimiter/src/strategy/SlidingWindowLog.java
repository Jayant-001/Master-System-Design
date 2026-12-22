package strategy;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

public class SlidingWindowLog implements RateLimiter {

    private static final int MAX_LIMIT = 3;
    private static final long LIMIT_WINDOW = 60_000;
    private final Map<String, List<Long>> clientRequests;

    public SlidingWindowLog() {
        clientRequests = new ConcurrentHashMap<>();
    }

    @Override
    public boolean isAllowed(String clientId, long timestamp) {

        long windowStart = timestamp - LIMIT_WINDOW;
        AtomicBoolean allowed = new AtomicBoolean(false);

        clientRequests.compute(clientId, (key, value) -> {

            List<Long> temp = new ArrayList<>();

            if(value != null) {
                for(Long v : value) {
                    if(v >= windowStart && v <= timestamp) temp.add(v);
                }
            }

            if(temp.size() < MAX_LIMIT) {
                temp.add(timestamp);
                allowed.set(true);
            }

            return temp;
        });

        return allowed.get();
    }
}
