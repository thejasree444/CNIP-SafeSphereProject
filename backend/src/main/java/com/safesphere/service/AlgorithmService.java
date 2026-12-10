package com.safesphere.service;

import com.safesphere.dto.AlgorithmDtos.*;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class AlgorithmService {

    private final ActivityService activityService;

    public AlgorithmService(ActivityService activityService) {
        this.activityService = activityService;
    }

    public CrcResult runCrc(CrcRequest req, String actorEmail) {
        String data = req.dataBits().trim();
        String generator = req.generatorBits().trim();
        int r = generator.length() - 1;

        List<String> steps = new ArrayList<>();
        String paddedData = data + "0".repeat(r);
        steps.add("Input Data: " + data + " | Generator: " + generator + " (degree r=" + r + ")");
        steps.add("Appended " + r + " zero bits -> " + paddedData);

        String remainder = mod2Divide(paddedData, generator, steps, "Sender Division");
        String transmittedFrame = data + remainder;
        steps.add("Calculated CRC Remainder: " + remainder);
        steps.add("Transmitted Codeword: " + transmittedFrame);

        String frameToCheck = (req.receivedBits() != null && !req.receivedBits().isBlank())
                ? req.receivedBits().trim()
                : transmittedFrame;

        if (!frameToCheck.matches("[01]+") || frameToCheck.length() < generator.length()) {
            throw new IllegalArgumentException("Received frame must be binary and at least as long as generator.");
        }

        steps.add("Verifying Received Frame: " + frameToCheck);
        String checkRemainder = mod2Divide(frameToCheck, generator, steps, "Receiver Check");
        boolean corrupted = !checkRemainder.equals("0".repeat(r));
        steps.add(corrupted
                ? "RESULT: Non-zero remainder (" + checkRemainder + ") -> CORRUPTED DATA DETECTED!"
                : "RESULT: Zero remainder (" + checkRemainder + ") -> NO ERROR DETECTED.");

        CrcResult result = new CrcResult(
                data, generator, remainder, transmittedFrame, frameToCheck, checkRemainder, corrupted, steps
        );

        activityService.saveSimulation(
                "CRC",
                actorEmail,
                "Data=" + data + ", Gen=" + generator,
                "Remainder=" + remainder + ", Status=" + (corrupted ? "CORRUPTED" : "VALID"),
                result
        );
        activityService.logActivity("ALGORITHM", actorEmail,
                "Executed CRC check (" + (corrupted ? "Corruption detected" : "Frame valid") + ").");

        return result;
    }

    private String mod2Divide(String dividend, String divisor, List<String> steps, String label) {
        int pick = divisor.length();
        char[] current = dividend.toCharArray();
        int n = current.length;
        int limit = n - pick + 1;

        for (int i = 0; i < limit; i++) {
            if (current[i] == '1') {
                for (int j = 0; j < pick; j++) {
                    current[i + j] = (current[i + j] == divisor.charAt(j)) ? '0' : '1';
                }
                steps.add(String.format("[%s step %d] XOR at bit %d -> %s", label, i + 1, i, new String(current)));
            }
        }
        return new String(current, n - (pick - 1), pick - 1);
    }

    public GoBackNResult runGoBackN(GoBackNRequest req, String actorEmail) {
        int totalFrames = req.totalFrames();
        int windowSize = req.windowSize();
        int lostFrame = req.lostFrame();

        if (lostFrame > totalFrames) {
            throw new IllegalArgumentException("Lost frame number cannot exceed total frames (" + totalFrames + ").");
        }

        List<String> events = new ArrayList<>();
        int base = 1;
        int totalTransmissions = 0;
        int retransmissions = 0;
        int acks = 0;
        boolean lossTriggered = false;

        events.add("Starting Go-Back-N ARQ: totalFrames=" + totalFrames + ", windowSize=" + windowSize +
                (lostFrame > 0 ? ", simulatedLostFrame=" + lostFrame : ", no frame loss"));

        while (base <= totalFrames) {
            int windowEnd = Math.min(totalFrames, base + windowSize - 1);
            events.add("--- Sending Window [" + base + " .. " + windowEnd + "] ---");

            boolean windowHadLoss = false;
            int lostAt = -1;

            for (int f = base; f <= windowEnd; f++) {
                totalTransmissions++;
                if (lostFrame > 0 && f == lostFrame && !lossTriggered) {
                    events.add("TX Frame " + f + " -> [LOST IN CHANNEL]");
                    lossTriggered = true;
                    windowHadLoss = true;
                    lostAt = f;
                } else {
                    events.add("TX Frame " + f + " -> Delivered");
                }
            }

            if (windowHadLoss) {
                for (int f = base; f < lostAt; f++) {
                    acks++;
                    events.add("RX ACK " + f + " (Cumulative)");
                }
                String timeoutMessage = "TIMEOUT waiting for ACK " + lostAt + "!";
                if (lostAt < windowEnd) {
                    timeoutMessage += " Discarding out-of-order frames "
                            + (lostAt + 1) + ".." + windowEnd + ".";
                }
                events.add(timeoutMessage);
                int resendCount = windowEnd - lostAt + 1;
                retransmissions += resendCount;
                events.add("Go-Back-N sliding window resets base to Frame " + lostAt + " (will retransmit " + resendCount + " frame(s)).");
                base = lostAt;
            } else {
                for (int f = base; f <= windowEnd; f++) {
                    acks++;
                    events.add("RX ACK " + f);
                }
                base = windowEnd + 1;
            }
        }

        double efficiency = totalTransmissions == 0 ? 0.0 : (totalFrames * 100.0) / totalTransmissions;
        efficiency = Math.round(efficiency * 100.0) / 100.0;

        GoBackNResult result = new GoBackNResult(
                totalFrames, windowSize, lostFrame, totalTransmissions, retransmissions, acks, efficiency, events
        );

        activityService.saveSimulation(
                "GO_BACK_N",
                actorEmail,
                "Frames=" + totalFrames + ", N=" + windowSize + ", Lost=" + lostFrame,
                "TotalTX=" + totalTransmissions + ", Retransmissions=" + retransmissions + ", Eff=" + efficiency + "%",
                result
        );
        activityService.logActivity("ALGORITHM", actorEmail,
                "Simulated Go-Back-N ARQ (" + totalFrames + " frames, N=" + windowSize + ", retransmissions=" + retransmissions + ").");

        return result;
    }

    public LeakyBucketResult runLeakyBucket(LeakyBucketRequest req, String actorEmail) {
        int capacity = req.bucketCapacity();
        int outRate = req.outgoingRate();
        List<Integer> incomingList = req.incomingPackets();

        int currentLevel = 0;
        int totalIncoming = 0;
        int totalTransmitted = 0;
        int totalDropped = 0;
        List<LeakyBucketStep> steps = new ArrayList<>();

        for (int i = 0; i < incomingList.size(); i++) {
            int incoming = incomingList.get(i);
            totalIncoming += incoming;

            int beforeLeak = currentLevel + incoming;
            int dropped = 0;
            if (beforeLeak > capacity) {
                dropped = beforeLeak - capacity;
                currentLevel = capacity;
            } else {
                currentLevel = beforeLeak;
            }

            int transmitted = Math.min(currentLevel, outRate);
            currentLevel -= transmitted;

            totalDropped += dropped;
            totalTransmitted += transmitted;

            steps.add(new LeakyBucketStep(
                    i + 1,
                    incoming,
                    beforeLeak,
                    dropped,
                    transmitted,
                    currentLevel
            ));
        }

        LeakyBucketResult result = new LeakyBucketResult(
                capacity, outRate, totalIncoming, totalTransmitted, totalDropped, currentLevel, steps
        );

        activityService.saveSimulation(
                "LEAKY_BUCKET",
                actorEmail,
                "Cap=" + capacity + ", OutRate=" + outRate + ", Ticks=" + incomingList.size(),
                "Transmitted=" + totalTransmitted + ", Dropped=" + totalDropped + ", Remaining=" + currentLevel,
                result
        );
        activityService.logActivity("ALGORITHM", actorEmail,
                "Executed Leaky Bucket simulation (Transmitted: " + totalTransmitted + ", Dropped: " + totalDropped + ").");

        return result;
    }
}
