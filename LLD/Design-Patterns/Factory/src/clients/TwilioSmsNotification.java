package clients;

import model.Message;
import model.User;

public class TwilioSmsNotification implements NotificationClient {

    String cfg;

    public TwilioSmsNotification(String cfg) {
        this.cfg = cfg;
    }
    
    @Override 
    public void send(User user, Message message) {

        // same . send using sms client
    }
}
