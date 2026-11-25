package at.spengergasse.sj2526pos1javaseed.persistance.converters;

import at.spengergasse.sj2526pos1javaseed.domain.match.MatchType;

public class MatchTypeConverter {
    public Character convertToDatabaseColumn(MatchType match) {
        return switch (match) {
            case null -> null;
            case BlackList -> 'B';
            case WhiteList -> 'W';
        };
    }

    public MatchType convertToEntityAttribute(Character dbVal) {
        return switch (dbVal) {
            case null -> null;
            case 'B', 'b' -> MatchType.BlackList;
            case 'W', 'w' -> MatchType.WhiteList;
            default -> throw new IllegalArgumentException(String.format("invalid match type: %s", dbVal));
        };
    }
}
