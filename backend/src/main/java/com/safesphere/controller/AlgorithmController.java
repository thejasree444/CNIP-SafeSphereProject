package com.safesphere.controller;

import com.safesphere.dto.AlgorithmDtos.*;
import com.safesphere.service.ActivityService;
import com.safesphere.service.AlgorithmService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/algorithms")
public class AlgorithmController {

    private final AlgorithmService algorithmService;
    private final ActivityService activityService;

    public AlgorithmController(AlgorithmService algorithmService, ActivityService activityService) {
        this.algorithmService = algorithmService;
        this.activityService = activityService;
    }

    @PostMapping("/crc")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','OPERATOR')")
    public CrcResult runCrc(@Valid @RequestBody CrcRequest request, Authentication auth) {
        return algorithmService.runCrc(request, auth.getName());
    }

    @PostMapping("/go-back-n")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','OPERATOR')")
    public GoBackNResult runGoBackN(@Valid @RequestBody GoBackNRequest request, Authentication auth) {
        return algorithmService.runGoBackN(request, auth.getName());
    }

    @PostMapping("/leaky-bucket")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','OPERATOR')")
    public LeakyBucketResult runLeakyBucket(@Valid @RequestBody LeakyBucketRequest request, Authentication auth) {
        return algorithmService.runLeakyBucket(request, auth.getName());
    }

    @GetMapping("/latest")
    public LatestAlgorithmsResponse getLatest() {
        return new LatestAlgorithmsResponse(
                activityService.readLatestDetails("CRC", CrcResult.class),
                activityService.readLatestDetails("GO_BACK_N", GoBackNResult.class),
                activityService.readLatestDetails("LEAKY_BUCKET", LeakyBucketResult.class)
        );
    }
}
