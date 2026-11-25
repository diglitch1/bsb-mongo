package at.spengergasse.sj2526pos1javaseed.persistance.converters;

import at.spengergasse.sj2526pos1javaseed.domain.response.ResponseDecision;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class ResponseDecisionConverter implements AttributeConverter<ResponseDecision, Character> {
    public Character convertToDatabaseColumn(ResponseDecision decision) {
        return switch (decision) {
            case null -> null;
            case Deny -> 'D';
            case Accept -> 'A';
        };
    }

    public ResponseDecision convertToEntityAttribute(Character dbVal) {
        return switch (dbVal) {
            case null -> null;
            case 'D', 'd' -> ResponseDecision.Deny;
            case 'A', 'a' -> ResponseDecision.Accept;
            default -> throw new IllegalArgumentException("Unknown character value: " + dbVal);
        };
    }
}
