package com.safesphere.service;

import com.safesphere.dto.RoutingDtos.DijkstraResult;
import com.safesphere.dto.RoutingDtos.DvrEntry;
import com.safesphere.dto.RoutingDtos.DvrResult;
import com.safesphere.model.NetworkLink;
import com.safesphere.model.NetworkNode;
import com.safesphere.repository.NetworkLinkRepository;
import com.safesphere.repository.NetworkNodeRepository;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class RoutingService {

    private final NetworkNodeRepository nodeRepository;
    private final NetworkLinkRepository linkRepository;
    private final ActivityService activityService;

    public RoutingService(NetworkNodeRepository nodeRepository,
                          NetworkLinkRepository linkRepository,
                          ActivityService activityService) {
        this.nodeRepository = nodeRepository;
        this.linkRepository = linkRepository;
        this.activityService = activityService;
    }

    public DijkstraResult runDijkstra(String sourceCode, String destinationCode, String actorEmail, boolean persist) {
        List<NetworkNode> nodes = nodeRepository.findAll();
        List<NetworkLink> allLinks = linkRepository.findAll();

        validateNodeExists(nodes, sourceCode);
        validateNodeExists(nodes, destinationCode);

        PathOutcome activeOutcome = computeShortestPath(nodes, allLinks, sourceCode, destinationCode, true);
        PathOutcome idealOutcome = computeShortestPath(nodes, allLinks, sourceCode, destinationCode, false);

        boolean alternativeUsed = activeOutcome.reachable
                && idealOutcome.reachable
                && (!activeOutcome.path.equals(idealOutcome.path) || activeOutcome.totalCost > idealOutcome.totalCost);

        String message;
        if (!activeOutcome.reachable) {
            message = "No active path exists between " + sourceCode + " and " + destinationCode + " due to failed links.";
        } else if (alternativeUsed) {
            message = "Primary link(s) failed; alternative backup route selected automatically ("
                    + String.join(" -> ", activeOutcome.path) + ").";
        } else {
            message = "Optimal shortest path computed on healthy links.";
        }

        DijkstraResult result = new DijkstraResult(
                sourceCode,
                destinationCode,
                activeOutcome.reachable,
                activeOutcome.path,
                activeOutcome.totalCost,
                activeOutcome.totalLatencyMs,
                activeOutcome.bottleneckBandwidthMbps,
                alternativeUsed,
                message
        );

        if (persist && actorEmail != null) {
            String pathText = activeOutcome.reachable ? String.join(" -> ", activeOutcome.path) : "UNREACHABLE";
            activityService.saveSimulation(
                    "DIJKSTRA",
                    actorEmail,
                    sourceCode + " -> " + destinationCode,
                    "Path: " + pathText + " (Cost: " + (activeOutcome.reachable ? activeOutcome.totalCost : "N/A") + ")",
                    result
            );
            activityService.logActivity("ROUTING", actorEmail, "Ran Dijkstra (" + sourceCode + " -> " + destinationCode + "): " + pathText);
        }

        return result;
    }

    public DvrResult runDistanceVector(String sourceCode, String actorEmail, boolean persist) {
        List<NetworkNode> nodes = nodeRepository.findAll();
        List<NetworkLink> activeLinks = linkRepository.findAll().stream()
                .filter(l -> "ACTIVE".equalsIgnoreCase(l.getStatus()))
                .toList();

        validateNodeExists(nodes, sourceCode);

        Map<String, String> nameByCode = new HashMap<>();
        List<String> codes = new ArrayList<>();
        for (NetworkNode node : nodes) {
            codes.add(node.getCode());
            nameByCode.put(node.getCode(), node.getName());
        }

        // Distance vector table: dist[u][v], nextHop[u][v]
        final int INF = 1_000_000;
        Map<String, Map<String, Integer>> dist = new HashMap<>();
        Map<String, Map<String, String>> nextHop = new HashMap<>();

        for (String u : codes) {
            dist.put(u, new HashMap<>());
            nextHop.put(u, new HashMap<>());
            for (String v : codes) {
                if (u.equals(v)) {
                    dist.get(u).put(v, 0);
                    nextHop.get(u).put(v, u);
                } else {
                    dist.get(u).put(v, INF);
                    nextHop.get(u).put(v, null);
                }
            }
        }

        // Direct neighbor initialization
        for (NetworkLink link : activeLinks) {
            String u = link.getSourceCode();
            String v = link.getTargetCode();
            if (dist.containsKey(u) && dist.containsKey(v)) {
                if (link.getCost() < dist.get(u).get(v)) {
                    dist.get(u).put(v, link.getCost());
                    nextHop.get(u).put(v, v);
                }
                if (link.getCost() < dist.get(v).get(u)) {
                    dist.get(v).put(u, link.getCost());
                    nextHop.get(v).put(u, u);
                }
            }
        }

        // Iterative Bellman-Ford distance-vector exchange until convergence
        int iterations = 0;
        boolean updated;
        do {
            updated = false;
            iterations++;
            for (NetworkLink link : activeLinks) {
                String u = link.getSourceCode();
                String v = link.getTargetCode();
                if (!dist.containsKey(u) || !dist.containsKey(v)) continue;

                for (String dest : codes) {
                    int costViaV = dist.get(u).get(v) + dist.get(v).get(dest);
                    if (dist.get(v).get(dest) < INF && costViaV < dist.get(u).get(dest)) {
                        dist.get(u).put(dest, costViaV);
                        nextHop.get(u).put(dest, nextHop.get(u).get(v));
                        updated = true;
                    }

                    int costViaU = dist.get(v).get(u) + dist.get(u).get(dest);
                    if (dist.get(u).get(dest) < INF && costViaU < dist.get(v).get(dest)) {
                        dist.get(v).put(dest, costViaU);
                        nextHop.get(v).put(dest, nextHop.get(v).get(u));
                        updated = true;
                    }
                }
            }
        } while (updated && iterations <= codes.size() + 2);

        List<DvrEntry> entries = new ArrayList<>();
        for (String dest : codes) {
            int cost = dist.get(sourceCode).get(dest);
            boolean reachable = cost < INF;
            List<String> path = new ArrayList<>();
            if (reachable) {
                String curr = sourceCode;
                path.add(curr);
                int guard = 0;
                while (!curr.equals(dest) && guard++ < codes.size() + 1) {
                    String hop = nextHop.get(curr).get(dest);
                    if (hop == null) {
                        reachable = false;
                        path.clear();
                        break;
                    }
                    path.add(hop);
                    curr = hop;
                }
            }
            entries.add(new DvrEntry(
                    dest,
                    nameByCode.getOrDefault(dest, dest),
                    reachable ? nextHop.get(sourceCode).get(dest) : "-",
                    reachable ? cost : -1,
                    path,
                    reachable
            ));
        }

        DvrResult result = new DvrResult(sourceCode, iterations, entries);
        if (persist && actorEmail != null) {
            long reachableCount = entries.stream().filter(DvrEntry::reachable).count();
            activityService.saveSimulation(
                    "DVR",
                    actorEmail,
                    "Source: " + sourceCode,
                    "Converged in " + iterations + " iterations (" + reachableCount + "/" + entries.size() + " reachable)",
                    result
            );
            activityService.logActivity("ROUTING", actorEmail, "Computed Distance Vector table for node " + sourceCode + ".");
        }
        return result;
    }

    private void validateNodeExists(List<NetworkNode> nodes, String code) {
        boolean found = nodes.stream().anyMatch(n -> n.getCode().equalsIgnoreCase(code));
        if (!found) {
            throw new IllegalArgumentException("Unknown network node code: " + code);
        }
    }

    private PathOutcome computeShortestPath(List<NetworkNode> nodes,
                                            List<NetworkLink> links,
                                            String source,
                                            String dest,
                                            boolean activeOnly) {
        Map<String, List<NetworkLink>> adj = new HashMap<>();
        for (NetworkNode node : nodes) {
            adj.put(node.getCode(), new ArrayList<>());
        }
        for (NetworkLink link : links) {
            if (activeOnly && !"ACTIVE".equalsIgnoreCase(link.getStatus())) {
                continue;
            }
            adj.computeIfAbsent(link.getSourceCode(), k -> new ArrayList<>()).add(link);
            adj.computeIfAbsent(link.getTargetCode(), k -> new ArrayList<>())
                    .add(new NetworkLink(link.getTargetCode(), link.getSourceCode(),
                            link.getCost(), link.getLatencyMs(), link.getBandwidthMbps(), link.getStatus()));
        }

        Map<String, Integer> dist = new HashMap<>();
        Map<String, String> prev = new HashMap<>();
        Map<String, NetworkLink> prevLink = new HashMap<>();
        for (NetworkNode node : nodes) {
            dist.put(node.getCode(), Integer.MAX_VALUE);
        }
        dist.put(source, 0);

        PriorityQueue<String> pq = new PriorityQueue<>(Comparator.comparingInt(dist::get));
        pq.add(source);
        Set<String> visited = new HashSet<>();

        while (!pq.isEmpty()) {
            String u = pq.poll();
            if (!visited.add(u)) continue;
            if (u.equals(dest)) break;

            for (NetworkLink edge : adj.getOrDefault(u, List.of())) {
                String v = edge.getTargetCode();
                if (dist.get(u) == Integer.MAX_VALUE) continue;
                int alt = dist.get(u) + edge.getCost();
                if (alt < dist.getOrDefault(v, Integer.MAX_VALUE)) {
                    dist.put(v, alt);
                    prev.put(v, u);
                    prevLink.put(v, edge);
                    pq.add(v);
                }
            }
        }

        if (dist.getOrDefault(dest, Integer.MAX_VALUE) == Integer.MAX_VALUE) {
            return new PathOutcome(false, List.of(), 0, 0, 0.0);
        }

        LinkedList<String> path = new LinkedList<>();
        int totalLatency = 0;
        double minBw = Double.MAX_VALUE;
        String step = dest;
        path.addFirst(step);
        while (!step.equals(source)) {
            NetworkLink usedEdge = prevLink.get(step);
            if (usedEdge != null) {
                totalLatency += usedEdge.getLatencyMs();
                minBw = Math.min(minBw, usedEdge.getBandwidthMbps());
            }
            step = prev.get(step);
            if (step == null) {
                return new PathOutcome(false, List.of(), 0, 0, 0.0);
            }
            path.addFirst(step);
        }

        if (minBw == Double.MAX_VALUE) minBw = 100.0;
        return new PathOutcome(true, path, dist.get(dest), totalLatency, minBw);
    }

    private record PathOutcome(boolean reachable, List<String> path, int totalCost, int totalLatencyMs, double bottleneckBandwidthMbps) {}
}
