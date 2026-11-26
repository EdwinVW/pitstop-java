package nl.pitstop.notificationservice.notificationchannels;

/** Sends a notification by e-mail; an interface so the worker tests can mock it. */
public interface EmailNotifier {

    void sendEmail(String to, String from, String subject, String body);
}
