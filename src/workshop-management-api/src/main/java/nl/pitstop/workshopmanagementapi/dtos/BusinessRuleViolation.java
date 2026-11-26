package nl.pitstop.workshopmanagementapi.dtos;

/**
 * The body of a 409 response when planning a job violates a business rule: {@code {"errorMessage": "..."}}.
 *
 * @param errorMessage the message of the {@code BusinessRuleViolationException}
 */
public record BusinessRuleViolation(String errorMessage) {
}
