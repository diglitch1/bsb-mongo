package at.spengergasse.sj2526pos1javaseed.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

public class UsernameTest {
    Username username;

    @Test
    void valid_usernames_should_be_accepted() {
        new Username("divi-67");
        new Username("test_56-cb");
        new Username("abc_bcd");
    }

    @Test
    void null_username_should_throw_exception() {
        assertThrows(NullPointerException.class, () -> new Username(null));
    }

    @Test
    void invalid_usernames_should_throw_exception() {
        assertInvalidUsername("");
        assertInvalidUsername("@divi");
        assertInvalidUsername("big.ben");
        assertInvalidUsername("zz&hh");
        assertInvalidUsername("_cd45ab");
        assertInvalidUsername("abc_");
        assertInvalidUsername("67no");
    }

    void assertInvalidUsername(String username) {
        assertThrows(IllegalArgumentException.class, () -> new Username(username));
    }

    @Test
    void username_should_be_case_insensitive() {
        var username1 = new Username("test123");
        var username2 = new Username("Test123");

        assertEquals(username1, username2);
    }

    @Test
    void username_too_short_or_long_should_throw_exception() {
        assertInvalidUsername("dg");
        assertInvalidUsername("G7X9L2QP4MZ1HT8RC5VD0LUBNA8967");
    }
}
