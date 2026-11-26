package nl.pitstop.webapp.models;

/** The body of a 409 from the WorkshopManagementAPI: {@code {"errorMessage": "..."}}. */
public record BusinessRuleViolation(String errorMessage) {
}
