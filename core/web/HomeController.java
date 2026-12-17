package com.pharmacy.core.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Shows the temporary home page at http://localhost:8080/
 */
@Controller
public class HomeController {

    @GetMapping("/")
    public String home() {
        return "index"; // loads src/main/resources/templates/index.html
    }
}
