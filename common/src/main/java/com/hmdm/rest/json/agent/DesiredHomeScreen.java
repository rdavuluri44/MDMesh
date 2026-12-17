/*
 * Copyright (C) 2026 the MDMesh contributors. Licensed under the Apache License, Version 2.0.
 */
package com.hmdm.rest.json.agent;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;
import lombok.Setter;

/** The HomeScreen section of {@link DesiredConfig}: see proto/payloads/config-apply.schema.json. */
@Getter
@Setter
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class DesiredHomeScreen {
    private String layout;
    /** The Home layout: rows of package names, bottom row first. Null (not sent) = alphabetical from the top. */
    private java.util.List<java.util.List<String>> rows;
    /** Apps the one-page home doesn't show (still installed and usable), sorted. Null (not sent) = none. */
    private java.util.List<String> hiddenFromHome;
}
