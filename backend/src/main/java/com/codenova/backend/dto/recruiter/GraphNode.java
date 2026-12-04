package com.codenova.backend.dto.recruiter;

import java.util.List;

/**
 * One node of the skill graph. {@code type} is job, candidate, skill or domain; importance, status, heldBy and
 * domain apply to skill nodes only and are null elsewhere.
 */
public record GraphNode(String id, String type, String label, String importance, String status,
                        List<String> heldBy, String domain) {
}
