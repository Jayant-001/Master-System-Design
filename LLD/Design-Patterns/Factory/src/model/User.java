package model;

public class User {
    private String device;
    private String notificationType;

    public User(String device, String notificationtype) {
        this.device = device;
        this.notificationType = notificationtype;
    }

    public String getDevice() {
        return this.device;
    }

    public String getNotificationType() {
        return this.notificationType;
    }
}
