package strategy;

/** Sliding Window Counter. Rules: README.md → "3. Sliding Window Counter". */
public class SlidingWindowCounter implements RateLimiter {

    @Override
    public boolean isAllowed(String clientId, long timestamp) {
        throw new UnsupportedOperationException("TODO");
    }
}
