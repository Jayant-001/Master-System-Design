package strategy;

/** Token Bucket. Rules: README.md → "4. Token Bucket". */
public class TokenBucket implements RateLimiter {

    @Override
    public boolean isAllowed(String clientId, long timestamp) {
        throw new UnsupportedOperationException("TODO");
    }
}
