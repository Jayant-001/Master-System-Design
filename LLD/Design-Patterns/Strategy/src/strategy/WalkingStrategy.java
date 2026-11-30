package strategy;

/**
 * <b>Concrete Strategy</b>: route on foot.
 * Adding a new mode (Bike, Transit) means adding a class like this one; Navigator is not touched.
 */
public class WalkingStrategy implements RouteStrategy {

    @Override
    public String buildRoute(String source, String destination) {
        // Real world: footpaths and shortcuts allowed, highways excluded.
        return "Route build by walking strategy";
    }
}
