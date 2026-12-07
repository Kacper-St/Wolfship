package com.example.backend.routing.integration;

import com.example.backend.support.IntegrationTest;
import com.example.backend.routing.application.graph.HubGraphBuilder;
import org.jgrapht.graph.DefaultWeightedEdge;
import org.jgrapht.graph.SimpleDirectedWeightedGraph;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("HubGraphBuilder — integration with real DB")
class HubGraphBuilderIntegrationTest extends IntegrationTest {

    private static final int HUB_COUNT = 10;
    private static final int CONNECTION_COUNT = 34;

    @Autowired
    private HubGraphBuilder hubGraphBuilder;

    @Test
    @DisplayName("builds connected graph of all hubs with positive travel times")
    void buildsCompleteGraph() {
        SimpleDirectedWeightedGraph<UUID, DefaultWeightedEdge> graph = hubGraphBuilder.getGraph();

        assertThat(graph.vertexSet()).hasSize(HUB_COUNT);
        assertThat(graph.edgeSet()).hasSize(CONNECTION_COUNT);
        assertThat(graph.edgeSet()).allSatisfy(edge -> assertThat(graph.getEdgeWeight(edge)).isPositive());
        assertThat(graph.vertexSet()).allSatisfy(hub -> assertThat(graph.degreeOf(hub)).isPositive());
    }
}
