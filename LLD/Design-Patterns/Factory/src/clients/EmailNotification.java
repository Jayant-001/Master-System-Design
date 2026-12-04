package clients;

import model.Message;
import model.User;

public class EmailNotification implements NotificationClient {
    
    // TODO: Build SmtpEmailClient instance from cfg

    String cfg;

    public EmailNotification(String cfg) {
        this.cfg = cfg;
    }

    @Override 
    public void send(User user, Message message) {

        // send notification using smtp client
        // smtpClient.send(cfg.host, cfg.smtpPort, cfg.smtpUser, cfg.smtpPass)
            // .send(user.email, subject, html)

    }
}
