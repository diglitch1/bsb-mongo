package at.spengergasse.sj2526pos1javaseed.persistance.converters;

import static org.assertj.core.api.Assertions.assertThat;

import at.spengergasse.sj2526pos1javaseed.domain.match.MatchType;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayNameGeneration;
import org.junit.jupiter.api.DisplayNameGenerator;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@DisplayNameGeneration(DisplayNameGenerator.ReplaceUnderscores.class)
public class MatchTypeConverterTest {
    private final MatchTypeConverter converter = new MatchTypeConverter();

    @ParameterizedTest
    @MethodSource("mappingData")
    void can_convert_to_db_value_and_back(MatchType match, Character dbVal) {
        var result = converter.convertToDatabaseColumn(match);
        assertThat(result).isEqualTo(dbVal);
        var result2 = converter.convertToEntityAttribute(result);
        assertThat(result2).isEqualTo(match);
    }

    private static Stream<Arguments> mappingData() {
        return Stream.of(Arguments.of(MatchType.BlackList, 'B', 'b'), Arguments.of(MatchType.WhiteList, 'W', 'w'));
    }

    void can_convert_null_values_safely() {
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
        assertThat(converter.convertToEntityAttribute(null)).isNull();
    }
}
