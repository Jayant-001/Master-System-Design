import context.Navigator;
import strategy.RoadStrategy;
import strategy.WalkingStrategy;

/**
 * <b>Client</b>: <i>chooses</i> the strategy and talks only to the Context.
 * Choosing (client/factory) and using (Context) stay separate.
 */
public class App {
    public static void main(String[] args) throws Exception {

        Navigator navigator = new Navigator(new RoadStrategy());

        String roadRoute = navigator.buildRoute("Delhi", "Mumbai");
        System.out.println(roadRoute);

        // Runtime swap, e.g. "Walk" button clicked:
        //   onWalkClicked() -> navigator.setRouteStrategy(new WalkingStrategy());
        // Real world: choose through a registry/factory instead of `new`:
        //   navigator.setRouteStrategy(registry.get(Mode.WALK));
        navigator.setRouteStrategy(new WalkingStrategy());

        String walkingRoute = navigator.buildRoute("Delhi", "Mumbai");
        System.out.println(walkingRoute);
    }
}
