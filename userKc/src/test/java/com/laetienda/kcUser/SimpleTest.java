package com.laetienda.kcUser;

import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
public class SimpleTest {
    private static final Logger log = LoggerFactory.getLogger(SimpleTest.class);

    @Value("${webapp.test.cipher}")
    private String cypherTest;

    @Test
    void helloWorld(){
        assertTrue(true);
    }

    @Test
    void value() throws Exception{
        assertEquals("\"uHPihSFWNl1tgNCnNm3RMI>\\\"", cypherTest);
        log.debug(cypherTest);
    }
}
