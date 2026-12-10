package com.safesphere.dto;

import jakarta.validation.constraints.*;
import java.util.List;

public class AlgorithmDtos {

    public record CrcRequest(
            @NotBlank @Pattern(regexp = "[01]{2,64}", message = "Data bits must contain only 0 and 1 (2-64 bits)") String dataBits,
            @NotBlank @Pattern(regexp = "1[01]{1,16}", message = "Generator must start with 1 and contain only 0 and 1") String generatorBits,
            String receivedBits
    ) {}

    public record CrcResult(
            String dataBits,
            String generatorBits,
            String remainder,
            String transmittedFrame,
            String checkedFrame,
            String checkRemainder,
            boolean corrupted,
            List<String> steps
    ) {}

    public record GoBackNRequest(
            @Min(1) @Max(30) int totalFrames,
            @Min(1) @Max(10) int windowSize,
            @Min(0) @Max(30) int lostFrame
    ) {}

    public record GoBackNResult(
            int totalFrames,
            int windowSize,
            int lostFrame,
            int totalTransmissions,
            int retransmissions,
            int acknowledgements,
            double efficiencyPercent,
            List<String> events
    ) {}

    public record LeakyBucketRequest(
            @Min(1) @Max(500) int bucketCapacity,
            @Min(1) @Max(200) int outgoingRate,
            @NotEmpty List<@Min(0) @Max(1000) Integer> incomingPackets
    ) {}

    public record LeakyBucketStep(
            int timeSlot,
            int incoming,
            int bucketBeforeLeak,
            int dropped,
            int transmitted,
            int remaining
    ) {}

    public record LeakyBucketResult(
            int bucketCapacity,
            int outgoingRate,
            int totalIncoming,
            int totalTransmitted,
            int totalDropped,
            int finalBucketLevel,
            List<LeakyBucketStep> steps
    ) {}

    public record LatestAlgorithmsResponse(
            CrcResult crc,
            GoBackNResult goBackN,
            LeakyBucketResult leakyBucket
    ) {}
}
