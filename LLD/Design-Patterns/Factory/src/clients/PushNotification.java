package clients;

import model.Message;
import model.User;

public class PushNotification implements NotificationClient {
   
    String cfg;

    public PushNotification(String cfg) {
        this.cfg = cfg;
    }

    @Override 
    public void send(User user, Message message) {

        // same . send using pushNotification client
    }
}
