package dev.hkb.limitforge.demo;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class DemoController {

    @GetMapping("/demo")
    public Map<String, Object> demo() {
        return Map.of(
                "status", "ok",
                "service", "limitforge-demo",
                "timestamp", Instant.now().toString()
        );
    }
}
