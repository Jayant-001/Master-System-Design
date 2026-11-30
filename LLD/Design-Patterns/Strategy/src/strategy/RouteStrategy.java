package strategy;

/**
 * <b>Strategy</b>: the contract for the part that varies (how a route is calculated).
 * <p>
 * One method, so it is a functional interface and lambdas work too:
 * {@code navigator.setRouteStrategy((src, dst) -> "bike route");}
 * <p>
 * Real world: take a {@code RouteRequest} and return a {@code Route}
 * so the signature stays stable when new inputs are added.
 */
public interface RouteStrategy {

    String buildRoute(String source, String destination);
}
