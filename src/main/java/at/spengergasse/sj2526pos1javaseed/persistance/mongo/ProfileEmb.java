package at.spengergasse.sj2526pos1javaseed.persistance.mongo;

import java.util.List;

/** Replaces table profile. Lives inside {@link UserDocument}, so no user_id FK needed. */
public record ProfileEmb(
        Long profileId, String redirect, UserRef freezer, List<MatchEmb> matches, List<RequestEmb> requests) {}
