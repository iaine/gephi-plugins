package uk.ac.warwick.cim.AppStudies;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.gephi.io.importer.api.ContainerLoader;
import org.gephi.io.importer.api.EdgeDraft;
import org.gephi.io.importer.api.Issue;
import org.gephi.io.importer.api.NodeDraft;
import org.gephi.io.importer.api.Report;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Builds AppStudies JSON into a Gephi import ContainerLoader.
 *
 * Schemas handled:
 *  1. "flows" files: a ready-made directed graph in graph.nodes / graph.links.
 *     Node fields: id, kind, category, vendor, modality, format, linked.
 *     Link fields: source, target, kind, score, modality.
 *  2. "listening"-style files with no node/edge arrays: derived from "chain",
 *     linking each module to its pipeline stage.
 *
 * Every element carries pkg + version (from the file's app object) so the graph
 * can be partitioned/coloured by package and by version, and is stamped with
 * addTimestamp(version) so the Timeline can play across versions.
 */
public final class AppStudiesGraphBuilder {

    private AppStudiesGraphBuilder() {
    }

    public static void declareColumns(ContainerLoader container) {
        // Identity / provenance - use these to colour by package or version.
        container.addNodeColumn("pkg", String.class);
        container.addNodeColumn("version", String.class);
        // Node classification - "kind" is the main one to colour by.
        container.addNodeColumn("kind", String.class);
        container.addNodeColumn("category", String.class);
        container.addNodeColumn("vendor", String.class);
        container.addNodeColumn("modality", String.class);
        // Modality is sparse on nodes (only inputs/models declare it) but rich on
        // "feeds" edges. These two columns propagate it onto the modules being fed
        // so it is actually useful to partition by:
        //   modality_effective - own, else all received modalities joined ("audio+image")
        //   modality_primary   - own, else the single highest-scoring received one
        container.addNodeColumn("modality_effective", String.class);
        container.addNodeColumn("modality_primary", String.class);

        container.addEdgeColumn("pkg", String.class);
        container.addEdgeColumn("version", String.class);
        container.addEdgeColumn("kind", String.class);
        container.addEdgeColumn("score", Integer.class);
        container.addEdgeColumn("modality", String.class);
    }

    public static void addDocument(ContainerLoader container, JSONObject root, Report report) {

        JSONObject app = root.optJSONObject("app");
        String pkg = (app != null) ? app.optString("pkg", "") : "";
        String version = resolveVersion(root, app);

        SharedVersionIndex.INSTANCE.add(version);
        double t = AppStudiesVersionMapper.toDouble(version);

        boolean built = false;

        // Schema 1: explicit directed graph (flows)
        JSONObject graphObj = root.optJSONObject("graph");
        if (graphObj != null) {
            JSONArray nodes = graphObj.optJSONArray("nodes");
            JSONArray links = optLinks(graphObj);
            if (nodes != null && nodes.length() > 0) {
                buildFromExplicitGraph(container, nodes, links, pkg, version, t);
                built = true;
            }
        }

        // Schema 2: derive from chain
        if (!built) {
            JSONArray chain = root.optJSONArray("chain");
            if (chain != null && chain.length() > 0) {
                buildFromChain(container, chain, pkg, version, t);
                built = true;
            }
        }

        if (!built && report != null) {
            report.logIssue(new Issue(
                    "AppStudies: no graph or chain data for " + pkg + " " + version,
                    Issue.Level.WARNING));
        }
    }

    // -- Schema 1: flows -----------------------------------------------------

    private static void buildFromExplicitGraph(ContainerLoader container,
                                               JSONArray nodes, JSONArray links,
                                               String pkg, String version, double t) {

        for (int i = 0; i < nodes.length(); i++) {
            JSONObject n = nodes.optJSONObject(i);
            if (n == null) {
                continue;
            }
            String id = n.optString("id", null);
            if (id == null || id.isEmpty()) {
                continue;
            }

            // Namespace the node id by package so that importing several apps
            // into one graph keeps their nodes distinct. Within one app,
            // re-importing another version reuses the same node (so it persists
            // across versions on the timeline).
            NodeDraft node = getOrCreateNode(container, nodeId(pkg, id), t);
            node.setLabel(shortName(id));

            node.setValue("pkg", pkg);
            node.setValue("version", version);
            setIfPresent(node, n, "kind");
            setIfPresent(node, n, "category");
            setIfPresent(node, n, "vendor");
            setIfPresent(node, n, "modality");
        }

        if (links == null) {
            return;
        }

        for (int i = 0; i < links.length(); i++) {
            JSONObject l = links.optJSONObject(i);
            if (l == null) {
                continue;
            }
            String src = l.optString("source", null);
            String tgt = l.optString("target", null);
            if (src == null || tgt == null || src.isEmpty() || tgt.isEmpty()) {
                continue;
            }

            NodeDraft s = getOrCreateNode(container, nodeId(pkg, src), t);
            NodeDraft d = getOrCreateNode(container, nodeId(pkg, tgt), t);

            // Repeated source->target pairs (this data has some) merge into one
            // edge rather than creating parallel duplicates.
            String edgeId = s.getId() + "->" + d.getId();
            EdgeDraft edge;
            if (container.edgeExists(edgeId)) {
                edge = container.getEdge(edgeId);
            } else {
                edge = container.factory().newEdgeDraft(edgeId);
                edge.setSource(s);
                edge.setTarget(d);
                edge.setValue("pkg", pkg);
                edge.setValue("version", version);
                setIfPresent(edge, l, "kind");
                setIfPresent(edge, l, "modality");
                if (l.has("score")) {
                    edge.setValue("score", l.optInt("score"));
                    edge.setWeight((float) l.optInt("score", 1));
                }
                container.addEdge(edge);
            }
            edge.addTimestamp(t);
        }

        applyModality(container, nodes, links, pkg);
    }

    /**
     * Propagate modality from "feeds" links onto the modules they feed, so the
     * graph can be partitioned by modality rather than only the handful of input
     * nodes that declare one directly.
     */
    private static void applyModality(ContainerLoader container, JSONArray nodes,
                                      JSONArray links, String pkg) {
        // target id -> set of modalities seen, and best (highest score) modality
        Map<String, Set<String>> received = new HashMap<>();
        Map<String, String> bestModality = new HashMap<>();
        Map<String, Integer> bestScore = new HashMap<>();

        if (links != null) {
            for (int i = 0; i < links.length(); i++) {
                JSONObject l = links.optJSONObject(i);
                if (l == null) {
                    continue;
                }
                String modality = l.optString("modality", null);
                if (modality == null || modality.isEmpty()) {
                    continue;
                }
                String target = l.optString("target", null);
                if (target == null || target.isEmpty()) {
                    continue;
                }
                received.computeIfAbsent(target, k -> new TreeSet<>()).add(modality);

                int score = l.optInt("score", 0);
                Integer current = bestScore.get(target);
                if (current == null || score > current) {
                    bestScore.put(target, score);
                    bestModality.put(target, modality);
                }
            }
        }

        for (int i = 0; i < nodes.length(); i++) {
            JSONObject n = nodes.optJSONObject(i);
            if (n == null) {
                continue;
            }
            String id = n.optString("id", null);
            if (id == null || id.isEmpty()) {
                continue;
            }
            String draftId = nodeId(pkg, id);
            if (!container.nodeExists(draftId)) {
                continue;
            }
            NodeDraft node = container.getNode(draftId);

            String own = n.optString("modality", null);
            if (own != null && !own.isEmpty()) {
                // Node declares its own modality - use it for both columns.
                node.setValue("modality_effective", own);
                node.setValue("modality_primary", own);
                continue;
            }

            Set<String> in = received.get(id);
            if (in != null && !in.isEmpty()) {
                node.setValue("modality_effective", String.join("+", in));
                node.setValue("modality_primary", bestModality.get(id));
            }
        }
    }

    // -- Schema 2: chain -----------------------------------------------------

    private static void buildFromChain(ContainerLoader container, JSONArray chain,
                                       String pkg, String version, double t) {
        for (int i = 0; i < chain.length(); i++) {
            JSONObject c = chain.optJSONObject(i);
            if (c == null) {
                continue;
            }
            String module = c.optString("module", null);
            String stage = c.optString("stage", null);
            if (module == null || stage == null) {
                continue;
            }

            NodeDraft stageNode = getOrCreateNode(container, nodeId(pkg, "stage:" + stage), t);
            stageNode.setLabel(stage);
            stageNode.setValue("kind", "stage");
            stageNode.setValue("pkg", pkg);
            stageNode.setValue("version", version);

            NodeDraft moduleNode = getOrCreateNode(container, nodeId(pkg, "module:" + module), t);
            moduleNode.setLabel(shortName(module));
            moduleNode.setValue("kind", "module");
            moduleNode.setValue("vendor", c.optString("vendor", "unknown"));
            moduleNode.setValue("pkg", pkg);
            moduleNode.setValue("version", version);

            String edgeId = moduleNode.getId() + "->" + stageNode.getId();
            EdgeDraft edge;
            if (container.edgeExists(edgeId)) {
                edge = container.getEdge(edgeId);
            } else {
                edge = container.factory().newEdgeDraft(edgeId);
                edge.setSource(moduleNode);
                edge.setTarget(stageNode);
                edge.setValue("kind", "module->stage");
                edge.setValue("pkg", pkg);
                edge.setValue("version", version);
                container.addEdge(edge);
            }
            edge.addTimestamp(t);
        }
    }

    // -- helpers -------------------------------------------------------------

    private static NodeDraft getOrCreateNode(ContainerLoader container, String id, double t) {
        NodeDraft node;
        if (container.nodeExists(id)) {
            node = container.getNode(id);
        } else {
            node = container.factory().newNodeDraft(id);
            container.addNode(node);
        }
        node.addTimestamp(t);
        return node;
    }

    /** Namespace ids by package so multiple apps can coexist in one graph. */
    private static String nodeId(String pkg, String id) {
        return (pkg == null || pkg.isEmpty()) ? id : pkg + "|" + id;
    }

    private static void setIfPresent(NodeDraft d, JSONObject o, String key) {
        String v = o.optString(key, null);
        if (v != null && !v.isEmpty()) {
            d.setValue(key, v);
        }
    }

    private static void setIfPresent(EdgeDraft d, JSONObject o, String key) {
        String v = o.optString(key, null);
        if (v != null && !v.isEmpty()) {
            d.setValue(key, v);
        }
    }

    private static JSONArray optLinks(JSONObject graph) {
        JSONArray a = graph.optJSONArray("links");
        return a != null ? a : graph.optJSONArray("edges");
    }

    /** Prefer app.version; fall back to toolkit_version. */
    private static String resolveVersion(JSONObject root, JSONObject app) {
        if (app != null) {
            String v = app.optString("version", null);
            if (v != null && !v.isEmpty()) {
                return v;
            }
        }
        return root.optString("toolkit_version", "0");
    }

    /** "lib/arm64-v8a/libFoo.so" -> "libFoo.so"; endpoints/urls kept as-is. */
    private static String shortName(String id) {
        if (id.startsWith("lib/")) {
            int slash = id.lastIndexOf('/');
            return slash >= 0 ? id.substring(slash + 1) : id;
        }
        return id;
    }
}
