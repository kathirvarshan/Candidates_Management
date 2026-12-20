package com.candidates.skill;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.candidates.common.api.Paging;
import com.candidates.common.api.Responses;
import com.candidates.common.config.AppProperties;
import com.candidates.common.error.ApiException;
import com.candidates.skill.dto.SkillResponse;

/** Lets a client read the system skill list, to learn the ids used in candidate requests. */
@RestController
@RequestMapping("/skills")
public class SkillController {

    private final SkillCache skillCache;
    private final AppProperties properties;

    public SkillController(SkillCache skillCache, AppProperties properties) {
        this.skillCache = skillCache;
        this.properties = properties;
    }

    @GetMapping
    public ResponseEntity<Object> list(@RequestParam(required = false) String name,
                                       @RequestParam(required = false) Integer page,
                                       @RequestParam(name = "per_page", required = false) Integer perPage) {
        Paging paging = Paging.of(page, perPage, properties.limits());
        if (name != null && (name.isBlank() || name.length() > 50)) {
            throw ApiException.invalidData("name", "1 to 50 characters");
        }
        // The list is small and fully cached, so paging is done in memory.
        List<SkillResponse> all = skillCache.list(name);
        int from = Math.min(paging.offset(), all.size());
        int to = Math.min(from + paging.perPage(), all.size());
        return Responses.page("skills", all.subList(from, to), paging, to < all.size());
    }
}
