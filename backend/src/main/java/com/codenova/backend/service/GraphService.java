package com.codenova.backend.service;

import com.codenova.backend.common.JsonStore;
import com.codenova.backend.dto.Meta;
import com.codenova.backend.dto.profile.CvProfile;
import com.codenova.backend.dto.profile.CvSkill;
import com.codenova.backend.dto.profile.JdProfile;
import com.codenova.backend.dto.profile.JdSkill;
import com.codenova.backend.dto.recruiter.EvaluationResponse;
import com.codenova.backend.dto.recruiter.GraphLink;
import com.codenova.backend.dto.recruiter.GraphNode;
import com.codenova.backend.dto.recruiter.GraphResponse;
import com.codenova.backend.dto.recruiter.GraphStats;
import com.codenova.backend.dto.recruiter.RankedCandidate;
import com.codenova.backend.entity.Document;
import com.codenova.backend.entity.DocumentKind;
import com.codenova.backend.entity.Evaluation;
import com.codenova.backend.error.ApiException;
import com.codenova.backend.error.ErrorCode;
import com.codenova.backend.fallback.SkillDictionary;
import com.codenova.backend.llm.Coerce;
import com.codenova.backend.llm.LlmException;
import com.codenova.backend.llm.LlmResult;
import com.codenova.backend.llm.LlmService;
import com.codenova.backend.llm.Task;
import com.codenova.backend.llm.output.DomainGroup;
import com.codenova.backend.llm.output.Relation;
import com.codenova.backend.llm.output.RelationsOut;
import com.codenova.backend.repository.EvaluationRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Builds the skill knowledge graph of an evaluation: the job, its candidates, every skill any of them names, the
 * domain each skill belongs to and the relations between skills. The model only groups and relates skills; which
 * candidate holds which skill is decided in code.
 */
@Service
public class GraphService {

    static final int MAX_SKILLS = 60;
    static final int MAX_RELATIONS = 80;
    private static final Set<String> RELATION_TYPES = Set.of("prerequisite_of", "related_to", "alternative_to", "part_of");

    private final EvaluationService evaluationService;
    private final EvaluationRepository evaluations;
    private final DocumentService documents;
    private final ExtractionService extraction;
    private final LlmService llm;
    private final SkillMatcher matcher;
    private final SkillDictionary dictionary;
    private final JsonStore json;

    public GraphService(EvaluationService evaluationService, EvaluationRepository evaluations, DocumentService documents,
                        ExtractionService extraction, LlmService llm, SkillMatcher matcher, SkillDictionary dictionary,
                        JsonStore json) {
        this.evaluationService = evaluationService;
        this.evaluations = evaluations;
        this.documents = documents;
        this.extraction = extraction;
        this.llm = llm;
        this.matcher = matcher;
        this.dictionary = dictionary;
        this.json = json;
    }

    private record Holder(String id, CvProfile cv, String text) {
    }

    /** Working state for one skill while the graph is assembled. */
    private static final class SkillInfo {
        final String key;
        final String label;
        final boolean inJd;
        final String importance;
        final List<String> heldBy = new ArrayList<>();
        String id;
        String domain;
        String domainId;

        SkillInfo(String key, String label, boolean inJd, String importance) {
            this.key = key;
            this.label = label;
            this.inJd = inJd;
            this.importance = importance;
        }

        String status() {
            if (!inJd) {
                return "extra";
            }
            return heldBy.isEmpty() ? "gap" : "covered";
        }
    }

    public GraphResponse build(String evaluationId) {
        EvaluationResponse evaluation = evaluationService.get(evaluationId);
        Evaluation entity = evaluations.findById(evaluationId)
                .orElseThrow(() -> ApiException.notFound("Evaluation", evaluationId));
        List<String> warnings = new ArrayList<>();
        JdProfile jd = extraction.ensureJd(documents.require(entity.getJdDocumentId(), DocumentKind.JD), warnings);
        List<Holder> holders = new ArrayList<>();
        for (RankedCandidate c : evaluation.ranking()) {
            Document doc = documents.require(c.candidateId(), DocumentKind.CV);
            holders.add(new Holder(c.candidateId(), extraction.ensureCv(doc, warnings), doc.getText()));
        }

        List<SkillInfo> skills = skillSet(jd, holders);
        RelationsOut out = new RelationsOut(List.of(), List.of());
        Meta meta;
        long started = System.nanoTime();
        if (skills.isEmpty()) {
            meta = Meta.fallback(0, 0, List.of("No skills found to build a graph from"));
        } else {
            try {
                LlmResult<RelationsOut> result = llm.callJson(Task.SKILL_RELATIONS,
                        userMessage(jd, evaluation.jdTitle(), skills), RelationsOut.class, false);
                out = result.value();
                meta = result.meta();
            } catch (LlmException e) {
                meta = Meta.fallback(e.attempts(), (System.nanoTime() - started) / 1_000_000,
                        List.of(e.fallbackWarning()));
            }
        }

        Map<String, SkillInfo> byKey = new LinkedHashMap<>();
        skills.forEach(s -> byKey.put(s.key, s));
        assignIds(skills);
        Map<String, String> domains = assignDomains(skills, byKey, out.domains());
        List<GraphLink> relations = relations(byKey, out.relations());

        GraphResponse response = new GraphResponse(nodes(evaluation, domains, skills),
                links(holders, skills, relations), stats(skills, domains, relations), meta.withWarnings(warnings));
        entity.setGraphJson(json.write(response));
        evaluations.save(entity);
        return response;
    }

    public GraphResponse get(String evaluationId) {
        Evaluation entity = evaluations.findById(evaluationId)
                .orElseThrow(() -> ApiException.notFound("Evaluation", evaluationId));
        if (entity.getGraphJson() == null) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Graph not generated yet for evaluation " + evaluationId);
        }
        return json.read(entity.getGraphJson(), GraphResponse.class);
    }

    /** JD skills in JD order, then the candidates' other skills by holder count and label, capped at 60. */
    private List<SkillInfo> skillSet(JdProfile jd, List<Holder> holders) {
        Map<String, SkillInfo> jdSkills = new LinkedHashMap<>();
        for (JdSkill s : jd.skills()) {
            String key = dictionary.normalize(s.name());
            if (key.isEmpty() || jdSkills.containsKey(key)) {
                continue;
            }
            SkillInfo info = new SkillInfo(key, s.name().strip(), true, s.importance());
            holders.stream().filter(h -> matcher.has(h.cv(), h.text(), s.name())).forEach(h -> info.heldBy.add(h.id()));
            jdSkills.put(key, info);
        }
        Map<String, SkillInfo> extras = new LinkedHashMap<>();
        for (Holder h : holders) {
            for (CvSkill s : h.cv().skills()) {
                String key = dictionary.normalize(s.name());
                if (key.isEmpty() || jdSkills.containsKey(key)) {
                    continue;
                }
                SkillInfo info = extras.computeIfAbsent(key, k -> new SkillInfo(k, s.name().strip(), false, null));
                if (!info.heldBy.contains(h.id())) {
                    info.heldBy.add(h.id());
                }
            }
        }
        List<SkillInfo> all = new ArrayList<>(jdSkills.values());
        extras.values().stream()
                .sorted(Comparator.<SkillInfo>comparingInt(s -> -s.heldBy.size())
                        .thenComparing(s -> s.label, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(s -> s.label))
                .limit(Math.max(0, MAX_SKILLS - all.size()))
                .forEach(all::add);
        return all.size() > MAX_SKILLS ? new ArrayList<>(all.subList(0, MAX_SKILLS)) : all;
    }

    private String userMessage(JdProfile jd, String jdTitle, List<SkillInfo> skills) {
        String domain = jd.domain() == null || jd.domain().isBlank() ? jdTitle : jd.domain().strip();
        return "JOB DOMAIN: " + domain + "\nSKILLS: " + json.write(skills.stream().map(s -> s.label).toList());
    }

    private static void assignIds(List<SkillInfo> skills) {
        Set<String> used = new HashSet<>();
        for (SkillInfo s : skills) {
            String base = slug(s.label).isEmpty() ? "skill" : slug(s.label);
            String id = base;
            for (int n = 2; !used.add(id); n++) {
                id = base + "-" + n;
            }
            s.id = "skill:" + id;
        }
    }

    /**
     * Each skill takes the first model group that names it; the rest take the dictionary's domain. Returns the
     * domains in use, slug to label, in the order the skills first reach them.
     */
    private Map<String, String> assignDomains(List<SkillInfo> skills, Map<String, SkillInfo> byKey,
                                              List<DomainGroup> groups) {
        for (DomainGroup group : groups) {
            if (slug(group.name()).isEmpty()) {
                continue;
            }
            for (String name : group.skills()) {
                SkillInfo s = byKey.get(dictionary.normalize(name));
                if (s != null && s.domain == null) {
                    s.domain = group.name();
                }
            }
        }
        Map<String, String> domains = new LinkedHashMap<>();
        for (SkillInfo s : skills) {
            if (s.domain == null) {
                s.domain = dictionary.domainOf(s.label);
            }
            String slug = slug(s.domain);
            s.domain = domains.computeIfAbsent(slug, k -> s.domain);
            s.domainId = "domain:" + slug;
        }
        return domains;
    }

    /** Relations between two different skills of the graph, with an allowed type, without repeats, at most 80. */
    private List<GraphLink> relations(Map<String, SkillInfo> byKey, List<Relation> proposed) {
        Set<GraphLink> kept = new LinkedHashSet<>();
        for (Relation r : proposed) {
            if (kept.size() == MAX_RELATIONS) {
                break;
            }
            String type = Coerce.oneOf(r.type(), RELATION_TYPES, null);
            SkillInfo source = byKey.get(dictionary.normalize(r.source()));
            SkillInfo target = byKey.get(dictionary.normalize(r.target()));
            if (type != null && source != null && target != null && source != target) {
                kept.add(new GraphLink(source.id, target.id, type));
            }
        }
        return new ArrayList<>(kept);
    }

    private static List<GraphNode> nodes(EvaluationResponse evaluation, Map<String, String> domains,
                                         List<SkillInfo> skills) {
        List<GraphNode> nodes = new ArrayList<>();
        nodes.add(new GraphNode("job", "job", evaluation.jdTitle(), null, null, null, null));
        domains.forEach((slug, label) -> nodes.add(new GraphNode("domain:" + slug, "domain", label, null, null, null, null)));
        for (SkillInfo s : skills) {
            nodes.add(new GraphNode(s.id, "skill", s.label, s.importance, s.status(), List.copyOf(s.heldBy), s.domain));
        }
        for (RankedCandidate c : evaluation.ranking()) {
            nodes.add(new GraphNode("cand:" + c.candidateId(), "candidate", c.name(), null, null, null, null));
        }
        return nodes;
    }

    private static List<GraphLink> links(List<Holder> holders, List<SkillInfo> skills, List<GraphLink> relations) {
        List<GraphLink> links = new ArrayList<>();
        for (SkillInfo s : skills) {
            if (s.inJd) {
                links.add(new GraphLink("job", s.id, "requires"));
            }
            links.add(new GraphLink(s.id, s.domainId, "in_domain"));
        }
        for (Holder h : holders) {
            skills.stream().filter(s -> s.heldBy.contains(h.id()))
                    .forEach(s -> links.add(new GraphLink("cand:" + h.id(), s.id, "has")));
        }
        links.addAll(relations);
        return links;
    }

    private static GraphStats stats(List<SkillInfo> skills, Map<String, String> domains, List<GraphLink> relations) {
        int required = (int) skills.stream().filter(s -> s.inJd && "required".equals(s.importance)).count();
        int gaps = (int) skills.stream().filter(s -> "gap".equals(s.status())).count();
        return new GraphStats(skills.size(), required, gaps, domains.size(), relations.size());
    }

    /** Lower-case; runs of characters outside a-z, 0-9, + and # become one dash; dashes trimmed from the ends. */
    static String slug(String text) {
        if (text == null) {
            return "";
        }
        String s = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9+#]+", "-");
        return s.replaceAll("^-+|-+$", "");
    }
}
