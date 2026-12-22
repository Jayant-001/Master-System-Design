package strategy;

public interface RateLimiter {
    
    boolean isAllowed(String clientId, long timestamp);
}
 