package com.learnjava.skillswapapi.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Reports which commit is running, so the pipeline knows when a new version is live. */
@RestController
public class VersionController {

    private final String commit;

    public VersionController(@Value("${APP_COMMIT:unknown}") String commit) {
        this.commit = commit;
    }

    @GetMapping("/api/version")
    public Map<String, String> version() {
        return Map.of("commit", commit);
    }
}
