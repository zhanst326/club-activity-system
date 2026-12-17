package com.campus.club.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Only known Vue history routes forward to index.html. Never forward API requests. */
@Controller
public class SpaPageController {
    @GetMapping({"/", "/login", "/activities", "/leader", "/admin",
            "/clubs", "/venues", "/activity-list", "/activity/{id:[0-9]+}",
            "/manage-activities", "/activity-approvals", "/messages",
            "/participation/{id:[0-9]+}", "/my-registrations",
            "/manage-participation/{id:[0-9]+}", "/my-quotas", "/quota-approvals",
            "/my-credits", "/credit-corrections", "/reviews", "/reports"})
    public String page() {
        return "forward:/index.html";
    }
}
