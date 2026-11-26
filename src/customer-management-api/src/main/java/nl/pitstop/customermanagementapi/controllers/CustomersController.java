package nl.pitstop.customermanagementapi.controllers;

import java.net.URI;
import java.util.List;

import io.swagger.v3.oas.annotations.tags.Tag;
import nl.pitstop.customermanagementapi.commands.RegisterCustomer;
import nl.pitstop.customermanagementapi.dataaccess.CustomerRepository;
import nl.pitstop.customermanagementapi.events.CustomerRegistered;
import nl.pitstop.customermanagementapi.model.Customer;
import nl.pitstop.infrastructure.messaging.MessagePublisher;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * REST API for customers.
 *
 * <p>Spring matches routes case-sensitively, so the lowercase route the WebApp calls is mapped.
 * The {@code Location} header is lowercase too ({@code /api/customers/{id}}).
 */
@RestController
@RequestMapping("/api/customers")
// Groups the operations under "Customers" in the Swagger UI; springdoc would use "customers-controller".
@Tag(name = "Customers")
public class CustomersController {

    private final CustomerRepository customerRepository;
    private final MessagePublisher messagePublisher;

    public CustomersController(CustomerRepository customerRepository, MessagePublisher messagePublisher) {
        this.customerRepository = customerRepository;
        this.messagePublisher = messagePublisher;
    }

    @GetMapping
    public ResponseEntity<List<Customer>> getAll() {
        return ResponseEntity.ok(customerRepository.findAll());
    }

    @GetMapping("/{customerId}")
    public ResponseEntity<Customer> getByCustomerId(@PathVariable String customerId) {
        // See CustomerRepository.findByCustomerId for why this is not findById (it would echo the requested casing instead of the stored id).
        return customerRepository.findByCustomerId(customerId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<Customer> register(@RequestBody RegisterCustomer command) {
        // RegisterCustomer has no validation annotations: the only invalid input is a body that cannot be
        // read (missing, malformed JSON, wrong types), and that never reaches this method, see
        // handleUnreadableBody() below. That is why there is no @Valid / Bean Validation here.
        try {
            // insert customer
            Customer customer = Customer.createFrom(command);
            // saveAndFlush, so the INSERT (and a primary-key violation) happens here, inside the try;
            // see Customer.isNew() for why this always inserts.
            customerRepository.saveAndFlush(customer);

            // send event
            // Known issue (Q15): the event is published after the save without an outbox, so a failing
            // publish leaves a stored customer without an event and returns 500 (a dual write).
            CustomerRegistered event = CustomerRegistered.createFrom(command);
            messagePublisher.publishMessage(event.messageType(), event, "");

            // return result: 201 with the absolute URL of the new customer (as CreatedAtRoute does)
            URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                    .path("/{customerId}")
                    .buildAndExpand(customer.getCustomerId())
                    .toUri();
            return ResponseEntity.created(location).body(customer);
        } catch (DataAccessException ex) {
            // Any error while saving (e.g. a duplicate customer id).
            // It returns an empty 500. The database error itself is logged by Hibernate.
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * An unreadable body (missing, malformed JSON, a non-UUID {@code messageId}, ...) returns 400 with an
     * empty body, instead of Spring Boot's default JSON error body.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Void> handleUnreadableBody(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest().build();
    }
}
