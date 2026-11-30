package context;

import strategy.RouteStrategy;

/**
 * <b>Context</b>: owns the stable workflow and delegates only the varying step to a {@link RouteStrategy}.
 * <ul>
 *   <li>Depends on the interface only, never on a concrete strategy.</li>
 *   <li>No {@code if (mode == WALK)} here. A new mode is a new class (Open/Closed).</li>
 *   <li>Callers (map, share, ETA screens) call {@link #buildRoute} without knowing the mode.</li>
 * </ul>
 */
public class Navigator {

    private RouteStrategy strategy;

    /** Inject the initial strategy. Real world: null-check here, or use a default strategy. */
    public Navigator(RouteStrategy strategy) {
        this.strategy = strategy;
    }

    /**
     * Swap behavior at runtime, e.g. from the "Walk" button click handler.
     * Note: on a shared Navigator this changes the mode for every caller,
     * so prefer one Navigator per user or request.
     */
    public void setRouteStrategy(RouteStrategy strategy) {
        this.strategy = strategy;
    }

    /** Stable workflow. Only the route calculation step varies by strategy. */
    public String buildRoute(String source, String destination) {
        // validate(source, destination);                         // shared: same for every mode
        String route = strategy.buildRoute(source, destination);  // varies: delegated to strategy
        // history.add(route);                                    // shared
        // mapView.render(route);                                 // shared
        // etaService.update(route);                              // shared
        return route;
    }
}
