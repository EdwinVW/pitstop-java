package nl.pitstop.infrastructure.messaging.testmessages;

/** The customer data nested in a message ({@code customerInfo} on the wire). */
public record CustomerInfo(String id, String name, String telephoneNumber) {
}
