package service;

import java.util.ArrayList;
import java.util.List;

import clients.NotificationClient;
import model.Message;
import model.User;

/**
 * Unit test for {@link OrderService} with no network: both the factory and the client are fakes.
 * Plain Java with a main method because lib/ has no JUnit.
 */
public class OrderServiceTest {

    /** Fake client: records what would have been sent instead of calling a vendor. */
    static class FakeNotificationClient implements NotificationClient {
        final List<User> users = new ArrayList<>();
        final List<Message> messages = new ArrayList<>();

        @Override
        public void send(User user, Message message) {
            users.add(user);
            messages.add(message);
        }
    }

    public static void main(String[] args) {
        FakeNotificationClient fakeClient = new FakeNotificationClient();
        List<User> factoryCalls = new ArrayList<>();

        // Fake factory as a lambda: records who it was asked about and always returns the fake client.
        OrderService orderService = new OrderService(user -> {
            factoryCalls.add(user);
            return fakeClient;
        });

        User user = new User("ios", "sms");
        orderService.onOrderPlaced(user, "ORD-42");

        check(factoryCalls.size() == 1 && factoryCalls.get(0) == user, "factory asked to route the ordering user");
        check(fakeClient.messages.size() == 1, "exactly one notification sent");
        check(fakeClient.users.get(0) == user, "notification sent to the ordering user");
        check(fakeClient.messages.get(0).getTitle().equals("Order placed"), "order-placed title");
        check(fakeClient.messages.get(0).getContent().contains("ORD-42"), "content has the order id");

        System.out.println("OrderServiceTest: all checks passed");
    }

    private static void check(boolean condition, String what) {
        if (!condition) throw new AssertionError("FAILED: " + what);
    }
}
