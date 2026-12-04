package com.codenova.backend.dto.recruiter;

/** A directed edge: requires, has, in_domain, or a skill relation such as related_to. */
public record GraphLink(String source, String target, String type) {
}
