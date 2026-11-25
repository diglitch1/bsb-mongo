package at.spengergasse.sj2526pos1javaseed.persistance.mongo;

/** Replaces table profile_matches. type is BlackList or WhiteList, pattern is the regex as text. */
public record MatchEmb(String type, String pattern) {}
