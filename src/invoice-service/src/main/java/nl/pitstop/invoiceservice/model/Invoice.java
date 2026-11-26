package nl.pitstop.invoiceservice.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * An invoice for all finished, not yet invoiced jobs of one customer: a record that the worker creates once
 * all values are known.
 *
 * @param invoiceId     {@code yyyyMMddhhmmss-<first 4 characters of the customer id>} (known issue Q7)
 * @param invoiceDate   the invoice date at midnight
 * @param amount        the total in euros, 2 decimals (stored in a {@code decimal(5,2)} column, known issue Q26)
 * @param specification one line per job, each line ending with the platform line separator
 * @param jobIds        the ids of the invoiced jobs, separated by {@code |}
 */
public record Invoice(String invoiceId, LocalDateTime invoiceDate, String customerId, BigDecimal amount,
        String specification, String jobIds) {
}
