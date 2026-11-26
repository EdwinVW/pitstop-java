package nl.pitstop.workshopmanagementapi.domain.core;

/**
 * An entity in the domain (DDD): an object with an identity.
 *
 * <p>Equality is reference equality ({@code equals} is not overridden).
 * In a real-world project, this class would be shared over domains in a library.
 *
 * @param <I> the type of the id of the entity
 */
public abstract class Entity<I> {

    private final I id;

    protected Entity(I id) {
        this.id = id;
    }

    public I getId() {
        return id;
    }
}
