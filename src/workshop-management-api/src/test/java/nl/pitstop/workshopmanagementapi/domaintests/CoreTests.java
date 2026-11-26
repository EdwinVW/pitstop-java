package nl.pitstop.workshopmanagementapi.domaintests;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Objects;

import nl.pitstop.workshopmanagementapi.domain.core.ValueObject;
import org.junit.jupiter.api.Test;

class CoreTests {

    /** A value object is a record (see {@link ValueObject}). */
    private record TestValue(String value) implements ValueObject {
    }

    @Test
    void valueObject_Equality_Should_Detect_Equal_Values() {
        // arrange
        TestValue value1 = new TestValue("TestValue");
        TestValue value2 = new TestValue("TestValue");

        // act
        // Objects.equals is the null-safe equality check (== would compare references).
        boolean implicitEqual = Objects.equals(value1, value2);
        boolean explicitEqual = value1.equals(value2);

        // assert
        assertThat(implicitEqual).isTrue();
        assertThat(explicitEqual).isTrue();
    }

    @Test
    void valueObject_Equality_Should_Detect_NotEqual_Values() {
        // arrange
        TestValue value1 = new TestValue("TestValue 1");
        TestValue value2 = new TestValue("TestValue 2");

        // act
        boolean implicitEqual = !Objects.equals(value1, value2);
        boolean explicitEqual = !value1.equals(value2);

        // assert
        assertThat(implicitEqual).isTrue();
        assertThat(explicitEqual).isTrue();
    }
}
