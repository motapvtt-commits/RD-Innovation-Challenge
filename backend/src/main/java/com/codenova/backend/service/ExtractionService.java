package com.codenova.backend.service;

import com.codenova.backend.common.JsonStore;
import com.codenova.backend.dto.ExtractResponse;
import com.codenova.backend.dto.Meta;
import com.codenova.backend.dto.profile.CvProfile;
import com.codenova.backend.dto.profile.CvSkill;
import com.codenova.backend.dto.profile.JdProfile;
import com.codenova.backend.dto.profile.JdSkill;
import com.codenova.backend.entity.Document;
import com.codenova.backend.entity.DocumentKind;
import com.codenova.backend.fallback.FallbackExtractor;
import com.codenova.backend.fallback.SkillDictionary;
import com.codenova.backend.llm.LlmException;
import com.codenova.backend.llm.LlmResult;
import com.codenova.backend.llm.LlmService;
import com.codenova.backend.llm.Task;
import com.codenova.backend.repository.DocumentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * Turns a CV or JD into a structured profile with the LLM, falling back to keyword extraction.
 * The profile is stored on the document; later calls reuse it unless forced. A stored profile that
 * came from the fallback is re-extracted, so analyses improve once the AI is reachable again.
 */
@Service
public class ExtractionService {

    private static final Logger log = LoggerFactory.getLogger(ExtractionService.class);

    static final int MAX_CV_SKILLS = 30;
    static final int MAX_JD_SKILLS = 25;
    private static final String FALLBACK = "fallback";

    private final DocumentService documents;
    private final DocumentRepository repository;
    private final LlmService llm;
    private final JsonStore json;
    private final FallbackExtractor fallback;
    private final SkillDictionary dictionary;

    public ExtractionService(DocumentService documents, DocumentRepository repository, LlmService llm, JsonStore json,
                             FallbackExtractor fallback, SkillDictionary dictionary) {
        this.documents = documents;
        this.repository = repository;
        this.llm = llm;
        this.json = json;
        this.fallback = fallback;
        this.dictionary = dictionary;
    }

    public ExtractResponse extract(String documentId, boolean force) {
        Document doc = documents.require(documentId, null);
        if (!force) {
            Object stored = storedProfile(doc);
            if (stored != null) {
                return new ExtractResponse(doc.getId(), doc.getKind().name(), stored, Meta.cache());
            }
        }
        Extraction result = run(doc, force);
        return new ExtractResponse(doc.getId(), doc.getKind().name(), result.profile(), result.meta());
    }

    /** The CV's stored profile, extracting it first if needed. Notes in {@code warnings} when rules were used. */
    public CvProfile ensureCv(Document doc, List<String> warnings) {
        return (CvProfile) ensure(doc, warnings);
    }

    /** The JD's stored profile, extracting it first if needed. Notes in {@code warnings} when rules were used. */
    public JdProfile ensureJd(Document doc, List<String> warnings) {
        return (JdProfile) ensure(doc, warnings);
    }

    private Object ensure(Document doc, List<String> warnings) {
        Object stored = storedProfile(doc);
        if (stored != null) {
            return stored;
        }
        Extraction result = run(doc, false);
        if (FALLBACK.equals(result.meta().source())) {
            warnings.add("Used rule-based extraction for " + (doc.getFilename() != null ? doc.getFilename() : doc.getId()));
        }
        return result.profile();
    }

    private record Extraction(Object profile, Meta meta) {
    }

    private Extraction run(Document doc, boolean force) {
        long started = System.nanoTime();
        boolean cv = doc.getKind() == DocumentKind.CV;
        Object profile;
        Meta meta;
        try {
            if (cv) {
                LlmResult<CvProfile> r = llm.callJson(Task.CV_EXTRACT,
                        "Extract the CV below.\n<<<CV\n" + doc.getText() + "\nCV>>>", CvProfile.class, force);
                profile = clean(r.value());
                meta = r.meta();
            } else {
                LlmResult<JdProfile> r = llm.callJson(Task.JD_EXTRACT,
                        "<<<JD\n" + doc.getText() + "\nJD>>>", JdProfile.class, force);
                profile = clean(r.value());
                meta = r.meta();
            }
        } catch (LlmException e) {
            profile = cv ? clean(fallback.cv(doc.getText())) : clean(fallback.jd(doc.getText()));
            meta = Meta.fallback(e.attempts(), (System.nanoTime() - started) / 1_000_000, List.of(e.fallbackWarning()));
        }
        doc.setExtractedJson(json.write(profile));
        doc.setExtractionSource("cache".equals(meta.source()) ? "llm" : meta.source());
        repository.save(doc);
        return new Extraction(profile, meta);
    }

    /** The stored profile, or null when there is none, it came from the fallback, or it can no longer be read. */
    private Object storedProfile(Document doc) {
        if (doc.getExtractedJson() == null || FALLBACK.equals(doc.getExtractionSource())) {
            return null;
        }
        try {
            return doc.getKind() == DocumentKind.CV
                    ? json.read(doc.getExtractedJson(), CvProfile.class)
                    : json.read(doc.getExtractedJson(), JdProfile.class);
        } catch (RuntimeException e) {
            log.warn("Stored profile of document {} is unreadable ({}); extracting again", doc.getId(),
                    e.getClass().getSimpleName());
            return null;
        }
    }

    private CvProfile clean(CvProfile profile) {
        return profile.withSkills(dedupe(profile.skills(), CvSkill::name, MAX_CV_SKILLS));
    }

    private JdProfile clean(JdProfile profile) {
        return profile.withSkills(dedupe(profile.skills(), JdSkill::name, MAX_JD_SKILLS));
    }

    /** Drops blank names and later duplicates (by normalized name), keeping at most {@code max}. */
    private <T> List<T> dedupe(List<T> skills, Function<T, String> name, int max) {
        Set<String> seen = new HashSet<>();
        List<T> out = new ArrayList<>();
        for (T skill : skills) {
            String n = name.apply(skill);
            if (n == null || n.isBlank() || !seen.add(dictionary.normalize(n))) {
                continue;
            }
            out.add(skill);
            if (out.size() == max) {
                break;
            }
        }
        return out;
    }
}
