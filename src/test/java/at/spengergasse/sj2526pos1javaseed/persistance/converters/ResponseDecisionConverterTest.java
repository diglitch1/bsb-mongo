package at.spengergasse.sj2526pos1javaseed.persistance.converters;

import static org.assertj.core.api.Assertions.assertThat;

import at.spengergasse.sj2526pos1javaseed.domain.response.ResponseDecision;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayNameGeneration;
import org.junit.jupiter.api.DisplayNameGenerator;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@DisplayNameGeneration(DisplayNameGenerator.ReplaceUnderscores.class)
public class ResponseDecisionConverterTest {
    private final ResponseDecisionConverter converter = new ResponseDecisionConverter();

    @ParameterizedTest
    @MethodSource("mappingData")
    void can_convert_to_db_value_and_back(ResponseDecision decision, Character dbVal) {
        var result = converter.convertToDatabaseColumn(decision);
        assertThat(result).isEqualTo(dbVal);
        var result2 = converter.convertToEntityAttribute(result);
        assertThat(result2).isEqualTo(decision);
    }

    private static Stream<Arguments> mappingData() {
        return Stream.of(Arguments.of(ResponseDecision.Deny, 'D'), Arguments.of(ResponseDecision.Accept, 'A'));
    }

    void can_convert_null_values_safely() {
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
        assertThat(converter.convertToEntityAttribute(null)).isNull();
    }
}
