package com.canteen.auth;

import com.canteen.common.HashUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class HashUtilTest {

    @Test
    void sha256IsDeterministicAndFixedLength() {
        String h1 = HashUtil.sha256Hex("123456");
        String h2 = HashUtil.sha256Hex("123456");
        String h3 = HashUtil.sha256Hex("654321");

        assertEquals(64, h1.length());
        assertEquals(h1, h2);
        assertNotEquals(h1, h3);
    }
}
