package nl.pitstop.invoiceservice.communicationchannels;

/** Sends an e-mail; an interface so the worker tests can mock it. */
public interface EmailCommunicator {

    void sendEmail(MailMessage message);
}
