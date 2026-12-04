package com.codenova.backend.service;

import com.codenova.backend.common.Ids;
import com.codenova.backend.common.JsonStore;
import com.codenova.backend.dto.Meta;
import com.codenova.backend.dto.applicant.AnalysisResponse;
import com.codenova.backend.dto.applicant.HaveItem;
import com.codenova.backend.dto.applicant.MissingItem;
import com.codenova.backend.dto.applicant.Phase;
import com.codenova.backend.dto.applicant.Resource;
import com.codenova.backend.dto.applicant.RoadmapRequest;
import com.codenova.backend.dto.applicant.RoadmapResponse;
import com.codenova.backend.dto.applicant.Slot;
import com.codenova.backend.entity.Roadmap;
import com.codenova.backend.fallback.FallbackRoadmap;
import com.codenova.backend.llm.LlmException;
import com.codenova.backend.llm.LlmResult;
import com.codenova.backend.llm.LlmService;
import com.codenova.backend.llm.Task;
import com.codenova.backend.llm.output.RoadmapOut;
import com.codenova.backend.repository.RoadmapRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Builds a roadmap for an analysis's gaps. The weeks are fixed in code (slots); the LLM only fills them,
 * and anything it leaves out is filled from the template.
 */
@Service
public class RoadmapService {

    private static final Pattern URL = Pattern.compile("https?://\\S+");
    private static final Pattern SPACES = Pattern.compile("\\s{2,}");
    private static final Map<String, Integer> IMPORTANCE_RANK = Map.of("required", 0, "preferred", 1);
    private static final Map<String, Integer> PRIORITY_RANK = Map.of("high", 0, "medium", 1, "low", 2);
    private static final int MAX_FOCUS = 3;
    private static final int MAX_RESOURCES = 3;

    private final GapAnalysisService analyses;
    private final LlmService llm;
    private final RoadmapRepository roadmaps;
    private final RoadmapSlots slots;
    private final FallbackRoadmap fallback;
    private final JsonStore json;

    public RoadmapService(GapAnalysisService analyses, LlmService llm, RoadmapRepository roadmaps, RoadmapSlots slots,
                          FallbackRoadmap fallback, JsonStore json) {
        this.analyses = analyses;
        this.llm = llm;
        this.roadmaps = roadmaps;
        this.slots = slots;
        this.fallback = fallback;
        this.json = json;
    }

    public RoadmapResponse create(String analysisId, RoadmapRequest request) {
        AnalysisResponse analysis = analyses.get(analysisId);
        int weeks = slots.weeks(request.timeframeValue(), request.timeframeUnit());
        String label = slots.label(request.timeframeValue(), request.timeframeUnit());
        List<Slot> plan = slots.slots(weeks);
        int hours = request.hoursPerWeek();
        List<MissingItem> gaps = new ArrayList<>(analysis.missing());
        gaps.sort(Comparator.comparingInt((MissingItem g) -> IMPORTANCE_RANK.getOrDefault(g.importance(), 1))
                .thenComparingInt(g -> PRIORITY_RANK.getOrDefault(g.priority(), 1)));
        RoadmapOut template = fallback.build(plan, gaps, analysis.have(), analysis.jdTitle());

        long started = System.nanoTime();
        RoadmapOut out;
        Meta meta;
        try {
            LlmResult<RoadmapOut> result = llm.callJson(Task.ROADMAP,
                    userMessage(weeks, hours, plan, gaps, analysis), RoadmapOut.class, false);
            out = result.value();
            meta = result.meta();
        } catch (LlmException e) {
            out = template;
            meta = Meta.fallback(e.attempts(), (System.nanoTime() - started) / 1_000_000, List.of(e.fallbackWarning()));
        }

        List<String> warnings = new ArrayList<>();
        List<Phase> phases = new ArrayList<>();
        int filled = 0;
        for (int i = 0; i < plan.size(); i++) {
            Phase phase = i < out.phases().size() ? out.phases().get(i) : null;
            if (phase == null) {
                phase = template.phases().get(i);
                filled++;
            }
            phases.add(fit(phase, plan.get(i)));
        }
        if (filled > 0) {
            warnings.add(filled + " phase(s) filled from template");
        }
        String finalOutcome = clean(out.finalOutcome());
        if (finalOutcome.isBlank()) {
            finalOutcome = template.finalOutcome();
        }

        String id = Ids.newId("rdm");
        RoadmapResponse response = new RoadmapResponse(id, analysisId, weeks, label, hours, phases, finalOutcome,
                meta.withWarnings(warnings));
        String source = "cache".equals(meta.source()) ? "llm" : meta.source();
        roadmaps.save(new Roadmap(id, analysisId, weeks, label, hours, json.write(response), source));
        return response;
    }

    /** Roadmaps of an analysis, newest first. */
    public List<RoadmapResponse> list(String analysisId) {
        analyses.get(analysisId);
        return roadmaps.findByAnalysisIdOrderByCreatedAtDesc(analysisId).stream()
                .map(r -> json.read(r.getResultJson(), RoadmapResponse.class))
                .toList();
    }

    private String userMessage(int weeks, int hours, List<Slot> plan, List<MissingItem> gaps, AnalysisResponse analysis) {
        List<String> skills = analysis.have().stream().filter(h -> "skill".equals(h.type())).map(HaveItem::requirement).toList();
        return "TIMEFRAME: " + weeks + " weeks, about " + hours + " hours per week.\n"
                + "SLOTS: " + json.write(plan) + "\n"
                + "GAPS (priority order): " + json.write(gaps) + "\n"
                + "CANDIDATE SUMMARY: " + analysis.summary() + "; existing skills: " + String.join(", ", skills) + "\n"
                + "TARGET ROLE: " + analysis.jdTitle();
    }

    /** The phase on the slot's weeks, without URLs, with focus skills and resources capped. */
    private static Phase fit(Phase phase, Slot slot) {
        List<Resource> resources = phase.resources().stream()
                .map(r -> new Resource(clean(r.name()), r.type()))
                .filter(r -> !r.name().isBlank())
                .limit(MAX_RESOURCES)
                .toList();
        return new Phase(slot.slot(), slot.startWeek(), slot.endWeek(), clean(phase.title()),
                texts(phase.focusSkills()).stream().limit(MAX_FOCUS).toList(), texts(phase.objectives()),
                texts(phase.activities()), resources, clean(phase.milestone()));
    }

    private static List<String> texts(List<String> values) {
        return values.stream().map(RoadmapService::clean).filter(s -> !s.isBlank()).toList();
    }

    private static String clean(String text) {
        if (text == null) {
            return "";
        }
        return SPACES.matcher(URL.matcher(text).replaceAll("")).replaceAll(" ").strip();
    }
}
