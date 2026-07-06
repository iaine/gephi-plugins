package uk.ac.warwick.cim.AppStudies;

import org.gephi.io.importer.api.ContainerLoader;
import org.gephi.io.importer.api.EdgeDraft;
import org.gephi.io.importer.api.Issue;
import org.gephi.io.importer.api.NodeDraft;
import org.gephi.io.importer.api.Report;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Builds AppStudies JSON into a Gephi import ContainerLoader (Gephi 0.11).
 *
 * Writes node/edge DRAFTS into the container; Gephi's processor turns those into
 * the actual graph afterwards. Each element is stamped with addTimestamp(version)
 * so the Timeline can play the graph across versions (the default container time
 * representation is TIMESTAMP).
 *
 * Two schemas:
 *   1. "flows" files with graph.nodes / graph.links.
 *   2. "listening"-style files with no node/edge arrays: derived from "chain",
 *      linking each module to its pipeline stage.
 */
public final class AppStudiesGraphBuilder {

    private AppStudiesGraphBuilder() {
    }

    public static void declareColumns(ContainerLoader container) {
        container.addNodeColumn("kind", String.class);
        container.addNodeColumn("vendor", String.class);
        container.addNodeColumn("version", String.class);
        container.addEdgeColumn("relation", String.class);
    }

    public static void addDocument(ContainerLoader container, JSONObject root, Report report) {

        String version = resolveVersion(root);
        SharedVersionIndex.INSTANCE.add(version);
        double t = AppStudiesVersionMapper.toDouble(version);

        boolean built = false;

        JSONObject graphObj = root.optJSONObject("graph");
        if (graphObj != null) {
            JSONArray nodes = graphObj.optJSONArray("nodes");
            JSONArray links = optLinks(graphObj);
            if (nodes != null && nodes.length() > 0) {
                buildFromExplicitGraph(container, nodes, links, version, t);
                built = true;
            }
        }

        if (!built) {
            JSONArray chain = root.optJSONArray("chain");
            if (chain != null && chain.length() > 0) {
                buildFromChain(container, chain, version, t);
                built = true;
            }
        }

        if (!built && report != null) {
            report.logIssue(new Issue(
                    "AppStudies: no graph or chain data for version " + version,
                    Issue.Level.WARNING));
        }
    }

    // -- Schema 1 ----------------------------------------------------------

    private static void buildFromExplicitGraph(ContainerLoader container,
                                               JSONArray nodes, JSONArray links,
                                               String version, double t) {
        for (int i = 0; i < nodes.length(); i++) {
            JSONObject n = nodes.optJSONObject(i);
            if (n == null) {
                continue;
            }
            String id = n.optString("id", n.optString("name", String.valueOf(i)));
            NodeDraft node = getOrCreateNode(container, id, t);
            node.setValue("kind", "node");
            node.setValue("version", version);
            if (n.has("label")) {
                node.setLabel(n.optString("label", id));
            }
        }

        if (links != null) {
            for (int i = 0; i < links.length(); i++) {
                JSONObject l = links.optJSONObject(i);
                if (l == null) {
                    continue;
                }
                String src = l.optString("source", null);
                String tgt = l.optString("target", null);
                if (src == null || tgt == null) {
                    continue;
                }
                NodeDraft s = getOrCreateNode(container, src, t);
                NodeDraft d = getOrCreateNode(container, tgt, t);
                addEdge(container, s, d, "link", t);
            }
        }
    }

    // -- Schema 2 ----------------------------------------------------------

    private static void buildFromChain(ContainerLoader container, JSONArray chain,
                                       String version, double t) {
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
            String vendor = c.optString("vendor", "unknown");

            String stageId = "stage:" + stage;
            NodeDraft stageNode = getOrCreateNode(container, stageId, t);
            stageNode.setLabel(stage);
            stageNode.setValue("kind", "stage");
            stageNode.setValue("version", version);

            String moduleId = "module:" + module;
            NodeDraft moduleNode = getOrCreateNode(container, moduleId, t);
            moduleNode.setLabel(shortName(module));
            moduleNode.setValue("kind", "module");
            moduleNode.setValue("vendor", vendor);
            moduleNode.setValue("version", version);

            addEdge(container, moduleNode, stageNode, "module->stage", t);
        }
    }

    // -- helpers -----------------------------------------------------------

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

    private static void addEdge(ContainerLoader container, NodeDraft s, NodeDraft d,
                                String relation, double t) {
        String edgeId = s.getId() + "->" + d.getId();
        EdgeDraft edge;
        if (container.edgeExists(edgeId)) {
            edge = container.getEdge(edgeId);
        } else {
            edge = container.factory().newEdgeDraft(edgeId);
            edge.setSource(s);
            edge.setTarget(d);
            edge.setValue("relation", relation);
            container.addEdge(edge);
        }
        edge.addTimestamp(t);
    }

    private static JSONArray optLinks(JSONObject graph) {
        JSONArray a = graph.optJSONArray("links");
        return a != null ? a : graph.optJSONArray("edges");
    }

    private static String resolveVersion(JSONObject root) {
        JSONObject app = root.optJSONObject("app");
        if (app != null) {
            String v = app.optString("version", null);
            if (v != null && !v.isEmpty()) {
                return v;
            }
        }
        return root.optString("toolkit_version", "0");
    }

    private static String shortName(String path) {
        int slash = path.lastIndexOf('/');
        return slash >= 0 ? path.substring(slash + 1) : path;
    }
}
