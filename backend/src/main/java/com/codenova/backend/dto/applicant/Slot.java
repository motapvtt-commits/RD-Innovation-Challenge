package com.codenova.backend.dto.applicant;

/** A fixed block of roadmap weeks; the LLM fills one phase per slot. */
public record Slot(int slot, int startWeek, int endWeek) {
}
