package SkillSpike.controller;

import SkillSpike.judge.Language;
import SkillSpike.judge.StarterTemplates;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;

@RestController
public class LanguageController {

    public record LanguageInfo(String id, String label, double timeFactor, String template) {}

    private static final List<LanguageInfo> LANGUAGES = Arrays.stream(Language.values())
            .map(l -> new LanguageInfo(l.id(), l.label(), l.scaleTime(1000) / 1000.0, StarterTemplates.forLanguage(l)))
            .toList();

    @GetMapping("/api/languages")
    public ResponseEntity<List<LanguageInfo>> languages() {
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic()).body(LANGUAGES);
    }
}
