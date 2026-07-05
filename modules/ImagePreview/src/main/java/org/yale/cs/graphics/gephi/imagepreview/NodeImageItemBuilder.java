/*
Copyright 2012 Yale Computer Graphics Group
Authors : Yitzchak Lockerman
Website : http://graphics.cs.yale.edu/

DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS HEADER.

Copyright 2012 Yale Computer Graphics Group. All rights reserved.

The contents of this file are subject to the terms of the GNU
General Public License Version 3 only ("GPL" or "License"). 
You may not use this file except in compliance with the
License. You can obtain a copy of the License at /gpl-3.0.txt.
See the License for the specific language governing permissions and limitations 
under the License.  When distributing the software, include this License Header
Notice in each file and include the License file at /gpl-3.0.txt. 
If applicable, add the following below the License Header, with the fields
enclosed by brackets [] replaced by your own identifying information:
"Portions Copyrighted [year] [name of copyright owner]"

Contributor(s): Totetmatt (0.9.X Transition)
Contributor(s): iaine (0.11.x Transition)

This file is based on, and meant to be used with, Gephi. (http://gephi.org/)
 */
package org.yale.cs.graphics.gephi.imagepreview;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.gephi.graph.api.Column;
import org.gephi.graph.api.Graph;
import org.gephi.graph.api.Node;
import org.gephi.graph.api.NodeIterable;
import org.gephi.preview.api.Item;
import org.gephi.preview.plugin.items.NodeItem;
import org.gephi.preview.spi.ItemBuilder;
import org.openide.util.lookup.ServiceProvider;

/**
 * This is a simple class that creates an {@link ImageItem} for each node.
 *
 * @author Yitzchak Lockerman
 */
@ServiceProvider(service = ItemBuilder.class)
public class NodeImageItemBuilder implements ItemBuilder {

    private static final Logger LOG = Logger.getLogger(NodeImageItemBuilder.class.getName());

    @Override
    public Item[] getItems(Graph graph) {
        final List<Item> items = new ArrayList<Item>();
        final Column imageColumn = graph.getModel().getNodeTable().getColumn("image");

        if (imageColumn == null) {
            // Diagnostic: list the columns that DO exist so a naming mismatch
            // (e.g. "Image" vs "image", or a different id) is obvious in the log.
            final StringBuilder cols = new StringBuilder();
            for (Column c : graph.getModel().getNodeTable().toArray()) {
                cols.append('"').append(c.getId()).append("\" ");
            }
            LOG.log(Level.WARNING,
                "No node column with id \"image\" found. Existing columns: {0}", cols.toString().trim());
            return new Item[0];
        }

        LOG.log(Level.INFO,
            "image column found: id=\"{0}\" title=\"{1}\" type={2}",
            new Object[]{imageColumn.getId(), imageColumn.getTitle(),
                imageColumn.getTypeClass().getName()});

        final NodeIterable nodesIterable = graph.getNodes();
        int nodeCount = 0;
        try {
            for (Node node : nodesIterable) {
                nodeCount++;
                final Object raw = node.getAttribute(imageColumn);
                LOG.log(Level.INFO, "  node {0}: image attribute = {1}",
                    new Object[]{node.getId(), raw});
                final String imageName = Objects.toString(raw, null);

                if (imageName != null && !imageName.trim().isEmpty()) {
                    final ImageItem imageItem = new ImageItem(imageName);
                    imageItem.setData(NodeItem.X, node.x());
                    imageItem.setData(NodeItem.Y, -node.y());
                    imageItem.setData(NodeItem.Z, node.z());
                    imageItem.setData(NodeItem.SIZE, node.size() * 2f);
                    imageItem.setData(NodeItem.COLOR, new Color((int) (node.r() * 255),
                        (int) (node.g() * 255),
                        (int) (node.b() * 255),
                        (int) (node.alpha() * 255)));

                    items.add(imageItem);
                }
            }
        } catch (Exception e) {
            nodesIterable.doBreak();
            LOG.log(Level.SEVERE, null, e);
        }

        LOG.log(Level.INFO, "NodeImageItemBuilder saw {0} node(s), built {1} image item(s)",
            new Object[]{nodeCount, items.size()});
        return items.toArray(new Item[0]);
    }

    @Override
    public String getType() {
        return ImageItem.IMAGE;
    }

}