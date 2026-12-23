package app.sentinel.application.event;

public record AppEvent(String type, String emailId, String message) {
    public static AppEvent of(String type, String message) {
        return new AppEvent(type, null, message);
    }

    public static AppEvent email(String type, String emailId, String message) {
        return new AppEvent(type, emailId, message);
    }
}
