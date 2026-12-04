package com.codenova.backend.dto.recruiter;

import com.codenova.backend.dto.Meta;

import java.util.List;

/** Endpoints 13 and 14: the skill knowledge graph for one evaluation. */
public record GraphResponse(List<GraphNode> nodes, List<GraphLink> links, GraphStats stats, Meta meta) {
}
