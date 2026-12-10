package com.safesphere.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.safesphere.dto.AlgorithmDtos.CrcRequest;
import com.safesphere.dto.AlgorithmDtos.GoBackNRequest;
import com.safesphere.dto.AlgorithmDtos.LeakyBucketRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlgorithmServiceTest {

    private AlgorithmService service;

    @BeforeEach
    void setUp() {
        service = new AlgorithmService(new NoOpActivityService());
    }

    @Test
    void crcCreatesValidCodewordAndDetectsChangedFrame() {
        var valid = service.runCrc(new CrcRequest("1101011011", "10011", null), "tester");
        var corrupted = service.runCrc(
                new CrcRequest("1101011011", "10011", "11010111111110"), "tester");

        assertEquals("1110", valid.remainder());
        assertEquals("11010110111110", valid.transmittedFrame());
        assertFalse(valid.corrupted());
        assertTrue(corrupted.corrupted());
        assertEquals("1100", corrupted.checkRemainder());
    }

    @Test
    void goBackNRetransmitsFromLostFrameWithoutInventingEmptyRange() {
        var result = service.runGoBackN(new GoBackNRequest(8, 4, 4), "tester");

        assertEquals(9, result.totalTransmissions());
        assertEquals(1, result.retransmissions());
        assertTrue(result.events().stream().anyMatch(e -> e.contains("TIMEOUT waiting for ACK 4")));
        assertFalse(result.events().stream().anyMatch(e -> e.contains("5..4")));
    }

    @Test
    void leakyBucketAccountsForTransmittedDroppedAndRemainingPackets() {
        var result = service.runLeakyBucket(
                new LeakyBucketRequest(10, 4, List.of(5, 9, 7, 3, 12, 2)), "tester");

        assertEquals(38, result.totalIncoming());
        assertEquals(24, result.totalTransmitted());
        assertEquals(10, result.totalDropped());
        assertEquals(4, result.finalBucketLevel());
    }

    private static class NoOpActivityService extends ActivityService {
        NoOpActivityService() {
            super(null, null, new ObjectMapper());
        }

        @Override
        public void logActivity(String category, String actorEmail, String message) {
            // Persistence is outside the scope of these algorithm unit tests.
        }

        @Override
        public void saveSimulation(String type, String actorEmail, String inputSummary,
                                   String resultSummary, Object detailsObj) {
            // Persistence is outside the scope of these algorithm unit tests.
        }
    }
}
