package com.ssafy.secome.graph.application;

import java.util.List;

/** react-force-graph 가 그대로 받는 형태({nodes, links}) — 컨트롤러가 변환 없이 직렬화한다. */
public record GraphResult(List<GraphNode> nodes, List<GraphLink> links) {
}
