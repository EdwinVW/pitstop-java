package nl.pitstop.workshopmanagementapi.dtos;

import nl.pitstop.workshopmanagementapi.domain.entities.Customer;

/** The customer of a maintenance job in the API responses. */
public record CustomerDto(String customerId, String name, String telephoneNumber) {

    /** Maps a customer of the domain onto the DTO. */
    public static CustomerDto createFrom(Customer source) {
        return new CustomerDto(source.getId(), source.getName(), source.getTelephoneNumber());
    }
}
