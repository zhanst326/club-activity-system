package com.campus.club.diagnostic;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.Rollback;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Requires local MySQL, initialized schema, and DB_PASSWORD. */
@SpringBootTest
@Transactional
@Rollback
class DatabaseSmokeTest {

    @Autowired
    private VenueSmokeMapper mapper;

    @Test
    void shouldInsertSelectUpdateAndDeleteVenue() {
        String name = "S1_SMOKE_" + UUID.randomUUID();

        assertNull(mapper.findCapacity(name));
        assertEquals(1, mapper.insertVenue(name, 10));
        assertEquals(Integer.valueOf(10), mapper.findCapacity(name));

        assertEquals(1, mapper.updateCapacity(name, 20));
        assertEquals(Integer.valueOf(20), mapper.findCapacity(name));

        assertEquals(1, mapper.deleteVenue(name));
        assertNull(mapper.findCapacity(name));
    }
}
