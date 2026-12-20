package com.candidates.skill;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.candidates.skill.dto.SkillResponse;

/**
 * The whole system skill list, held in memory.
 *
 * Skills are fixed, so the list is loaded once at startup. Candidate rows store skill ids only;
 * names are looked up here, so reading candidates never joins the skills table. If an id is not
 * found (a skill added by a later migration while the application was running), the cache
 * reloads from the database once before giving up.
 */
@Component
public class SkillCache {

    private final SkillRepository repository;
    private final Map<Long, String> nameById = new ConcurrentHashMap<>();
    private final Map<String, Long> idByName = new ConcurrentHashMap<>();

    public SkillCache(SkillRepository repository) {
        this.repository = repository;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void load() {
        for (SkillEntity skill : repository.findAll()) {
            nameById.put(skill.getId(), skill.getName());
            idByName.put(skill.getName(), skill.getId());
        }
    }

    public boolean exists(Long id) {
        return nameOf(id).isPresent();
    }

    public Optional<String> nameOf(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        if (!nameById.containsKey(id)) {
            load();
        }
        return Optional.ofNullable(nameById.get(id));
    }

    public Optional<Long> idOf(String name) {
        if (name == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(idByName.get(normalise(name)));
    }

    /** Ids of the skills whose name contains the text. Used by search. */
    public List<Long> idsWithNameContaining(String text) {
        String needle = normalise(text);
        return idByName.entrySet().stream()
                .filter(e -> e.getKey().contains(needle))
                .map(Map.Entry::getValue)
                .toList();
    }

    /** All skills sorted by name, optionally only those whose name starts with the prefix. */
    public List<SkillResponse> list(String namePrefix) {
        String prefix = namePrefix == null ? "" : normalise(namePrefix);
        return nameById.entrySet().stream()
                .filter(e -> e.getValue().startsWith(prefix))
                .map(e -> new SkillResponse(e.getKey(), e.getValue()))
                .sorted(Comparator.comparing(SkillResponse::name))
                .toList();
    }

    public SkillResponse toResponse(Long id) {
        return new SkillResponse(id, nameOf(id).orElse(null));
    }

    private static String normalise(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }
}
