package strategy;

/**
 * <b>Concrete Strategy</b>: route by road.
 * Stateless, so one instance can be shared (registry, enum, Spring singleton).
 */
public class RoadStrategy implements RouteStrategy {

    @Override
    public String buildRoute(String source, String destination) {
        // Real world: graph search on the road network, e.g. Dijkstra or A* weighted by traffic.
        return "Route build by road strategy";
    }
}
