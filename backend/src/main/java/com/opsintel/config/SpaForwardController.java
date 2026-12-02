package com.opsintel.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Serves the React UI at "/". JS/CSS under /assets/** are served as static files.
 * Do not catch-all here — that would break hashed asset URLs.
 */
@Controller
public class SpaForwardController {

    @GetMapping("/")
    public String index() {
        return "forward:/index.html";
    }
}
