/*
 * Copyright (C) 2026 the MDMesh contributors. Licensed under the Apache License, Version 2.0.
 */
package com.hmdm.rest.json.agent;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;
import lombok.Setter;

/**
 * System updates section of {@link DesiredConfig}: how the device installs OS updates
 * ({@code DevicePolicyManager.setSystemUpdatePolicy}). {@code automatic}, {@code windowed} (between
 * {@code windowStart} and {@code windowEnd}, minutes after the device's local midnight; may cross midnight) or
 * {@code postpone} (up to 30 days).
 */
@Getter
@Setter
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class DesiredSystemUpdate {
    private String policy;
    private Integer windowStart;
    private Integer windowEnd;
}
